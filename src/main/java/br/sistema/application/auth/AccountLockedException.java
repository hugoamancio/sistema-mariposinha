package br.sistema.application.auth;

public final class AccountLockedException extends RuntimeException {

    public AccountLockedException() {
        super("Account is temporarily locked");
    }
}
