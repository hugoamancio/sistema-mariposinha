package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.port.backup.BackupExternoPort;
import br.sistema.application.port.backup.LocalBackupPort;
import br.sistema.config.AppConfig;
import br.sistema.config.DatabaseConfig;
import br.sistema.domain.model.auditoria.LogAuditoria;
import br.sistema.domain.model.backup.BackupRegras;
import br.sistema.application.port.backup.BackupException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public class BackupService {

    private static final Logger log = LoggerFactory.getLogger(BackupService.class);

    public static final String ENTIDADE_BACKUP = "BACKUP";

    private final LocalBackupPort localBackupPort;
    private final BackupExternoPort backupExternoPort;
    private final DatabaseConfig databaseConfig;
    private final AppConfig appConfig;
    private final AuditoriaService auditoriaService;
    private final AuthorizationService authorizationService;

    public BackupService(
            LocalBackupPort localBackupPort,
            BackupExternoPort backupExternoPort,
            DatabaseConfig databaseConfig,
            AppConfig appConfig,
            AuditoriaService auditoriaService,
            AuthorizationService authorizationService
    ) {
        this.localBackupPort = localBackupPort;
        this.backupExternoPort = backupExternoPort;
        this.databaseConfig = databaseConfig;
        this.appConfig = appConfig;
        this.auditoriaService = auditoriaService;
        this.authorizationService = authorizationService;
    }

    public ResultadoBackup executarBackupManual(SessionContext session) {
        authorizationService.require(Permissao.CONFIGURAR_SISTEMA);
        return executarBackupInterno(Optional.of(session), AuditoriaService.ACAO_BACKUP_MANUAL);
    }

    public ResultadoBackup executarBackupAutomatico() {
        return executarBackupInterno(Optional.empty(), AuditoriaService.ACAO_BACKUP_AUTOMATICO);
    }

    private ResultadoBackup executarBackupInterno(Optional<SessionContext> session, String acaoAuditoria) {
        if (appConfig.backupDryRun()) {
            log.info("Backup dry-run: pg_dump não executado");
            return new ResultadoBackup(resolverDiretorioBackup(), true, "dry-run");
        }
        Path dir = resolverDiretorioBackup();
        BackupRegras.validarDiretorio(dir);
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            registrarFalha(session, "criar diretório: " + e.getMessage());
            throw new BackupException("Não foi possível criar pasta de backup", e);
        }

        Path dumpFile = null;
        Path snapshot = null;
        try {
            dumpFile = localBackupPort.executarDump(databaseConfig, appConfig.backupPgDumpPath());
            try {
                snapshot = criarSnapshotProperties();
            } catch (IOException snapEx) {
                snapshot = null;
                log.debug("Snapshot de properties omitido: {}", snapEx.getMessage());
            }
            String nome = BackupRegras.nomeArquivoBackup(appConfig.appVersion(), Instant.now());
            Path zip = dir.resolve(nome);
            localBackupPort.empacotarZip(zip, dumpFile, snapshot);
            aplicarRetencao(dir, appConfig.backupRetentionCount());
            enviarExternoSeConfigurado(zip);
            registrarSucesso(session, acaoAuditoria, zip);
            return new ResultadoBackup(zip, true, null);
        } catch (RuntimeException e) {
            registrarFalha(session, e.getMessage());
            throw e;
        } finally {
            if (dumpFile != null) {
                try {
                    Files.deleteIfExists(dumpFile);
                } catch (IOException ignored) {
                    log.debug("Falha ao remover dump temporário");
                }
            }
            if (snapshot != null) {
                try {
                    Files.deleteIfExists(snapshot);
                } catch (IOException ignored) {
                    log.debug("Falha ao remover snapshot temporário");
                }
            }
        }
    }

    private void enviarExternoSeConfigurado(Path zip) {
        if ("none".equalsIgnoreCase(appConfig.backupExternoMode())) {
            return;
        }
        try {
            backupExternoPort.enviar(zip);
        } catch (RuntimeException e) {
            auditoriaService.registrarBackupFalha(
                    Optional.empty(),
                    "externo: " + truncar(e.getMessage(), 400));
            log.warn("Backup externo falhou (arquivo local mantido): {}", e.getMessage());
        }
    }

    public List<Path> listarArquivos(Path dir) {
        BackupRegras.validarDiretorio(dir);
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".zip"))
                    .sorted(Comparator.comparing(Path::getFileName).reversed())
                    .toList();
        } catch (IOException e) {
            throw new BackupException("Falha ao listar backups: " + e.getMessage(), e);
        }
    }

    public void aplicarRetencao(Path dir, int manter) {
        BackupRegras.validarRetencao(manter);
        List<Path> arquivos = listarArquivos(dir);
        for (int i = manter; i < arquivos.size(); i++) {
            try {
                Files.deleteIfExists(arquivos.get(i));
                log.info("Backup antigo removido: {}", arquivos.get(i).getFileName());
            } catch (IOException e) {
                log.warn("Não foi possível remover backup antigo {}: {}", arquivos.get(i), e.getMessage());
            }
        }
    }

    public Path resolverDiretorioBackup() {
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.isBlank()) {
            return Path.of(appData, "Sistema", "backups");
        }
        return Path.of(System.getProperty("user.home"), ".sistema", "backups");
    }

    private Path criarSnapshotProperties() throws IOException {
        Path temp = Files.createTempFile("sistema-props-", ".properties");
        var resource = getClass().getClassLoader().getResourceAsStream("application.properties");
        if (resource != null) {
            String content = new String(resource.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            content = content.replaceAll("(?m)^db\\.password=.*$", "db.password=***");
            Files.writeString(temp, content);
        }
        return temp;
    }

    private void registrarSucesso(Optional<SessionContext> session, String acao, Path zip) {
        Optional<Long> usuarioId = session.map(SessionContext::usuarioId);
        auditoriaService.registrarBackup(
                usuarioId,
                acao,
                zip.getFileName().toString(),
                AuditoriaService.RESULTADO_SUCESSO);
    }

    private void registrarFalha(Optional<SessionContext> session, String detalhes) {
        auditoriaService.registrarBackupFalha(session.map(SessionContext::usuarioId), truncar(detalhes, 500));
    }

    private static String truncar(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    public record ResultadoBackup(Path arquivo, boolean sucesso, String mensagem) {
    }
}
