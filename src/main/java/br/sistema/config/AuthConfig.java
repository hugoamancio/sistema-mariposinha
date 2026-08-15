package br.sistema.config;

/**
 * Authentication settings loaded from application properties.
 */
public record AuthConfig(
        int bcryptCost,
        int maxTentativas,
        int bloqueioMinutos,
        String seedLogin
) {
}
