package br.sistema.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Loads and validates configuration from classpath properties and optional local overrides.
 */
public final class ConfigLoader {

    private ConfigLoader() {
    }

    public static AppConfig load() {
        Properties properties = new Properties();
        loadClasspath(properties, "application.properties");

        if (isDevEnvironment()) {
            loadClasspath(properties, "application-dev.properties");
        }

        Path overridePath = resolveOverridePath();
        if (overridePath != null && Files.isRegularFile(overridePath)) {
            loadFile(properties, overridePath);
        }

        validateRequiredKeys(properties);

        String appName = properties.getProperty("app.name", "Sistema");
        String environment = properties.getProperty("app.environment", "prod");
        String logLevel = properties.getProperty("logging.level", "INFO");

        DatabaseConfig database = new DatabaseConfig(
                properties.getProperty("db.jdbcUrl"),
                properties.getProperty("db.username"),
                properties.getProperty("db.password", ""),
                parseInt(properties.getProperty("db.pool.maxSize"), 10),
                parseLong(properties.getProperty("db.pool.connectionTimeoutMs"), 30_000L)
        );

        boolean migrateOnStartup = Boolean.parseBoolean(
                properties.getProperty("app.db.migrateOnStartup", "false"));

        boolean printEnabled = Boolean.parseBoolean(
                System.getProperty("sistema.print.enabled",
                        properties.getProperty("sistema.print.enabled", "true")));
        boolean printShowDialog = Boolean.parseBoolean(
                properties.getProperty("sistema.print.showDialog", "true"));
        int printLabelWidthMm = parseInt(properties.getProperty("sistema.print.label.widthMm"), 58);
        int dashboardRefreshSeconds = parseInt(
                properties.getProperty("sistema.dashboard.refreshSeconds"), 30);

        boolean backupEnabled = Boolean.parseBoolean(
                properties.getProperty("sistema.backup.enabled", "true"));
        int backupRetentionCount = parseInt(
                properties.getProperty("sistema.backup.retentionDays"), 7);
        int backupHour = parseInt(properties.getProperty("sistema.backup.hour"), 2);
        String backupPgDumpPath = properties.getProperty("sistema.backup.pgDumpPath", "pg_dump");
        String backupExternoMode = properties.getProperty("sistema.backup.externo", "none");
        boolean backupDryRun = Boolean.parseBoolean(
                System.getProperty("sistema.backup.dryRun",
                        properties.getProperty("sistema.backup.dryRun", "false")));
        String appVersion = loadAppVersion(properties);

        return new AppConfig(
                appName, environment, database, logLevel, migrateOnStartup,
                printEnabled, printShowDialog, printLabelWidthMm, dashboardRefreshSeconds,
                backupEnabled, backupRetentionCount, backupHour, backupPgDumpPath,
                backupExternoMode, appVersion, backupDryRun);
    }

    private static String loadAppVersion(Properties properties) {
        String fromProps = properties.getProperty("app.version");
        if (fromProps != null && !fromProps.isBlank()) {
            return fromProps.trim();
        }
        Properties version = new Properties();
        try (InputStream input = ConfigLoader.class.getClassLoader().getResourceAsStream("version.properties")) {
            if (input != null) {
                version.load(input);
                String v = version.getProperty("app.version");
                if (v != null && !v.isBlank() && !v.contains("${")) {
                    return v.trim();
                }
            }
        } catch (IOException e) {
            // fallback below
        }
        return "dev";
    }

    private static boolean isDevEnvironment() {
        String systemEnv = System.getProperty("sistema.env");
        if (systemEnv != null && systemEnv.equalsIgnoreCase("dev")) {
            return true;
        }
        String envVar = System.getenv("SISTEMA_ENV");
        return envVar != null && envVar.equalsIgnoreCase("dev");
    }

    private static Path resolveOverridePath() {
        String overrideProperty = System.getProperty("sistema.config.override");
        if (overrideProperty != null && !overrideProperty.isBlank()) {
            return Path.of(overrideProperty);
        }

        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.isBlank()) {
            return Path.of(appData, "Sistema", "application-local.properties");
        }
        return null;
    }

    private static void loadClasspath(Properties properties, String resourceName) {
        try (InputStream input = ConfigLoader.class.getClassLoader().getResourceAsStream(resourceName)) {
            if (input == null) {
                if ("application.properties".equals(resourceName)) {
                    throw new ConfigException("Missing classpath resource: " + resourceName);
                }
                return;
            }
            properties.load(input);
        } catch (IOException e) {
            throw new ConfigException("Failed to load " + resourceName, e);
        }
    }

    private static void loadFile(Properties properties, Path path) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new ConfigException("Failed to load override file: " + path, e);
        }
    }

    private static void validateRequiredKeys(Properties properties) {
        List<String> missing = new ArrayList<>();
        if (isBlank(properties.getProperty("db.jdbcUrl"))) {
            missing.add("db.jdbcUrl");
        }
        if (isBlank(properties.getProperty("db.username"))) {
            missing.add("db.username");
        }
        if (!missing.isEmpty()) {
            throw new ConfigException("Missing required configuration keys: " + String.join(", ", missing));
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static int parseInt(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Integer.parseInt(value.trim());
    }

    private static long parseLong(String value, long defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Long.parseLong(value.trim());
    }
}
