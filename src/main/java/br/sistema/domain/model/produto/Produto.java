package br.sistema.domain.model.produto;

import br.sistema.utils.Preconditions;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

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
        Instant atualizadoEm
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
    }
}
