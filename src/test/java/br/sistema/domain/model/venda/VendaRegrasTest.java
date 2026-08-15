package br.sistema.domain.model.venda;

import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VendaRegrasTest {

    @Test
    void calcularTotalLinha() {
        assertEquals(
                new BigDecimal("19.0000"),
                VendaRegras.calcularTotalLinha(2, new BigDecimal("10.00"), new BigDecimal("1.00"))
        );
    }

    @Test
    void calcularTotalLinhaNullDesconto() {
        assertEquals(
                new BigDecimal("20.0000"),
                VendaRegras.calcularTotalLinha(2, new BigDecimal("10.00"), null)
        );
    }

    @Test
    void calcularSubtotal() {
        assertEquals(
                new BigDecimal("15.0000"),
                VendaRegras.calcularSubtotal(List.of(new BigDecimal("10"), new BigDecimal("5")))
        );
    }

    @Test
    void calcularTotal() {
        assertEquals(
                new BigDecimal("90.0000"),
                VendaRegras.calcularTotal(new BigDecimal("100"), new BigDecimal("10"))
        );
    }

    @Test
    void calcularTotalClampsWhenDescontoExceedsSubtotal() {
        assertEquals(
                BigDecimal.ZERO.setScale(4),
                VendaRegras.calcularTotal(new BigDecimal("100"), new BigDecimal("150"))
        );
    }

    @Test
    void validarDescontoVendaRejectsAboveMax() {
        assertThrows(IllegalArgumentException.class,
                () -> VendaRegras.validarDescontoVenda(
                        new BigDecimal("26"),
                        new BigDecimal("100"),
                        new BigDecimal("25")));
    }

    @Test
    void validarDescontoVendaAllowsAtMax() {
        VendaRegras.validarDescontoVenda(
                new BigDecimal("25"),
                new BigDecimal("100"),
                new BigDecimal("25"));
    }

    @Test
    void validarCarrinhoNaoVazio() {
        assertThrows(IllegalArgumentException.class, () -> VendaRegras.validarCarrinhoNaoVazio(0));
    }

    @Test
    void validarQuantidadeParaVenda() {
        assertThrows(IllegalArgumentException.class,
                () -> VendaRegras.validarQuantidadeParaVenda(3, 3, 5));
        VendaRegras.validarQuantidadeParaVenda(2, 3, 5);
    }

    @Test
    void validarProdutoVendavel() {
        Produto inativo = sampleProduto(StatusProduto.INATIVO, 5);
        assertThrows(IllegalArgumentException.class, () -> VendaRegras.validarProdutoVendavel(inativo));
        VendaRegras.validarProdutoVendavel(sampleProduto(StatusProduto.ATIVO, 3));
    }

    private static Produto sampleProduto(StatusProduto status, int qty) {
        return new Produto(
                1L,
                "Item",
                "COD-001",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                qty,
                BigDecimal.ZERO,
                new BigDecimal("10"),
                Optional.empty(),
                Optional.empty(),
                status,
                Optional.empty(),
                Optional.empty(),
                Instant.now(),
                Instant.now()
        );
    }
}
