package br.sistema.infrastructure.persistence.jpa;

import br.sistema.infrastructure.persistence.PersistenceBootstrapException;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

/**
 * Lazily creates and shuts down the Hibernate {@link EntityManagerFactory}.
 */
public final class EntityManagerFactoryProvider {

    private static final Logger log = LoggerFactory.getLogger(EntityManagerFactoryProvider.class);

    private final DataSource dataSource;
    private final JpaProperties jpaProperties;
    private volatile EntityManagerFactory entityManagerFactory;
    private volatile boolean closed;

    public EntityManagerFactoryProvider(DataSource dataSource, JpaProperties jpaProperties) {
        this.dataSource = dataSource;
        this.jpaProperties = jpaProperties;
    }

    public EntityManagerFactory getEntityManagerFactory() {
        if (closed) {
            throw new IllegalStateException("EntityManagerFactoryProvider has been closed");
        }
        if (entityManagerFactory == null) {
            synchronized (this) {
                if (entityManagerFactory == null) {
                    entityManagerFactory = createEntityManagerFactory();
                }
            }
        }
        return entityManagerFactory;
    }

    public void close() {
        if (closed) {
            return;
        }
        synchronized (this) {
            if (closed) {
                return;
            }
            closed = true;
            if (entityManagerFactory != null && entityManagerFactory.isOpen()) {
                entityManagerFactory.close();
                log.info("EntityManagerFactory closed");
            }
        }
    }

    private EntityManagerFactory createEntityManagerFactory() {
        try {
            Map<String, Object> settings = new HashMap<>();
            settings.put(AvailableSettings.JAKARTA_NON_JTA_DATASOURCE, dataSource);
            settings.put(AvailableSettings.DIALECT, jpaProperties.dialect());
            settings.put(AvailableSettings.HBM2DDL_AUTO, jpaProperties.hbm2ddl());
            settings.put(AvailableSettings.SHOW_SQL, jpaProperties.showSql());
            settings.put(AvailableSettings.JDBC_TIME_ZONE, "UTC");

            StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                    .applySettings(settings)
                    .build();

            MetadataSources metadataSources = new MetadataSources(registry);
            for (Class<?> entityClass : JpaEntities.all()) {
                metadataSources.addAnnotatedClass(entityClass);
            }
            var metadata = metadataSources.getMetadataBuilder().build();

            return metadata.getSessionFactoryBuilder().build();
        } catch (RuntimeException e) {
            throw new PersistenceBootstrapException("Failed to create EntityManagerFactory: " + e.getMessage(), e);
        }
    }
}
