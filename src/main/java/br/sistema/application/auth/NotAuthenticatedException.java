package br.sistema.application.auth;

/**
 * Raised when an operation requires an active session but none is open.
 */
public final class NotAuthenticatedException extends RuntimeException {

    public NotAuthenticatedException() {
        super("No active session");
    }
}
