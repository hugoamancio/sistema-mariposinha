package br.sistema.presentation.produto;

import br.sistema.application.auth.Permissao;
import br.sistema.application.service.ProdutoService;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppLabel;
import br.sistema.presentation.component.AppModal;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import br.sistema.presentation.shell.Refreshable;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.function.Consumer;

public class ProdutosController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(ProdutosController.class);

    @FXML
    private AppTextField searchField;

    @FXML
    private AppButton btnNovo;

    @FXML
    private AppButton btnInativar;

    @FXML
    private AppButton btnEtiqueta;

    @FXML
    private AppButton btnAtualizar;

    @FXML
    private AppTableView<ProdutoRow> tabela;

    @FXML
    private Label statusLabel;

    private final javafx.collections.ObservableList<ProdutoRow> rows =
            javafx.collections.FXCollections.observableArrayList();

    private Consumer<ProdutoRow> onEdit = row -> {};
    private Runnable onNovo = () -> {};
    private PauseTransition searchDebounce;
    private ProdutoRow selectedRow;

    @FXML
    void initialize() {
        configureTable();
        tabela.setItems(rows);
        boolean canManage = UiContext.get().authorizationService().has(Permissao.GERENCIAR_PRODUTOS);
        btnNovo.setVisible(canManage);
        btnNovo.setManaged(canManage);
        btnInativar.setVisible(canManage);
        btnInativar.setManaged(canManage);
        btnInativar.setDisable(true);
        if (!btnNovo.getStyleClass().contains("app-button-primary")) {
            btnNovo.getStyleClass().add("app-button-primary");
        }
        if (!btnInativar.getStyleClass().contains("app-button-danger")) {
            btnInativar.getStyleClass().add("app-button-danger");
        }
        btnNovo.setOnAction(e -> onNovo.run());
        btnAtualizar.setOnAction(e -> refresh());
        btnInativar.setOnAction(e -> confirmarInativar());
        btnEtiqueta.setOnAction(e -> gerarEtiquetaSelecionada());
        btnEtiqueta.setDisable(true);
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            selectedRow = selected;
            updateInativarButton();
            btnEtiqueta.setDisable(selected == null || !canManage);
        });
        tabela.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && selectedRow != null) {
                onEdit.accept(selectedRow);
            }
        });
        searchDebounce = new PauseTransition(Duration.millis(300));
        searchDebounce.setOnFinished(e -> refresh());
        searchField.textProperty().addListener((obs, old, value) -> searchDebounce.playFromStart());
        refresh();
    }

    public void setOnEdit(Consumer<ProdutoRow> onEdit) {
        this.onEdit = onEdit != null ? onEdit : row -> {};
    }

    public void setOnNovo(Runnable onNovo) {
        this.onNovo = onNovo != null ? onNovo : () -> {};
    }

    @Override
    public void refresh() {
        String termo = searchField.getText();
        statusLabel.setText("Carregando...");
        Task<List<ProdutoRow>> task = new Task<>() {
            @Override
            protected List<ProdutoRow> call() {
                ProdutoService service = UiContext.get().produtoService();
                return service.listar(termo).stream().map(ProdutoRow::from).toList();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            rows.setAll(task.getValue());
            statusLabel.setText(rows.size() + " produto(s)");
            updateInativarButton();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            log.warn("Failed to load products", task.getException());
            statusLabel.setText("Erro ao carregar produtos");
        }));
        Thread.startVirtualThread(task);
    }

    private void confirmarInativar() {
        if (selectedRow == null) {
            return;
        }
        Window window = tabela.getScene().getWindow();
        StackPane host = ProdutoUiSupport.modalHost(window.getScene());
        AppButton confirmar = new AppButton("Confirmar", AppButton.Variant.DANGER);
        AppButton cancelar = new AppButton("Cancelar", AppButton.Variant.SECONDARY);
        Runnable close = () -> host.getChildren().removeIf(n -> n.getStyleClass().contains("app-modal-overlay"));
        confirmar.setOnAction(e -> {
            inativarSelecionado();
            close.run();
        });
        cancelar.setOnAction(e -> close.run());
        VBox content = new VBox(8,
                AppLabel.muted("Inativar produto " + selectedRow.codigo() + "? Não poderá ser vendido."),
                new javafx.scene.layout.HBox(8, confirmar, cancelar)
        );
        AppModal.show(host, "Confirmar inativação", content, null);
    }

    private void inativarSelecionado() {
        long id = selectedRow.id();
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                UiContext.get().produtoService().inativar(id);
                return null;
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            statusLabel.setText("Produto inativado");
            refresh();
        }));
        task.setOnFailed(e -> Platform.runLater(() ->
                statusLabel.setText("Erro: " + task.getException().getMessage())));
        Thread.startVirtualThread(task);
    }

    private void gerarEtiquetaSelecionada() {
        if (selectedRow == null) {
            return;
        }
        long produtoId = selectedRow.id();
        statusLabel.setText("Gerando etiqueta…");
        Task<String> task = new Task<>() {
            @Override
            protected String call() {
                return UiContext.get().etiquetaService().gerarParaProduto(produtoId).codigo();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() ->
                statusLabel.setText("Etiqueta gerada: " + task.getValue() + " — abra Etiquetas para imprimir")));
        task.setOnFailed(e -> Platform.runLater(() ->
                statusLabel.setText("Erro etiqueta: " + task.getException().getMessage())));
        Thread.startVirtualThread(task);
    }

    private void updateInativarButton() {
        boolean canManage = UiContext.get().authorizationService().has(Permissao.GERENCIAR_PRODUTOS);
        if (!canManage) {
            btnInativar.setDisable(true);
            return;
        }
        boolean enabled = selectedRow != null && "Ativo".equals(selectedRow.statusLabel());
        btnInativar.setDisable(!enabled);
    }

    private void configureTable() {
        TableColumn<ProdutoRow, String> colCodigo = new TableColumn<>();
        TableColumn<ProdutoRow, String> colNome = new TableColumn<>();
        TableColumn<ProdutoRow, String> colPreco = new TableColumn<>();
        TableColumn<ProdutoRow, String> colQty = new TableColumn<>();
        TableColumn<ProdutoRow, String> colStatus = new TableColumn<>();
        TableColumn<ProdutoRow, String> colVendavel = new TableColumn<>();
        tabela.configureColumn(colCodigo, "Código", ProdutoRow::codigo);
        tabela.configureColumn(colNome, "Nome", ProdutoRow::nome);
        tabela.configureColumn(colPreco, "Preço", ProdutoRow::precoVendaFormatado);
        tabela.configureColumn(colQty, "Qtd", r -> String.valueOf(r.quantidade()));
        tabela.configureColumn(colStatus, "Status", ProdutoRow::statusLabel);
        tabela.configureColumn(colVendavel, "Vendável", ProdutoRow::vendavelSimNao);
    }

    Produto loadProduto(long id) {
        return UiContext.get().produtoService().buscarPorId(id);
    }
}
