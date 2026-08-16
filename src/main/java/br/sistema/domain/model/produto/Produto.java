package br.sistema.domain.model.produto;

import br.sistema.domain.model.fiscal.DadosFiscaisProduto;
import br.sistema.utils.Preconditions;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/**
 * Produto do catálogo.
 *
 * <p>⚠️ Ao reconstruir um produto existente (mudar quantidade, status etc.),
 * use o construtor canônico repassando {@code dadosFiscais} e
 * {@code garantiaDias} do original. As formas reduzidas zeram esses campos —
 * existem só para código legado e testes que nunca os preencheram.
 *
 * <p>{@code precoCusto} segue {@code >= 0} com uma convenção: <b>0 significa
 * "custo não informado"</b>, e cálculos de CMV/margem devem excluir o produto
 * em vez de tratá-lo como custo zero (o que inflaria o lucro aparente).
 */
public record Produto(
        Long id,
        String nome,
        String codigo,
        Optional<String> codigoBarras,
        Optional<String> categoria,
        Optional<String> marca,
        Optional<String> cor,
        Optional<String> tamanho,
        int quantidade,
        BigDecimal precoCusto,
        BigDecimal precoVenda,
        Optional<BigDecimal> margemLucro,
        Optional<String> descricao,
        StatusProduto status,
        Optional<String> imagemPath,
        Optional<String> identificadorEtiqueta,
        Instant criadoEm,
        Instant atualizadoEm,
        DadosFiscaisProduto dadosFiscais,
        Optional<Integer> garantiaDias
) {
    public Produto {
        Preconditions.checkArgument(nome != null && !nome.isBlank(), "nome", "nome must not be blank");
        Preconditions.checkArgument(codigo != null && !codigo.isBlank(), "codigo", "codigo must not be blank");
        Preconditions.checkArgument(
                precoVenda != null && precoVenda.signum() >= 0,
                "precoVenda",
                "precoVenda must be >= 0"
        );
        Preconditions.checkArgument(quantidade >= 0, "quantidade", "quantidade must be >= 0");
        // Ausência de classificação fiscal é estado válido: todo produto
        // cadastrado antes da integração fiscal está nessa situação. O bloqueio
        // acontece na emissão da nota, não no cadastro.
        dadosFiscais = dadosFiscais == null ? DadosFiscaisProduto.vazio() : dadosFiscais;
        garantiaDias = garantiaDias == null ? Optional.empty() : garantiaDias;
    }

    /** Forma com dados fiscais mas sem garantia (chamadas anteriores à V6). */
    public Produto(
            Long id,
            String nome,
            String codigo,
            Optional<String> codigoBarras,
            Optional<String> categoria,
            Optional<String> marca,
            Optional<String> cor,
            Optional<String> tamanho,
            int quantidade,
            BigDecimal precoCusto,
            BigDecimal precoVenda,
            Optional<BigDecimal> margemLucro,
            Optional<String> descricao,
            StatusProduto status,
            Optional<String> imagemPath,
            Optional<String> identificadorEtiqueta,
            Instant criadoEm,
            Instant atualizadoEm,
            DadosFiscaisProduto dadosFiscais
    ) {
        this(id, nome, codigo, codigoBarras, categoria, marca, cor, tamanho, quantidade,
                precoCusto, precoVenda, margemLucro, descricao, status, imagemPath,
                identificadorEtiqueta, criadoEm, atualizadoEm, dadosFiscais, Optional.empty());
    }

    /** Forma sem classificação fiscal nem garantia — cadastro puramente comercial. */
    public Produto(
            Long id,
            String nome,
            String codigo,
            Optional<String> codigoBarras,
            Optional<String> categoria,
            Optional<String> marca,
            Optional<String> cor,
            Optional<String> tamanho,
            int quantidade,
            BigDecimal precoCusto,
            BigDecimal precoVenda,
            Optional<BigDecimal> margemLucro,
            Optional<String> descricao,
            StatusProduto status,
            Optional<String> imagemPath,
            Optional<String> identificadorEtiqueta,
            Instant criadoEm,
            Instant atualizadoEm
    ) {
        this(id, nome, codigo, codigoBarras, categoria, marca, cor, tamanho, quantidade,
                precoCusto, precoVenda, margemLucro, descricao, status, imagemPath,
                identificadorEtiqueta, criadoEm, atualizadoEm, DadosFiscaisProduto.vazio(),
                Optional.empty());
    }

    /** {@code true} se este produto pode compor uma nota fiscal. */
    public boolean aptoParaNotaFiscal() {
        return dadosFiscais.completoParaEmissao();
    }

    /** {@code true} se o custo foi informado (0 = não informado, fora do CMV). */
    public boolean temCustoInformado() {
        return precoCusto != null && precoCusto.signum() > 0;
    }

    /**
     * Cópia deste produto com outra quantidade — preserva todos os demais
     * campos. É o caminho certo para sincronizar a quantidade após um movimento
     * de estoque; reconstruir na mão com uma forma reduzida do construtor já
     * apagou dados fiscais uma vez.
     */
    public Produto comQuantidade(int novaQuantidade, Instant novoAtualizadoEm) {
        return new Produto(id, nome, codigo, codigoBarras, categoria, marca, cor, tamanho,
                novaQuantidade, precoCusto, precoVenda, margemLucro, descricao, status,
                imagemPath, identificadorEtiqueta, criadoEm, novoAtualizadoEm,
                dadosFiscais, garantiaDias);
    }
}
