package br.sistema.infrastructure.backup;

import br.sistema.application.port.backup.BackupExternoPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class LoggingBackupExternoAdapter implements BackupExternoPort {

    private static final Logger log = LoggerFactory.getLogger(LoggingBackupExternoAdapter.class);

    @Override
    public void enviar(Path arquivoZip) {
        try {
            long size = Files.size(arquivoZip);
            log.info("Backup externo (stub): arquivo={}, bytes={}", arquivoZip.getFileName(), size);
        } catch (IOException e) {
            throw new BackupExternoException("Falha ao ler tamanho do backup", e);
        }
    }
}
