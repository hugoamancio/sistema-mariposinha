package br.sistema.presentation.auditoria;

import br.sistema.application.dto.AuditoriaFiltro;
import br.sistema.application.dto.AuditoriaLinha;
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

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Tela de Auditoria: exibe TODOS os registros de atividade do sistema num
 * intervalo de datas. Sem filtro de ação — apenas a escolha das datas (De/Até).
 */
public class AuditoriaController implements Refreshable {

    private static final DateTimeFormatter DATA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final int LIMITE = 1000;

    @FXML private DatePicker dpInicio;
    @FXML private DatePicker dpFim;
    @FXML private AppButton btnAtualizar;
    @FXML private AppTableView<AuditoriaLinha> tabela;
    @FXML private Label statusLabel;

    private final ObservableList<AuditoriaLinha> rows = FXCollections.observableArrayList();

    @FXML
    void initialize() {
        configureTable();
        tabela.setItems(rows);

        LocalDate hoje = LocalDate.now();
        dpInicio.setValue(hoje.minusDays(6));
        dpFim.setValue(hoje);

        dpInicio.valueProperty().addListener((o, a, b) -> refresh());
        dpFim.valueProperty().addListener((o, a, b) -> refresh());
        btnAtualizar.setOnAction(e -> refresh());
    }

    @Override
    public void refresh() {
        LocalDate inicio = dpInicio.getValue();
        LocalDate fim = dpFim.getValue();
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            statusLabel.setText("A data inicial não pode ser posterior à final");
            return;
        }
        AuditoriaFiltro filtro = new AuditoriaFiltro(
                Optional.ofNullable(inicio),
                Optional.ofNullable(fim),
                Optional.empty(),   // sem filtro de ação: traz tudo no período
                Optional.empty());
        statusLabel.setText("Carregando…");
        Task<List<AuditoriaLinha>> task = new Task<>() {
            @Override
            protected List<AuditoriaLinha> call() {
                return UiContext.get().auditoriaConsultaService().listar(filtro, LIMITE);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            rows.setAll(task.getValue());
            statusLabel.setText(rows.isEmpty() ? "Nenhum registro no período" : rows.size() + " registro(s)");
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable ex = task.getException();
            statusLabel.setText(ex != null && ex.getMessage() != null ? ex.getMessage() : "Erro ao carregar auditoria");
            rows.clear();
        }));
        Thread.startVirtualThread(task);
    }

    private void configureTable() {
        TableColumn<AuditoriaLinha, String> colData = new TableColumn<>("Data/hora");
        colData.setCellValueFactory(c -> new SimpleStringProperty(DATA.format(c.getValue().criadoEm())));
        colData.setPrefWidth(150);
        TableColumn<AuditoriaLinha, String> colUsuario = new TableColumn<>("Usuário");
        colUsuario.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().usuarioLogin().orElse("—")));
        colUsuario.setPrefWidth(120);
        TableColumn<AuditoriaLinha, String> colAcao = new TableColumn<>("Ação");
        colAcao.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().acao()));
        colAcao.setPrefWidth(170);
        TableColumn<AuditoriaLinha, String> colEntidade = new TableColumn<>("Entidade");
        colEntidade.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().entidade().orElse("—")));
        colEntidade.setPrefWidth(110);
        TableColumn<AuditoriaLinha, String> colId = new TableColumn<>("ID");
        colId.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().entidadeId().map(String::valueOf).orElse("—")));
        colId.setPrefWidth(70);
        TableColumn<AuditoriaLinha, String> colResultado = new TableColumn<>("Resultado");
        colResultado.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().resultado()));
        colResultado.setPrefWidth(90);
        TableColumn<AuditoriaLinha, String> colDetalhes = new TableColumn<>("Detalhes");
        colDetalhes.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().detalhes().orElse("")));
        colDetalhes.setPrefWidth(280);
        tabela.getColumns().setAll(colData, colUsuario, colAcao, colEntidade, colId, colResultado, colDetalhes);
    }
}
