package br.sistema.domain.model.dashboard;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DashboardRegrasTest {

    @Test
    void validarPeriodo_valido() {
        LocalDate inicio = LocalDate.of(2026, 1, 1);
        LocalDate fim = LocalDate.of(2026, 1, 31);
        assertDoesNotThrow(() -> DashboardRegras.validarPeriodo(inicio, fim));
    }

    @Test
    void validarPeriodo_fimAntesInicioRejeita() {
        LocalDate inicio = LocalDate.of(2026, 2, 1);
        LocalDate fim = LocalDate.of(2026, 1, 1);
        assertThrows(IllegalArgumentException.class,
                () -> DashboardRegras.validarPeriodo(inicio, fim));
    }

    @Test
    void validarPeriodo_span367DiasRejeita() {
        LocalDate inicio = LocalDate.of(2025, 1, 1);
        LocalDate fim = inicio.plusDays(367);
        assertThrows(IllegalArgumentException.class,
                () -> DashboardRegras.validarPeriodo(inicio, fim));
    }

    @Test
    void validarLimiteConsulta_1e100() {
        DashboardRegras.validarLimiteConsulta(1);
        DashboardRegras.validarLimiteConsulta(100);
    }

    @Test
    void validarLimiteConsulta_zeroRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> DashboardRegras.validarLimiteConsulta(0));
    }

    @Test
    void validarLimiteConsulta_101Rejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> DashboardRegras.validarLimiteConsulta(101));
    }

    @Test
    void validarDataReferencia_nullRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> DashboardRegras.validarDataReferencia(null));
    }

    @Test
    void validarDataReferencia_hojeOk() {
        DashboardRegras.validarDataReferencia(LocalDate.now());
    }
}
