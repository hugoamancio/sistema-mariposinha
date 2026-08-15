package br.sistema.application.auth;

import br.sistema.domain.model.usuario.PapelUsuario;

/**
 * Fail-closed permission checks for application services (Phase 5+ should call {@link #require}).
 */
public final class AuthorizationService {

    private final SessionManager sessionManager;

    public AuthorizationService(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    public void require(Permissao permissao) {
        SessionContext session = sessionManager.requireCurrent();
        if (!PapelPermissoes.possui(session.papel(), permissao)) {
            throw new AccessDeniedException(permissao, session.login());
        }
    }

    public boolean has(Permissao permissao) {
        return sessionManager.current()
                .map(session -> PapelPermissoes.possui(session.papel(), permissao))
                .orElse(false);
    }

    public void requireAdministrador() {
        SessionContext session = sessionManager.requireCurrent();
        if (session.papel() != PapelUsuario.ADMINISTRADOR) {
            throw new AccessDeniedException(Permissao.GERENCIAR_USUARIOS, session.login());
        }
    }
}
