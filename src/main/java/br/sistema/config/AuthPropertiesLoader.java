package br.sistema.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

final class AuthPropertiesLoader {

    private AuthPropertiesLoader() {
    }

    static AuthConfig load() {
        Properties properties = new Properties();
        try (InputStream input = AuthPropertiesLoader.class.getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (input == null) {
                throw new ConfigException("Missing classpath resource: application.properties");
            }
            properties.load(input);
        } catch (IOException e) {
            throw new ConfigException("Failed to load application.properties", e);
        }
        return new AuthConfig(
                parseInt(properties.getProperty("auth.bcrypt.cost"), 12),
                parseInt(properties.getProperty("auth.maxTentativas"), 5),
                parseInt(properties.getProperty("auth.bloqueioMinutos"), 15),
                properties.getProperty("auth.seed.login", "admin")
        );
    }

    private static int parseInt(String value, int defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Integer.parseInt(value.trim());
    }
}
