package br.sistema.domain.model.dashboard;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    // ------------------------------------------------------------------
    // Granularidade do gráfico
    // ------------------------------------------------------------------

    @Test
    void granularidade_umDiaEhPorHora() {
        LocalDate dia = LocalDate.of(2026, 8, 15);
        assertEquals(Granularidade.HORA, DashboardRegras.granularidadePara(dia, dia));
    }

    @Test
    void granularidade_seteDiasEhPorDia() {
        LocalDate fim = LocalDate.of(2026, 8, 15);
        assertEquals(Granularidade.DIA, DashboardRegras.granularidadePara(fim.minusDays(6), fim));
    }

    @Test
    void granularidade_trintaDiasEhPorDia() {
        LocalDate fim = LocalDate.of(2026, 8, 15);
        assertEquals(Granularidade.DIA, DashboardRegras.granularidadePara(fim.minusDays(29), fim));
    }

    @Test
    void granularidade_anoInteiroEhPorMes() {
        assertEquals(Granularidade.MES, DashboardRegras.granularidadePara(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)));
    }

    @Test
    void granularidade_trocaParaMesAcimaDoLimiteDeDias() {
        LocalDate inicio = LocalDate.of(2026, 1, 1);
        assertEquals(Granularidade.DIA,
                DashboardRegras.granularidadePara(inicio, inicio.plusDays(DashboardRegras.MAX_DIAS_POR_DIA - 1)));
        assertEquals(Granularidade.MES,
                DashboardRegras.granularidadePara(inicio, inicio.plusDays(DashboardRegras.MAX_DIAS_POR_DIA)));
    }

    // ------------------------------------------------------------------
    // Comparação com o período anterior
    // ------------------------------------------------------------------

    @Test
    void variacao_altaPositiva() {
        assertEquals(new BigDecimal("8.4"), DashboardRegras.variacaoPercentual(
                new BigDecimal("1084"), new BigDecimal("1000")).orElseThrow());
    }

    @Test
    void variacao_quedaNegativa() {
        assertEquals(new BigDecimal("-20.0"), DashboardRegras.variacaoPercentual(
                new BigDecimal("80"), new BigDecimal("100")).orElseThrow());
    }

    @Test
    void variacao_semBaseAnteriorNaoInventaPercentual() {
        assertTrue(DashboardRegras.variacaoPercentual(
                new BigDecimal("500"), BigDecimal.ZERO).isEmpty());
        assertTrue(DashboardRegras.variacaoPercentual(new BigDecimal("500"), null).isEmpty());
    }

    // ------------------------------------------------------------------
    // Limite de blocos complementares
    // ------------------------------------------------------------------

    @Test
    void validarQuantidadeBlocos_ateOLimiteOk() {
        assertDoesNotThrow(() -> DashboardRegras.validarQuantidadeBlocos(0));
        assertDoesNotThrow(() -> DashboardRegras.validarQuantidadeBlocos(
                DashboardRegras.MAX_BLOCOS_SECUNDARIOS));
    }

    @Test
    void validarQuantidadeBlocos_acimaDoLimiteRejeita() {
        assertThrows(IllegalArgumentException.class, () -> DashboardRegras.validarQuantidadeBlocos(
                DashboardRegras.MAX_BLOCOS_SECUNDARIOS + 1));
    }
}
