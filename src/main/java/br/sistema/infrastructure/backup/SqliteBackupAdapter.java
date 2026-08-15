package br.sistema.infrastructure.backup;

import br.sistema.application.port.backup.BackupException;
import br.sistema.application.port.backup.LocalBackupPort;
import br.sistema.config.DatabaseConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Backup local para bancos SQLite em arquivo.
 *
 * <p>Gera uma cópia consistente do banco usando {@code VACUUM INTO}, que produz
 * um único arquivo {@code .db} limpo (sem WAL pendente), e o empacota em um ZIP.
 */
public final class SqliteBackupAdapter implements LocalBackupPort {

    private static final Logger log = LoggerFactory.getLogger(SqliteBackupAdapter.class);

    @Override
    public Path executarDump(DatabaseConfig db, String pgDumpPathIgnorado) {
        String jdbcUrl = db.jdbcUrl();
        if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:sqlite:")) {
            throw new BackupException("URL JDBC SQLite inválida para backup: " + jdbcUrl);
        }

        Path dumpFile;
        try {
            dumpFile = Files.createTempFile("sistema-backup-", ".db");
            // VACUUM INTO exige que o arquivo de destino não exista ainda.
            Files.deleteIfExists(dumpFile);
        } catch (IOException e) {
            throw new BackupException("Não foi possível preparar arquivo temporário de backup", e);
        }

        String destino = dumpFile.toAbsolutePath().toString()
                .replace('\\', '/')
                .replace("'", "''");

        try (Connection connection = DriverManager.getConnection(jdbcUrl);
             Statement statement = connection.createStatement()) {
            statement.execute("VACUUM INTO '" + destino + "'");
            log.info("Backup SQLite gerado ({} bytes)", Files.size(dumpFile));
            return dumpFile;
        } catch (SQLException | IOException e) {
            safeDelete(dumpFile);
            throw new BackupException("Falha ao gerar cópia do banco SQLite: " + e.getMessage(), e);
        }
    }

    @Override
    public void empacotarZip(Path destinoZip, Path dumpFile, Path propertiesSnapshot) {
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(destinoZip))) {
            addFileToZip(zos, "sistema.db", dumpFile);
            if (propertiesSnapshot != null && Files.isRegularFile(propertiesSnapshot)) {
                addFileToZip(zos, "application.properties.snapshot", propertiesSnapshot);
            }
        } catch (IOException e) {
            throw new BackupException("Falha ao compactar backup: " + e.getMessage(), e);
        }
    }

    private static void addFileToZip(ZipOutputStream zos, String entryName, Path file) throws IOException {
        zos.putNextEntry(new ZipEntry(entryName));
        Files.copy(file, zos);
        zos.closeEntry();
    }

    private static void safeDelete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // best effort cleanup
        }
    }
}
