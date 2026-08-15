package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.config.ConfigLoader;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.domain.model.venda.Venda;
import br.sistema.infrastructure.persistence.HikariDataSourceProvider;
import br.sistema.infrastructure.persistence.flyway.FlywayMigrator;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaProperties;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration test requires {@code SISTEMA_IT_DB=true} and migrated PostgreSQL database.
 */
class JpaVendaRepositoryIT {

    private static final long SEED_ADMIN_ID = 1L;

    @Test
    @EnabledIfEnvironmentVariable(named = "SISTEMA_IT_DB", matches = "true")
    void openSaleLifecycle() {
        var config = ConfigLoader.load();
        var provider = new HikariDataSourceProvider(config.database());
        try {
            new FlywayMigrator(provider.getDataSource()).migrate();
            var emfProvider = new EntityManagerFactoryProvider(provider.getDataSource(), JpaProperties.load());
            var unitOfWork = new JpaUnitOfWork(emfProvider);
            var repository = new JpaVendaRepository(emfProvider, unitOfWork);

            long numero = repository.proximoNumero();
            Instant now = Instant.now();
            Venda draft = new Venda(
                    null,
                    numero,
                    SEED_ADMIN_ID,
                    StatusVenda.ABERTA,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    now,
                    Optional.empty(),
                    List.of(new ItemVenda(
                            null,
                            null,
                            1L,
                            1,
                            new BigDecimal("10.0000"),
                            BigDecimal.ZERO,
                            new BigDecimal("10.0000")
                    )),
                    List.of()
            );
            Venda saved = repository.save(draft);
            assertTrue(saved.id() != null);
            assertEquals(new BigDecimal("10.0000"), saved.itens().getFirst().totalLinha());

            Optional<Venda> aberta = repository.findAbertaPorUsuario(SEED_ADMIN_ID);
            assertTrue(aberta.isPresent());
            assertEquals(saved.id(), aberta.get().id());

            long next = repository.proximoNumero();
            assertTrue(next > numero);

            repository.cancelarAberta(saved.id());
            assertTrue(repository.findAbertaPorUsuario(SEED_ADMIN_ID).isEmpty());
        } finally {
            provider.shutdown();
        }
    }
}
