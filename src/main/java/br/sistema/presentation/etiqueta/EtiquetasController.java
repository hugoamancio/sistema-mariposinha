package br.sistema.presentation.etiqueta;

import br.sistema.application.auth.Permissao;
import br.sistema.application.port.impressao.DadosEtiquetaImpressao;
import br.sistema.application.service.EtiquetaService;
import br.sistema.domain.model.etiqueta.Etiqueta;
import br.sistema.domain.model.produto.Produto;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import br.sistema.presentation.shell.Refreshable;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EtiquetasController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(EtiquetasController.class);

    @FXML
    private AppTextField searchProdutoField;

    @FXML
    private AppButton btnGerar;

    @FXML
    private AppButton btnImprimir;

    @FXML
    private AppButton btnReimprimir;

    @FXML
    private AppButton btnAtualizar;

    @FXML
    private AppTableView<EtiquetaRow> tabela;

    @FXML
    private Label statusLabel;

    private final javafx.collections.ObservableList<EtiquetaRow> rows =
            javafx.collections.FXCollections.observableArrayList();

    private EtiquetaRow selectedRow;
    private Long produtoSelecionadoId;

    @FXML
    void initialize() {
        configureTable();
        tabela.setItems(rows);
        boolean canManage = UiContext.get().authorizationService().has(Permissao.GERENCIAR_PRODUTOS);
        btnGerar.setDisable(!canManage);
        btnGerar.setManaged(canManage);
        btnGerar.setVisible(canManage);
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, old, row) -> {
            selectedRow = row;
            atualizarBotoes();
        });
        searchProdutoField.textProperty().addListener((obs, o, n) -> buscarProduto(n));
        btnGerar.setOnAction(e -> gerar());
        btnImprimir.setOnAction(e -> imprimir(false));
        btnReimprimir.setOnAction(e -> imprimir(true));
        btnAtualizar.setOnAction(e -> refresh());
        atualizarBotoes();
    }

    @Override
    public void refresh() {
        statusLabel.setText("Carregando…");
        Task<List<EtiquetaRow>> task = new Task<>() {
            @Override
            protected List<EtiquetaRow> call() {
                EtiquetaService service = UiContext.get().etiquetaService();
                List<Etiqueta> etiquetas = produtoSelecionadoId != null
                        ? service.listarPorProduto(produtoSelecionadoId, 50)
                        : service.listarRecentes(50);
                List<EtiquetaRow> result = new ArrayList<>();
                for (Etiqueta e : etiquetas) {
                    result.add(EtiquetaRow.from(e));
                }
                return result;
            }
        };
        task.setOnSucceeded(ev -> Platform.runLater(() -> {
            rows.setAll(task.getValue());
            statusLabel.setText(rows.isEmpty() ? "Nenhuma etiqueta" : rows.size() + " etiqueta(s)");
        }));
        task.setOnFailed(ev -> Platform.runLater(() -> {
            Throwable ex = task.getException();
            statusLabel.setText(ex != null ? ex.getMessage() : "Erro ao carregar");
            log.warn("Falha ao listar etiquetas", ex);
        }));
        Thread.startVirtualThread(task);
    }

    private void buscarProduto(String termo) {
        if (termo == null || termo.isBlank()) {
            produtoSelecionadoId = null;
            statusLabel.setText("Informe produto para gerar etiqueta");
            return;
        }
        Task<Optional<Produto>> task = new Task<>() {
            @Override
            protected Optional<Produto> call() {
                List<Produto> found = UiContext.get().produtoService().listar(termo.trim());
                return found.isEmpty() ? Optional.empty() : Optional.of(found.getFirst());
            }
        };
        task.setOnSucceeded(ev -> Platform.runLater(() -> {
            Optional<Produto> produto = task.getValue();
            if (produto.isPresent()) {
                produtoSelecionadoId = produto.get().id();
                statusLabel.setText("Produto: " + produto.get().nome() + " (" + produto.get().codigo() + ")");
                refresh();
            } else {
                produtoSelecionadoId = null;
                statusLabel.setText("Produto não encontrado");
            }
        }));
        Thread.startVirtualThread(task);
    }

    private void gerar() {
        if (produtoSelecionadoId == null) {
            statusLabel.setText("Selecione um produto válido");
            return;
        }
        statusLabel.setText("Gerando…");
        Long pid = produtoSelecionadoId;
        Task<Etiqueta> task = new Task<>() {
            @Override
            protected Etiqueta call() {
                return UiContext.get().etiquetaService().gerarParaProduto(pid);
            }
        };
        task.setOnSucceeded(ev -> Platform.runLater(() -> {
            statusLabel.setText("Etiqueta gerada: " + task.getValue().codigo());
            refresh();
        }));
        task.setOnFailed(ev -> Platform.runLater(() -> {
            Throwable ex = task.getException();
            statusLabel.setText(ex != null ? ex.getMessage() : "Erro ao gerar");
        }));
        Thread.startVirtualThread(task);
    }

    private void imprimir(boolean reimpressao) {
        if (selectedRow == null) {
            statusLabel.setText("Selecione uma etiqueta na tabela");
            return;
        }
        Long etiquetaId = selectedRow.id();
        statusLabel.setText(reimpressao ? "Reimprimindo…" : "Imprimindo…");
        Task<DadosEtiquetaImpressao> task = new Task<>() {
            @Override
            protected DadosEtiquetaImpressao call() {
                return UiContext.get().etiquetaService().prepararImpressao(etiquetaId, reimpressao);
            }
        };
        task.setOnSucceeded(ev -> Platform.runLater(() -> {
            DadosEtiquetaImpressao dados = task.getValue();
            UiContext.get().etiquetaImpressaoPort().imprimir(dados);
            Thread.startVirtualThread(() -> {
                UiContext.get().etiquetaService().registrarImpressaoConcluida(etiquetaId, reimpressao);
                Platform.runLater(() -> {
                    statusLabel.setText(reimpressao ? "Reimpressão registrada" : "Impressão registrada");
                    refresh();
                });
            });
        }));
        task.setOnFailed(ev -> Platform.runLater(() -> {
            Throwable ex = task.getException();
            statusLabel.setText(ex != null ? ex.getMessage() : "Erro na impressão");
        }));
        Thread.startVirtualThread(task);
    }

    private void atualizarBotoes() {
        boolean hasRow = selectedRow != null;
        btnImprimir.setDisable(!hasRow);
        btnReimprimir.setDisable(!hasRow);
    }

    private void configureTable() {
        TableColumn<EtiquetaRow, String> colCodigo = new TableColumn<>("Código");
        colCodigo.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().codigo()));
        colCodigo.setPrefWidth(160);
        TableColumn<EtiquetaRow, String> colProduto = new TableColumn<>("Produto ID");
        colProduto.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                c.getValue().produtoId() != null ? String.valueOf(c.getValue().produtoId()) : "-"));
        colProduto.setPrefWidth(90);
        TableColumn<EtiquetaRow, String> colGerada = new TableColumn<>("Gerada em");
        colGerada.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().geradaEmTexto()));
        colGerada.setPrefWidth(140);
        TableColumn<EtiquetaRow, String> colImpressa = new TableColumn<>("Impressa em");
        colImpressa.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().impressaEmTexto()));
        colImpressa.setPrefWidth(140);
        tabela.getColumns().setAll(colCodigo, colProduto, colGerada, colImpressa);
    }
}
