package br.sistema.presentation.auditoria;

import br.sistema.application.service.DashboardService.TotalDiarioVendas;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;
import br.sistema.presentation.shell.Refreshable;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;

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

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));

    @FXML private DatePicker dpInicio;
    @FXML private DatePicker dpFim;
    @FXML private AppButton btnAtualizar;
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
        tabela.getColumns().setAll(colData, colQtd, colTotal);
    }
}
