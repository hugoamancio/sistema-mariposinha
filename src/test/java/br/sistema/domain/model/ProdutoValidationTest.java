package br.sistema.domain.model;

import br.sistema.domain.exception.ValidationException;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.ProdutoRegras;
import br.sistema.domain.model.produto.StatusProduto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProdutoValidationTest {

    private static Produto validProduto() {
        return new Produto(
                null,
                "Camiseta",
                "CAM-001",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                10,
                BigDecimal.ZERO,
                BigDecimal.TEN,
                Optional.empty(),
                Optional.empty(),
                StatusProduto.ATIVO,
                Optional.empty(),
                Optional.empty(),
                Instant.now(),
                Instant.now()
        );
    }

    @Test
    void validProdutoConstructs() {
        assertDoesNotThrow(ProdutoValidationTest::validProduto);
    }

    @Test
    void blankNomeThrows() {
        assertThrows(ValidationException.class, () -> new Produto(
                null,
                "  ",
                "CAM-001",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                10,
                BigDecimal.ZERO,
                BigDecimal.TEN,
                Optional.empty(),
                Optional.empty(),
                StatusProduto.ATIVO,
                Optional.empty(),
                Optional.empty(),
                Instant.now(),
                Instant.now()
        ));
    }

    @Test
    void ehVendavelTrueForValidProduto() {
        assertTrue(ProdutoRegras.ehVendavel(validProduto()));
    }

    @Test
    void ehVendavelFalseForZeroQuantity() {
        Produto semEstoque = new Produto(
                null,
                "Camiseta",
                "CAM-001",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                0,
                BigDecimal.ZERO,
                BigDecimal.TEN,
                Optional.empty(),
                Optional.empty(),
                StatusProduto.ATIVO,
                Optional.empty(),
                Optional.empty(),
                Instant.now(),
                Instant.now()
        );
        assertFalse(ProdutoRegras.ehVendavel(semEstoque));
    }

    @Test
    void negativePrecoVendaThrows() {
        assertThrows(ValidationException.class, () -> new Produto(
                null,
                "Camiseta",
                "CAM-001",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                10,
                BigDecimal.ZERO,
                new BigDecimal("-1"),
                Optional.empty(),
                Optional.empty(),
                StatusProduto.ATIVO,
                Optional.empty(),
                Optional.empty(),
                Instant.now(),
                Instant.now()
        ));
    }
}
