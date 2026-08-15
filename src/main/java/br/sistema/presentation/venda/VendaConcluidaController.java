package br.sistema.presentation.venda;

import br.sistema.application.dto.ResumoVendaConcluida;
import br.sistema.presentation.component.AppButton;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Resumo final da venda — o que o operador vê depois que a venda foi salva.
 *
 * <p>É uma tela de leitura: recebe um {@link ResumoVendaConcluida} já calculado e
 * não chama nenhum serviço que altere estado. Nem o botão de imprimir: a
 * impressão recebida em {@code impressao} atua sobre a venda que já está no
 * banco, então tentar de novo depois de uma falha de impressora não registra
 * venda nova, não baixa estoque de novo e não pede pagamento outra vez.
 */
public final class VendaConcluidaController {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy '•' HH:mm").withZone(ZoneId.systemDefault());

    /** Impressão do recibo da venda já concluída. Roda fora da thread da interface. */
    @FunctionalInterface
    public interface ImpressaoRecibo {
        void imprimir() throws Exception;
    }

    @FXML private StackPane iconeSucessoHost;
    @FXML private Label lblNumero;
    @FXML private Label lblDataHora;
    @FXML private Label lblNota;
    @FXML private Label lblTotal;
    @FXML private Label lblDesconto;
    @FXML private HBox boxPagamentoValores;
    @FXML private VBox boxValorPago;
    @FXML private Label lblValorPago;
    @FXML private VBox boxTroco;
    @FXML private Label lblTroco;
    @FXML private Label lblFormaTitulo;
    @FXML private VBox boxFormas;
    @FXML private Label lblItens;
    @FXML private AppButton btnVerDetalhes;
    @FXML private ScrollPane scrollDetalhes;
    @FXML private VBox boxDetalhes;
    @FXML private HBox boxImpressao;
    @FXML private Label lblStatusImpressao;
    @FXML private AppButton btnTentarImprimir;
    @FXML private AppButton btnImprimirRecibo;
    @FXML private AppButton btnNovaVenda;

    private ImpressaoRecibo impressao;
    private Runnable onNovaVenda;
    private boolean imprimindo;

    /**
     * Abre a tela sobre o PDV.
     *
     * @param imprimirAgora resposta que o operador deu à pergunta de impressão. Se
     *                      {@code false}, nada é impresso — apenas fica disponível
     *                      um botão discreto para imprimir depois.
     */
    public static void show(
            StackPane host,
            ResumoVendaConcluida resumo,
            String mensagemNota,
            List<PdvCartRow> itens,
            boolean imprimirAgora,
            ImpressaoRecibo impressao,
            Runnable onNovaVenda
    ) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    VendaConcluidaController.class.getResource("/fxml/venda-concluida.fxml"));
            Parent root = loader.load();
            VendaConcluidaController controller = loader.getController();
            controller.init(resumo, mensagemNota, itens, imprimirAgora, impressao, onNovaVenda, host, root);
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao carregar venda-concluida.fxml", e);
        }
    }

    @FXML
    void initialize() {
        btnVerDetalhes.setOnAction(e -> alternarDetalhes());
        btnTentarImprimir.setOnAction(e -> dispararImpressao());
        btnImprimirRecibo.setOnAction(e -> dispararImpressao());
    }

    private void init(
            ResumoVendaConcluida resumo,
            String mensagemNota,
            List<PdvCartRow> itens,
            boolean imprimirAgora,
            ImpressaoRecibo impressao,
            Runnable onNovaVenda,
            StackPane host,
            Parent raiz
    ) {
        this.impressao = impressao;
        this.onNovaVenda = onNovaVenda;

        iconeSucessoHost.getChildren().setAll(PagamentoIcons.sucesso());
        lblNumero.setText("Venda #" + formatarNumero(resumo.numero()));
        lblDataHora.setText(DATA_HORA.format(resumo.concluidaEm()));
        mostrarNota(mensagemNota);

        lblTotal.setText(BRL.format(resumo.total()));
        if (resumo.desconto().signum() > 0) {
            lblDesconto.setText("Desconto aplicado: " + BRL.format(resumo.desconto()));
            exibir(lblDesconto, true);
        }
        lblValorPago.setText(BRL.format(resumo.valorPago()));
        // Sem troco (PIX, cartão, dinheiro exato) o bloco simplesmente não existe
        // na tela, em vez de mostrar "R$ 0,00" ocupando espaço.
        if (resumo.temTroco()) {
            lblTroco.setText(BRL.format(resumo.troco()));
            exibir(boxTroco, true);
        }

        lblFormaTitulo.setText(resumo.pagamentoMisto() ? "Formas de pagamento" : "Forma de pagamento");
        preencherFormas(resumo);

        lblItens.setText(resumo.descricaoItens());
        preencherDetalhes(itens);

        Runnable fechar = PdvOverlay.mostrar(host, raiz, null);
        btnNovaVenda.setOnAction(e -> {
            fechar.run();
            if (this.onNovaVenda != null) {
                this.onNovaVenda.run();
            }
        });

        if (imprimirAgora) {
            dispararImpressao();
        } else {
            // Escolha do operador: nenhum aviso de erro, só a porta aberta para
            // imprimir depois — sobre a mesma venda, sem refazer nada.
            exibir(btnImprimirRecibo, true);
        }
        Platform.runLater(btnNovaVenda::requestFocus);
    }

    private void mostrarNota(String mensagemNota) {
        if (mensagemNota == null || mensagemNota.isBlank()) {
            return;
        }
        lblNota.setText(mensagemNota);
        exibir(lblNota, true);
    }

    private void preencherFormas(ResumoVendaConcluida resumo) {
        boxFormas.getChildren().clear();
        for (ResumoVendaConcluida.FormaResumo forma : resumo.formas()) {
            HBox linha = new HBox(10);
            linha.setAlignment(Pos.CENTER_LEFT);
            linha.getStyleClass().add("vc-forma-linha");

            StackPane icone = new StackPane(PagamentoIcons.forForma(forma.forma()));
            icone.getStyleClass().add("vc-forma-icon-host");

            Label nome = new Label(forma.rotulo());
            nome.getStyleClass().add("vc-forma-nome");

            Region espaco = new Region();
            HBox.setHgrow(espaco, javafx.scene.layout.Priority.ALWAYS);

            Label valor = new Label(BRL.format(forma.valor()));
            valor.getStyleClass().add("vc-forma-valor");

            linha.getChildren().addAll(icone, nome, espaco, valor);
            boxFormas.getChildren().add(linha);
        }
    }

    private void preencherDetalhes(List<PdvCartRow> itens) {
        boxDetalhes.getChildren().clear();
        if (itens == null || itens.isEmpty()) {
            btnVerDetalhes.setManaged(false);
            btnVerDetalhes.setVisible(false);
            return;
        }
        for (PdvCartRow item : itens) {
            HBox linha = new HBox(10);
            linha.setAlignment(Pos.CENTER_LEFT);
            linha.getStyleClass().add("vc-detalhe-linha");

            Label nome = new Label(item.quantidade() + "× " + item.nome());
            nome.getStyleClass().add("vc-detalhe-nome");
            nome.setWrapText(true);

            Region espaco = new Region();
            HBox.setHgrow(espaco, javafx.scene.layout.Priority.ALWAYS);

            Label total = new Label(item.totalLinhaFmt());
            total.getStyleClass().add("vc-detalhe-valor");

            linha.getChildren().addAll(nome, espaco, total);
            boxDetalhes.getChildren().add(linha);
        }
    }

    private void alternarDetalhes() {
        boolean abrir = !scrollDetalhes.isVisible();
        exibir(scrollDetalhes, abrir);
        btnVerDetalhes.setText(abrir ? "Ocultar detalhes" : "Ver detalhes");
    }

    // ----------------------------------------------------------------------
    // Impressão — sempre sobre a venda já salva
    // ----------------------------------------------------------------------

    private void dispararImpressao() {
        if (impressao == null || imprimindo) {
            return;
        }
        imprimindo = true;
        exibir(btnImprimirRecibo, false);
        exibir(btnTentarImprimir, false);
        exibir(boxImpressao, true);
        status("Enviando recibo para impressão…", "vc-impressao-andamento");

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                impressao.imprimir();
                return null;
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            imprimindo = false;
            status("✓ Recibo enviado para impressão", "vc-impressao-ok");
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            imprimindo = false;
            Throwable causa = task.getException();
            String detalhe = causa != null && causa.getMessage() != null ? causa.getMessage() : "";
            // A venda continua concluída: a falha é só da impressora.
            status("Venda concluída com sucesso. Não foi possível imprimir o recibo."
                    + (detalhe.isBlank() ? "" : " (" + detalhe + ")"), "vc-impressao-erro");
            exibir(btnTentarImprimir, true);
        }));
        Thread.startVirtualThread(task);
    }

    private void status(String texto, String modificador) {
        lblStatusImpressao.setText(texto);
        lblStatusImpressao.getStyleClass().removeAll(
                "vc-impressao-andamento", "vc-impressao-ok", "vc-impressao-erro");
        lblStatusImpressao.getStyleClass().add(modificador);
    }

    private static void exibir(javafx.scene.Node node, boolean visivel) {
        node.setManaged(visivel);
        node.setVisible(visivel);
    }

    /** Número da venda em largura fixa, como aparece no recibo: "000123". */
    private static String formatarNumero(long numero) {
        return String.format("%06d", numero);
    }
}
