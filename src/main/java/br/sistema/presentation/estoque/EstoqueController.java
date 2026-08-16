package br.sistema.presentation.estoque;

import br.sistema.application.auth.Permissao;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.application.service.EstoqueService;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import br.sistema.presentation.shell.Refreshable;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.function.Consumer;

public class EstoqueController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(EstoqueController.class);

    @FXML
    private AppTextField searchField;

    @FXML
    private ComboBox<String> filtroAlerta;

    @FXML
    private AppButton btnMovimentar;

    @FXML
    private AppButton btnAtualizar;

    @FXML
    private AppTableView<EstoqueRow> tabela;

    @FXML
    private Label statusLabel;

    @FXML
    private Label cmvLabel;

    private final javafx.collections.ObservableList<EstoqueRow> rows =
            javafx.collections.FXCollections.observableArrayList();

    private Consumer<EstoqueRow> onMovimentar = row -> {};
    private PauseTransition searchDebounce;
    private EstoqueRow selectedRow;

    @FXML
    void initialize() {
        filtroAlerta.getItems().addAll("Todos", "Estoque baixo", "Sem estoque");
        filtroAlerta.getSelectionModel().selectFirst();
        filtroAlerta.valueProperty().addListener((obs, old, val) -> refresh());

        configureTable();
        tabela.setItems(rows);

        boolean canManage = UiContext.get().authorizationService().has(Permissao.GERENCIAR_ESTOQUE);
        btnMovimentar.setVisible(canManage);
        btnMovimentar.setManaged(canManage);
        if (!btnMovimentar.getStyleClass().contains("app-button-primary")) {
            btnMovimentar.getStyleClass().add("app-button-primary");
        }

        btnMovimentar.setOnAction(e -> {
            if (selectedRow != null) {
                onMovimentar.accept(selectedRow);
            }
        });
        btnAtualizar.setOnAction(e -> refresh());
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> selectedRow = selected);
        tabela.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && selectedRow != null) {
                onMovimentar.accept(selectedRow);
            }
        });

        searchDebounce = new PauseTransition(Duration.millis(300));
        searchDebounce.setOnFinished(e -> refresh());
        searchField.textProperty().addListener((obs, old, value) -> searchDebounce.playFromStart());
        refresh();
    }

    public void setOnMovimentar(Consumer<EstoqueRow> onMovimentar) {
        this.onMovimentar = onMovimentar != null ? onMovimentar : row -> {};
    }

    @Override
    public void refresh() {
        String termo = searchField.getText();
        String filtro = filtroAlerta.getValue();
        statusLabel.setText("Carregando...");
        Task<List<EstoqueRow>> task = new Task<>() {
            @Override
            protected List<EstoqueRow> call() {
                EstoqueService service = UiContext.get().estoqueService();
                List<EstoqueResumo> base = switch (filtro != null ? filtro : "Todos") {
                    case "Estoque baixo" -> service.alertasEstoqueBaixo();
                    case "Sem estoque" -> service.alertasSemEstoque();
                    default -> service.listar(termo);
                };
                if (!"Todos".equals(filtro) && termo != null && !termo.isBlank()) {
                    String lower = termo.trim().toLowerCase();
                    base = base.stream()
                            .filter(r -> r.nomeProduto().toLowerCase().contains(lower)
                                    || r.codigoProduto().toLowerCase().contains(lower))
                            .toList();
                }
                return base.stream().map(EstoqueRow::from).toList();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            rows.setAll(task.getValue());
            long baixo = rows.stream().filter(r -> r.statusAlerta() == EstoqueRow.StatusAlerta.BAIXO).count();
            long zerado = rows.stream().filter(r -> r.statusAlerta() == EstoqueRow.StatusAlerta.ZERADO).count();
            statusLabel.setText(rows.size() + " item(ns) | baixo: " + baixo + " | zerado: " + zerado);
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            log.warn("Failed to load inventory", task.getException());
            statusLabel.setText("Erro ao carregar estoque");
        }));
        Thread.startVirtualThread(task);
        atualizarCmv();
    }

    /**
     * CMV do mês corrente + valor do estoque a custo. Só para quem tem a
     * permissão financeira; para os demais o label nem aparece. Produto sem
     * custo informado fica fora da conta — e o texto diz quantos são, para o
     * número nunca fingir uma precisão que não tem.
     */
    private void atualizarCmv() {
        if (!UiContext.get().authorizationService().has(Permissao.VER_RELATORIO_FINANCEIRO)) {
            return;
        }
        Task<br.sistema.application.service.DashboardService.ResumoCmv> task = new Task<>() {
            @Override
            protected br.sistema.application.service.DashboardService.ResumoCmv call() {
                java.time.LocalDate hoje = java.time.LocalDate.now();
                return UiContext.get().dashboardService()
                        .resumoCmv(hoje.withDayOfMonth(1), hoje);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            var resumo = task.getValue();
            cmvLabel.setVisible(true);
            cmvLabel.setManaged(true);
            if (!resumo.temBase()) {
                cmvLabel.setText("CMV indisponível: nenhum produto tem preço de custo informado. "
                        + "Preencha o custo no cadastro do produto para acompanhar o CMV.");
                return;
            }
            java.text.NumberFormat brl =
                    java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("pt-BR"));
            StringBuilder texto = new StringBuilder()
                    .append("CMV do mês: ").append(brl.format(resumo.cmvPeriodo()))
                    .append("  ·  Estoque a custo: ").append(brl.format(resumo.valorEstoqueACusto()));
            if (resumo.produtosSemCusto() > 0) {
                texto.append("  ·  ").append(resumo.produtosSemCusto())
                        .append(" produto(s) sem custo informado (fora da conta)");
            }
            cmvLabel.setText(texto.toString());
        }));
        task.setOnFailed(e -> log.warn("Falha ao calcular o CMV", task.getException()));
        Thread.startVirtualThread(task);
    }

    private void configureTable() {
        TableColumn<EstoqueRow, String> colCodigo = new TableColumn<>();
        TableColumn<EstoqueRow, String> colNome = new TableColumn<>();
        TableColumn<EstoqueRow, String> colCategoria = new TableColumn<>();
        TableColumn<EstoqueRow, String> colQty = new TableColumn<>();
        TableColumn<EstoqueRow, String> colMin = new TableColumn<>();
        TableColumn<EstoqueRow, String> colAlerta = new TableColumn<>();
        tabela.configureColumn(colCodigo, "Código", EstoqueRow::codigo);
        tabela.configureColumn(colNome, "Nome", EstoqueRow::nome);
        tabela.configureColumn(colCategoria, "Categoria", EstoqueRow::categoria);
        tabela.configureColumn(colQty, "Qtd", r -> String.valueOf(r.quantidade()));
        tabela.configureColumn(colMin, "Mín", r -> String.valueOf(r.quantidadeMinima()));
        tabela.configureColumn(colAlerta, "Alerta", EstoqueRow::alertaLabel);
        tabela.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(EstoqueRow item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().removeAll("estoque-row-baixo", "estoque-row-zerado");
                if (item != null) {
                    if (item.statusAlerta() == EstoqueRow.StatusAlerta.ZERADO) {
                        getStyleClass().add("estoque-row-zerado");
                    } else if (item.statusAlerta() == EstoqueRow.StatusAlerta.BAIXO) {
                        getStyleClass().add("estoque-row-baixo");
                    }
                }
            }
        });
    }
}
