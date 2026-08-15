package br.sistema.domain.model.produto;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProdutoRegrasTest {

    private static Produto produto(StatusProduto status, int quantidade) {
        return new Produto(
                1L,
                "Camiseta",
                "CAM-001",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                quantidade,
                new BigDecimal("40"),
                new BigDecimal("100"),
                Optional.empty(),
                Optional.empty(),
                status,
                Optional.empty(),
                Optional.empty(),
                Instant.now(),
                Instant.now()
        );
    }

    @Test
    void normalizeCodigoTrimsAndUppercases() {
        assertEquals("ABC-01", ProdutoRegras.normalizeCodigo("  abc-01  "));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "-", "a b"})
    void validarFormatoCodigoRejectsInvalid(String codigo) {
        assertThrows(IllegalArgumentException.class, () -> ProdutoRegras.validarFormatoCodigo(codigo));
    }

    @Test
    void validarFormatoCodigoRejectsTooLong() {
        assertThrows(IllegalArgumentException.class,
                () -> ProdutoRegras.validarFormatoCodigo("A".repeat(51)));
    }

    @Test
    void validarFormatoCodigoAcceptsValid() {
        ProdutoRegras.validarFormatoCodigo("cam_01");
    }

    @Test
    void calcularMargemLucroReturnsSixtyPercent() {
        assertEquals(
                new BigDecimal("60.0000"),
                ProdutoRegras.calcularMargemLucro(new BigDecimal("40"), new BigDecimal("100"))
        );
    }

    @Test
    void calcularMargemLucroZeroWhenVendaZero() {
        assertEquals(
                BigDecimal.ZERO.setScale(4),
                ProdutoRegras.calcularMargemLucro(new BigDecimal("40"), BigDecimal.ZERO)
        );
    }

    @Test
    void ehVendavelAtivoWithStock() {
        assertTrue(ProdutoRegras.ehVendavel(produto(StatusProduto.ATIVO, 1)));
    }

    @Test
    void ehVendavelInativoFalse() {
        assertFalse(ProdutoRegras.ehVendavel(produto(StatusProduto.INATIVO, 1)));
    }

    @Test
    void ehVendavelAtivoZeroQtyFalse() {
        assertFalse(ProdutoRegras.ehVendavel(produto(StatusProduto.ATIVO, 0)));
    }

    @Test
    void validarPrecoCustoNegativeThrows() {
        assertThrows(IllegalArgumentException.class, () -> ProdutoRegras.validarPrecoCusto(new BigDecimal("-1")));
    }

    @Test
    void validarCodigoBarrasBlankThrows() {
        assertThrows(IllegalArgumentException.class, () -> ProdutoRegras.validarCodigoBarras(Optional.of("   ")));
    }

    @Test
    void validarCodigoBarrasTooLongThrows() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ProdutoRegras.validarCodigoBarras(Optional.of("X".repeat(51)))
        );
    }
}
