package br.sistema.application.auth;

import br.sistema.domain.model.usuario.PapelUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionManagerTest {

    private SessionManager sessionManager;

    @BeforeEach
    void setUp() {
        sessionManager = new SessionManager();
    }

    @Test
    void openThenCurrentPresent() {
        SessionContext session = sampleSession(1L);

        sessionManager.open(session);

        assertEquals(session, sessionManager.current().orElseThrow());
    }

    @Test
    void closeClearsSession() {
        sessionManager.open(sampleSession(1L));

        sessionManager.close();

        assertTrue(sessionManager.current().isEmpty());
    }

    @Test
    void secondOpenWhileActiveThrows() {
        sessionManager.open(sampleSession(1L));

        assertThrows(SessionAlreadyActiveException.class,
                () -> sessionManager.open(sampleSession(2L)));
    }

    @Test
    void requireCurrentWithoutSessionThrows() {
        assertThrows(NotAuthenticatedException.class, sessionManager::requireCurrent);
    }

    private static SessionContext sampleSession(long usuarioId) {
        return new SessionContext(
                usuarioId,
                "user" + usuarioId,
                "User " + usuarioId,
                PapelUsuario.VENDEDOR,
                Instant.parse("2026-05-24T12:00:00Z")
        );
    }
}
