package br.sistema.infrastructure.persistence.jpa;

import br.sistema.config.ConfigLoader;
import br.sistema.infrastructure.persistence.PersistenceBootstrapException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * JPA/Hibernate settings loaded from {@code application.properties}.
 */
public record JpaProperties(String dialect, boolean showSql, String hbm2ddl) {

    private static final String DEFAULT_DIALECT = "org.hibernate.community.dialect.SQLiteDialect";
    private static final String DEFAULT_HBM2DDL = "none";

    public static JpaProperties load() {
        Properties properties = new Properties();
        try (InputStream input = ConfigLoader.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (input == null) {
                throw new PersistenceBootstrapException("Missing classpath resource: application.properties");
            }
            properties.load(input);
        } catch (IOException e) {
            throw new PersistenceBootstrapException("Failed to load JPA properties", e);
        }
        return from(properties);
    }

    public static JpaProperties from(Properties properties) {
        String dialect = properties.getProperty("jpa.dialect", DEFAULT_DIALECT);
        boolean showSql = Boolean.parseBoolean(properties.getProperty("jpa.showSql", "false"));
        String hbm2ddl = properties.getProperty("jpa.hbm2ddl", DEFAULT_HBM2DDL);
        if (!"validate".equals(hbm2ddl) && !"none".equals(hbm2ddl)) {
            throw new PersistenceBootstrapException(
                    "jpa.hbm2ddl must be 'validate' or 'none' (DDL is owned by Flyway); got: " + hbm2ddl);
        }
        return new JpaProperties(dialect, showSql, hbm2ddl);
    }
}
