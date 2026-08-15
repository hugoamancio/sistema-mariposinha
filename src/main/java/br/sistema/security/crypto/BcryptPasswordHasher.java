package br.sistema.security.crypto;

import at.favre.lib.crypto.bcrypt.BCrypt;
import br.sistema.application.port.security.PasswordHasher;
import br.sistema.config.ConfigLoader;
import br.sistema.config.ConfigException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * BCrypt adapter using at.favre.lib:bcrypt.
 */
public final class BcryptPasswordHasher implements PasswordHasher {

    private static final int DEFAULT_COST = 12;
    private static final String COST_KEY = "auth.bcrypt.cost";

    private final int cost;

    public BcryptPasswordHasher(int cost) {
        if (cost < 4 || cost > 31) {
            throw new IllegalArgumentException("BCrypt cost must be between 4 and 31");
        }
        this.cost = cost;
    }

    public static BcryptPasswordHasher fromProperties() {
        Properties properties = new Properties();
        try (InputStream input = ConfigLoader.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (input == null) {
                throw new ConfigException("Missing classpath resource: application.properties");
            }
            properties.load(input);
        } catch (IOException e) {
            throw new ConfigException("Failed to load application.properties", e);
        }
        return from(properties);
    }

    public static BcryptPasswordHasher from(Properties properties) {
        String costValue = properties.getProperty(COST_KEY, String.valueOf(DEFAULT_COST));
        int cost = Integer.parseInt(costValue.trim());
        return new BcryptPasswordHasher(cost);
    }

    @Override
    public String hash(char[] plainPassword) {
        validatePassword(plainPassword);
        return BCrypt.withDefaults().hashToString(cost, plainPassword);
    }

    @Override
    public boolean matches(char[] plainPassword, String storedHash) {
        validatePassword(plainPassword);
        if (storedHash == null || storedHash.isBlank()) {
            throw new IllegalArgumentException("storedHash must not be blank");
        }
        return BCrypt.verifyer().verify(plainPassword, storedHash).verified;
    }

    private static void validatePassword(char[] plainPassword) {
        if (plainPassword == null || plainPassword.length == 0) {
            throw new IllegalArgumentException("password must not be blank");
        }
        for (char c : plainPassword) {
            if (!Character.isWhitespace(c)) {
                return;
            }
        }
        throw new IllegalArgumentException("password must not be blank");
    }
}
