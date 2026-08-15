package br.sistema.infrastructure.persistence;

import br.sistema.config.DatabaseConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pool lifecycle tests. Integration test requires {@code SISTEMA_IT_DB=true} and local PostgreSQL.
 */
class HikariDataSourceProviderTest {

    private static DatabaseConfig testConfig() {
        return new DatabaseConfig(
                "jdbc:postgresql://127.0.0.1:1/nonexistent",
                "sistema",
                "",
                5,
                5_000L
        );
    }

    @Test
    void buildsPoolWithConfigValues() {
        HikariDataSourceProvider provider = new HikariDataSourceProvider(testConfig());
        HikariDataSource dataSource = (HikariDataSource) provider.getDataSource();

        assertNotNull(dataSource);
        assertEquals("SistemaPool", dataSource.getPoolName());
        assertEquals(5, dataSource.getMaximumPoolSize());

        provider.shutdown();
    }

    @Test
    void shutdownPreventsReuse() {
        HikariDataSourceProvider provider = new HikariDataSourceProvider(testConfig());
        provider.getDataSource();
        provider.shutdown();

        assertThrows(IllegalStateException.class, provider::getDataSource);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "SISTEMA_IT_DB", matches = "true")
    void connectsWhenDatabaseAvailable() {
        DatabaseConfig config = new DatabaseConfig(
                "jdbc:postgresql://localhost:5432/sistema",
                "sistema",
                "",
                2,
                5_000L
        );
        HikariDataSourceProvider provider = new HikariDataSourceProvider(config);
        try {
            assertTrue(provider.isHealthy());
        } finally {
            provider.shutdown();
        }
    }
}
