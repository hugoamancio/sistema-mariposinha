package br.sistema.infrastructure.persistence.jpa;

import br.sistema.config.ConfigLoader;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.infrastructure.persistence.HikariDataSourceProvider;
import br.sistema.infrastructure.persistence.flyway.FlywayMigrator;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.ProdutoMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Integration test requires {@code SISTEMA_IT_DB=true} and migrated PostgreSQL database.
 */
class CatalogEntityMappingIT {

    @Test
    @EnabledIfEnvironmentVariable(named = "SISTEMA_IT_DB", matches = "true")
    void persistsAndFindsProdutoEntity() {
        var config = ConfigLoader.load();
        var provider = new HikariDataSourceProvider(config.database());
        try {
            new FlywayMigrator(provider.getDataSource()).migrate();
            var emfProvider = new EntityManagerFactoryProvider(provider.getDataSource(), JpaProperties.load());
            var emf = emfProvider.getEntityManagerFactory();
            EntityManager em = emf.createEntityManager();
            try {
                em.getTransaction().begin();
                Produto domain = new Produto(
                        null,
                        "IT Produto",
                        "IT-" + System.nanoTime(),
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
                );
                ProdutoEntity entity = ProdutoMapper.toEntity(domain);
                em.persist(entity);
                em.flush();
                em.getTransaction().commit();

                ProdutoEntity found = em.find(ProdutoEntity.class, entity.getId());
                assertNotNull(found);
                assertEquals("IT Produto", found.getNome());
            } finally {
                em.close();
                emfProvider.close();
            }
        } finally {
            provider.shutdown();
        }
    }
}
