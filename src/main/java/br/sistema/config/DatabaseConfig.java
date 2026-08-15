package br.sistema.config;

import br.sistema.utils.Preconditions;

/**
 * Immutable database connection settings.
 */
public record DatabaseConfig(
        String jdbcUrl,
        String username,
        String password,
        int maximumPoolSize,
        long connectionTimeoutMs
) {
    public DatabaseConfig {
        Preconditions.checkArgument(
                jdbcUrl != null && jdbcUrl.startsWith("jdbc:sqlite:"),
                "db.jdbcUrl",
                "db.jdbcUrl must start with jdbc:sqlite:");
        Preconditions.checkArgument(
                maximumPoolSize >= 1 && maximumPoolSize <= 50,
                "db.pool.maxSize",
                "db.pool.maxSize must be between 1 and 50");
        // username/password são mantidos por compatibilidade; o SQLite (arquivo
        // local) não usa autenticação de servidor, então podem ficar em branco.
    }
}
