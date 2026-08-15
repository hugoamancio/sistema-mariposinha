package br.sistema.application.port.backup;

import java.nio.file.Path;

public interface BackupExternoPort {

    void enviar(Path arquivoZip);
}
