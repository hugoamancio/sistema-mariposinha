package br.sistema.infrastructure.backup;

import br.sistema.application.service.BackupService;
import br.sistema.domain.model.backup.BackupRegras;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class BackupScheduler {

    private static final Logger log = LoggerFactory.getLogger(BackupScheduler.class);

    private final BackupService backupService;
    private final boolean enabled;
    private final int hour;
    private final AtomicBoolean started = new AtomicBoolean(false);
    private ScheduledExecutorService executor;

    public BackupScheduler(BackupService backupService, boolean enabled, int hour) {
        this.backupService = backupService;
        this.enabled = enabled;
        BackupRegras.validarHoraAgendada(hour);
        this.hour = hour;
    }

    public void start() {
        if (!enabled || !started.compareAndSet(false, true)) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "sistema-backup-scheduler");
            t.setDaemon(true);
            return t;
        });
        long initialDelayMs = millisUntilNextRun(hour);
        long periodMs = Duration.ofDays(1).toMillis();
        executor.scheduleAtFixedRate(this::runSafe, initialDelayMs, periodMs, TimeUnit.MILLISECONDS);
        log.info("Backup automático agendado: próxima execução em {} ms (hora local {})",
                initialDelayMs, hour);
    }

    public void shutdown() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        started.set(false);
    }

    private void runSafe() {
        try {
            backupService.executarBackupAutomatico();
        } catch (RuntimeException e) {
            log.error("Backup automático falhou: {}", e.getMessage());
        }
    }

    static long millisUntilNextRun(int hour) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDateTime now = LocalDateTime.now(zone);
        LocalDateTime next = now.withHour(hour).withMinute(0).withSecond(0).withNano(0);
        if (!next.isAfter(now)) {
            next = next.plusDays(1);
        }
        return Duration.between(now, next).toMillis();
    }
}
