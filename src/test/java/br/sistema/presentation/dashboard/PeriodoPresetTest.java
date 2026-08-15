package br.sistema.presentation.dashboard;

import br.sistema.application.dto.PeriodoDashboard;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Aritmética de calendário do seletor de período. Sem isto, "Mês anterior" e
 * "Últimos 30 dias" viram fonte silenciosa de números errados no painel.
 */
class PeriodoPresetTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 8, 15);

    @Test
    void hojeCobreApenasODia() {
        PeriodoDashboard periodo = PeriodoPreset.HOJE.resolver(HOJE);
        assertEquals(HOJE, periodo.inicio());
        assertEquals(HOJE, periodo.fim());
        assertEquals(1, periodo.dias());
    }

    @Test
    void ontemCobreApenasOdiaAnterior() {
        PeriodoDashboard periodo = PeriodoPreset.ONTEM.resolver(HOJE);
        assertEquals(LocalDate.of(2026, 8, 14), periodo.inicio());
        assertEquals(LocalDate.of(2026, 8, 14), periodo.fim());
    }

    @Test
    void ultimos7DiasIncluiHoje() {
        PeriodoDashboard periodo = PeriodoPreset.ULTIMOS_7_DIAS.resolver(HOJE);
        assertEquals(LocalDate.of(2026, 8, 9), periodo.inicio());
        assertEquals(HOJE, periodo.fim());
        assertEquals(7, periodo.dias());
    }

    @Test
    void ultimos30DiasIncluiHoje() {
        PeriodoDashboard periodo = PeriodoPreset.ULTIMOS_30_DIAS.resolver(HOJE);
        assertEquals(LocalDate.of(2026, 7, 17), periodo.inicio());
        assertEquals(30, periodo.dias());
    }

    @Test
    void esteMesVaiDoDiaUmAteHoje() {
        PeriodoDashboard periodo = PeriodoPreset.ESTE_MES.resolver(HOJE);
        assertEquals(LocalDate.of(2026, 8, 1), periodo.inicio());
        assertEquals(HOJE, periodo.fim());
    }

    @Test
    void mesAnteriorCobreOMesCompleto() {
        PeriodoDashboard periodo = PeriodoPreset.MES_ANTERIOR.resolver(HOJE);
        assertEquals(LocalDate.of(2026, 7, 1), periodo.inicio());
        assertEquals(LocalDate.of(2026, 7, 31), periodo.fim());
        assertEquals(31, periodo.dias());
    }

    @Test
    void mesAnteriorFunelaEmJaneiro() {
        PeriodoDashboard periodo = PeriodoPreset.MES_ANTERIOR.resolver(LocalDate.of(2026, 1, 10));
        assertEquals(LocalDate.of(2025, 12, 1), periodo.inicio());
        assertEquals(LocalDate.of(2025, 12, 31), periodo.fim());
    }

    @Test
    void esteAnoComecaEmJaneiro() {
        PeriodoDashboard periodo = PeriodoPreset.ESTE_ANO.resolver(HOJE);
        assertEquals(LocalDate.of(2026, 1, 1), periodo.inicio());
        assertEquals(HOJE, periodo.fim());
    }

    @Test
    void apenasPersonalizadoPedeDatas() {
        for (PeriodoPreset preset : PeriodoPreset.values()) {
            if (preset == PeriodoPreset.PERSONALIZADO) {
                assertTrue(preset.exigeDatas());
            } else {
                assertFalse(preset.exigeDatas(), preset + " não deveria exigir datas");
            }
        }
    }

    @Test
    void todosOsPresetsResolvemSemErro() {
        for (PeriodoPreset preset : PeriodoPreset.values()) {
            PeriodoDashboard periodo = preset.resolver(HOJE);
            assertTrue(periodo.dias() >= 1, preset + " deveria cobrir ao menos um dia");
            assertFalse(periodo.fim().isBefore(periodo.inicio()));
        }
    }

    @Test
    void periodoAnteriorTemMesmaDuracaoETerminaVespera() {
        PeriodoDashboard periodo = PeriodoPreset.ULTIMOS_7_DIAS.resolver(HOJE);
        PeriodoDashboard anterior = periodo.anterior();

        assertEquals(periodo.dias(), anterior.dias());
        assertEquals(periodo.inicio().minusDays(1), anterior.fim());
        assertEquals(LocalDate.of(2026, 8, 2), anterior.inicio());
    }

    @Test
    void anteriorDeHojeEhOntem() {
        PeriodoDashboard anterior = PeriodoPreset.HOJE.resolver(HOJE).anterior();
        assertEquals(LocalDate.of(2026, 8, 14), anterior.inicio());
        assertEquals(LocalDate.of(2026, 8, 14), anterior.fim());
    }
}
