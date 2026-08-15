package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.backup.BackupExternoPort;
import br.sistema.application.port.backup.LocalBackupPort;
import br.sistema.application.support.InMemoryAuditoriaRepository;
import br.sistema.config.AppConfig;
import br.sistema.config.DatabaseConfig;
import br.sistema.application.port.backup.LocalBackupPort;
import br.sistema.domain.model.auditoria.LogAuditoria;
import br.sistema.domain.model.usuario.PapelUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackupServiceTest {

    @TempDir
    Path backupDir;

    private final List<LogAuditoria> auditLog = new ArrayList<>();
    private BackupService backupService;
    private SessionContext adminSession;

    @BeforeEach
    void setUp() {
        InMemoryAuditoriaRepository repo = new InMemoryAuditoriaRepository(auditLog::add);
        AuditoriaService auditoriaService = new AuditoriaService(repo);
        SessionManager sessionManager = new SessionManager();
        AuthorizationService auth = new AuthorizationService(sessionManager);
        adminSession = new SessionContext(1L, "admin", "Administrador", PapelUsuario.ADMINISTRADOR, Instant.now());
        sessionManager.open(adminSession);

        DatabaseConfig db = new DatabaseConfig(
                "jdbc:postgresql://localhost:5432/sistema",
                "sistema",
                "",
                10,
                30_000L);
        AppConfig config = new AppConfig(
                "Sistema", "test", db, "INFO", false,
                false, false, 58, 30,
                true, 7, 2, "pg_dump", "none", "1.0-SNAPSHOT", false);

        LocalBackupPort fakePort = new LocalBackupPort() {
            @Override
            public Path executarDump(DatabaseConfig database, String pgDumpPath) {
                try {
                    Path dump = backupDir.resolve("temp.custom");
                    Files.writeString(dump, "fake");
                    return dump;
                } catch (java.io.IOException e) {
                    throw new RuntimeException(e);
                }
            }

            @Override
            public void empacotarZip(Path destinoZip, Path dumpFile, Path propertiesSnapshot) {
                try {
                    java.nio.file.Files.copy(dumpFile, destinoZip,
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (java.io.IOException e) {
                    throw new RuntimeException(e);
                }
            }
        };

        backupService = new TestableBackupService(
                fakePort,
                zip -> {
                },
                db,
                config,
                auditoriaService,
                auth,
                backupDir);
    }

    @Test
    void executarBackupManual_criaZipEAuditaSucesso() {
        var resultado = backupService.executarBackupManual(adminSession);
        assertTrue(resultado.sucesso());
        assertTrue(Files.exists(resultado.arquivo()));
        assertTrue(resultado.arquivo().getFileName().toString().endsWith(".zip"));
        assertEquals(1, auditLog.size());
        assertEquals(AuditoriaService.ACAO_BACKUP_MANUAL, auditLog.getFirst().acao());
        assertEquals(AuditoriaService.RESULTADO_SUCESSO, auditLog.getFirst().resultado());
    }

    @Test
    void aplicarRetencao_removeArquivosAntigos() throws Exception {
        Files.writeString(backupDir.resolve("sistema-a-20260101-010000.zip"), "1");
        Files.writeString(backupDir.resolve("sistema-b-20260102-010000.zip"), "2");
        Files.writeString(backupDir.resolve("sistema-c-20260103-010000.zip"), "3");
        backupService.aplicarRetencao(backupDir, 2);
        assertEquals(2, backupService.listarArquivos(backupDir).size());
    }

    private static final class TestableBackupService extends BackupService {
        private final Path backupDir;

        TestableBackupService(
                LocalBackupPort localBackupPort,
                BackupExternoPort backupExternoPort,
                DatabaseConfig databaseConfig,
                AppConfig appConfig,
                AuditoriaService auditoriaService,
                AuthorizationService authorizationService,
                Path backupDir
        ) {
            super(localBackupPort, backupExternoPort, databaseConfig, appConfig,
                    auditoriaService, authorizationService);
            this.backupDir = backupDir;
        }

        @Override
        public Path resolverDiretorioBackup() {
            return backupDir;
        }
    }
}
