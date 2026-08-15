package br.sistema.infrastructure.persistence.jpa;

import br.sistema.config.DatabaseConfig;
import br.sistema.infrastructure.persistence.HikariDataSourceProvider;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Full transaction rollback/commit is covered by gated integration tests.
 */
class JpaUnitOfWorkTest {

    @Test
    void constructsWithEmfProvider() {
        var config = new DatabaseConfig(
                "jdbc:postgresql://127.0.0.1:1/nonexistent",
                "sistema",
                "",
                2,
                5_000L
        );
        var dsProvider = new HikariDataSourceProvider(config);
        try {
            var emfProvider = new EntityManagerFactoryProvider(dsProvider.getDataSource(), JpaProperties.load());
            JpaUnitOfWork unitOfWork = new JpaUnitOfWork(emfProvider);
            assertNotNull(unitOfWork);
        } finally {
            dsProvider.shutdown();
        }
    }
}
