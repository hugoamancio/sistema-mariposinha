package br.sistema.domain.model.etiqueta;

import br.sistema.domain.model.produto.StatusProduto;

import java.time.Instant;
import java.util.Optional;

/**
 * Pure label business rules (SDD §13.2).
 */
public final class EtiquetaRegras {

    private static final int MAX_CONTEUDO_CODIGO_BARRAS = 80;

    private EtiquetaRegras() {
    }

    /**
     * Produto deve estar ativo e com nome para geração de etiqueta.
     */
    public static void validarProdutoParaEtiqueta(StatusProduto status, String nome) {
        if (status != StatusProduto.ATIVO) {
            throw new IllegalArgumentException(
                    "Etiqueta só pode ser gerada para produto ativo (status atual: " + status + ")");
        }
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Nome do produto é obrigatório para gerar etiqueta");
        }
    }

    /**
     * Código da etiqueta deve ser único no cadastro.
     */
    public static void validarCodigoUnico(boolean codigoJaExiste) {
        if (codigoJaExiste) {
            throw new IllegalArgumentException("Já existe etiqueta com este código");
        }
    }

    public static void validarConteudoCodigoBarras(String conteudo) {
        if (conteudo == null || conteudo.isBlank()) {
            throw new IllegalArgumentException("Conteúdo do código de barras não pode ser vazio");
        }
        if (conteudo.length() > MAX_CONTEUDO_CODIGO_BARRAS) {
            throw new IllegalArgumentException(
                    "Conteúdo do código de barras não pode exceder " + MAX_CONTEUDO_CODIGO_BARRAS + " caracteres");
        }
    }

    public static void validarPodeImprimir(Optional<Instant> impressaEm) {
        // Primeira impressão (vazio) ou reimpressão idempotente (já impressa) — sem restrição aqui.
    }

    public static void validarPodeReimprimir(Optional<Instant> impressaEm) {
        if (impressaEm.isEmpty()) {
            throw new IllegalArgumentException(
                    "Reimpressão permitida apenas para etiqueta já impressa");
        }
    }

    public static String gerarCodigoEtiqueta(long produtoId, Optional<String> identificadorEtiqueta) {
        if (identificadorEtiqueta.isPresent() && !identificadorEtiqueta.get().isBlank()) {
            return identificadorEtiqueta.get().trim();
        }
        return "ETQ-" + produtoId + "-" + System.nanoTime();
    }

    public static String resolverConteudoCodigoBarras(Optional<String> codigoBarras, String codigoProduto) {
        if (codigoBarras.isPresent() && !codigoBarras.get().isBlank()) {
            return codigoBarras.get().trim();
        }
        return codigoProduto;
    }
}
