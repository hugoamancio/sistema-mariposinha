package br.sistema.presentation.auditoria;

import br.sistema.application.service.DashboardService.TotalDiarioVendas;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.shell.Refreshable;
import br.sistema.reports.AuditoriaPdfGenerator;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.stage.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.File;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Tela de Auditoria — total diário de vendas.
 *
 * <p>O usuário escolhe um intervalo (De/Até) e a tela mostra, para cada dia,
 * quantas vendas foram concluídas e a <b>soma dos valores</b> do dia.
 */
public class AuditoriaController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaController.class);

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));

    @FXML private DatePicker dpInicio;
    @FXML private DatePicker dpFim;
    @FXML private AppButton btnAtualizar;
    @FXML private AppButton btnPdfPeriodo;
    @FXML private AppTableView<TotalDiarioVendas> tabela;
    @FXML private Label statusLabel;

    private final ObservableList<TotalDiarioVendas> rows = FXCollections.observableArrayList();

    @FXML
    void initialize() {
        configureTable();
        tabela.setItems(rows);

        LocalDate hoje = LocalDate.now();
        dpInicio.setValue(hoje.withDayOfMonth(1));
        dpFim.setValue(hoje);

        dpInicio.valueProperty().addListener((o, a, b) -> refresh());
        dpFim.valueProperty().addListener((o, a, b) -> refresh());
        btnAtualizar.setOnAction(e -> refresh());
        btnPdfPeriodo.setOnAction(e -> gerarPdfPeriodo());
        btnPdfPeriodo.setDisable(true);
    }

    // ------------------------------------------------------------------ PDFs

    /**
     * Fechamento de um dia — o papel que se confere ao fechar o caixa.
     * Busca o detalhe sob demanda: carregar o fechamento de todos os dias
     * listados só para ter o botão pronto seria desperdício.
     */
    private void gerarPdfDoDia(LocalDate dia) {
        File destino = escolherDestino(
                "Salvar fechamento do dia",
                "fechamento-" + dia.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) + ".pdf");
        if (destino == null) {
            return;
        }
        statusLabel.setText("Gerando PDF do dia " + DATA.format(dia) + "…");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                AuditoriaPdfGenerator.gerarFechamentoDiario(
                        UiContext.get().dashboardService().fechamentoDoDia(dia), destino.toPath());
                return null;
            }
        };
        concluir(task, destino, "✓ Fechamento do dia " + DATA.format(dia) + " salvo",
                "Não foi possível gerar o PDF do dia.");
    }

    private void gerarPdfPeriodo() {
        LocalDate inicio = dpInicio.getValue();
        LocalDate fim = dpFim.getValue();
        if (inicio == null || fim == null) {
            statusLabel.setText("Selecione as datas inicial e final");
            return;
        }
        if (rows.isEmpty()) {
            statusLabel.setText("Não há vendas no período para gerar o PDF.");
            return;
        }
        File destino = escolherDestino(
                "Salvar resumo do período",
                "vendas-" + inicio.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                        + "-a-" + fim.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) + ".pdf");
        if (destino == null) {
            return;
        }
        // Cópia da lista: a tabela pode ser recarregada enquanto o PDF é escrito
        // em outra thread, e o relatório sairia com dados de dois períodos.
        List<TotalDiarioVendas> dados = List.copyOf(rows);
        statusLabel.setText("Gerando PDF do período…");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                AuditoriaPdfGenerator.gerarResumoPeriodo(inicio, fim, dados, destino.toPath());
                return null;
            }
        };
        concluir(task, destino, "✓ Resumo do período salvo", "Não foi possível gerar o PDF do período.");
    }

    private File escolherDestino(String titulo, String nomeSugerido) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(titulo);
        chooser.setInitialFileName(nomeSugerido);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF", "*.pdf"));
        return chooser.showSaveDialog(tabela.getScene() != null ? tabela.getScene().getWindow() : null);
    }

    private void concluir(Task<Void> task, File destino, String sucesso, String erroGenerico) {
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            statusLabel.setText(sucesso + ": " + destino.getName());
            abrir(destino);
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable causa = task.getException();
            log.warn("Falha ao gerar PDF da auditoria", causa);
            statusLabel.setText(causa instanceof IllegalArgumentException && causa.getMessage() != null
                    ? causa.getMessage() : erroGenerico);
        }));
        Thread.startVirtualThread(task);
    }

    private void abrir(File arquivo) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(arquivo);
            }
        } catch (Exception e) {
            log.warn("Não foi possível abrir o PDF automaticamente: {}", e.getMessage());
        }
    }

    @Override
    public void refresh() {
        LocalDate inicio = dpInicio.getValue();
        LocalDate fim = dpFim.getValue();
        if (inicio == null || fim == null) {
            statusLabel.setText("Selecione as datas inicial e final");
            return;
        }
        if (inicio.isAfter(fim)) {
            statusLabel.setText("A data inicial não pode ser posterior à final");
            return;
        }
        statusLabel.setText("Carregando…");
        Task<List<TotalDiarioVendas>> task = new Task<>() {
            @Override
            protected List<TotalDiarioVendas> call() {
                return UiContext.get().dashboardService().totaisDiariosDeVendas(inicio, fim);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            List<TotalDiarioVendas> dados = task.getValue();
            rows.setAll(dados);
            btnPdfPeriodo.setDisable(dados.isEmpty());
            if (dados.isEmpty()) {
                statusLabel.setText("Nenhuma venda concluída no período");
            } else {
                BigDecimal total = dados.stream()
                        .map(TotalDiarioVendas::total)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                long vendas = dados.stream().mapToLong(TotalDiarioVendas::quantidade).sum();
                statusLabel.setText(dados.size() + " dia(s) · " + vendas + " venda(s) · total do período: "
                        + BRL.format(total));
            }
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable ex = task.getException();
            statusLabel.setText(ex != null && ex.getMessage() != null ? ex.getMessage() : "Erro ao carregar");
            rows.clear();
            btnPdfPeriodo.setDisable(true);
        }));
        Thread.startVirtualThread(task);
    }

    private void configureTable() {
        TableColumn<TotalDiarioVendas, String> colData = new TableColumn<>("Data");
        colData.setCellValueFactory(c -> new SimpleStringProperty(DATA.format(c.getValue().data())));
        colData.setPrefWidth(160);
        TableColumn<TotalDiarioVendas, String> colQtd = new TableColumn<>("Nº de vendas");
        colQtd.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().quantidade())));
        colQtd.setPrefWidth(140);
        TableColumn<TotalDiarioVendas, String> colTotal = new TableColumn<>("Total do dia");
        colTotal.setCellValueFactory(c -> new SimpleStringProperty(BRL.format(c.getValue().total())));
        colTotal.setPrefWidth(200);

        // Botão por linha: o fechamento é sempre de um dia específico, então o
        // gesto natural é pedir na própria linha — não selecionar e procurar um
        // botão em outro canto da tela.
        TableColumn<TotalDiarioVendas, Void> colPdf = new TableColumn<>("");
        colPdf.setPrefWidth(140);
        colPdf.setSortable(false);
        colPdf.setCellFactory(col -> new TableCell<>() {
            private final AppButton botao = new AppButton();

            {
                botao.setText("PDF do dia");
                botao.getStyleClass().add("app-button");
                botao.setOnAction(e -> {
                    TotalDiarioVendas linha = getTableRow() == null ? null : getTableRow().getItem();
                    if (linha != null) {
                        gerarPdfDoDia(linha.data());
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || getTableRow() == null || getTableRow().getItem() == null ? null : botao);
            }
        });

        tabela.getColumns().setAll(colData, colQtd, colTotal, colPdf);
    }
}
