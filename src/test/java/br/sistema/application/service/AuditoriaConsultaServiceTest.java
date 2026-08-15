package br.sistema.application.service;

import br.sistema.application.auth.AccessDeniedException;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.dto.AuditoriaFiltro;
import br.sistema.application.dto.AuditoriaLinha;
import br.sistema.application.port.persistence.AuditoriaRepository;
import br.sistema.domain.model.auditoria.LogAuditoria;
import br.sistema.domain.model.usuario.PapelUsuario;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuditoriaConsultaServiceTest {

    private static final AuditoriaRepository STUB_REPO = new AuditoriaRepository() {
        @Override
        public void registrar(LogAuditoria entrada) {
        }

        @Override
        public List<AuditoriaLinha> listar(AuditoriaFiltro filtro, int limite) {
            return List.of(new AuditoriaLinha(
                    1L,
                    Optional.of("admin"),
                    "LOGIN",
                    Optional.of("USUARIO"),
                    Optional.of(1L),
                    "SUCESSO",
                    Optional.of("pc"),
                    Optional.empty(),
                    Instant.now()));
        }
    };

    @Test
    void listar_adminPermitido() {
        SessionManager sessionManager = new SessionManager();
        sessionManager.open(new SessionContext(1L, "admin", "Admin", PapelUsuario.ADMINISTRADOR, Instant.now()));
        AuditoriaConsultaService service = new AuditoriaConsultaService(
                STUB_REPO, new AuthorizationService(sessionManager));
        var linhas = service.listar(AuditoriaFiltro.vazio(), 50);
        assertEquals(1, linhas.size());
    }

    @Test
    void listar_vendedorNegado() {
        SessionManager sessionManager = new SessionManager();
        sessionManager.open(new SessionContext(2L, "vend", "Vendedor", PapelUsuario.VENDEDOR, Instant.now()));
        AuditoriaConsultaService service = new AuditoriaConsultaService(
                STUB_REPO, new AuthorizationService(sessionManager));
        assertThrows(AccessDeniedException.class,
                () -> service.listar(AuditoriaFiltro.vazio(), 50));
    }
}
