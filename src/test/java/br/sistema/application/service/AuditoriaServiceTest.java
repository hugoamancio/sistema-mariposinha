package br.sistema.application.service;

import br.sistema.application.auth.SessionContext;
import br.sistema.application.port.persistence.AuditoriaRepository;
import br.sistema.domain.model.auditoria.LogAuditoria;
import br.sistema.domain.model.usuario.PapelUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditoriaServiceTest {

    private final AtomicReference<LogAuditoria> last = new AtomicReference<>();
    private AuditoriaService auditoriaService;

    @BeforeEach
    void setUp() {
        auditoriaService = new AuditoriaService(
                new br.sistema.application.support.InMemoryAuditoriaRepository(last::set));
    }

    @Test
    void registrarLoginCapturesFields() {
        SessionContext session = new SessionContext(1L, "admin", "Admin", PapelUsuario.ADMINISTRADOR, Instant.now());
        auditoriaService.registrarLogin(session);
        LogAuditoria entry = last.get();
        assertEquals(AuditoriaService.ACAO_LOGIN, entry.acao());
        assertEquals(AuditoriaService.ENTIDADE_USUARIO, entry.entidade());
        assertEquals(AuditoriaService.RESULTADO_SUCESSO, entry.resultado());
        assertEquals(1L, entry.usuarioId().orElseThrow());
    }

    @Test
    void registrarLoginFalhaWithoutUsuarioId() {
        auditoriaService.registrarLoginFalha("admin", "senha incorreta");
        LogAuditoria entry = last.get();
        assertEquals(AuditoriaService.ACAO_LOGIN_FALHA, entry.acao());
        assertTrue(entry.usuarioId().isEmpty());
        assertEquals(AuditoriaService.RESULTADO_FALHA, entry.resultado());
        assertTrue(entry.detalhes().contains("admin"));
    }
}
