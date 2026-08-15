package br.sistema.application.port.backup;

import br.sistema.config.DatabaseConfig;

import java.nio.file.Path;

public interface LocalBackupPort {

    Path executarDump(DatabaseConfig db, String pgDumpPath);

    void empacotarZip(Path destinoZip, Path dumpFile, Path propertiesSnapshot);
}
