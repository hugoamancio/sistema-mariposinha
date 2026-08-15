package br.sistema.infrastructure.persistence.jpa;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JPA property loading tests. Integration test requires {@code SISTEMA_IT_DB=true} and local PostgreSQL.
 */
class EntityManagerFactoryProviderTest {

    @Test
    void loadsJpaPropertiesFromClasspath() {
        JpaProperties props = JpaProperties.load();

        assertEquals("org.hibernate.community.dialect.SQLiteDialect", props.dialect());
        assertFalse(props.showSql());
        assertEquals("none", props.hbm2ddl());
    }

    @Test
    void rejectsNonValidateHbm2ddl() {
        Properties properties = new Properties();
        properties.setProperty("jpa.dialect", "org.hibernate.dialect.PostgreSQLDialect");
        properties.setProperty("jpa.showSql", "false");
        properties.setProperty("jpa.hbm2ddl", "update");

        assertThrows(
                br.sistema.infrastructure.persistence.PersistenceBootstrapException.class,
                () -> JpaProperties.from(properties)
        );
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "SISTEMA_IT_DB", matches = "true")
    void createsEntityManagerFactoryAfterMigration() {
        var config = br.sistema.config.ConfigLoader.load();
        var dataSourceProvider = new br.sistema.infrastructure.persistence.HikariDataSourceProvider(config.database());
        try {
            var migrator = new br.sistema.infrastructure.persistence.flyway.FlywayMigrator(
                    dataSourceProvider.getDataSource()
            );
            migrator.migrate();

            var emfProvider = new EntityManagerFactoryProvider(
                    dataSourceProvider.getDataSource(),
                    JpaProperties.load()
            );
            var emf = emfProvider.getEntityManagerFactory();
            assertTrue(emf.isOpen());
            emfProvider.close();
        } finally {
            dataSourceProvider.shutdown();
        }
    }
}
