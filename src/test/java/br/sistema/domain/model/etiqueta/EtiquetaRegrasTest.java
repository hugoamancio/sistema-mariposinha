package br.sistema.domain.model.etiqueta;

import br.sistema.domain.model.produto.StatusProduto;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EtiquetaRegrasTest {

    @Test
    void validarProdutoParaEtiqueta_ativoComNome() {
        EtiquetaRegras.validarProdutoParaEtiqueta(StatusProduto.ATIVO, "Produto A");
    }

    @Test
    void validarProdutoParaEtiqueta_inativoRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> EtiquetaRegras.validarProdutoParaEtiqueta(StatusProduto.INATIVO, "Produto A"));
    }

    @Test
    void validarProdutoParaEtiqueta_nomeVazioRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> EtiquetaRegras.validarProdutoParaEtiqueta(StatusProduto.ATIVO, "   "));
    }

    @Test
    void validarCodigoUnico_naoExiste() {
        EtiquetaRegras.validarCodigoUnico(false);
    }

    @Test
    void validarCodigoUnico_jaExisteRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> EtiquetaRegras.validarCodigoUnico(true));
    }

    @Test
    void validarConteudoCodigoBarras_valido() {
        EtiquetaRegras.validarConteudoCodigoBarras("7891234567890");
    }

    @Test
    void validarConteudoCodigoBarras_vazioRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> EtiquetaRegras.validarConteudoCodigoBarras("  "));
    }

    @Test
    void validarConteudoCodigoBarras_muitoLongoRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> EtiquetaRegras.validarConteudoCodigoBarras("x".repeat(81)));
    }

    @Test
    void validarPodeImprimir_semImpressaoAnterior() {
        EtiquetaRegras.validarPodeImprimir(Optional.empty());
    }

    @Test
    void validarPodeImprimir_comImpressaoAnteriorPermiteIdempotencia() {
        EtiquetaRegras.validarPodeImprimir(Optional.of(Instant.now()));
    }

    @Test
    void validarPodeReimprimir_comImpressaoAnterior() {
        EtiquetaRegras.validarPodeReimprimir(Optional.of(Instant.now()));
    }

    @Test
    void validarPodeReimprimir_semImpressaoAnteriorRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> EtiquetaRegras.validarPodeReimprimir(Optional.empty()));
    }

    @Test
    void gerarCodigoEtiqueta_comIdentificadorUsaIdentificador() {
        String codigo = EtiquetaRegras.gerarCodigoEtiqueta(42L, Optional.of("  SKU-XYZ  "));
        assertEquals("SKU-XYZ", codigo);
    }

    @Test
    void gerarCodigoEtiqueta_semIdentificadorUsaPrefixoEtq() {
        String codigo = EtiquetaRegras.gerarCodigoEtiqueta(42L, Optional.empty());
        assertTrue(codigo.startsWith("ETQ-42-"));
    }

    @Test
    void resolverConteudoCodigoBarras_prefereCodigoBarras() {
        assertEquals("789",
                EtiquetaRegras.resolverConteudoCodigoBarras(Optional.of("789"), "COD-1"));
    }

    @Test
    void resolverConteudoCodigoBarras_fallbackCodigoProduto() {
        assertEquals("COD-1",
                EtiquetaRegras.resolverConteudoCodigoBarras(Optional.empty(), "COD-1"));
    }
}
