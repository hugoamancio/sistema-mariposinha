package br.sistema.presentation.dashboard;

import br.sistema.application.dto.DashboardSnapshot;
import br.sistema.application.dto.PagamentoFormaResumo;
import br.sistema.application.dto.ProdutoRankingLinha;
import br.sistema.application.dto.VendaResumoLinha;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppModal;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.shell.Refreshable;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class DashboardController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(DashboardController.class);
    private static final DateTimeFormatter HORA_FMT =
            DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault());

    @FXML
    private Label faturamentoDiaLabel;
    @FXML
    private Label faturamentoMesLabel;
    @FXML
    private Label vendasDiaLabel;
    @FXML
    private Label ticketMedioLabel;
    @FXML
    private Label usuariosAtivosLabel;
    @FXML
    private BarChart<String, Number> topProdutosChart;
    @FXML
    private CategoryAxis produtoAxis;
    @FXML
    private NumberAxis quantidadeAxis;
    @FXML
    private AppTableView<VendaRow> ultimasVendasTable;
    @FXML
    private AppTableView<EstoqueRow> estoqueBaixoTable;
    @FXML
    private AppTableView<EstoqueRow> semEstoqueTable;
    @FXML
    private AppTableView<PagamentoRow> pagamentosTable;
    @FXML
    private Label ultimaAtualizacaoLabel;
    @FXML
    private AppButton btnRelatorioVendas;
    @FXML
    private AppButton btnRelatorioEstoque;

    private final NumberFormat currency = NumberFormat.getCurrencyInstance(new Locale("pt", "BR"));
    private Timeline refreshTimeline;

    @FXML
    void initialize() {
        configureTables();
        btnRelatorioVendas.setOnAction(e -> exportarVendas());
        btnRelatorioEstoque.setOnAction(e -> exportarEstoque());
        btnRelatorioVendas.setTooltip(new javafx.scene.control.Tooltip("Exportar PDF"));
        btnRelatorioEstoque.setTooltip(new javafx.scene.control.Tooltip("Exportar PDF"));
        int seconds = UiContext.get().dashboardRefreshSeconds();
        refreshTimeline = new Timeline(new KeyFrame(Duration.seconds(seconds), e -> carregar()));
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

    private void carregar() {
        ultimaAtualizacaoLabel.setText("Atualizando…");
        Task<DashboardSnapshot> task = new Task<>() {
            @Override
            protected DashboardSnapshot call() {
                return UiContext.get().dashboardService().carregarSnapshot();
            }
        };
        task.setOnSucceeded(e -> aplicarSnapshot(task.getValue()));
        task.setOnFailed(e -> {
            Throwable err = task.getException();
            log.warn("Dashboard load failed", err);
            ultimaAtualizacaoLabel.setText("Erro ao carregar painel — verifique conexão com o banco");
        });
        new Thread(task, "dashboard-load").start();
    }

    private void aplicarSnapshot(DashboardSnapshot snapshot) {
        Platform.runLater(() -> {
            var ind = snapshot.indicadores();
            faturamentoDiaLabel.setText(currency.format(ind.faturamentoDia()));
            faturamentoMesLabel.setText(currency.format(ind.faturamentoMes()));
            vendasDiaLabel.setText(String.valueOf(ind.vendasDia()));
            ticketMedioLabel.setText(currency.format(ind.ticketMedioDia()));
            usuariosAtivosLabel.setText(String.valueOf(ind.usuariosAtivosDia()));

            topProdutosChart.getData().clear();
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            for (ProdutoRankingLinha linha : snapshot.topProdutos()) {
                String nome = linha.nome().length() > 18 ? linha.nome().substring(0, 18) + "…" : linha.nome();
                series.getData().add(new XYChart.Data<>(nome, linha.quantidadeVendida()));
            }
            topProdutosChart.getData().add(series);

            ultimasVendasTable.getItems().setAll(snapshot.ultimasVendas().stream().map(VendaRow::from).toList());
            estoqueBaixoTable.getItems().setAll(snapshot.estoqueBaixo().stream().map(EstoqueRow::from).toList());
            semEstoqueTable.getItems().setAll(snapshot.semEstoque().stream().map(EstoqueRow::from).toList());
            pagamentosTable.getItems().setAll(snapshot.pagamentosHoje().stream().map(PagamentoRow::from).toList());

            ultimaAtualizacaoLabel.setText("Atualizado em " + HORA_FMT.format(snapshot.geradoEm()));
        });
    }

    private void exportarVendas() {
        LocalDate hoje = LocalDate.now();
        DatePicker inicioPicker = new DatePicker(hoje.withDayOfMonth(1));
        DatePicker fimPicker = new DatePicker(hoje);
        AppButton exportar = new AppButton("Exportar PDF", AppButton.Variant.PRIMARY);
        VBox box = new VBox(8,
                new Label("Período"),
                inicioPicker,
                fimPicker,
                exportar);
        StackPane root = findModalRoot();
        if (root == null) {
            ultimaAtualizacaoLabel.setText("Não foi possível abrir diálogo de período");
            return;
        }
        AppModal.show(root, "Relatório de vendas", box, null);
        exportar.setOnAction(e -> {
            LocalDate inicio = inicioPicker.getValue();
            LocalDate fim = fimPicker.getValue();
            if (inicio == null || fim == null) {
                ultimaAtualizacaoLabel.setText("Informe início e fim do período");
                return;
            }
            root.getChildren().removeIf(n -> n.getStyleClass().contains("app-modal-overlay"));
            salvarPdf(() -> UiContext.get().relatorioService().gerarRelatorioVendas(inicio, fim),
                    "relatorio_vendas.pdf", "Salvar relatório de vendas");
        });
    }

    private void exportarEstoque() {
        salvarPdf(() -> UiContext.get().relatorioService().gerarRelatorioEstoque(),
                "relatorio_estoque.pdf", "Salvar relatório de estoque");
    }

    private void salvarPdf(PdfSupplier supplier, String defaultName, String chooserTitle) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(chooserTitle);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        chooser.setInitialFileName(defaultName);
        var stage = ultimaAtualizacaoLabel.getScene() != null
                ? ultimaAtualizacaoLabel.getScene().getWindow() : null;
        if (stage == null) {
            ultimaAtualizacaoLabel.setText("Janela indisponível para salvar PDF");
            return;
        }
        Path path;
        try {
            java.io.File file = chooser.showSaveDialog(stage);
            if (file == null) {
                return;
            }
            path = file.toPath();
        } catch (RuntimeException e) {
            ultimaAtualizacaoLabel.setText("Seleção de arquivo cancelada");
            return;
        }

        btnRelatorioVendas.setDisable(true);
        btnRelatorioEstoque.setDisable(true);
        Task<byte[]> task = new Task<>() {
            @Override
            protected byte[] call() throws Exception {
                return supplier.get();
            }
        };
        task.setOnSucceeded(ev -> {
            try {
                Files.write(path, task.getValue());
                ultimaAtualizacaoLabel.setText("Relatório salvo em " + path.toAbsolutePath());
            } catch (Exception ex) {
                log.warn("Save PDF failed", ex);
                ultimaAtualizacaoLabel.setText("Erro ao salvar PDF: " + ex.getMessage());
            } finally {
                btnRelatorioVendas.setDisable(false);
                btnRelatorioEstoque.setDisable(false);
            }
        });
        task.setOnFailed(ev -> {
            log.warn("PDF export failed", task.getException());
            ultimaAtualizacaoLabel.setText("Erro ao gerar relatório — verifique permissões e banco");
            btnRelatorioVendas.setDisable(false);
            btnRelatorioEstoque.setDisable(false);
        });
        new Thread(task, "dashboard-pdf").start();
    }

    private StackPane findModalRoot() {
        if (ultimaAtualizacaoLabel.getScene() == null) {
            return null;
        }
        javafx.scene.Parent p = ultimaAtualizacaoLabel.getScene().getRoot();
        while (p != null) {
            if (p instanceof StackPane sp) {
                return sp;
            }
            p = p.getParent();
        }
        return null;
    }

    private void configureTables() {
        TableColumn<VendaRow, String> colNum = new TableColumn<>();
        TableColumn<VendaRow, String> colVend = new TableColumn<>();
        TableColumn<VendaRow, String> colTotal = new TableColumn<>();
        TableColumn<VendaRow, String> colHora = new TableColumn<>();
        ultimasVendasTable.configureColumn(colNum, "Nº", VendaRow::numero);
        ultimasVendasTable.configureColumn(colVend, "Vendedor", VendaRow::vendedor);
        ultimasVendasTable.configureColumn(colTotal, "Total", VendaRow::total);
        ultimasVendasTable.configureColumn(colHora, "Hora", VendaRow::hora);

        TableColumn<EstoqueRow, String> colCod = new TableColumn<>();
        TableColumn<EstoqueRow, String> colNome = new TableColumn<>();
        TableColumn<EstoqueRow, String> colQtd = new TableColumn<>();
        estoqueBaixoTable.configureColumn(colCod, "Cód.", EstoqueRow::codigo);
        estoqueBaixoTable.configureColumn(colNome, "Produto", EstoqueRow::nome);
        estoqueBaixoTable.configureColumn(colQtd, "Qtd", EstoqueRow::quantidade);
        TableColumn<EstoqueRow, String> colCod2 = new TableColumn<>();
        TableColumn<EstoqueRow, String> colNome2 = new TableColumn<>();
        TableColumn<EstoqueRow, String> colQtd2 = new TableColumn<>();
        semEstoqueTable.configureColumn(colCod2, "Cód.", EstoqueRow::codigo);
        semEstoqueTable.configureColumn(colNome2, "Produto", EstoqueRow::nome);
        semEstoqueTable.configureColumn(colQtd2, "Qtd", EstoqueRow::quantidade);

        TableColumn<PagamentoRow, String> colForma = new TableColumn<>();
        TableColumn<PagamentoRow, String> colValor = new TableColumn<>();
        pagamentosTable.configureColumn(colForma, "Forma", PagamentoRow::forma);
        pagamentosTable.configureColumn(colValor, "Valor", PagamentoRow::valor);
    }

    @FunctionalInterface
    private interface PdfSupplier {
        byte[] get() throws Exception;
    }

    record VendaRow(String numero, String vendedor, String total, String hora) {
        static VendaRow from(VendaResumoLinha linha) {
            NumberFormat nf = NumberFormat.getCurrencyInstance(new Locale("pt", "BR"));
            return new VendaRow(
                    String.valueOf(linha.numero()),
                    linha.vendedorNome(),
                    nf.format(linha.total()),
                    HORA_FMT.format(linha.concluidaEm()));
        }
    }

    record EstoqueRow(String codigo, String nome, String quantidade) {
        static EstoqueRow from(EstoqueResumo resumo) {
            return new EstoqueRow(resumo.codigoProduto(), resumo.nomeProduto(), String.valueOf(resumo.quantidade()));
        }
    }

    record PagamentoRow(String forma, String valor) {
        static PagamentoRow from(PagamentoFormaResumo resumo) {
            NumberFormat nf = NumberFormat.getCurrencyInstance(new Locale("pt", "BR"));
            return new PagamentoRow(resumo.forma(), nf.format(resumo.valorTotal()));
        }
    }
}
