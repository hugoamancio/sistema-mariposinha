package br.sistema.presentation.configuracao;

import br.sistema.application.service.BackupService;
import br.sistema.presentation.app.UiContext;
import br.sistema.presentation.component.AppButton;
import br.sistema.presentation.shell.Refreshable;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Tela de Configurações.
 *
 * <p>Contém apenas manutenção da instalação (backup/restauração). A consulta de
 * Auditoria vive na sua própria área do menu — não é mais duplicada aqui — e a
 * seção "Sobre" foi removida por não ser usada em nenhum fluxo.
 */
public final class ConfiguracoesController implements Refreshable {

    private static final Logger log = LoggerFactory.getLogger(ConfiguracoesController.class);

    @FXML private Label backupDirLabel;
    @FXML private Label ultimoBackupLabel;
    @FXML private AppButton btnExecutarBackup;
    @FXML private ProgressIndicator backupProgress;
    @FXML private Label backupStatusLabel;

    @FXML
    void initialize() {
        Path dir = UiContext.get().backupService().resolverDiretorioBackup();
        backupDirLabel.setText(dir.toAbsolutePath().toString());
        atualizarUltimoBackup(dir);
    }

    @FXML
    void onExecutarBackup() {
        var session = UiContext.get().sessionManager().current().orElse(null);
        if (session == null) {
            backupStatusLabel.setText("Sessão expirada. Entre novamente para executar o backup.");
            return;
        }
        btnExecutarBackup.setDisable(true);
        mostrarProgresso(true);
        backupStatusLabel.setText("Executando backup…");

        Task<BackupService.ResultadoBackup> task = new Task<>() {
            @Override
            protected BackupService.ResultadoBackup call() {
                return UiContext.get().backupService().executarBackupManual(session);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            BackupService.ResultadoBackup r = task.getValue();
            backupStatusLabel.setText("✓ Backup concluído: " + r.arquivo().getFileName());
            atualizarUltimoBackup(r.arquivo().getParent());
            finalizarBackupUi();
        }));
        task.setOnFailed(e -> Platform.runLater(() -> {
            Throwable err = task.getException();
            log.warn("Falha no backup manual", err);
            backupStatusLabel.setText(err != null && err.getMessage() != null
                    ? "Não foi possível concluir o backup: " + err.getMessage()
                    : "Não foi possível concluir o backup. Tente novamente.");
            finalizarBackupUi();
        }));
        new Thread(task, "backup-manual").start();
    }

    @Override
    public void refresh() {
        atualizarUltimoBackup(UiContext.get().backupService().resolverDiretorioBackup());
    }

    private void finalizarBackupUi() {
        btnExecutarBackup.setDisable(false);
        mostrarProgresso(false);
    }

    private void mostrarProgresso(boolean visivel) {
        backupProgress.setVisible(visivel);
        backupProgress.setManaged(visivel);
    }

    private void atualizarUltimoBackup(Path dir) {
        var arquivos = UiContext.get().backupService().listarArquivos(dir);
        ultimoBackupLabel.setText(arquivos.isEmpty()
                ? "Nenhum backup executado até agora"
                : arquivos.getFirst().getFileName().toString());
    }
}
