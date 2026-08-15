package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.config.ConfigLoader;
import br.sistema.domain.model.estoque.Estoque;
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

class JpaEstoqueRepositoryIT {

    @Test
    @EnabledIfEnvironmentVariable(named = "SISTEMA_IT_DB", matches = "true")
    void savesAndListsAlerts() {
        var config = ConfigLoader.load();
        var provider = new HikariDataSourceProvider(config.database());
        try {
            new FlywayMigrator(provider.getDataSource()).migrate();
            var emfProvider = new EntityManagerFactoryProvider(provider.getDataSource(), JpaProperties.load());
            var unitOfWork = new JpaUnitOfWork(emfProvider);
            var movRepo = new JpaMovimentacaoRepository(emfProvider, unitOfWork);
            var estoqueRepo = new JpaEstoqueRepository(emfProvider, unitOfWork, movRepo);
            var produtoRepo = new JpaProdutoRepository(emfProvider, unitOfWork);

            String codigo = "EST-" + System.nanoTime();
            Produto produto = produtoRepo.save(new Produto(
                    null,
                    "Estoque IT",
                    codigo,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    10,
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

            Estoque saved = estoqueRepo.save(new Estoque(
                    null, produto.id(), 10, 5, Instant.now()));
            assertEquals(10, estoqueRepo.findByProdutoId(produto.id()).orElseThrow().quantidade());

            estoqueRepo.save(new Estoque(saved.id(), produto.id(), 2, 5, Instant.now()));
            assertTrue(estoqueRepo.listarEstoqueBaixo().stream()
                    .anyMatch(r -> r.produtoId() == produto.id()));
            assertFalse(estoqueRepo.listarSemEstoque().stream()
                    .anyMatch(r -> r.produtoId() == produto.id()));

            emfProvider.close();
        } finally {
            provider.shutdown();
        }
    }
}
