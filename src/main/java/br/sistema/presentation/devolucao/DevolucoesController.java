package br.sistema.presentation.devolucao;

import br.sistema.application.service.DevolucaoService;
import br.sistema.application.service.DevolucaoService.ConsultaVenda;
import br.sistema.application.service.DevolucaoService.ItemConsulta;
import br.sistema.domain.model.devolucao.Devolucao;
import br.sistema.domain.model.devolucao.FormaReembolso;
import br.sistema.domain.model.devolucao.TipoDevolucao;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppDialogs;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import br.sistema.presentation.shell.Refreshable;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Balcão de devoluções e trocas.
 *
 * <p>O valor a devolver é <b>sempre</b> recalculado no serviço a partir do que
 * foi pago — a tela só coleta quantidades. Nenhum campo aqui permite digitar
 * valor de reembolso, de propósito.
 */
public class DevolucoesController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(DevolucoesController.class);
    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    @FXML private AppTextField numeroVendaField;
    @FXML private AppButton btnBuscar;
    @FXML private Label vendaInfoLabel;
    @FXML private AppTableView<LinhaItem> tabelaItens;
    @FXML private ComboBox<TipoDevolucao> tipoCombo;
    @FXML private ComboBox<FormaReembolso> reembolsoCombo;
    @FXML private AppTextField motivoField;
    @FXML private Label totalLabel;
    @FXML private AppButton btnConfirmar;
    @FXML private Label statusLabel;
    @FXML private AppTableView<Devolucao> tabelaHistorico;

    // Troca por outro produto
    @FXML private javafx.scene.layout.VBox trocaBox;
    @FXML private AppTextField novoProdutoField;
    @FXML private Spinner<Integer> novoQtdSpinner;
    @FXML private AppButton btnAdicionarNovo;
    @FXML private AppTableView<LinhaNovo> tabelaNovos;
    @FXML private Label resumoTrocaLabel;
    @FXML private javafx.scene.layout.VBox diferencaBox;
    @FXML private ComboBox<br.sistema.domain.model.venda.FormaPagamento> formaDiferencaCombo;
    @FXML private javafx.scene.layout.VBox sobraBox;
    @FXML private ComboBox<FormaReembolso> formaSobraCombo;

    private final ObservableList<LinhaItem> itens = FXCollections.observableArrayList();
    private final ObservableList<LinhaNovo> novos = FXCollections.observableArrayList();
    private final ObservableList<Devolucao> historico = FXCollections.observableArrayList();

    private ConsultaVenda consultaAtual;

    @FXML
    void initialize() {
        configurarTabelaItens();
        configurarTabelaHistorico();
        tabelaItens.setItems(itens);
        tabelaHistorico.setItems(historico);

        tipoCombo.getItems().addAll(TipoDevolucao.values());
        tipoCombo.setValue(TipoDevolucao.TROCA);
        reembolsoCombo.getItems().addAll(FormaReembolso.values());
        reembolsoCombo.setValue(FormaReembolso.TROCA_POR_PRODUTO);

        // Troca direta não mexe no caixa; devolução normalmente sim. Ajustar o
        // padrão junto com o tipo poupa um esquecimento comum do operador.
        tipoCombo.valueProperty().addListener((obs, antigo, novo) -> {
            if (novo == TipoDevolucao.TROCA) {
                reembolsoCombo.setValue(FormaReembolso.TROCA_POR_PRODUTO);
            } else if (reembolsoCombo.getValue() == FormaReembolso.TROCA_POR_PRODUTO) {
                reembolsoCombo.setValue(FormaReembolso.DINHEIRO);
            }
        });

        btnBuscar.setOnAction(e -> buscarVenda());
        numeroVendaField.setOnAction(e -> buscarVenda());
        btnConfirmar.setOnAction(e -> confirmar());

        configurarTroca();

        limpar();
        refresh();
    }

    private void configurarTroca() {
        configurarTabelaNovos();
        tabelaNovos.setItems(novos);
        novoQtdSpinner.setValueFactory(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 999, 1));

        // Formas de pagar a diferença: as mesmas do caixa (sem VALE/MISTO, que
        // não fazem sentido aqui — o vale é justamente o crédito da devolução).
        formaDiferencaCombo.getItems().addAll(
                br.sistema.domain.model.venda.FormaPagamento.DINHEIRO,
                br.sistema.domain.model.venda.FormaPagamento.PIX,
                br.sistema.domain.model.venda.FormaPagamento.DEBITO,
                br.sistema.domain.model.venda.FormaPagamento.CREDITO);
        formaDiferencaCombo.setValue(br.sistema.domain.model.venda.FormaPagamento.DINHEIRO);
        formaSobraCombo.getItems().addAll(
                FormaReembolso.DINHEIRO, FormaReembolso.PIX, FormaReembolso.VALE_TROCA);
        formaSobraCombo.setValue(FormaReembolso.DINHEIRO);

        btnAdicionarNovo.setOnAction(e -> adicionarProdutoNovo());
        novoProdutoField.setOnAction(e -> adicionarProdutoNovo());

        // O painel de troca só existe quando o reembolso é troca por produto.
        reembolsoCombo.valueProperty().addListener((obs, antigo, novo) -> atualizarModoTroca());
        atualizarModoTroca();
    }

    private boolean modoTrocaPorProduto() {
        return reembolsoCombo.getValue() == FormaReembolso.TROCA_POR_PRODUTO;
    }

    private void atualizarModoTroca() {
        boolean troca = modoTrocaPorProduto();
        trocaBox.setVisible(troca);
        trocaBox.setManaged(troca);
        btnConfirmar.setText(troca ? "Registrar troca" : "Registrar devolução");
        atualizarTotal();
    }

    private void adicionarProdutoNovo() {
        String codigo = novoProdutoField.getText();
        if (codigo == null || codigo.isBlank()) {
            statusLabel.setText("Digite o código do produto novo.");
            return;
        }
        int quantidade = novoQtdSpinner.getValue() == null ? 1 : novoQtdSpinner.getValue();
        Task<java.util.Optional<br.sistema.domain.model.produto.Produto>> task = new Task<>() {
            @Override
            protected java.util.Optional<br.sistema.domain.model.produto.Produto> call() {
                return UiContext.get().vendaService().localizarPorCodigo(codigo.trim());
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            var encontrado = task.getValue();
            if (encontrado.isEmpty()) {
                statusLabel.setText("Nenhum produto com o código \"" + codigo.trim() + "\".");
                return;
            }
            var produto = encontrado.get();
            if (produto.quantidade() < quantidade) {
                statusLabel.setText("Estoque insuficiente de " + produto.nome()
                        + " (" + produto.quantidade() + " disponível).");
                return;
            }
            // Mesmo produto adicionado de novo soma a quantidade.
            LinhaNovo existente = novos.stream()
                    .filter(l -> l.produto.id().equals(produto.id()))
                    .findFirst().orElse(null);
            if (existente != null) {
                existente.quantidade += quantidade;
                tabelaNovos.refresh();
            } else {
                novos.add(new LinhaNovo(produto, quantidade));
            }
            novoProdutoField.setText("");
            statusLabel.setText("");
            atualizarTotal();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            log.warn("Falha ao localizar produto para troca", task.getException());
            statusLabel.setText("Não foi possível localizar o produto. Tente novamente.");
        }));
        Thread.startVirtualThread(task);
    }

    @Override
    public void refresh() {
        Task<List<Devolucao>> task = new Task<>() {
            @Override
            protected List<Devolucao> call() {
                return UiContext.get().devolucaoService().listarRecentes(50);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> historico.setAll(task.getValue())));
        task.setOnFailed(e -> log.warn("Falha ao listar devoluções recentes", task.getException()));
        Thread.startVirtualThread(task);
    }

    private void buscarVenda() {
        String texto = numeroVendaField.getText();
        long numero;
        try {
            numero = Long.parseLong(texto == null ? "" : texto.trim());
        } catch (NumberFormatException ex) {
            statusLabel.setText("Informe o número da venda (só dígitos, como está no recibo).");
            return;
        }
        statusLabel.setText("Buscando venda…");
        Task<ConsultaVenda> task = new Task<>() {
            @Override
            protected ConsultaVenda call() {
                return UiContext.get().devolucaoService().consultarVenda(numero);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> mostrarConsulta(task.getValue())));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable causa = task.getException();
            log.warn("Falha ao consultar venda para devolução", causa);
            limpar();
            statusLabel.setText(causa instanceof IllegalArgumentException && causa.getMessage() != null
                    ? causa.getMessage()
                    : "Não foi possível consultar a venda. Tente novamente.");
        }));
        Thread.startVirtualThread(task);
    }

    private void mostrarConsulta(ConsultaVenda consulta) {
        consultaAtual = consulta;
        itens.setAll(consulta.itens().stream().map(LinhaItem::new).toList());
        statusLabel.setText("");

        String quando = consulta.venda().concluidaEm()
                .map(DATA_HORA::format)
                .orElse("—");
        StringBuilder info = new StringBuilder("Venda #" + consulta.venda().numero()
                + " · concluída em " + quando
                + " · total " + BRL.format(consulta.venda().total()));
        if (!consulta.devolucoesAnteriores().isEmpty()) {
            info.append(" · ").append(consulta.devolucoesAnteriores().size())
                    .append(" devolução(ões) anterior(es)");
        }
        vendaInfoLabel.setText(info.toString());

        if (!consulta.temItensDisponiveis()) {
            statusLabel.setText("Todos os itens desta venda já foram devolvidos.");
        }
        atualizarTotal();
        btnConfirmar.setDisable(!consulta.temItensDisponiveis());
    }

    private void confirmar() {
        if (consultaAtual == null) {
            statusLabel.setText("Busque uma venda primeiro.");
            return;
        }
        Map<Long, Integer> quantidades = new HashMap<>();
        for (LinhaItem linha : itens) {
            if (linha.quantidadeSelecionada > 0) {
                quantidades.put(linha.item.itemVendaId(), linha.quantidadeSelecionada);
            }
        }
        if (quantidades.isEmpty()) {
            statusLabel.setText("Marque a quantidade a devolver em pelo menos um item.");
            return;
        }

        TipoDevolucao tipo = tipoCombo.getValue();
        FormaReembolso reembolso = reembolsoCombo.getValue();
        long numeroVenda = consultaAtual.venda().numero();
        String motivo = motivoField.getText();

        if (modoTrocaPorProduto()) {
            confirmarTroca(numeroVenda, quantidades, motivo);
            return;
        }

        BigDecimal totalPrevisto = totalSelecionado();
        boolean confirmado = AppDialogs.confirmar(
                "Devoluções",
                tipo.rotulo() + " — venda #" + numeroVenda,
                "Confirmar " + tipo.rotulo().toLowerCase(Locale.ROOT) + " de "
                        + quantidades.values().stream().mapToInt(Integer::intValue).sum()
                        + " peça(s), no valor de " + BRL.format(totalPrevisto)
                        + " (" + reembolso.rotulo() + ")?\n\n"
                        + "Os itens voltam ao estoque e a operação fica registrada na auditoria.",
                "Confirmar",
                "Cancelar");
        if (!confirmado) {
            return;
        }

        btnConfirmar.setDisable(true);
        statusLabel.setText("Registrando…");
        Task<Devolucao> task = new Task<>() {
            @Override
            protected Devolucao call() {
                return UiContext.get().devolucaoService()
                        .registrar(numeroVenda, quantidades, tipo, reembolso, motivo);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            Devolucao registrada = task.getValue();
            statusLabel.setText("✓ " + tipo.rotulo() + " registrada: "
                    + BRL.format(registrada.valorTotal()) + " · os itens voltaram ao estoque.");
            motivoField.setText("");
            // Reconsulta a mesma venda: o disponível de cada linha mudou.
            buscarVenda();
            refresh();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            btnConfirmar.setDisable(false);
            Throwable causa = task.getException();
            log.warn("Falha ao registrar devolução", causa);
            statusLabel.setText(causa instanceof IllegalArgumentException && causa.getMessage() != null
                    ? causa.getMessage()
                    : "Não foi possível registrar. Nada foi alterado — tente novamente.");
        }));
        Thread.startVirtualThread(task);
    }

    private void confirmarTroca(long numeroVenda, Map<Long, Integer> quantidades, String motivo) {
        if (novos.isEmpty()) {
            statusLabel.setText("Adicione o(s) produto(s) que o cliente vai levar em troca.");
            return;
        }
        BigDecimal credito = totalSelecionado();
        BigDecimal totalNovos = novos.stream()
                .map(LinhaNovo::totalLinha)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal diferenca = totalNovos.subtract(credito);

        String acerto;
        if (diferenca.signum() > 0) {
            acerto = "Cliente paga a diferença de " + BRL.format(diferenca)
                    + " (" + formaDiferencaCombo.getValue() + ").";
        } else if (diferenca.signum() < 0) {
            acerto = "Sobra de " + BRL.format(diferenca.negate())
                    + " devolvida ao cliente (" + formaSobraCombo.getValue().rotulo() + ").";
        } else {
            acerto = "Sem diferença de valor.";
        }

        boolean confirmado = AppDialogs.confirmar(
                "Devoluções",
                "Troca — venda #" + numeroVenda,
                "Devolver " + quantidades.values().stream().mapToInt(Integer::intValue).sum()
                        + " peça(s) (" + BRL.format(credito) + ") e levar "
                        + novos.stream().mapToInt(l -> l.quantidade).sum()
                        + " peça(s) nova(s) (" + BRL.format(totalNovos) + ").\n"
                        + acerto + "\n\n"
                        + "O estoque é ajustado nos dois sentidos e uma nova venda é registrada.",
                "Confirmar troca",
                "Cancelar");
        if (!confirmado) {
            return;
        }

        Map<Long, Integer> produtosNovos = new HashMap<>();
        for (LinhaNovo linha : novos) {
            produtosNovos.merge(linha.produto.id(), linha.quantidade, Integer::sum);
        }
        var formaDiferenca = formaDiferencaCombo.getValue();
        var formaSobra = formaSobraCombo.getValue();

        btnConfirmar.setDisable(true);
        statusLabel.setText("Registrando troca…");
        Task<DevolucaoService.ResultadoTroca> task = new Task<>() {
            @Override
            protected DevolucaoService.ResultadoTroca call() {
                return UiContext.get().devolucaoService().registrarTroca(
                        numeroVenda, quantidades, produtosNovos, formaDiferenca, formaSobra, motivo);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            var resultado = task.getValue();
            StringBuilder texto = new StringBuilder("✓ Troca registrada — nova venda #")
                    .append(resultado.novaVenda().numero())
                    .append(" (").append(BRL.format(resultado.totalNovos())).append(")");
            if (resultado.pagoPeloCliente().signum() > 0) {
                texto.append(" · cliente pagou ").append(BRL.format(resultado.pagoPeloCliente()));
            }
            if (resultado.devolvidoAoCliente().signum() > 0) {
                texto.append(" · devolvido ao cliente ").append(BRL.format(resultado.devolvidoAoCliente()));
            }
            statusLabel.setText(texto.toString());
            motivoField.setText("");
            novos.clear();
            buscarVenda();
            refresh();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            btnConfirmar.setDisable(false);
            Throwable causa = task.getException();
            log.warn("Falha ao registrar troca", causa);
            // IllegalState = devolução gravada mas venda falhou: a mensagem
            // explica o estado real e o caminho de recuperação. Tem que aparecer.
            statusLabel.setText(causa != null && causa.getMessage() != null
                    && (causa instanceof IllegalArgumentException || causa instanceof IllegalStateException)
                    ? causa.getMessage()
                    : "Não foi possível registrar a troca. Tente novamente.");
        }));
        Thread.startVirtualThread(task);
    }

    private void limpar() {
        consultaAtual = null;
        itens.clear();
        novos.clear();
        vendaInfoLabel.setText("Digite o número da venda e busque para começar.");
        totalLabel.setText("Total a devolver: " + BRL.format(BigDecimal.ZERO));
        btnConfirmar.setDisable(true);
        atualizarTotal();
    }

    private void atualizarTotal() {
        BigDecimal credito = totalSelecionado();
        if (!modoTrocaPorProduto()) {
            totalLabel.setText("Total a devolver: " + BRL.format(credito));
            return;
        }

        BigDecimal totalNovos = novos.stream()
                .map(LinhaNovo::totalLinha)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal diferenca = totalNovos.subtract(credito);

        resumoTrocaLabel.setText("Crédito da devolução: " + BRL.format(credito)
                + "   ·   Produtos novos: " + BRL.format(totalNovos));

        boolean pagaDiferenca = diferenca.signum() > 0;
        boolean recebeSobra = diferenca.signum() < 0;
        diferencaBox.setVisible(pagaDiferenca);
        diferencaBox.setManaged(pagaDiferenca);
        sobraBox.setVisible(recebeSobra);
        sobraBox.setManaged(recebeSobra);

        if (pagaDiferenca) {
            totalLabel.setText("Cliente paga a diferença: " + BRL.format(diferenca));
        } else if (recebeSobra) {
            totalLabel.setText("Sobra para o cliente: " + BRL.format(diferenca.negate()));
        } else {
            totalLabel.setText("Troca sem diferença de valor");
        }
    }

    private BigDecimal totalSelecionado() {
        BigDecimal total = BigDecimal.ZERO;
        for (LinhaItem linha : itens) {
            if (linha.quantidadeSelecionada > 0) {
                total = total.add(linha.item.valorUnitarioPago()
                        .multiply(BigDecimal.valueOf(linha.quantidadeSelecionada)));
            }
        }
        return total;
    }

    // ------------------------------------------------------------- tabelas

    private void configurarTabelaItens() {
        TableColumn<LinhaItem, String> colProduto = new TableColumn<>("Produto");
        colProduto.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().item.produtoNome()));
        colProduto.setPrefWidth(220);

        TableColumn<LinhaItem, String> colVendida = new TableColumn<>("Vendida");
        colVendida.setCellValueFactory(c -> new SimpleStringProperty(
                String.valueOf(c.getValue().item.vendida())));
        colVendida.setPrefWidth(70);

        TableColumn<LinhaItem, String> colDevolvida = new TableColumn<>("Já devolvida");
        colDevolvida.setCellValueFactory(c -> new SimpleStringProperty(
                String.valueOf(c.getValue().item.jaDevolvida())));
        colDevolvida.setPrefWidth(95);

        TableColumn<LinhaItem, String> colValor = new TableColumn<>("Valor pago/un.");
        colValor.setCellValueFactory(c -> new SimpleStringProperty(
                BRL.format(c.getValue().item.valorUnitarioPago())));
        colValor.setPrefWidth(110);

        TableColumn<LinhaItem, String> colGarantia = new TableColumn<>("Garantia");
        colGarantia.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().item.garantiaDescricao()));
        colGarantia.setPrefWidth(190);

        // Spinner por linha: quantidade a devolver, limitada ao disponível.
        TableColumn<LinhaItem, Void> colDevolver = new TableColumn<>("Devolver");
        colDevolver.setPrefWidth(110);
        colDevolver.setSortable(false);
        colDevolver.setCellFactory(col -> new TableCell<>() {
            private final Spinner<Integer> spinner = new Spinner<>();

            {
                spinner.setPrefWidth(90);
                spinner.valueProperty().addListener((obs, antigo, novo) -> {
                    LinhaItem linha = getTableRow() == null ? null : getTableRow().getItem();
                    if (linha != null && novo != null) {
                        linha.quantidadeSelecionada = novo;
                        atualizarTotal();
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                LinhaItem linha = getTableRow() == null ? null : getTableRow().getItem();
                if (empty || linha == null) {
                    setGraphic(null);
                    return;
                }
                if (linha.item.disponivel() <= 0) {
                    setGraphic(null);
                    setText("—");
                    return;
                }
                setText(null);
                spinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                        0, linha.item.disponivel(), linha.quantidadeSelecionada));
                setGraphic(spinner);
            }
        });

        tabelaItens.getColumns().setAll(colProduto, colVendida, colDevolvida,
                colValor, colGarantia, colDevolver);
    }

    private void configurarTabelaHistorico() {
        TableColumn<Devolucao, String> colQuando = new TableColumn<>("Data");
        colQuando.setCellValueFactory(c -> new SimpleStringProperty(
                DATA_HORA.format(c.getValue().criadoEm())));
        colQuando.setPrefWidth(140);

        TableColumn<Devolucao, String> colTipo = new TableColumn<>("Operação");
        colTipo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().tipo().rotulo()));
        colTipo.setPrefWidth(100);

        TableColumn<Devolucao, String> colItens = new TableColumn<>("Itens");
        colItens.setCellValueFactory(c -> new SimpleStringProperty(
                String.valueOf(c.getValue().itens().stream().mapToInt(i -> i.quantidade()).sum())));
        colItens.setPrefWidth(60);

        TableColumn<Devolucao, String> colValor = new TableColumn<>("Valor");
        colValor.setCellValueFactory(c -> new SimpleStringProperty(
                BRL.format(c.getValue().valorTotal())));
        colValor.setPrefWidth(110);

        TableColumn<Devolucao, String> colReembolso = new TableColumn<>("Reembolso");
        colReembolso.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().formaReembolso().rotulo()));
        colReembolso.setPrefWidth(170);

        TableColumn<Devolucao, String> colMotivo = new TableColumn<>("Motivo");
        colMotivo.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().motivo().orElse("")));
        colMotivo.setPrefWidth(220);

        tabelaHistorico.getColumns().setAll(colQuando, colTipo, colItens,
                colValor, colReembolso, colMotivo);
    }

    private void configurarTabelaNovos() {
        TableColumn<LinhaNovo, String> colProduto = new TableColumn<>("Produto");
        colProduto.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().produto.nome()));
        colProduto.setPrefWidth(240);

        TableColumn<LinhaNovo, String> colQtd = new TableColumn<>("Qtd.");
        colQtd.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().quantidade)));
        colQtd.setPrefWidth(60);

        TableColumn<LinhaNovo, String> colPreco = new TableColumn<>("Preço");
        colPreco.setCellValueFactory(c -> new SimpleStringProperty(
                BRL.format(c.getValue().produto.precoVenda())));
        colPreco.setPrefWidth(100);

        TableColumn<LinhaNovo, String> colTotal = new TableColumn<>("Total");
        colTotal.setCellValueFactory(c -> new SimpleStringProperty(BRL.format(c.getValue().totalLinha())));
        colTotal.setPrefWidth(110);

        TableColumn<LinhaNovo, Void> colRemover = new TableColumn<>("");
        colRemover.setPrefWidth(100);
        colRemover.setSortable(false);
        colRemover.setCellFactory(col -> new TableCell<>() {
            private final AppButton botao = new AppButton();

            {
                botao.setText("Remover");
                botao.getStyleClass().add("app-button");
                botao.setOnAction(e -> {
                    LinhaNovo linha = getTableRow() == null ? null : getTableRow().getItem();
                    if (linha != null) {
                        novos.remove(linha);
                        atualizarTotal();
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || getTableRow() == null || getTableRow().getItem() == null ? null : botao);
            }
        });

        tabelaNovos.getColumns().setAll(colProduto, colQtd, colPreco, colTotal, colRemover);
    }

    /** Item da consulta + a quantidade que o operador marcou para devolver. */
    private static final class LinhaItem {

        private final ItemConsulta item;
        private int quantidadeSelecionada;

        private LinhaItem(ItemConsulta item) {
            this.item = item;
        }
    }

    /** Produto novo escolhido para a troca. */
    private static final class LinhaNovo {

        private final br.sistema.domain.model.produto.Produto produto;
        private int quantidade;

        private LinhaNovo(br.sistema.domain.model.produto.Produto produto, int quantidade) {
            this.produto = produto;
            this.quantidade = quantidade;
        }

        private BigDecimal totalLinha() {
            return produto.precoVenda().multiply(BigDecimal.valueOf(quantidade));
        }
    }
}
