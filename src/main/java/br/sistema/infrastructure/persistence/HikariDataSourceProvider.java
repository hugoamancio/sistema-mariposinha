package br.sistema.infrastructure.persistence;

import br.sistema.config.DatabaseConfig;
import br.sistema.infrastructure.persistence.port.DataSourceProvider;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

/**
 * HikariCP-backed {@link DataSourceProvider} with lazy initialization and graceful shutdown.
 */
public final class HikariDataSourceProvider implements DataSourceProvider {

    private static final Logger log = LoggerFactory.getLogger(HikariDataSourceProvider.class);

    private final DatabaseConfig config;
    private volatile HikariDataSource dataSource;
    private volatile boolean shutdown;

    public HikariDataSourceProvider(DatabaseConfig config) {
        this.config = config;
    }

    @Override
    public DataSource getDataSource() {
        if (shutdown) {
            throw new IllegalStateException("DataSourceProvider has been shut down");
        }
        if (dataSource == null) {
            synchronized (this) {
                if (dataSource == null) {
                    dataSource = createDataSource();
                }
            }
        }
        return dataSource;
    }

    @Override
    public boolean isHealthy() {
        if (shutdown || dataSource == null) {
            return false;
        }
        try (var connection = dataSource.getConnection()) {
            return connection.isValid(2);
        } catch (SQLException e) {
            log.warn("Database health check failed: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public void shutdown() {
        if (shutdown) {
            return;
        }
        synchronized (this) {
            if (shutdown) {
                return;
            }
            shutdown = true;
            if (dataSource != null) {
                dataSource.close();
            }
        }
    }

    private HikariDataSource createDataSource() {
        ensureSqliteDirectory(config.jdbcUrl());
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(config.jdbcUrl());
        hikariConfig.setUsername(config.username());
        hikariConfig.setPassword(config.password());
        hikariConfig.setMaximumPoolSize(config.maximumPoolSize());
        hikariConfig.setConnectionTimeout(config.connectionTimeoutMs());
        hikariConfig.setPoolName("SistemaPool");
        hikariConfig.setAutoCommit(false);
        hikariConfig.setInitializationFailTimeout(-1);
        return new HikariDataSource(hikariConfig);
    }

    /**
     * Cria a pasta que conterá o arquivo SQLite, se ainda não existir. O driver
     * cria o arquivo do banco automaticamente, mas não os diretórios pais.
     */
    private static void ensureSqliteDirectory(String jdbcUrl) {
        if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:sqlite:")) {
            return;
        }
        String remainder = jdbcUrl.substring("jdbc:sqlite:".length());
        int queryIndex = remainder.indexOf('?');
        String filePath = (queryIndex >= 0 ? remainder.substring(0, queryIndex) : remainder).trim();
        if (filePath.isEmpty() || ":memory:".equals(filePath)) {
            return;
        }
        Path parent = Path.of(filePath).toAbsolutePath().getParent();
        if (parent == null) {
            return;
        }
        try {
            Files.createDirectories(parent);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Não foi possível criar a pasta do banco SQLite: " + parent, e);
        }
    }

    String jdbcUrl() {
        return config.jdbcUrl();
    }
}
