package br.sistema.application.port.security;

/**
 * Password hashing port (SDD §18.2). Implementations live outside the application layer.
 */
public interface PasswordHasher {

    String hash(char[] plainPassword);

    boolean matches(char[] plainPassword, String storedHash);
}
