package br.sistema.infrastructure.backup;

import br.sistema.application.port.backup.BackupException;
import br.sistema.application.port.backup.LocalBackupPort;
import br.sistema.config.DatabaseConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class PgDumpLocalBackupAdapter implements LocalBackupPort {

    private static final Logger log = LoggerFactory.getLogger(PgDumpLocalBackupAdapter.class);
    private static final Pattern JDBC_PG =
            Pattern.compile("jdbc:postgresql://([^:/]+)(?::(\\d+))?/([^?]+)");

    @Override
    public Path executarDump(DatabaseConfig db, String pgDumpPath) {
        JdbcTarget target = parseJdbcUrl(db.jdbcUrl());
        Path dumpFile;
        try {
            dumpFile = Files.createTempFile("sistema-dump-", ".custom");
        } catch (IOException e) {
            throw new BackupException("Não foi possível criar arquivo temporário de dump", e);
        }

        List<String> command = List.of(
                pgDumpPath,
                "-Fc",
                "-h", target.host(),
                "-p", String.valueOf(target.port()),
                "-U", db.username(),
                "-f", dumpFile.toAbsolutePath().toString(),
                "--no-owner",
                target.database()
        );

        ProcessBuilder builder = new ProcessBuilder(command);
        builder.redirectErrorStream(true);
        if (db.password() != null && !db.password().isBlank()) {
            builder.environment().put("PGPASSWORD", db.password());
        }

        try {
            Process process = builder.start();
            String output = readProcessOutput(process);
            int exit = process.waitFor();
            if (exit != 0) {
                safeDelete(dumpFile);
                throw new BackupException("pg_dump falhou (código " + exit + "): " + sanitize(output));
            }
            log.info("pg_dump concluído para banco {}", target.database());
            return dumpFile;
        } catch (IOException e) {
            safeDelete(dumpFile);
            throw new BackupException("Falha ao executar pg_dump: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            safeDelete(dumpFile);
            throw new BackupException("pg_dump interrompido", e);
        }
    }

    private static void safeDelete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // best effort cleanup
        }
    }

    @Override
    public void empacotarZip(Path destinoZip, Path dumpFile, Path propertiesSnapshot) {
        criarZip(destinoZip, dumpFile, propertiesSnapshot);
    }

    private static void criarZip(Path destinoZip, Path dumpFile, Path propertiesSnapshot) {
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(destinoZip))) {
            addFileToZip(zos, "dump.custom", dumpFile);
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

    static JdbcTarget parseJdbcUrl(String jdbcUrl) {
        Matcher matcher = JDBC_PG.matcher(jdbcUrl);
        if (!matcher.find()) {
            throw new BackupException("URL JDBC PostgreSQL inválida para backup");
        }
        String host = matcher.group(1);
        int port = matcher.group(2) != null ? Integer.parseInt(matcher.group(2)) : 5432;
        String database = matcher.group(3);
        return new JdbcTarget(host, port, database);
    }

    private static String readProcessOutput(Process process) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (var reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString().trim();
    }

    private static String sanitize(String text) {
        if (text == null || text.isBlank()) {
            return "(sem saída)";
        }
        String redacted = text.replaceAll("(?i)password=\\S+", "password=***");
        return redacted.length() > 500 ? redacted.substring(0, 500) + "…" : redacted;
    }

    record JdbcTarget(String host, int port, String database) {
    }
}
