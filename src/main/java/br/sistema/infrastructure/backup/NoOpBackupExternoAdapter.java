package br.sistema.infrastructure.backup;

import br.sistema.application.port.backup.BackupExternoPort;

import java.nio.file.Path;

public final class NoOpBackupExternoAdapter implements BackupExternoPort {

    @Override
    public void enviar(Path arquivoZip) {
        // modo none — sem envio externo
    }
}
