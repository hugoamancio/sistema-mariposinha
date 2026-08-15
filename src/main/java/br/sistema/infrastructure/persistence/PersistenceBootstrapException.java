package br.sistema.infrastructure.persistence;

/**
 * Raised when Flyway migration or JPA bootstrap fails.
 */
public final class PersistenceBootstrapException extends RuntimeException {

    public PersistenceBootstrapException(String message) {
        super(message);
    }

    public PersistenceBootstrapException(String message, Throwable cause) {
        super(message, cause);
    }
}
