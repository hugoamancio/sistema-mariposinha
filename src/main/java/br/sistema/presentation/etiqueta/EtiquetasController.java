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
import javafx.scene.control.SelectionMode;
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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EtiquetasController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(EtiquetasController.class);

    @FXML private AppTextField searchProdutoField;
    @FXML private AppButton btnGerar;
    @FXML private AppButton btnGerarPdf;
    @FXML private AppButton btnImprimir;
    @FXML private AppButton btnAtualizar;
    @FXML private AppTableView<EtiquetaRow> tabela;
    @FXML private Label statusLabel;

    private final javafx.collections.ObservableList<EtiquetaRow> rows =
            javafx.collections.FXCollections.observableArrayList();

    private Long produtoSelecionadoId;

    @FXML
    void initialize() {
        configureTable();
        tabela.setItems(rows);
        // Seleção múltipla: imprimir/gerar PDF valem para um lote de etiquetas.
        tabela.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        boolean canManage = UiContext.get().authorizationService().has(Permissao.GERENCIAR_PRODUTOS);
        btnGerar.setDisable(!canManage);
        btnGerar.setManaged(canManage);
        btnGerar.setVisible(canManage);
        searchProdutoField.textProperty().addListener((obs, o, n) -> buscarProduto(n));
        btnGerar.setOnAction(e -> gerar());
        btnGerarPdf.setOnAction(e -> gerarPdf());
        btnImprimir.setOnAction(e -> imprimir());
        btnAtualizar.setOnAction(e -> refresh());
        refresh();
    }

    /**
     * Etiquetas alvo de uma ação: as selecionadas ou, se nada estiver
     * selecionado, todas as listadas.
     */
    private List<EtiquetaRow> etiquetasAlvo() {
        List<EtiquetaRow> selecionadas = new ArrayList<>(tabela.getSelectionModel().getSelectedItems());
        return selecionadas.isEmpty() ? new ArrayList<>(rows) : selecionadas;
    }

    /**
     * Prepara os dados de impressão de um lote, ignorando etiquetas que não
     * puderem ser montadas (produto removido, sem código de barras).
     */
    private static List<DadosEtiquetaImpressao> prepararLote(List<Long> ids) {
        EtiquetaService service = UiContext.get().etiquetaService();
        List<DadosEtiquetaImpressao> dados = new ArrayList<>();
        for (Long id : ids) {
            try {
                dados.add(service.prepararDadosPdf(id));
            } catch (RuntimeException ex) {
                log.warn("Etiqueta {} ignorada no lote: {}", id, ex.getMessage());
            }
        }
        if (dados.isEmpty()) {
            throw new IllegalStateException(
                    "Nenhuma etiqueta pôde ser preparada (produto ou código de barras ausente)");
        }
        return dados;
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
                    result.add(EtiquetaRow.from(e, codigoProdutoDe(e)));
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

    /** Resolve o código do produto de uma etiqueta (para exibição), tolerando ausências. */
    private static String codigoProdutoDe(Etiqueta etiqueta) {
        return etiqueta.produtoId()
                .map(pid -> {
                    try {
                        return UiContext.get().produtoService().buscarPorId(pid).codigo();
                    } catch (RuntimeException ex) {
                        return null;
                    }
                })
                .orElse(null);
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

    /** Gera um PDF com as etiquetas selecionadas (ou todas as listadas, se nenhuma selecionada). */
    private void gerarPdf() {
        List<EtiquetaRow> alvo = etiquetasAlvo();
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
                List<DadosEtiquetaImpressao> dados = prepararLote(ids);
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

    /**
     * Envia as etiquetas selecionadas para impressão.
     *
     * <p>O layout impresso é <em>exatamente</em> o mesmo do PDF: geramos o
     * documento com {@link EtiquetaPdfGenerator} em um arquivo temporário e o
     * mandamos para a impressora. Assim não existem dois desenhos de etiqueta
     * para manter em sincronia, e o dimensionamento de página fica a cargo do
     * visualizador de PDF do sistema — nada é cortado ou desalinhado.
     *
     * <p>Depois de enviar, cada etiqueta é marcada como impressa via
     * {@code EtiquetaService}, que aplica as regras de primeira impressão x
     * reimpressão e registra a auditoria.
     */
    private void imprimir() {
        List<EtiquetaRow> alvo = etiquetasAlvo();
        if (alvo.isEmpty()) {
            statusLabel.setText("Nenhuma etiqueta para imprimir");
            return;
        }
        statusLabel.setText("Preparando impressão de " + alvo.size() + " etiqueta(s)…");
        btnImprimir.setDisable(true);
        List<Long> ids = alvo.stream().map(EtiquetaRow::id).toList();
        List<Boolean> jaImpressas = alvo.stream()
                .map(r -> r.etiqueta().impressaEm().isPresent())
                .toList();

        Task<Integer> task = new Task<>() {
            @Override
            protected Integer call() throws IOException {
                List<DadosEtiquetaImpressao> dados = prepararLote(ids);
                Path arquivo = Files.createTempFile("etiquetas-", ".pdf");
                EtiquetaPdfGenerator.gerar(dados, arquivo);
                enviarParaImpressora(arquivo);

                EtiquetaService service = UiContext.get().etiquetaService();
                for (int i = 0; i < ids.size(); i++) {
                    try {
                        service.registrarImpressaoConcluida(ids.get(i), jaImpressas.get(i));
                    } catch (RuntimeException ex) {
                        log.warn("Não foi possível registrar a impressão da etiqueta {}: {}",
                                ids.get(i), ex.getMessage());
                    }
                }
                return dados.size();
            }
        };
        task.setOnSucceeded(ev -> Platform.runLater(() -> {
            statusLabel.setText("✓ " + task.getValue() + " etiqueta(s) enviada(s) para impressão");
            btnImprimir.setDisable(false);
            refresh();
        }));
        task.setOnFailed(ev -> Platform.runLater(() -> {
            Throwable ex = task.getException();
            statusLabel.setText(ex != null && ex.getMessage() != null
                    ? "Não foi possível imprimir: " + ex.getMessage()
                    : "Não foi possível imprimir as etiquetas. Tente novamente.");
            log.warn("Falha ao imprimir etiquetas", ex);
            btnImprimir.setDisable(false);
        }));
        Thread.startVirtualThread(task);
    }

    /**
     * Manda o PDF para a impressora padrão. Se a plataforma não expuser a ação de
     * impressão, abre o arquivo para o operador imprimir manualmente — nunca
     * falha em silêncio.
     */
    private static void enviarParaImpressora(Path arquivo) {
        if (!Desktop.isDesktopSupported()) {
            throw new IllegalStateException("impressão não disponível neste sistema");
        }
        Desktop desktop = Desktop.getDesktop();
        try {
            if (desktop.isSupported(Desktop.Action.PRINT)) {
                desktop.print(arquivo.toFile());
                return;
            }
            if (desktop.isSupported(Desktop.Action.OPEN)) {
                desktop.open(arquivo.toFile());
                return;
            }
        } catch (IOException e) {
            throw new IllegalStateException("falha ao acionar a impressora: " + e.getMessage(), e);
        }
        throw new IllegalStateException("nenhuma impressora disponível no sistema");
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
        TableColumn<EtiquetaRow, String> colCodigo = new TableColumn<>("Código do produto");
        colCodigo.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().produtoCodigo()));
        colCodigo.setPrefWidth(220);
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

        TableColumn<EtiquetaRow, String> colGerada = new TableColumn<>("Gerada em");
        colGerada.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().geradaEmTexto()));
        colGerada.setPrefWidth(160);
        TableColumn<EtiquetaRow, String> colImpressa = new TableColumn<>("Impressa em");
        colImpressa.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().impressaEmTexto()));
        colImpressa.setPrefWidth(160);
        tabela.getColumns().setAll(colCodigo, colGerada, colImpressa);
    }
}
