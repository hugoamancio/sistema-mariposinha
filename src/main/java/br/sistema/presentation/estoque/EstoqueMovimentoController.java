package br.sistema.presentation.estoque;

import br.sistema.application.auth.Permissao;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.application.service.EstoqueService;
import br.sistema.domain.model.estoque.EstoqueRegras;
import br.sistema.domain.model.estoque.Movimentacao;
import br.sistema.domain.model.produto.Produto;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.BooleanSupplier;

public class EstoqueMovimentoController {

    private static final Logger log = LoggerFactory.getLogger(EstoqueMovimentoController.class);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM HH:mm")
            .withZone(ZoneId.systemDefault());

    @FXML
    private Label lblProduto;

    @FXML
    private TabPane tabPane;

    @FXML
    private AppTextField entradaQty;

    @FXML
    private AppTextField entradaObs;

    @FXML
    private AppTextField ajusteDelta;

    @FXML
    private AppTextField ajusteObs;

    @FXML
    private AppTextField inventarioContagem;

    @FXML
    private Label lblDivergencia;

    @FXML
    private AppTextField inventarioObs;

    @FXML
    private AppTextField transferDestinoCodigo;

    @FXML
    private AppTextField transferQty;

    @FXML
    private AppTextField transferObs;

    @FXML
    private AppTableView<MovimentacaoRow> historicoTabela;

    @FXML
    private Label errorLabel;

    @FXML
    private AppButton btnConfirmar;

    @FXML
    private AppButton btnCancelar;

    private EstoqueRow row;
    private Runnable onSuccess = () -> {};
    private BooleanSupplier onCancel = () -> true;

    @FXML
    void initialize() {
        if (!btnConfirmar.getStyleClass().contains("app-button-primary")) {
            btnConfirmar.getStyleClass().add("app-button-primary");
        }
        if (!btnCancelar.getStyleClass().contains("app-button-secondary")) {
            btnCancelar.getStyleClass().add("app-button-secondary");
        }
        configureHistoricoTable();
        inventarioContagem.textProperty().addListener((obs, o, v) -> updateDivergencia());
        btnCancelar.setOnAction(e -> onCancel.getAsBoolean());
    }

    public void preparar(EstoqueRow estoqueRow, Runnable onSuccess, BooleanSupplier onCancel) {
        this.row = estoqueRow;
        this.onSuccess = onSuccess != null ? onSuccess : () -> {};
        this.onCancel = onCancel != null ? onCancel : () -> true;
        lblProduto.setText(estoqueRow.codigo() + " — " + estoqueRow.nome() + " (saldo: " + estoqueRow.quantidade() + ")");
        updateDivergencia();
        boolean canManage = UiContext.get().authorizationService().has(Permissao.GERENCIAR_ESTOQUE);
        tabPane.getTabs().stream()
                .filter(t -> !"Histórico".equals(t.getText()))
                .forEach(t -> t.setDisable(!canManage));
        btnConfirmar.setDisable(!canManage);
        btnConfirmar.setOnAction(e -> confirmar());
        loadHistorico();
    }

    private void confirmar() {
        clearError();
        int tabIndex = tabPane.getSelectionModel().getSelectedIndex();
        Task<EstoqueResumo> task = new Task<>() {
            @Override
            protected EstoqueResumo call() throws Exception {
                EstoqueService service = UiContext.get().estoqueService();
                return switch (tabIndex) {
                    case 0 -> service.registrarEntrada(row.produtoId(), parsePositive(entradaQty.getText()),
                            entradaObs.getText());
                    case 1 -> service.registrarAjuste(row.produtoId(), parseSigned(ajusteDelta.getText()),
                            ajusteObs.getText());
                    case 2 -> service.registrarInventario(row.produtoId(), parseNonNegative(inventarioContagem.getText()),
                            inventarioObs.getText());
                    case 3 -> {
                        String destCodigo = transferDestinoCodigo.getText();
                        Produto destino = UiContext.get().produtoService()
                                .buscarPorCodigo(destCodigo)
                                .orElseThrow(() -> new IllegalArgumentException(
                                        "Produto destino não encontrado: " + destCodigo));
                        if (destino.id().equals(row.produtoId())) {
                            throw new IllegalArgumentException("Destino deve ser diferente do produto atual");
                        }
                        service.registrarTransferencia(
                                row.produtoId(),
                                destino.id(),
                                parsePositive(transferQty.getText()),
                                transferObs.getText()
                        );
                        yield null;
                    }
                    default -> throw new IllegalStateException("Selecione uma aba de movimentação");
                };
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(onSuccess));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable ex = task.getException();
            log.warn("Stock movement failed", ex);
            showError(ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage());
        }));
        Thread.startVirtualThread(task);
    }

    private void loadHistorico() {
        Task<List<MovimentacaoRow>> task = new Task<>() {
            @Override
            protected List<MovimentacaoRow> call() {
                return UiContext.get().estoqueService().historico(row.produtoId(), 50).stream()
                        .map(MovimentacaoRow::from)
                        .toList();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() ->
                historicoTabela.setItems(javafx.collections.FXCollections.observableArrayList(task.getValue()))));
        Thread.startVirtualThread(task);
    }

    private void updateDivergencia() {
        try {
            int contagem = parseNonNegative(inventarioContagem.getText());
            int div = EstoqueRegras.calcularDivergenciaInventario(row.quantidade(), contagem);
            lblDivergencia.setText("Divergência: " + div);
        } catch (Exception e) {
            lblDivergencia.setText("Divergência: —");
        }
    }

    private void configureHistoricoTable() {
        TableColumn<MovimentacaoRow, String> colTipo = new TableColumn<>();
        TableColumn<MovimentacaoRow, String> colQty = new TableColumn<>();
        TableColumn<MovimentacaoRow, String> colData = new TableColumn<>();
        TableColumn<MovimentacaoRow, String> colObs = new TableColumn<>();
        historicoTabela.configureColumn(colTipo, "Tipo", MovimentacaoRow::tipo);
        historicoTabela.configureColumn(colQty, "Qtd", MovimentacaoRow::quantidade);
        historicoTabela.configureColumn(colData, "Data", MovimentacaoRow::data);
        historicoTabela.configureColumn(colObs, "Obs", MovimentacaoRow::observacao);
    }

    private static int parsePositive(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Informe a quantidade");
        }
        int value = Integer.parseInt(text.trim());
        if (value <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser maior que zero");
        }
        return value;
    }

    private static int parseSigned(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Informe o delta");
        }
        return Integer.parseInt(text.trim());
    }

    private static int parseNonNegative(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Informe a contagem física");
        }
        int value = Integer.parseInt(text.trim());
        if (value < 0) {
            throw new IllegalArgumentException("Contagem não pode ser negativa");
        }
        return value;
    }

    private void showError(String message) {
        errorLabel.setText(message != null ? message : "Erro na operação");
        errorLabel.setManaged(true);
        errorLabel.setVisible(true);
    }

    private void clearError() {
        errorLabel.setText("");
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);
    }

    record MovimentacaoRow(String tipo, String quantidade, String data, String observacao) {
        static MovimentacaoRow from(Movimentacao m) {
            String obs = m.observacao() != null && m.observacao().length() > 40
                    ? m.observacao().substring(0, 40) + "…"
                    : (m.observacao() != null ? m.observacao() : "");
            return new MovimentacaoRow(
                    m.tipo().name(),
                    String.valueOf(m.quantidade()),
                    FMT.format(m.criadoEm()),
                    obs
            );
        }
    }
}
