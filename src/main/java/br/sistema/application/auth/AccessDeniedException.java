package br.sistema.application.auth;

public final class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(Permissao permissao, String login) {
        super("Access denied: " + permissao + " for user " + login);
    }
}
