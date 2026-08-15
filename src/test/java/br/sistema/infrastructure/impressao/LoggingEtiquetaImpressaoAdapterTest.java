package br.sistema.infrastructure.impressao;

import br.sistema.application.port.impressao.DadosEtiquetaImpressao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class LoggingEtiquetaImpressaoAdapterTest {

    @Test
    void imprimirNaoLanca() {
        LoggingEtiquetaImpressaoAdapter adapter = new LoggingEtiquetaImpressaoAdapter();
        DadosEtiquetaImpressao dados = new DadosEtiquetaImpressao(
                1L, "ETQ-1-1", "Produto", "COD-1", new BigDecimal("10.00"), new byte[]{1, 2, 3});
        assertDoesNotThrow(() -> adapter.imprimir(dados));
    }
}
