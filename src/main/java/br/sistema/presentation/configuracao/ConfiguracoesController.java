package br.sistema.presentation.configuracao;

import br.sistema.application.dto.AuditoriaFiltro;
import br.sistema.application.dto.AuditoriaLinha;
import br.sistema.application.service.BackupService;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.shell.Refreshable;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.component.AppTableView;

import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

public final class ConfiguracoesController implements Refreshable {

    private static final DateTimeFormatter DT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault());

    @FXML private Label backupDirLabel;
    @FXML private Label ultimoBackupLabel;
    @FXML private AppButton btnExecutarBackup;
    @FXML private ProgressIndicator backupProgress;
    @FXML private Label backupStatusLabel;
    @FXML private DatePicker auditoriaInicioPicker;
    @FXML private DatePicker auditoriaFimPicker;
    @FXML private TextField auditoriaAcaoField;
    @FXML private AppTableView<AuditoriaRow> auditoriaTable;
    @FXML private TableColumn<AuditoriaRow, String> colData;
    @FXML private TableColumn<AuditoriaRow, String> colUsuario;
    @FXML private TableColumn<AuditoriaRow, String> colAcao;
    @FXML private TableColumn<AuditoriaRow, String> colEntidade;
    @FXML private TableColumn<AuditoriaRow, String> colResultado;
    @FXML private TableColumn<AuditoriaRow, String> colMaquina;
    @FXML private TableColumn<AuditoriaRow, String> colDetalhes;
    @FXML private Label sobreNomeLabel;
    @FXML private Label sobreVersaoLabel;

    @FXML
    void initialize() {
        sobreNomeLabel.setText(UiContext.get().appName());
        sobreVersaoLabel.setText("Versão " + UiContext.get().appVersion());
        Path dir = UiContext.get().backupService().resolverDiretorioBackup();
        backupDirLabel.setText("Pasta: " + dir.toAbsolutePath());
        atualizarUltimoBackup(dir);
        configurarTabelaAuditoria();
    }

    @FXML
    void onExecutarBackup() {
        var session = UiContext.get().sessionManager().current()
                .orElse(null);
        if (session == null) {
            backupStatusLabel.setText("Sessão inválida.");
            return;
        }
        btnExecutarBackup.setDisable(true);
        backupProgress.setVisible(true);
        backupStatusLabel.setText("Executando backup…");
        Task<BackupService.ResultadoBackup> task = new Task<>() {
            @Override
            protected BackupService.ResultadoBackup call() {
                return UiContext.get().backupService().executarBackupManual(session);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            BackupService.ResultadoBackup r = task.getValue();
            backupStatusLabel.setText("Backup concluído: " + r.arquivo());
            atualizarUltimoBackup(r.arquivo().getParent());
            finalizarBackupUi();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable err = task.getException();
            backupStatusLabel.setText("Falha no backup: "
                    + (err != null ? err.getMessage() : "erro desconhecido"));
            finalizarBackupUi();
        }));
        new Thread(task, "backup-manual").start();
    }

    @FXML
    void onBuscarAuditoria() {
        AuditoriaFiltro filtro = new AuditoriaFiltro(
                Optional.ofNullable(auditoriaInicioPicker.getValue()),
                Optional.ofNullable(auditoriaFimPicker.getValue()),
                Optional.ofNullable(auditoriaAcaoField.getText()).filter(s -> !s.isBlank()),
                Optional.empty());
        Task<java.util.List<AuditoriaLinha>> task = new Task<>() {
            @Override
            protected java.util.List<AuditoriaLinha> call() {
                return UiContext.get().auditoriaConsultaService().listar(filtro, 200);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            var rows = task.getValue().stream().map(ConfiguracoesController::toRow).toList();
            auditoriaTable.setItems(FXCollections.observableArrayList(rows));
        }));
        task.setOnFailed(e -> Platform.runLater(() ->
                backupStatusLabel.setText("Falha ao buscar auditoria: "
                        + (task.getException() != null ? task.getException().getMessage() : ""))));
        new Thread(task, "auditoria-busca").start();
    }

    @Override
    public void refresh() {
        atualizarUltimoBackup(UiContext.get().backupService().resolverDiretorioBackup());
    }

    private void finalizarBackupUi() {
        btnExecutarBackup.setDisable(false);
        backupProgress.setVisible(false);
    }

    private void atualizarUltimoBackup(Path dir) {
        var arquivos = UiContext.get().backupService().listarArquivos(dir);
        if (arquivos.isEmpty()) {
            ultimoBackupLabel.setText("Último backup: nenhum");
        } else {
            ultimoBackupLabel.setText("Último backup: " + arquivos.getFirst().getFileName());
        }
    }

    private void configurarTabelaAuditoria() {
        colData.setCellValueFactory(new PropertyValueFactory<>("dataHora"));
        colUsuario.setCellValueFactory(new PropertyValueFactory<>("usuario"));
        colAcao.setCellValueFactory(new PropertyValueFactory<>("acao"));
        colEntidade.setCellValueFactory(new PropertyValueFactory<>("entidade"));
        colResultado.setCellValueFactory(new PropertyValueFactory<>("resultado"));
        colMaquina.setCellValueFactory(new PropertyValueFactory<>("maquina"));
        colDetalhes.setCellValueFactory(new PropertyValueFactory<>("detalhes"));
    }

    private static AuditoriaRow toRow(AuditoriaLinha linha) {
        String detalhes = linha.detalhes().orElse("");
        if (detalhes.length() > 80) {
            detalhes = detalhes.substring(0, 77) + "…";
        }
        return new AuditoriaRow(
                DT.format(linha.criadoEm()),
                linha.usuarioLogin().orElse("—"),
                linha.acao(),
                linha.entidade().orElse("—"),
                linha.resultado(),
                linha.maquina().orElse("—"),
                detalhes
        );
    }

    public record AuditoriaRow(
            String dataHora,
            String usuario,
            String acao,
            String entidade,
            String resultado,
            String maquina,
            String detalhes
    ) {
    }
}
