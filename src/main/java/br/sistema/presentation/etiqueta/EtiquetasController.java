package br.sistema.presentation.etiqueta;

import br.sistema.application.auth.Permissao;
import br.sistema.application.port.impressao.DadosEtiquetaImpressao;
import br.sistema.application.service.EtiquetaService;
import br.sistema.domain.model.etiqueta.Etiqueta;
import br.sistema.domain.model.produto.Produto;
import br.sistema.reports.EtiquetaPdfGenerator;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.component.AppTextField;
import br.sistema.presentation.shell.Refreshable;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.stage.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EtiquetasController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(EtiquetasController.class);

    @FXML private AppTextField searchProdutoField;
    @FXML private AppButton btnGerar;
    @FXML private AppButton btnGerarPdf;
    @FXML private AppButton btnAtualizar;
    @FXML private AppTableView<EtiquetaRow> tabela;
    @FXML private Label statusLabel;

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
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, old, row) -> selectedRow = row);
        searchProdutoField.textProperty().addListener((obs, o, n) -> buscarProduto(n));
        btnGerar.setOnAction(e -> gerar());
        btnGerarPdf.setOnAction(e -> gerarPdf());
        btnAtualizar.setOnAction(e -> refresh());
        refresh();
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
        statusLabel.setText("Gerando etiqueta…");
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

    /** Gera um PDF com a etiqueta selecionada (ou todas as listadas, se nenhuma selecionada). */
    private void gerarPdf() {
        List<EtiquetaRow> alvo = selectedRow != null ? List.of(selectedRow) : new ArrayList<>(rows);
        if (alvo.isEmpty()) {
            statusLabel.setText("Nenhuma etiqueta para gerar o PDF");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Salvar etiquetas em PDF");
        chooser.setInitialFileName("etiquetas.pdf");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        File destino = chooser.showSaveDialog(tabela.getScene() != null ? tabela.getScene().getWindow() : null);
        if (destino == null) {
            return;
        }
        statusLabel.setText("Gerando PDF…");
        List<Long> ids = alvo.stream().map(EtiquetaRow::id).toList();
        Task<Integer> task = new Task<>() {
            @Override
            protected Integer call() {
                EtiquetaService service = UiContext.get().etiquetaService();
                List<DadosEtiquetaImpressao> dados = new ArrayList<>();
                for (Long id : ids) {
                    try {
                        dados.add(service.prepararDadosPdf(id));
                    } catch (RuntimeException ex) {
                        log.warn("Etiqueta {} ignorada no PDF: {}", id, ex.getMessage());
                    }
                }
                if (dados.isEmpty()) {
                    throw new IllegalStateException("Nenhuma etiqueta pôde ser preparada (produto/código de barras ausente)");
                }
                EtiquetaPdfGenerator.gerar(dados, destino.toPath());
                return dados.size();
            }
        };
        task.setOnSucceeded(ev -> Platform.runLater(() -> {
            statusLabel.setText("✓ PDF gerado com " + task.getValue() + " etiqueta(s)");
            abrirArquivo(destino);
        }));
        task.setOnFailed(ev -> Platform.runLater(() -> {
            Throwable ex = task.getException();
            statusLabel.setText(ex != null && ex.getMessage() != null ? ex.getMessage() : "Erro ao gerar PDF");
        }));
        Thread.startVirtualThread(task);
    }

    private void copiarCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return;
        }
        ClipboardContent content = new ClipboardContent();
        content.putString(codigo);
        Clipboard.getSystemClipboard().setContent(content);
        statusLabel.setText("✓ Código copiado: " + codigo);
    }

    private void abrirArquivo(File arquivo) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(arquivo);
            }
        } catch (Exception e) {
            log.warn("Não foi possível abrir o PDF automaticamente: {}", e.getMessage());
        }
    }

    private void configureTable() {
        TableColumn<EtiquetaRow, String> colCodigo = new TableColumn<>("Código");
        colCodigo.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().codigo()));
        colCodigo.setPrefWidth(200);
        // Célula clicável que copia o código para a área de transferência (P7).
        colCodigo.setCellFactory(col -> new TableCell<>() {
            {
                setCursor(Cursor.HAND);
                setTooltip(new Tooltip("Clique para copiar"));
                setOnMouseClicked(e -> {
                    if (!isEmpty() && getItem() != null) {
                        copiarCodigo(getItem());
                        e.consume();
                    }
                });
            }

            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setText(null);
                    getStyleClass().remove("codigo-copiavel");
                } else {
                    setText("⧉  " + value);
                    if (!getStyleClass().contains("codigo-copiavel")) {
                        getStyleClass().add("codigo-copiavel");
                    }
                }
            }
        });

        TableColumn<EtiquetaRow, String> colProduto = new TableColumn<>("Produto ID");
        colProduto.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                c.getValue().produtoId() != null ? String.valueOf(c.getValue().produtoId()) : "-"));
        colProduto.setPrefWidth(90);
        TableColumn<EtiquetaRow, String> colGerada = new TableColumn<>("Gerada em");
        colGerada.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().geradaEmTexto()));
        colGerada.setPrefWidth(150);
        TableColumn<EtiquetaRow, String> colImpressa = new TableColumn<>("Impressa em");
        colImpressa.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().impressaEmTexto()));
        colImpressa.setPrefWidth(150);
        tabela.getColumns().setAll(colCodigo, colProduto, colGerada, colImpressa);
    }
}
