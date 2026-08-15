package br.sistema.application.port.persistence;

import java.time.Instant;

public record EstoqueResumo(
        long estoqueId,
        long produtoId,
        String codigoProduto,
        String nomeProduto,
        String categoria,
        int quantidade,
        int quantidadeMinima,
        Instant atualizadoEm
) {
}
