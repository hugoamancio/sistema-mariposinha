package br.sistema.application.dto;

import java.math.BigDecimal;

public record ProdutoRankingLinha(
        long produtoId,
        String nome,
        long quantidadeVendida,
        BigDecimal valorTotal
) {
}
