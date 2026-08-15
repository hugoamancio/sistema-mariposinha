package br.sistema.application.auth;

/**
 * Raised when opening a session while another session is already active (login único).
 */
public final class SessionAlreadyActiveException extends RuntimeException {

    public SessionAlreadyActiveException() {
        super("A session is already active");
    }
}
