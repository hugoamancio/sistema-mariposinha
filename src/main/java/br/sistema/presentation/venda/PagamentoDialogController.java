package br.sistema.presentation.venda;

import br.sistema.application.dto.PagamentoLinha;
import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.domain.model.fiscal.StatusNotaFiscal;
import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.domain.model.venda.PagamentoRegras;
import br.sistema.domain.model.venda.Venda;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppModal;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.StackPane;
import javafx.stage.Window;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class PagamentoDialogController {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));

    @FXML
    private Label lblTotalVenda;

    @FXML
    private Label lblRestante;

    @FXML
    private ComboBox<FormaPagamento> cmbForma;

    @FXML
    private AppTextField valorField;

    @FXML
    private AppTextField recebidoField;

    @FXML
    private Spinner<Integer> parcelasSpinner;

    @FXML
    private AppButton btnAdicionarPagamento;

    @FXML
    private AppTableView<PagamentoLinhaRow> tabelaPagamentos;

    @FXML
    private Label lblTroco;

    @FXML
    private Label lblSomaPagamentos;

    @FXML
    private Label statusLabel;

    @FXML
    private AppButton btnConfirmar;

    @FXML
    private AppButton btnCancelar;

    private final ObservableList<PagamentoLinhaRow> linhas = FXCollections.observableArrayList();
    private BigDecimal totalVenda = BigDecimal.ZERO;
    private Consumer<ResultadoPagamento> onClosed;
    private boolean busy;

    /** Resultado do diálogo: sucesso, mensagem e a venda concluída (para o recibo). */
    public record ResultadoPagamento(boolean sucesso, String mensagem, Venda venda) {
    }

    @FXML
    void initialize() {
        cmbForma.setItems(FXCollections.observableArrayList(
                FormaPagamento.DINHEIRO,
                FormaPagamento.PIX,
                FormaPagamento.DEBITO,
                FormaPagamento.CREDITO,
                FormaPagamento.VALE
        ));
        cmbForma.getSelectionModel().selectFirst();
        parcelasSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 12, 1));
        parcelasSpinner.setDisable(true);
        recebidoField.setVisible(false);
        recebidoField.setManaged(false);
        configureTable();
        tabelaPagamentos.setItems(linhas);
        cmbForma.getSelectionModel().selectedItemProperty().addListener((obs, old, forma) -> atualizarCamposPorForma(forma));
        btnAdicionarPagamento.setOnAction(e -> adicionarPagamento());
        btnConfirmar.setOnAction(e -> confirmar());
        btnCancelar.setOnAction(e -> fechar(false, null, null));
        btnConfirmar.setDisable(true);
        atualizarCamposPorForma(cmbForma.getValue());
    }

    public static void show(Window owner, BigDecimal totalVenda, Consumer<ResultadoPagamento> onClosed) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    PagamentoDialogController.class.getResource("/fxml/pagamento-dialog.fxml"));
            Parent root = loader.load();
            PagamentoDialogController controller = loader.getController();
            StackPane host = PdvUiSupport.modalHost(owner.getScene());
            Runnable dismiss = () -> host.getChildren().removeIf(n -> n.getStyleClass().contains("app-modal-overlay"));
            controller.init(totalVenda, resultado -> {
                dismiss.run();
                onClosed.accept(resultado);
            });
            AppModal.show(host, "Pagamento", root, null);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load pagamento-dialog.fxml", e);
        }
    }

    void init(BigDecimal total, Consumer<ResultadoPagamento> onClosed) {
        this.totalVenda = total != null ? total : BigDecimal.ZERO;
        this.onClosed = onClosed;
        lblTotalVenda.setText(BRL.format(this.totalVenda));
        preencherValorRestante();
        atualizarTotais();
    }

    private void configureTable() {
        TableColumn<PagamentoLinhaRow, String> colForma = new TableColumn<>("Forma");
        colForma.setCellValueFactory(c -> c.getValue().formaExibicaoProperty());
        TableColumn<PagamentoLinhaRow, String> colValor = new TableColumn<>("Valor");
        colValor.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().valorAlocadoFmt()));
        TableColumn<PagamentoLinhaRow, String> colParcelas = new TableColumn<>("Parc.");
        colParcelas.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                String.valueOf(c.getValue().parcelas())));
        TableColumn<PagamentoLinhaRow, String> colTroco = new TableColumn<>("Troco");
        colTroco.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().trocoFmt()));
        tabelaPagamentos.getColumns().setAll(colForma, colValor, colParcelas, colTroco);
    }

    private void adicionarPagamento() {
        if (busy) {
            return;
        }
        try {
            FormaPagamento forma = cmbForma.getValue();
            if (forma == null) {
                statusLabel.setText("Selecione a forma de pagamento");
                return;
            }
            BigDecimal valorAlocado = parseDecimal(valorField.getText());
            if (valorAlocado.signum() <= 0) {
                statusLabel.setText("Informe um valor maior que zero");
                return;
            }
            int parcelas = forma == FormaPagamento.CREDITO ? parcelasSpinner.getValue() : 1;
            BigDecimal troco = BigDecimal.ZERO.setScale(4);
            BigDecimal valorRecebido = null;
            if (forma == FormaPagamento.DINHEIRO && recebidoField.getText() != null && !recebidoField.getText().isBlank()) {
                valorRecebido = parseDecimal(recebidoField.getText());
                troco = PagamentoRegras.calcularTroco(valorRecebido, valorAlocado);
            }
            PagamentoLinhaRow row = PagamentoLinhaRow.fromDomain(forma, valorAlocado, parcelas, troco);
            row.setValorRecebido(valorRecebido);
            linhas.add(row);
            valorField.clear();
            recebidoField.clear();
            statusLabel.setText("");
            preencherValorRestante();
            atualizarTotais();
        } catch (IllegalArgumentException e) {
            statusLabel.setText(e.getMessage());
        }
    }

    private void confirmar() {
        if (busy || linhas.isEmpty()) {
            if (linhas.isEmpty()) {
                statusLabel.setText("Adicione ao menos uma forma de pagamento");
            }
            return;
        }
        List<PagamentoLinha> dtos = new ArrayList<>();
        for (PagamentoLinhaRow row : linhas) {
            dtos.add(new PagamentoLinha(row.forma(), row.valorAlocado(), row.valorRecebido(), row.parcelas()));
        }
        setBusy(true);
        Task<Venda> task = new Task<>() {
            @Override
            protected Venda call() {
                return UiContext.get().vendaService().concluirVenda(dtos);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            Venda venda = task.getValue();
            fechar(true, mensagemNotaPosPagamento(venda), venda);
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            setBusy(false);
            Throwable cause = task.getException();
            statusLabel.setText(cause != null && cause.getMessage() != null ? cause.getMessage() : "Erro ao concluir venda");
        }));
        Thread.startVirtualThread(task);
    }

    private void atualizarTotais() {
        List<BigDecimal> valores = linhas.stream().map(PagamentoLinhaRow::valorAlocado).toList();
        BigDecimal soma = PagamentoRegras.calcularSomaAlocada(valores);
        lblSomaPagamentos.setText(BRL.format(soma));
        BigDecimal restante = totalVenda.subtract(soma).max(BigDecimal.ZERO).setScale(4, java.math.RoundingMode.HALF_UP);
        lblRestante.setText(BRL.format(restante));
        BigDecimal trocoTotal = linhas.stream()
                .map(PagamentoLinhaRow::troco)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        lblTroco.setText(BRL.format(trocoTotal));
        boolean suficiente = soma.compareTo(totalVenda) >= 0;
        btnConfirmar.setDisable(!suficiente || busy);
    }

    private void preencherValorRestante() {
        List<BigDecimal> valores = linhas.stream().map(PagamentoLinhaRow::valorAlocado).toList();
        BigDecimal soma = PagamentoRegras.calcularSomaAlocada(valores);
        BigDecimal restante = totalVenda.subtract(soma).max(BigDecimal.ZERO).setScale(4, java.math.RoundingMode.HALF_UP);
        if (restante.signum() > 0) {
            valorField.setText(restante.stripTrailingZeros().toPlainString().replace('.', ','));
        }
    }

    private void atualizarCamposPorForma(FormaPagamento forma) {
        boolean dinheiro = forma == FormaPagamento.DINHEIRO;
        boolean credito = forma == FormaPagamento.CREDITO;
        recebidoField.setVisible(dinheiro);
        recebidoField.setManaged(dinheiro);
        parcelasSpinner.setDisable(!credito);
        if (!credito) {
            parcelasSpinner.getValueFactory().setValue(1);
        }
    }

    private void fechar(boolean success, String message, Venda venda) {
        linhas.clear();
        if (onClosed != null) {
            onClosed.accept(new ResultadoPagamento(success, message, venda));
        }
    }

    private static String mensagemNotaPosPagamento(Venda venda) {
        var notaOpt = UiContext.get().notaFiscalService().obterPorVenda(venda.id());
        if (notaOpt.isPresent()) {
            NotaFiscal nota = notaOpt.get();
            if (nota.status() == StatusNotaFiscal.EMITIDA) {
                return "Venda #" + venda.numero() + " — Nota " + nota.numero() + " emitida";
            }
            if (nota.status() == StatusNotaFiscal.ERRO) {
                return "Venda #" + venda.numero() + " — Nota em erro; ver Notas fiscais";
            }
        }
        return "Venda #" + venda.numero() + " concluída";
    }

    private void setBusy(boolean value) {
        busy = value;
        btnAdicionarPagamento.setDisable(value);
        btnConfirmar.setDisable(value);
        btnCancelar.setDisable(value);
        cmbForma.setDisable(value);
        valorField.setDisable(value);
        recebidoField.setDisable(value);
        parcelasSpinner.setDisable(value || cmbForma.getValue() != FormaPagamento.CREDITO);
    }

    private static BigDecimal parseDecimal(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Informe o valor");
        }
        String normalized = text.trim().replace(".", "").replace(',', '.');
        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor inválido");
        }
    }
}
