package br.sistema.domain.model.devolucao;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GarantiaRegrasTest {

    private static final Instant VENDA = LocalDate.of(2026, 1, 10)
            .atStartOfDay(ZoneOffset.UTC).toInstant();

    @Test
    void vencimentoEhDataDaVendaMaisPrazo() {
        Optional<LocalDate> vencimento = GarantiaRegras.vencimento(
                Optional.of(VENDA), Optional.of(90), ZoneOffset.UTC);
        assertEquals(Optional.of(LocalDate.of(2026, 4, 10)), vencimento);
    }

    @Test
    void semPrazoOuSemDataNaoHaVencimento() {
        assertTrue(GarantiaRegras.vencimento(Optional.of(VENDA), Optional.empty(), ZoneOffset.UTC).isEmpty());
        assertTrue(GarantiaRegras.vencimento(Optional.empty(), Optional.of(90), ZoneOffset.UTC).isEmpty());
        assertTrue(GarantiaRegras.vencimento(Optional.of(VENDA), Optional.of(0), ZoneOffset.UTC).isEmpty());
    }

    /** O último dia do prazo ainda vale — garantia inclui a data de vencimento. */
    @Test
    void vigenteIncluiOUltimoDia() {
        Optional<LocalDate> vencimento = Optional.of(LocalDate.of(2026, 4, 10));
        assertTrue(GarantiaRegras.vigente(vencimento, LocalDate.of(2026, 4, 10)));
        assertTrue(GarantiaRegras.vigente(vencimento, LocalDate.of(2026, 2, 1)));
        assertFalse(GarantiaRegras.vigente(vencimento, LocalDate.of(2026, 4, 11)));
        assertFalse(GarantiaRegras.vigente(Optional.empty(), LocalDate.of(2026, 4, 10)));
    }

    @Test
    void descricaoDizAteVencidaOuIndefinida() {
        Optional<LocalDate> vencimento = Optional.of(LocalDate.of(2026, 4, 10));
        assertEquals("Garantia até 10/04/2026",
                GarantiaRegras.descrever(vencimento, LocalDate.of(2026, 3, 1)));
        assertEquals("Garantia vencida em 10/04/2026",
                GarantiaRegras.descrever(vencimento, LocalDate.of(2026, 5, 1)));
        assertEquals("Sem garantia definida",
                GarantiaRegras.descrever(Optional.empty(), LocalDate.of(2026, 5, 1)));
    }

    @Test
    void prazoForaDaFaixaEhRecusado() {
        GarantiaRegras.validarPrazo(null);
        GarantiaRegras.validarPrazo(90);
        GarantiaRegras.validarPrazo(3650);
        assertThrows(IllegalArgumentException.class, () -> GarantiaRegras.validarPrazo(-1));
        assertThrows(IllegalArgumentException.class, () -> GarantiaRegras.validarPrazo(3651));
    }
}
