package br.sistema.config;

/**
 * Immutable application configuration loaded once at startup.
 */
public record AppConfig(
        String appName,
        String environment,
        DatabaseConfig database,
        String logLevel,
        boolean migrateOnStartup,
        boolean printEnabled,
        boolean printShowDialog,
        int printLabelWidthMm,
        int dashboardRefreshSeconds,
        boolean backupEnabled,
        int backupRetentionCount,
        int backupHour,
        String backupPgDumpPath,
        String backupExternoMode,
        String appVersion,
        boolean backupDryRun
) {
}
