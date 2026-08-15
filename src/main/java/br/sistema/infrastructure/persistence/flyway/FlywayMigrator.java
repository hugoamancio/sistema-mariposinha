package br.sistema.infrastructure.persistence.flyway;

import br.sistema.infrastructure.persistence.PersistenceBootstrapException;
import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;

/**
 * Applies Flyway SQL migrations from {@code classpath:db/migration}.
 */
public final class FlywayMigrator {

    private static final Logger log = LoggerFactory.getLogger(FlywayMigrator.class);

    private final DataSource dataSource;

    public FlywayMigrator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public int migrate() {
        try {
            Flyway flyway = Flyway.configure()
                    .dataSource(dataSource)
                    .locations("classpath:db/migration")
                    .baselineOnMigrate(false)
                    .validateOnMigrate(true)
                    .load();
            var result = flyway.migrate();
            int applied = result.migrationsExecuted;
            log.info("Flyway applied {} migration(s)", applied);
            return applied;
        } catch (RuntimeException e) {
            throw new PersistenceBootstrapException("Flyway migration failed: " + e.getMessage(), e);
        }
    }
}
