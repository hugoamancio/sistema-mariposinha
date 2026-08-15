package br.sistema.domain.model.estoque;

import br.sistema.utils.Preconditions;

import java.time.Instant;

public record Estoque(
        Long id,
        Long produtoId,
        int quantidade,
        int quantidadeMinima,
        Instant atualizadoEm
) {
    public Estoque {
        Preconditions.checkArgument(quantidade >= 0, "quantidade", "quantidade must be >= 0");
    }
}
