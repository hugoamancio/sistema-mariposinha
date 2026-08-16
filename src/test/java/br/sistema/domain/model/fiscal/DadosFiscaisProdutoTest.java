package br.sistema.domain.model.fiscal;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DadosFiscaisProdutoTest {

    @Test
    void blocoVazioNaoEstaCompletoParaEmissao() {
        DadosFiscaisProduto vazio = DadosFiscaisProduto.vazio();

        assertFalse(vazio.completoParaEmissao());
        assertEquals(OrigemMercadoria.NACIONAL, vazio.origem());
        assertEquals("NCM, CFOP, CST/CSOSN de ICMS", vazio.descreverPendencias());
    }

    @Test
    void completoQuandoTemNcmCfopECstIcms() {
        assertTrue(comNcmCfopCst().completoParaEmissao());
        assertEquals("", comNcmCfopCst().descreverPendencias());
    }

    @Test
    void faltandoApenasUmCampoAPendenciaDizQual() {
        DadosFiscaisProduto semCfop = new DadosFiscaisProduto(
                Optional.of("61091000"), Optional.empty(), Optional.empty(),
                Optional.empty(), OrigemMercadoria.NACIONAL,
                Optional.of("102"), Optional.empty(), Optional.empty(), Optional.empty());

        assertFalse(semCfop.completoParaEmissao());
        assertEquals("CFOP", semCfop.descreverPendencias());
    }

    /** Strings em branco equivalem a ausência — evita "  " passar por preenchido. */
    @Test
    void normalizaValoresEmBrancoParaAusente() {
        DadosFiscaisProduto comBrancos = new DadosFiscaisProduto(
                Optional.of("   "), Optional.of(""), Optional.of(" 5102 "),
                Optional.of(""), null,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

        assertTrue(comBrancos.ncm().isEmpty());
        assertTrue(comBrancos.cest().isEmpty());
        assertEquals(Optional.of("5102"), comBrancos.cfop());
        assertEquals(OrigemMercadoria.NACIONAL, comBrancos.origem());
    }

    @Test
    void unidadeCaiNoPadraoQuandoAusente() {
        assertEquals("UN", DadosFiscaisProduto.vazio().unidadeOuPadrao());
    }

    /**
     * O layout exige o literal "SEM GTIN" quando não há código de barras de
     * fabricante. Mandar o código interno da loja nesse campo rejeita a nota.
     */
    @Test
    void gtinInvalidoOuAusenteViraSemGtin() {
        assertEquals("SEM GTIN", DadosFiscaisProduto.vazio().gtinOuSemGtin());
        assertEquals("SEM GTIN", comGtin("P3K9F2A1").gtinOuSemGtin());
        assertEquals("7891000315507", comGtin("7891000315507").gtinOuSemGtin());
    }

    private static DadosFiscaisProduto comNcmCfopCst() {
        return new DadosFiscaisProduto(
                Optional.of("61091000"), Optional.empty(), Optional.of("5102"),
                Optional.of("UN"), OrigemMercadoria.NACIONAL,
                Optional.of("102"), Optional.of("49"), Optional.of("49"), Optional.empty());
    }

    private static DadosFiscaisProduto comGtin(String gtin) {
        return new DadosFiscaisProduto(
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                OrigemMercadoria.NACIONAL,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(gtin));
    }
}
