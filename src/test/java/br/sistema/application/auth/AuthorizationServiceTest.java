package br.sistema.application.auth;

import br.sistema.domain.model.usuario.PapelUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthorizationServiceTest {

    private SessionManager sessionManager;
    private AuthorizationService authorizationService;

    @BeforeEach
    void setUp() {
        sessionManager = new SessionManager();
        authorizationService = new AuthorizationService(sessionManager);
    }

    @Test
    void vendedorCanRealizarVenda() {
        openSession(PapelUsuario.VENDEDOR);
        assertDoesNotThrow(() -> authorizationService.require(Permissao.REALIZAR_VENDA));
    }

    @Test
    void vendedorCannotGerenciarUsuarios() {
        openSession(PapelUsuario.VENDEDOR);
        assertThrows(AccessDeniedException.class,
                () -> authorizationService.require(Permissao.GERENCIAR_USUARIOS));
    }

    @ParameterizedTest
    @EnumSource(Permissao.class)
    void administradorCanAllPermissions(Permissao permissao) {
        openSession(PapelUsuario.ADMINISTRADOR);
        assertDoesNotThrow(() -> authorizationService.require(permissao));
    }

    @Test
    void noSessionThrowsNotAuthenticated() {
        assertThrows(NotAuthenticatedException.class,
                () -> authorizationService.require(Permissao.REALIZAR_VENDA));
        assertFalse(authorizationService.has(Permissao.REALIZAR_VENDA));
    }

    @Test
    void hasReturnsTrueWhenPermitted() {
        openSession(PapelUsuario.VENDEDOR);
        assertTrue(authorizationService.has(Permissao.CONSULTAR_PRODUTO));
    }

    private void openSession(PapelUsuario papel) {
        sessionManager.open(new SessionContext(1L, "user", "User", papel, Instant.now()));
    }
}
