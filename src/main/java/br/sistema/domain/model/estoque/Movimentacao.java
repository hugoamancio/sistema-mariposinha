package br.sistema.domain.model.estoque;

import java.time.Instant;
import java.util.Optional;

public record Movimentacao(
        Long id,
        Long produtoId,
        TipoMovimentacao tipo,
        int quantidade,
        Long usuarioId,
        Optional<Long> vendaId,
        String observacao,
        Instant criadoEm
) {
}
