package br.sistema.infrastructure.persistence;

import br.sistema.infrastructure.persistence.port.DataSourceProvider;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Executes a simple JDBC health probe against the configured data source.
 */
public final class ConnectionHealthCheck {

    private static final Pattern JDBC_HOST_PATTERN =
            Pattern.compile("jdbc:postgresql://([^/?]+)");

    private final DataSourceProvider dataSourceProvider;

    public ConnectionHealthCheck(DataSourceProvider dataSourceProvider) {
        this.dataSourceProvider = dataSourceProvider;
    }

    public HealthResult check() {
        long start = System.currentTimeMillis();
        try (Connection connection = dataSourceProvider.getDataSource().getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT 1")) {
            if (!resultSet.next()) {
                return new HealthResult(false, "Database query returned no rows", elapsed(start));
            }
            return new HealthResult(true, "Database connection OK", elapsed(start));
        } catch (SQLException e) {
            String host = extractHost(dataSourceProvider);
            return new HealthResult(
                    false,
                    "Cannot reach database at " + host + ": " + e.getMessage(),
                    elapsed(start));
        }
    }

    private static long elapsed(long start) {
        return System.currentTimeMillis() - start;
    }

    private static String extractHost(DataSourceProvider provider) {
        if (provider instanceof HikariDataSourceProvider hikariProvider) {
            Matcher matcher = JDBC_HOST_PATTERN.matcher(hikariProvider.jdbcUrl());
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return "unknown host";
    }

    public record HealthResult(boolean ok, String message, long latencyMs) {
    }
}
