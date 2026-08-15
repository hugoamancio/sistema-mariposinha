package br.sistema.infrastructure.impressao;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZxingCodigoBarrasAdapterTest {

    private final ZxingCodigoBarrasAdapter adapter = new ZxingCodigoBarrasAdapter();

    @Test
    void gerarCode128Png_validoRetornaPng() {
        byte[] png = adapter.gerarCode128Png("7891234567890", 240, 80);
        assertTrue(png.length > 8);
        assertArrayEquals(new byte[]{(byte) 0x89, 'P', 'N', 'G'}, new byte[]{png[0], png[1], png[2], png[3]});
    }

    @Test
    void gerarCode128Png_vazioRejeita() {
        assertThrows(IllegalArgumentException.class, () -> adapter.gerarCode128Png("  ", 240, 80));
    }

    @Test
    void gerarCode128Png_muitoLongoRejeita() {
        assertThrows(IllegalArgumentException.class, () -> adapter.gerarCode128Png("x".repeat(81), 240, 80));
    }
}
