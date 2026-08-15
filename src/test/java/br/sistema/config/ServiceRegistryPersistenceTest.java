package br.sistema.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ServiceRegistryPersistenceTest {

    @Test
    void wiresPersistenceWithoutMigrateOnStartup() {
        ServiceRegistry registry = ServiceRegistry.create();

        assertNotNull(registry.getProdutoRepository());
        assertNotNull(registry.getProdutoService());
        assertNotNull(registry.getEstoqueService());
        assertNotNull(registry.getVendaService());
        assertNotNull(registry.getNotaFiscalService());
        assertNotNull(registry.getEtiquetaService());
        assertNotNull(registry.getUnitOfWork());
        assertNotNull(registry.getEntityManagerFactoryProvider());
        assertDoesNotThrow(registry::shutdown);
    }
}
