package br.sistema.infrastructure.persistence.flyway;

import br.sistema.config.ConfigLoader;
import br.sistema.infrastructure.persistence.HikariDataSourceProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration test requires {@code SISTEMA_IT_DB=true} and local PostgreSQL with database {@code sistema}.
 */
class FlywayMigrationTest {

    @Test
    @EnabledIfEnvironmentVariable(named = "SISTEMA_IT_DB", matches = "true")
    void appliesV1MigrationOnEmptyDatabase() throws Exception {
        var config = ConfigLoader.load();
        var provider = new HikariDataSourceProvider(config.database());
        try {
            new FlywayMigrator(provider.getDataSource()).migrate();

            try (Connection connection = provider.getDataSource().getConnection();
                 Statement statement = connection.createStatement()) {

                for (String table : new String[] {"produto", "venda", "usuario"}) {
                    ResultSet tables = statement.executeQuery(
                            "SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = '"
                                    + table + "'"
                    );
                    assertTrue(tables.next(), "Table missing: " + table);
                }

                ResultSet history = statement.executeQuery(
                        "SELECT version FROM flyway_schema_history WHERE version = '1'"
                );
                assertTrue(history.next(), "Flyway V1 not recorded");
            }
        } finally {
            provider.shutdown();
        }
    }
}
