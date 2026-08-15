package br.sistema.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigLoaderTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void clearOverrideProperty() {
        System.clearProperty("sistema.config.override");
    }

    @Test
    void loadsDefaultsFromClasspath() {
        AppConfig config = ConfigLoader.load();

        assertEquals("Sistema", config.appName());
        assertEquals("dev", config.environment());
        assertEquals("jdbc:sqlite:data/sistema.db?foreign_keys=on&busy_timeout=5000&journal_mode=WAL&date_class=text",
                config.database().jdbcUrl());
        assertEquals("sistema", config.database().username());
    }

    @Test
    void failsOnMissingJdbcUrl() throws IOException {
        Path override = tempDir.resolve("application-local.properties");
        Files.writeString(override, """
                db.jdbcUrl=
                db.username=sistema
                """);

        System.setProperty("sistema.config.override", override.toString());

        ConfigException exception = assertThrows(ConfigException.class, ConfigLoader::load);
        assertTrue(exception.getMessage().contains("db.jdbcUrl"));
    }
}
