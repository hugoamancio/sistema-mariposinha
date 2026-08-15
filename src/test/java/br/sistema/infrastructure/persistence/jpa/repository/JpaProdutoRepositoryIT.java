package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.config.ConfigLoader;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.infrastructure.persistence.HikariDataSourceProvider;
import br.sistema.infrastructure.persistence.flyway.FlywayMigrator;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaProperties;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration test requires {@code SISTEMA_IT_DB=true} and migrated PostgreSQL database.
 */
class JpaProdutoRepositoryIT {

    @Test
    @EnabledIfEnvironmentVariable(named = "SISTEMA_IT_DB", matches = "true")
    void savesAndFindsByCodigo() {
        var config = ConfigLoader.load();
        var provider = new HikariDataSourceProvider(config.database());
        try {
            new FlywayMigrator(provider.getDataSource()).migrate();
            var emfProvider = new EntityManagerFactoryProvider(provider.getDataSource(), JpaProperties.load());
            var unitOfWork = new JpaUnitOfWork(emfProvider);
            var repository = new JpaProdutoRepository(emfProvider, unitOfWork);

            String codigo = "REPO-" + System.nanoTime();
            Produto saved = repository.save(new Produto(
                    null,
                    "Repo Test",
                    codigo,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    3,
                    BigDecimal.ZERO,
                    new BigDecimal("9.99"),
                    Optional.empty(),
                    Optional.empty(),
                    StatusProduto.ATIVO,
                    Optional.empty(),
                    Optional.empty(),
                    Instant.now(),
                    Instant.now()
            ));

            assertTrue(saved.id() != null);
            Optional<Produto> found = repository.findByCodigo(codigo);
            assertTrue(found.isPresent());
            assertEquals("Repo Test", found.get().nome());

            assertTrue(repository.pesquisar("Repo").stream().anyMatch(p -> codigo.equals(p.codigo())));

            String otherCodigo = "REPO2-" + System.nanoTime();
            repository.save(new Produto(
                    null,
                    "Other",
                    otherCodigo,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    1,
                    BigDecimal.ZERO,
                    BigDecimal.ONE,
                    Optional.empty(),
                    Optional.empty(),
                    StatusProduto.ATIVO,
                    Optional.empty(),
                    Optional.empty(),
                    Instant.now(),
                    Instant.now()
            ));
            assertTrue(repository.existsByCodigo(codigo, null));
            assertFalse(repository.existsByCodigo(codigo, saved.id()));

            emfProvider.close();
        } finally {
            provider.shutdown();
        }
    }
}
