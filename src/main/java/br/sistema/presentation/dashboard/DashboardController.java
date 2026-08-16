package br.sistema.presentation.dashboard;

import br.sistema.application.dto.BlocoDashboard;
import br.sistema.application.dto.CategoriaResumo;
import br.sistema.application.dto.HoraMovimento;
import br.sistema.application.dto.MetricaDashboard;
import br.sistema.application.dto.PagamentoFormaResumo;
import br.sistema.application.dto.PeriodoDashboard;
import br.sistema.application.dto.PontoDashboard;
import br.sistema.application.dto.ProdutoRankingLinha;
import br.sistema.application.dto.ResumoVendaConcluida;
import br.sistema.application.dto.VendaResumoLinha;
import br.sistema.application.dto.VisaoDashboard;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.domain.model.dashboard.DashboardRegras;
import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppModal;
import br.sistema.presentation.shell.Refreshable;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import javafx.util.StringConverter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Painel administrativo.
 *
 * <p>Responde rápido a poucas perguntas — quanto vendemos, quantas vendas,
 * ticket médio, quantos produtos e qual a tendência — em vez de despejar tudo que
 * o sistema sabe. Por isso: quatro indicadores, <b>um</b> gráfico e no máximo
 * dois blocos complementares escolhidos pelo usuário.
 *
 * <p><b>Trocar métrica não recarrega nada.</b> A carga traz as quatro séries
 * juntas; os botões Faturamento/Vendas/Produtos/Ticket apenas redesenham o mesmo
 * gráfico a partir da visão já em memória. Só mudar o período (ou o conjunto de
 * blocos) volta ao banco.
 */
public class DashboardController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(DashboardController.class);
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter HORA_FMT =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter ATUALIZADO_FMT =
            DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault());
    /** Alvo de rótulos no eixo do tempo: além disso vira parede de texto. */
    private static final int MAX_ROTULOS_EIXO = 10;
    /** Teto de altura da lista dentro de um bloco; o excedente rola. */
    private static final double ALTURA_MAX_BLOCO = 196;

    @FXML private ComboBox<PeriodoPreset> cmbPeriodo;
    @FXML private HBox boxDatasPersonalizadas;
    @FXML private DatePicker dataInicio;
    @FXML private DatePicker dataFim;
    @FXML private MenuButton menuExportar;
    @FXML private MenuItem itemRelatorioVendas;
    @FXML private MenuItem itemRelatorioEstoque;
    @FXML private AppButton btnPersonalizar;

    @FXML private HBox kpiRow;
    @FXML private VBox cardFaturamento;
    @FXML private VBox cardVendas;
    @FXML private VBox cardTicket;
    @FXML private VBox cardProdutos;
    @FXML private Label lblFaturamento;
    @FXML private Label lblFaturamentoDelta;
    @FXML private Label lblVendas;
    @FXML private Label lblVendasDelta;
    @FXML private Label lblTicket;
    @FXML private Label lblTicketDelta;
    @FXML private Label lblProdutos;
    @FXML private Label lblProdutosDelta;

    @FXML private Label lblMetricaTitulo;
    @FXML private Label lblMetricaValor;
    @FXML private HBox segMetricas;
    @FXML private AreaChart<Number, Number> grafico;
    @FXML private NumberAxis eixoX;
    @FXML private NumberAxis eixoY;
    @FXML private VBox graficoVazio;

    @FXML private HBox blocosRow;
    @FXML private Label ultimaAtualizacaoLabel;

    private final NumberFormat moeda = NumberFormat.getCurrencyInstance(PT_BR);
    private final NumberFormat inteiro = NumberFormat.getIntegerInstance(PT_BR);
    private final DashboardPreferencias preferencias = new DashboardPreferencias();

    private final List<AppButton> botoesMetrica = new ArrayList<>();
    /** Última visão carregada: fonte de tudo que a tela desenha sem ir ao banco. */
    private VisaoDashboard visao;
    private MetricaDashboard metrica;
    private Set<BlocoDashboard> blocos;
    private Set<MetricaDashboard> kpisVisiveis;
    /** Quantidade por produto vs. faturamento por produto, no bloco de ranking. */
    private boolean rankingPorValor;
    private Timeline refreshTimeline;
    private boolean carregando;

    @FXML
    void initialize() {
        metrica = preferencias.metrica();
        blocos = new LinkedHashSet<>(preferencias.blocos());
        kpisVisiveis = new LinkedHashSet<>(preferencias.kpis());
        aplicarVisibilidadeKpis();

        configurarPeriodo();
        configurarMetricas();
        configurarGrafico();

        btnPersonalizar.setOnAction(e -> abrirPersonalizacao());
        itemRelatorioVendas.setOnAction(e -> exportarVendas());
        itemRelatorioEstoque.setOnAction(e -> exportarEstoque());

        int segundos = UiContext.get().dashboardRefreshSeconds();
        refreshTimeline = new Timeline(new KeyFrame(Duration.seconds(segundos), e -> carregar()));
        refreshTimeline.setCycleCount(Timeline.INDEFINITE);
        refreshTimeline.play();
        carregar();
    }

    public void shutdown() {
        if (refreshTimeline != null) {
            refreshTimeline.stop();
        }
    }

    @Override
    public void refresh() {
        carregar();
    }

    // ----------------------------------------------------------------------
    // Filtros do topo
    // ----------------------------------------------------------------------

    private void configurarPeriodo() {
        cmbPeriodo.getItems().setAll(PeriodoPreset.values());
        cmbPeriodo.getSelectionModel().select(preferencias.periodo());
        aplicarVisibilidadeDatas(cmbPeriodo.getValue());

        cmbPeriodo.getSelectionModel().selectedItemProperty().addListener((obs, antigo, novo) -> {
            if (novo == null) {
                return;
            }
            preferencias.salvarPeriodo(novo);
            aplicarVisibilidadeDatas(novo);
            carregar();
        });

        LocalDate hoje = LocalDate.now();
        dataInicio.setValue(hoje.withDayOfMonth(1));
        dataFim.setValue(hoje);
        dataInicio.valueProperty().addListener((obs, a, b) -> carregar());
        dataFim.valueProperty().addListener((obs, a, b) -> carregar());
    }

    private void aplicarVisibilidadeDatas(PeriodoPreset preset) {
        boolean personalizado = preset != null && preset.exigeDatas();
        boxDatasPersonalizadas.setManaged(personalizado);
        boxDatasPersonalizadas.setVisible(personalizado);
    }

    /** Período efetivo: preset resolvido, ou o intervalo digitado quando personalizado. */
    private PeriodoDashboard periodoAtual() {
        PeriodoPreset preset = cmbPeriodo.getValue();
        LocalDate hoje = LocalDate.now();
        if (preset == null) {
            return PeriodoPreset.ULTIMOS_30_DIAS.resolver(hoje);
        }
        if (!preset.exigeDatas()) {
            return preset.resolver(hoje);
        }
        LocalDate inicio = dataInicio.getValue();
        LocalDate fim = dataFim.getValue();
        if (inicio == null || fim == null || fim.isBefore(inicio)) {
            return preset.resolver(hoje);
        }
        return PeriodoDashboard.de(inicio, fim);
    }

    // ----------------------------------------------------------------------
    // Seletor de métrica — troca a série do mesmo gráfico
    // ----------------------------------------------------------------------

    private void configurarMetricas() {
        botoesMetrica.clear();
        segMetricas.getChildren().clear();
        for (MetricaDashboard opcao : MetricaDashboard.values()) {
            AppButton botao = new AppButton(opcao.rotulo(), AppButton.Variant.SECONDARY);
            botao.getStyleClass().add("seg-item");
            botao.setOnAction(e -> selecionarMetrica(opcao));
            botao.setUserData(opcao);
            botoesMetrica.add(botao);
            segMetricas.getChildren().add(botao);
        }
        marcarMetricaAtiva();
    }

    private void selecionarMetrica(MetricaDashboard nova) {
        if (nova == metrica) {
            return;
        }
        metrica = nova;
        preferencias.salvarMetrica(nova);
        marcarMetricaAtiva();
        // Sem ida ao banco: a visão em memória já traz as quatro métricas.
        desenharGrafico();
    }

    private void marcarMetricaAtiva() {
        for (AppButton botao : botoesMetrica) {
            boolean ativo = botao.getUserData() == metrica;
            botao.getStyleClass().remove("seg-item-ativo");
            if (ativo) {
                botao.getStyleClass().add("seg-item-ativo");
            }
        }
    }

    // ----------------------------------------------------------------------
    // Carga
    // ----------------------------------------------------------------------

    private void carregar() {
        if (carregando) {
            return;
        }
        carregando = true;
        ultimaAtualizacaoLabel.setText("Atualizando…");
        PeriodoDashboard periodo = periodoAtual();
        Set<BlocoDashboard> selecionados = Set.copyOf(blocos);

        Task<VisaoDashboard> task = new Task<>() {
            @Override
            protected VisaoDashboard call() {
                return UiContext.get().dashboardService().carregarVisao(periodo, selecionados);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            carregando = false;
            aplicar(task.getValue());
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            carregando = false;
            log.warn("Falha ao carregar o painel", task.getException());
            ultimaAtualizacaoLabel.setText("Erro ao carregar painel — verifique a conexão com o banco");
        }));
        Thread.startVirtualThread(task);
    }

    private void aplicar(VisaoDashboard nova) {
        this.visao = nova;
        atualizarIndicadores();
        desenharGrafico();
        montarBlocos();
        ultimaAtualizacaoLabel.setText("Atualizado em " + ATUALIZADO_FMT.format(nova.geradoEm()));
    }

    /** Mostra apenas os cards escolhidos; os visíveis dividem a largura entre si. */
    private void aplicarVisibilidadeKpis() {
        exibir(cardFaturamento, kpisVisiveis.contains(MetricaDashboard.FATURAMENTO));
        exibir(cardVendas, kpisVisiveis.contains(MetricaDashboard.VENDAS));
        exibir(cardTicket, kpisVisiveis.contains(MetricaDashboard.TICKET_MEDIO));
        exibir(cardProdutos, kpisVisiveis.contains(MetricaDashboard.PRODUTOS_VENDIDOS));
        kpiRow.setManaged(!kpisVisiveis.isEmpty());
        kpiRow.setVisible(!kpisVisiveis.isEmpty());
    }

    private static void exibir(Node node, boolean visivel) {
        node.setManaged(visivel);
        node.setVisible(visivel);
    }

    private void atualizarIndicadores() {
        lblFaturamento.setText(moeda.format(visao.atual().faturamento()));
        // Faturamento é LÍQUIDO de devoluções; o tooltip diz quanto foi
        // descontado, para o número nunca parecer "errado" a quem soma na mão.
        if (visao.devolucoesValor().signum() > 0) {
            lblFaturamento.setTooltip(new javafx.scene.control.Tooltip(
                    "Já desconta " + moeda.format(visao.devolucoesValor())
                            + " de " + visao.devolucoesQuantidade() + " devolução(ões) no período"));
        } else {
            lblFaturamento.setTooltip(null);
        }
        lblVendas.setText(inteiro.format(visao.atual().vendas()));
        lblTicket.setText(moeda.format(visao.atual().ticketMedio()));
        lblProdutos.setText(inteiro.format(visao.atual().unidades()));

        aplicarDelta(lblFaturamentoDelta, MetricaDashboard.FATURAMENTO);
        aplicarDelta(lblVendasDelta, MetricaDashboard.VENDAS);
        aplicarDelta(lblTicketDelta, MetricaDashboard.TICKET_MEDIO);
        aplicarDelta(lblProdutosDelta, MetricaDashboard.PRODUTOS_VENDIDOS);
    }

    /**
     * Comparação com o período anterior. Quando o período anterior não teve
     * movimento não há percentual honesto a mostrar, e a linha some — melhor do
     * que exibir um "↑ 100%" inventado.
     */
    private void aplicarDelta(Label alvo, MetricaDashboard qual) {
        Optional<BigDecimal> variacao = visao.variacao(qual);
        alvo.getStyleClass().removeAll("kpi-delta-alta", "kpi-delta-baixa", "kpi-delta-neutro");
        if (variacao.isEmpty()) {
            alvo.setText("sem base de comparação");
            alvo.getStyleClass().add("kpi-delta-neutro");
            return;
        }
        BigDecimal valor = variacao.get();
        int sinal = valor.signum();
        String seta = sinal > 0 ? "↑ " : sinal < 0 ? "↓ " : "→ ";
        alvo.setText(seta + valor.abs().toPlainString().replace('.', ',') + "% vs. período anterior");
        alvo.getStyleClass().add(sinal > 0 ? "kpi-delta-alta" : sinal < 0 ? "kpi-delta-baixa" : "kpi-delta-neutro");
    }

    // ----------------------------------------------------------------------
    // Gráfico
    // ----------------------------------------------------------------------

    private void configurarGrafico() {
        grafico.setLegendVisible(false);
        grafico.setAnimated(false);
        eixoY.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number valor) {
                return formatarEixoY(valor);
            }

            @Override
            public Number fromString(String texto) {
                return 0;
            }
        });
    }

    private void desenharGrafico() {
        if (visao == null) {
            return;
        }
        lblMetricaTitulo.setText(metrica.rotulo());
        lblMetricaValor.setText(formatar(metrica.valor(visao.atual()), metrica.monetaria()));

        List<PontoDashboard> serie = visao.serie();
        boolean vazio = visao.vazio() || serie.isEmpty();
        graficoVazio.setManaged(vazio);
        graficoVazio.setVisible(vazio);
        grafico.setVisible(!vazio);
        grafico.setManaged(!vazio);
        if (vazio) {
            grafico.getData().clear();
            return;
        }

        XYChart.Series<Number, Number> dados = new XYChart.Series<>();
        for (int i = 0; i < serie.size(); i++) {
            PontoDashboard ponto = serie.get(i);
            XYChart.Data<Number, Number> item = new XYChart.Data<>(i, metrica.valor(ponto));
            dados.getData().add(item);
        }
        grafico.getData().setAll(List.of(dados));
        configurarEixoX(serie);
        instalarTooltips(dados, serie);

        // Transição discreta ao trocar de métrica/período.
        FadeTransition fade = new FadeTransition(Duration.millis(220), grafico);
        fade.setFromValue(0.35);
        fade.setToValue(1);
        fade.play();
    }

    /**
     * Eixo do tempo por índice, com rótulos espaçados.
     *
     * <p>Um eixo de categorias mostraria os 30 rótulos de "Últimos 30 dias" um
     * colado no outro; aqui só aparece um a cada N, e o rótulo completo continua
     * disponível no tooltip.
     */
    private void configurarEixoX(List<PontoDashboard> serie) {
        int ultimo = Math.max(1, serie.size() - 1);
        int passo = Math.max(1, (int) Math.ceil(serie.size() / (double) MAX_ROTULOS_EIXO));
        eixoX.setAutoRanging(false);
        eixoX.setLowerBound(0);
        eixoX.setUpperBound(ultimo);
        eixoX.setTickUnit(passo);
        eixoX.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number valor) {
                double bruto = valor.doubleValue();
                int indice = (int) Math.round(bruto);
                if (Math.abs(bruto - indice) > 0.001 || indice < 0 || indice >= serie.size()) {
                    return "";
                }
                return serie.get(indice).rotulo();
            }

            @Override
            public Number fromString(String texto) {
                return 0;
            }
        });
    }

    private void instalarTooltips(XYChart.Series<Number, Number> dados, List<PontoDashboard> serie) {
        // Os nós só existem depois que o gráfico faz o layout.
        Platform.runLater(() -> {
            for (int i = 0; i < dados.getData().size() && i < serie.size(); i++) {
                Node no = dados.getData().get(i).getNode();
                if (no == null) {
                    continue;
                }
                PontoDashboard ponto = serie.get(i);
                Tooltip tooltip = new Tooltip(
                        ponto.rotulo() + "\n" + metrica.rotulo() + ": "
                                + formatar(metrica.valor(ponto), metrica.monetaria()));
                tooltip.setShowDelay(Duration.millis(80));
                tooltip.getStyleClass().add("dash-tooltip");
                Tooltip.install(no, tooltip);
            }
        });
    }

    /** Rótulos curtos no eixo: 12.450 vira "12,5 mil". */
    private String formatarEixoY(Number valor) {
        double bruto = valor.doubleValue();
        double absoluto = Math.abs(bruto);
        if (absoluto >= 1_000_000) {
            return String.format(PT_BR, "%.1f mi", bruto / 1_000_000);
        }
        if (absoluto >= 1_000) {
            return String.format(PT_BR, "%.1f mil", bruto / 1_000);
        }
        if (metrica != null && !metrica.monetaria()) {
            return inteiro.format(Math.round(bruto));
        }
        return String.format(PT_BR, "%.0f", bruto);
    }

    private String formatar(BigDecimal valor, boolean monetario) {
        return monetario ? moeda.format(valor) : inteiro.format(valor.longValue());
    }

    // ----------------------------------------------------------------------
    // Blocos complementares (no máximo dois)
    // ----------------------------------------------------------------------

    private void montarBlocos() {
        blocosRow.getChildren().clear();
        for (BlocoDashboard bloco : blocos) {
            VBox card = criarBloco(bloco);
            HBox.setHgrow(card, Priority.ALWAYS);
            card.setMaxWidth(Double.MAX_VALUE);
            blocosRow.getChildren().add(card);
        }
        blocosRow.setManaged(!blocos.isEmpty());
        blocosRow.setVisible(!blocos.isEmpty());
    }

    private VBox criarBloco(BlocoDashboard bloco) {
        VBox card = new VBox(10);
        card.getStyleClass().add("dash-bloco");

        HBox cabecalho = new HBox(8);
        cabecalho.setAlignment(Pos.CENTER_LEFT);
        Label titulo = new Label(bloco.rotulo());
        titulo.getStyleClass().add("dash-bloco-titulo");
        cabecalho.getChildren().add(titulo);

        if (bloco == BlocoDashboard.TOP_PRODUTOS) {
            Region espaco = new Region();
            HBox.setHgrow(espaco, Priority.ALWAYS);
            cabecalho.getChildren().addAll(espaco, alternadorRanking());
        }
        card.getChildren().add(cabecalho);

        VBox conteudo = new VBox(8);
        preencherBloco(bloco, conteudo);

        // O conteúdo rola dentro do card em vez de esticá-lo: oito linhas de
        // "Últimas vendas" empurravam o bloco para fora da área visível da tela.
        ScrollPane rolagem = new ScrollPane(conteudo);
        rolagem.getStyleClass().add("dash-bloco-scroll");
        rolagem.setFitToWidth(true);
        rolagem.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        rolagem.setMaxHeight(ALTURA_MAX_BLOCO);
        rolagem.setPrefHeight(ALTURA_MAX_BLOCO);
        VBox.setVgrow(rolagem, Priority.ALWAYS);
        card.getChildren().add(rolagem);
        return card;
    }

    private HBox alternadorRanking() {
        HBox seg = new HBox();
        seg.getStyleClass().add("segmented");
        AppButton porQtd = new AppButton("Quantidade", AppButton.Variant.SECONDARY);
        AppButton porValor = new AppButton("Faturamento", AppButton.Variant.SECONDARY);
        porQtd.getStyleClass().addAll("seg-item", "seg-item-pequeno");
        porValor.getStyleClass().addAll("seg-item", "seg-item-pequeno");
        (rankingPorValor ? porValor : porQtd).getStyleClass().add("seg-item-ativo");
        // Os dois rankings já vieram na mesma carga: alternar é só redesenhar.
        porQtd.setOnAction(e -> {
            rankingPorValor = false;
            montarBlocos();
        });
        porValor.setOnAction(e -> {
            rankingPorValor = true;
            montarBlocos();
        });
        seg.getChildren().addAll(porQtd, porValor);
        return seg;
    }

    private void preencherBloco(BlocoDashboard bloco, VBox destino) {
        switch (bloco) {
            case TOP_PRODUTOS -> {
                List<ProdutoRankingLinha> ranking =
                        rankingPorValor ? visao.topProdutosPorValor() : visao.topProdutosPorQuantidade();
                if (ranking.isEmpty()) {
                    destino.getChildren().add(vazio("Nenhum produto vendido neste período"));
                    return;
                }
                double maximo = ranking.stream()
                        .mapToDouble(l -> rankingPorValor ? l.valorTotal().doubleValue() : l.quantidadeVendida())
                        .max().orElse(1);
                int posicao = 1;
                for (ProdutoRankingLinha linha : ranking) {
                    double valor = rankingPorValor ? linha.valorTotal().doubleValue() : linha.quantidadeVendida();
                    destino.getChildren().add(linhaComBarra(
                            posicao++ + ". " + linha.nome(),
                            rankingPorValor ? moeda.format(linha.valorTotal())
                                    : inteiro.format(linha.quantidadeVendida()),
                            maximo <= 0 ? 0 : valor / maximo));
                }
            }
            case ULTIMAS_VENDAS -> {
                List<VendaResumoLinha> vendas = visao.ultimasVendas();
                if (vendas.isEmpty()) {
                    destino.getChildren().add(vazio("Nenhuma venda neste período"));
                    return;
                }
                for (VendaResumoLinha venda : vendas) {
                    destino.getChildren().add(linhaSimples(
                            "#" + venda.numero(),
                            moeda.format(venda.total()),
                            HORA_FMT.format(venda.concluidaEm())));
                }
            }
            case FORMAS_PAGAMENTO -> {
                List<PagamentoFormaResumo> formas = visao.formasPagamento();
                if (formas.isEmpty()) {
                    destino.getChildren().add(vazio("Nenhum pagamento neste período"));
                    return;
                }
                double total = formas.stream().mapToDouble(f -> f.valorTotal().doubleValue()).sum();
                for (PagamentoFormaResumo forma : formas) {
                    double fracao = total <= 0 ? 0 : forma.valorTotal().doubleValue() / total;
                    destino.getChildren().add(linhaComBarra(
                            nomeForma(forma.forma()),
                            String.format(PT_BR, "%.0f%%", fracao * 100),
                            fracao));
                }
            }
            case CATEGORIAS -> {
                List<CategoriaResumo> categorias = visao.categorias();
                if (categorias.isEmpty()) {
                    destino.getChildren().add(vazio("Nenhuma categoria vendida neste período"));
                    return;
                }
                double maximo = categorias.stream().mapToDouble(CategoriaResumo::quantidade).max().orElse(1);
                for (CategoriaResumo categoria : categorias) {
                    destino.getChildren().add(linhaComBarra(
                            categoria.categoria(),
                            inteiro.format(categoria.quantidade()),
                            maximo <= 0 ? 0 : categoria.quantidade() / maximo));
                }
            }
            case HORARIOS_PICO -> {
                List<HoraMovimento> horarios = visao.horarios();
                if (horarios.isEmpty()) {
                    destino.getChildren().add(vazio("Sem movimento registrado neste período"));
                    return;
                }
                double maximo = horarios.stream().mapToDouble(HoraMovimento::vendas).max().orElse(1);
                for (HoraMovimento hora : horarios.subList(0, Math.min(horarios.size(), 8))) {
                    destino.getChildren().add(linhaComBarra(
                            hora.rotulo(),
                            inteiro.format(hora.vendas()) + " vendas",
                            maximo <= 0 ? 0 : hora.vendas() / maximo));
                }
            }
            case ESTOQUE_BAIXO -> {
                List<EstoqueResumo> estoque = visao.estoqueBaixo();
                if (estoque.isEmpty()) {
                    destino.getChildren().add(vazio("Nenhum produto com estoque baixo"));
                    return;
                }
                for (EstoqueResumo item : estoque) {
                    destino.getChildren().add(linhaSimples(
                            item.nomeProduto(),
                            item.quantidade() + " un.",
                            item.codigoProduto()));
                }
            }
        }
    }

    /** "CREDITO" → "Cartão de Crédito"; valor desconhecido volta como veio. */
    private static String nomeForma(String bruto) {
        try {
            return ResumoVendaConcluida.nomeAmigavel(FormaPagamento.valueOf(bruto));
        } catch (IllegalArgumentException | NullPointerException e) {
            return bruto != null ? bruto : "—";
        }
    }

    /** Linha "rótulo — valor" com barra proporcional discreta. */
    private Node linhaComBarra(String rotulo, String valor, double fracao) {
        Label nome = new Label(rotulo);
        nome.getStyleClass().add("dash-linha-nome");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        Label numero = new Label(valor);
        numero.getStyleClass().add("dash-linha-valor");
        HBox topo = new HBox(8, nome, espaco, numero);
        topo.setAlignment(Pos.CENTER_LEFT);

        Region barra = new Region();
        barra.getStyleClass().add("dash-barra");
        StackPane trilho = new StackPane(barra);
        trilho.getStyleClass().add("dash-barra-trilho");
        trilho.setAlignment(Pos.CENTER_LEFT);
        double fracaoSegura = Math.max(0, Math.min(1, fracao));
        barra.prefWidthProperty().bind(trilho.widthProperty().multiply(fracaoSegura));
        barra.setMinWidth(0);

        return new VBox(4, topo, trilho);
    }

    private Node linhaSimples(String principal, String valor, String apoio) {
        Label nome = new Label(principal);
        nome.getStyleClass().add("dash-linha-nome");
        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        Label numero = new Label(valor);
        numero.getStyleClass().add("dash-linha-valor");
        Label extra = new Label(apoio);
        extra.getStyleClass().add("dash-linha-apoio");
        HBox linha = new HBox(10, nome, espaco, numero, extra);
        linha.setAlignment(Pos.CENTER_LEFT);
        linha.getStyleClass().add("dash-linha");
        return linha;
    }

    private Node vazio(String mensagem) {
        Label label = new Label(mensagem);
        label.getStyleClass().add("dash-vazio-texto");
        label.setWrapText(true);
        return label;
    }

    // ----------------------------------------------------------------------
    // Personalização
    // ----------------------------------------------------------------------

    private void abrirPersonalizacao() {
        StackPane host = modalHost();
        if (host == null) {
            ultimaAtualizacaoLabel.setText("Não foi possível abrir a personalização");
            return;
        }
        Set<BlocoDashboard> escolha = new LinkedHashSet<>(blocos);
        Set<MetricaDashboard> escolhaKpis = new LinkedHashSet<>(kpisVisiveis);
        List<CheckBox> caixas = new ArrayList<>();

        VBox lista = new VBox(8);

        Label tituloKpis = new Label("Indicadores principais");
        tituloKpis.getStyleClass().add("dash-bloco-titulo");
        lista.getChildren().add(tituloKpis);
        List<CheckBox> caixasKpi = new ArrayList<>();
        for (MetricaDashboard indicador : MetricaDashboard.values()) {
            CheckBox caixa = new CheckBox(indicador.rotulo());
            caixa.setSelected(escolhaKpis.contains(indicador));
            caixa.selectedProperty().addListener((obs, antes, agora) -> {
                if (agora) {
                    escolhaKpis.add(indicador);
                } else {
                    escolhaKpis.remove(indicador);
                }
                // Some o último card e o topo do painel fica vazio: o penúltimo
                // trava para que sempre reste um indicador.
                travarUltimoKpi(caixasKpi, escolhaKpis);
            });
            caixasKpi.add(caixa);
            lista.getChildren().add(caixa);
        }
        travarUltimoKpi(caixasKpi, escolhaKpis);

        Label tituloBlocos = new Label("Informações complementares");
        tituloBlocos.getStyleClass().add("dash-bloco-titulo");
        Label ajuda = new Label("Escolha até " + DashboardRegras.MAX_BLOCOS_SECUNDARIOS
                + " para exibir abaixo do gráfico.");
        ajuda.getStyleClass().add("app-label-muted");
        ajuda.setWrapText(true);
        lista.getChildren().addAll(new Region(), tituloBlocos, ajuda);

        for (BlocoDashboard bloco : BlocoDashboard.values()) {
            CheckBox caixa = new CheckBox(bloco.rotulo());
            caixa.setSelected(escolha.contains(bloco));
            caixa.setUserData(bloco);
            caixa.selectedProperty().addListener((obs, antes, agora) -> {
                if (agora) {
                    escolha.add(bloco);
                } else {
                    escolha.remove(bloco);
                }
                // O limite é a razão de ser desta tela: sem ele o painel volta a
                // ficar poluído. Desabilita o que sobra em vez de recusar depois.
                for (CheckBox outra : caixas) {
                    if (!outra.isSelected()) {
                        outra.setDisable(escolha.size() >= DashboardRegras.MAX_BLOCOS_SECUNDARIOS);
                    }
                }
            });
            caixas.add(caixa);
            lista.getChildren().add(caixa);
        }
        for (CheckBox caixa : caixas) {
            if (!caixa.isSelected()) {
                caixa.setDisable(escolha.size() >= DashboardRegras.MAX_BLOCOS_SECUNDARIOS);
            }
        }

        AppModal.show(host, "Personalizar dashboard", lista, () -> {
            if (!escolhaKpis.equals(kpisVisiveis)) {
                kpisVisiveis = new LinkedHashSet<>(escolhaKpis);
                preferencias.salvarKpis(kpisVisiveis);
                aplicarVisibilidadeKpis();
            }
            if (escolha.equals(blocos)) {
                return;
            }
            blocos = new LinkedHashSet<>(escolha);
            preferencias.salvarBlocos(blocos);
            // Blocos novos podem precisar de dados que não foram consultados.
            carregar();
        });
    }

    /** Impede desmarcar o único indicador restante. */
    private static void travarUltimoKpi(List<CheckBox> caixas, Set<MetricaDashboard> escolhidos) {
        boolean apenasUm = escolhidos.size() <= 1;
        for (CheckBox caixa : caixas) {
            caixa.setDisable(apenasUm && caixa.isSelected());
        }
    }

    private StackPane modalHost() {
        if (ultimaAtualizacaoLabel.getScene() == null) {
            return null;
        }
        javafx.scene.Parent raiz = ultimaAtualizacaoLabel.getScene().getRoot();
        if (raiz instanceof StackPane pane) {
            return pane;
        }
        StackPane host = new StackPane(raiz);
        ultimaAtualizacaoLabel.getScene().setRoot(host);
        return host;
    }

    // ----------------------------------------------------------------------
    // Exportações
    // ----------------------------------------------------------------------

    private void exportarVendas() {
        PeriodoDashboard periodo = periodoAtual();
        salvarPdf(() -> UiContext.get().relatorioService()
                        .gerarRelatorioVendas(periodo.inicio(), periodo.fim()),
                "relatorio_vendas.pdf", "Salvar relatório de vendas");
    }

    private void exportarEstoque() {
        salvarPdf(() -> UiContext.get().relatorioService().gerarRelatorioEstoque(),
                "relatorio_estoque.pdf", "Salvar relatório de estoque");
    }

    private void salvarPdf(PdfSupplier supplier, String nomePadrao, String titulo) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(titulo);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        chooser.setInitialFileName(nomePadrao);
        var janela = ultimaAtualizacaoLabel.getScene() != null
                ? ultimaAtualizacaoLabel.getScene().getWindow() : null;
        if (janela == null) {
            ultimaAtualizacaoLabel.setText("Janela indisponível para salvar PDF");
            return;
        }
        Path destino;
        try {
            java.io.File arquivo = chooser.showSaveDialog(janela);
            if (arquivo == null) {
                return;
            }
            destino = arquivo.toPath();
        } catch (RuntimeException e) {
            ultimaAtualizacaoLabel.setText("Seleção de arquivo cancelada");
            return;
        }

        menuExportar.setDisable(true);
        Task<byte[]> task = new Task<>() {
            @Override
            protected byte[] call() throws Exception {
                return supplier.get();
            }
        };
        task.setOnSucceeded(ev -> Platform.runLater(() -> {
            try {
                Files.write(destino, task.getValue());
                ultimaAtualizacaoLabel.setText("Relatório salvo em " + destino.toAbsolutePath());
            } catch (Exception ex) {
                log.warn("Falha ao salvar PDF", ex);
                ultimaAtualizacaoLabel.setText("Erro ao salvar PDF: " + ex.getMessage());
            } finally {
                menuExportar.setDisable(false);
            }
        }));
        task.setOnFailed(ev -> Platform.runLater(() -> {
            log.warn("Falha ao gerar relatório", task.getException());
            ultimaAtualizacaoLabel.setText("Erro ao gerar relatório — verifique permissões e banco");
            menuExportar.setDisable(false);
        }));
        Thread.startVirtualThread(task);
    }

    @FunctionalInterface
    private interface PdfSupplier {
        byte[] get() throws Exception;
    }
}
