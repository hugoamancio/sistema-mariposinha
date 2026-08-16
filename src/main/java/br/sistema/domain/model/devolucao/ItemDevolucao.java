package br.sistema.domain.model.devolucao;

import br.sistema.utils.Preconditions;

import java.math.BigDecimal;

/**
 * Um item devolvido, sempre amarrado ao item da venda original.
 *
 * <p>O vínculo com {@code itemVendaId} não é burocracia: é o que permite saber
 * quanto de cada linha já foi devolvido e barrar a segunda devolução da mesma
 * peça. O valor unitário é o <b>efetivamente pago</b> (com o desconto da venda
 * diluído), não o preço de tabela — devolver pelo preço cheio de um item vendido
 * com desconto seria dar dinheiro ao cliente.
 */
public record ItemDevolucao(
        Long id,
        Long itemVendaId,
        Long produtoId,
        int quantidade,
        BigDecimal valorUnitario,
        BigDecimal totalLinha
) {
    public ItemDevolucao {
        Preconditions.checkArgument(quantidade > 0, "quantidade", "quantidade must be > 0");
        Preconditions.checkArgument(
                valorUnitario != null && valorUnitario.signum() >= 0,
                "valorUnitario", "valorUnitario must be >= 0");
        Preconditions.checkArgument(
                totalLinha != null && totalLinha.signum() >= 0,
                "totalLinha", "totalLinha must be >= 0");
    }
}
