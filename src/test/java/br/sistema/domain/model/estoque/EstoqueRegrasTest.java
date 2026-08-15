package br.sistema.domain.model.estoque;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EstoqueRegrasTest {

    @Test
    void validarQuantidadeMovimentoRejectsZeroAndNegative() {
        assertThrows(IllegalArgumentException.class, () -> EstoqueRegras.validarQuantidadeMovimento(0));
        assertThrows(IllegalArgumentException.class, () -> EstoqueRegras.validarQuantidadeMovimento(-1));
    }

    @Test
    void calcularSaldoAposEntradaAddsQuantity() {
        assertEquals(15, EstoqueRegras.calcularSaldoApos(10, TipoMovimentacao.ENTRADA, 5));
    }

    @Test
    void calcularSaldoAposSaidaSubtractsQuantity() {
        assertEquals(7, EstoqueRegras.calcularSaldoApos(10, TipoMovimentacao.SAIDA, 3));
    }

    @Test
    void calcularSaldoAposSaidaOvershootThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> EstoqueRegras.calcularSaldoApos(2, TipoMovimentacao.SAIDA, 5));
    }

    @Test
    void calcularSaldoAposAjusteAppliesSignedDelta() {
        assertEquals(12, EstoqueRegras.calcularSaldoApos(10, TipoMovimentacao.AJUSTE, 2));
        assertEquals(8, EstoqueRegras.calcularSaldoApos(10, TipoMovimentacao.AJUSTE, -2));
    }

    @Test
    void calcularSaldoInventarioReturnsPhysicalCount() {
        assertEquals(8, EstoqueRegras.calcularSaldoInventario(10, 8));
    }

    @Test
    void ehEstoqueBaixoWhenAtOrBelowMinimumButNotZero() {
        assertTrue(EstoqueRegras.ehEstoqueBaixo(5, 5));
        assertFalse(EstoqueRegras.ehEstoqueBaixo(6, 5));
        assertFalse(EstoqueRegras.ehEstoqueBaixo(0, 5));
    }

    @Test
    void ehSemEstoqueOnlyWhenZero() {
        assertTrue(EstoqueRegras.ehSemEstoque(0));
        assertFalse(EstoqueRegras.ehSemEstoque(1));
    }

    @Test
    void calcularDivergenciaInventario() {
        assertEquals(-2, EstoqueRegras.calcularDivergenciaInventario(10, 8));
    }

    @Test
    void validarTransferenciaRejectsInsufficientOrigin() {
        assertThrows(IllegalArgumentException.class, () -> EstoqueRegras.validarTransferencia(3, 4));
    }
}
