package br.sistema.infrastructure.persistence.port;

import javax.sql.DataSource;

/**
 * Singleton connection abstraction for the application lifecycle.
 */
public interface DataSourceProvider {

    DataSource getDataSource();

    boolean isHealthy();

    void shutdown();
}
