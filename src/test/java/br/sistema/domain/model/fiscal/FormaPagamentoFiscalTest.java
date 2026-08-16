package br.sistema.domain.model.fiscal;

import br.sistema.domain.model.venda.FormaPagamento;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormaPagamentoFiscalTest {

    @ParameterizedTest
    @CsvSource({
            "DINHEIRO, 01",
            "CREDITO,  03",
            "DEBITO,   04",
            "VALE,     05",
            "PIX,      17",
            "MISTO,    99"
    })
    void traduzFormaDePagamentoParaOCodigoDaSefaz(FormaPagamento forma, String esperado) {
        assertEquals(esperado, FormaPagamentoFiscal.codigoSefaz(forma));
    }

    /**
     * Nenhuma forma pode ficar sem código: uma nova constante em
     * {@link FormaPagamento} sem tradução quebraria a emissão em produção, não
     * na compilação — o switch é exaustivo, mas este teste é a rede que pega
     * quem adicionar um valor e mapeá-lo displicentemente para nulo.
     */
    @ParameterizedTest
    @EnumSource(FormaPagamento.class)
    void todaFormaTemCodigoDeDoisDigitos(FormaPagamento forma) {
        String codigo = FormaPagamentoFiscal.codigoSefaz(forma);
        assertNotNull(codigo);
        assertEquals(2, codigo.length(), "código tPag tem 2 dígitos: " + forma);
        assertTrue(codigo.chars().allMatch(Character::isDigit));
    }

    @Test
    void formaNulaCaiEmOutros() {
        assertEquals("99", FormaPagamentoFiscal.codigoSefaz(null));
    }

    /** VALE e MISTO são aproximações e a interface precisa poder avisar. */
    @Test
    void sinalizaQuaisTraducoesSaoAproximadas() {
        assertTrue(FormaPagamentoFiscal.traducaoAproximada(FormaPagamento.VALE));
        assertTrue(FormaPagamentoFiscal.traducaoAproximada(FormaPagamento.MISTO));

        assertFalse(FormaPagamentoFiscal.traducaoAproximada(FormaPagamento.DINHEIRO));
        assertFalse(FormaPagamentoFiscal.traducaoAproximada(FormaPagamento.PIX));
        assertFalse(FormaPagamentoFiscal.traducaoAproximada(FormaPagamento.DEBITO));
        assertFalse(FormaPagamentoFiscal.traducaoAproximada(FormaPagamento.CREDITO));
    }
}
