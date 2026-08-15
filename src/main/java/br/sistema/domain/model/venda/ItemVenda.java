package br.sistema.domain.model.venda;

import br.sistema.utils.Preconditions;

import java.math.BigDecimal;

public record ItemVenda(
        Long id,
        Long vendaId,
        Long produtoId,
        int quantidade,
        BigDecimal precoUnitario,
        BigDecimal descontoLinha,
        BigDecimal totalLinha
) {
    public ItemVenda {
        Preconditions.checkArgument(quantidade > 0, "quantidade", "quantidade must be > 0");
    }
}
