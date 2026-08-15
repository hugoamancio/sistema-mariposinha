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
                jdbcUrl != null && jdbcUrl.startsWith("jdbc:postgresql:"),
                "db.jdbcUrl",
                "db.jdbcUrl must start with jdbc:postgresql:");
        Preconditions.checkArgument(
                username != null && !username.isBlank(),
                "db.username",
                "db.username must not be blank");
        Preconditions.checkArgument(
                maximumPoolSize >= 1 && maximumPoolSize <= 50,
                "db.pool.maxSize",
                "db.pool.maxSize must be between 1 and 50");
        if (password == null || password.isBlank()) {
            // allowed for local trust auth during development
        }
    }
}
