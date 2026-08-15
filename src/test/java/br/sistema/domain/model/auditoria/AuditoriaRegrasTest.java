package br.sistema.domain.model.auditoria;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditoriaRegrasTest {

    @Test
    void validarPeriodo_valido() {
        assertDoesNotThrow(() -> AuditoriaRegras.validarPeriodo(
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31)));
    }

    @Test
    void validarPeriodo_fimAntesInicioRejeita() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> AuditoriaRegras.validarPeriodo(
                        LocalDate.of(2026, 2, 1),
                        LocalDate.of(2026, 1, 1)));
        assertTrue(ex.getMessage().contains("início"));
    }

    @Test
    void validarPeriodo_span367DiasRejeita() {
        LocalDate inicio = LocalDate.of(2025, 1, 1);
        assertThrows(IllegalArgumentException.class,
                () -> AuditoriaRegras.validarPeriodo(inicio, inicio.plusDays(367)));
    }

    @Test
    void validarLimite_1e500() {
        AuditoriaRegras.validarLimite(1);
        AuditoriaRegras.validarLimite(500);
    }

    @Test
    void validarLimite_zeroRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> AuditoriaRegras.validarLimite(0));
    }

    @Test
    void validarLimite_501Rejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> AuditoriaRegras.validarLimite(501));
    }
}
