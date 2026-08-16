package br.sistema.domain.model.devolucao;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Uma devolução ou troca registrada.
 *
 * <p>É registro imutável, como venda concluída: não se edita uma devolução —
 * se foi registrada errada, o acerto é outra operação. Os itens voltam ao
 * estoque na mesma transação que grava este registro (responsabilidade do
 * adapter de persistência), para que nunca exista devolução sem estoque
 * ajustado nem estoque ajustado sem devolução que o explique.
 */
public record Devolucao(
        Long id,
        Long vendaId,
        Long usuarioId,
        TipoDevolucao tipo,
        FormaReembolso formaReembolso,
        Optional<String> motivo,
        BigDecimal valorTotal,
        Instant criadoEm,
        List<ItemDevolucao> itens
) {
    public Devolucao {
        itens = itens == null ? List.of() : List.copyOf(itens);
        motivo = motivo == null ? Optional.empty() : motivo;
        tipo = tipo == null ? TipoDevolucao.DEVOLUCAO : tipo;
        formaReembolso = formaReembolso == null ? FormaReembolso.DINHEIRO : formaReembolso;
    }
}
