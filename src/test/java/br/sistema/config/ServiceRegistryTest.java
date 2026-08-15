package br.sistema.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ServiceRegistryTest {

    @Test
    void createRegistryLoadsConfig() {
        ServiceRegistry registry = ServiceRegistry.create();

        assertNotNull(registry.getConfig());
        assertNotNull(registry.getDataSourceProvider());
        assertNotNull(registry.getHealthCheck());
        assertDoesNotThrow(registry::shutdown);
    }
}
