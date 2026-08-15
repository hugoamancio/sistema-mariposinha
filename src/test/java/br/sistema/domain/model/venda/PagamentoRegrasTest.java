package br.sistema.domain.model.venda;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PagamentoRegrasTest {

    @Test
    void calcularSomaAlocada() {
        assertEquals(
                new BigDecimal("80.0000"),
                PagamentoRegras.calcularSomaAlocada(List.of(new BigDecimal("50"), new BigDecimal("30")))
        );
    }

    @Test
    void validarPagamentoSuficienteOk() {
        PagamentoRegras.validarPagamentoSuficiente(new BigDecimal("100"), new BigDecimal("100"));
    }

    @Test
    void validarPagamentoSuficienteThrowsWhenInsufficient() {
        assertThrows(IllegalArgumentException.class,
                () -> PagamentoRegras.validarPagamentoSuficiente(new BigDecimal("100"), new BigDecimal("99")));
    }

    @Test
    void validarParcelasCreditoOk() {
        PagamentoRegras.validarParcelas(FormaPagamento.CREDITO, 12, 12);
    }

    @Test
    void validarParcelasCreditoExceedsMax() {
        assertThrows(IllegalArgumentException.class,
                () -> PagamentoRegras.validarParcelas(FormaPagamento.CREDITO, 13, 12));
    }

    @Test
    void validarParcelasPixMustBeOne() {
        assertThrows(IllegalArgumentException.class,
                () -> PagamentoRegras.validarParcelas(FormaPagamento.PIX, 2, 12));
    }

    @Test
    void validarFormaLinhaRejectsMisto() {
        assertThrows(IllegalArgumentException.class,
                () -> PagamentoRegras.validarFormaLinha(FormaPagamento.MISTO));
    }

    @Test
    void validarFormaLinhaRejectsNull() {
        assertThrows(IllegalArgumentException.class,
                () -> PagamentoRegras.validarFormaLinha(null));
    }

    @Test
    void calcularTrocoDinheiro() {
        assertEquals(
                new BigDecimal("5.0000"),
                PagamentoRegras.calcularTroco(new BigDecimal("105"), new BigDecimal("100"))
        );
    }

    @Test
    void calcularTrocoZeroWhenExact() {
        assertEquals(
                BigDecimal.ZERO.setScale(4),
                PagamentoRegras.calcularTroco(new BigDecimal("100"), new BigDecimal("100"))
        );
    }

    @Test
    void validarTrocoSomenteDinheiroOk() {
        PagamentoRegras.validarTrocoSomenteDinheiro(FormaPagamento.DINHEIRO, new BigDecimal("5"));
    }

    @Test
    void validarTrocoSomenteDinheiroRejectsPix() {
        assertThrows(IllegalArgumentException.class,
                () -> PagamentoRegras.validarTrocoSomenteDinheiro(FormaPagamento.PIX, new BigDecimal("1")));
    }

    @Test
    void validarListaNaoVaziaThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> PagamentoRegras.validarListaNaoVazia(0));
    }
}
