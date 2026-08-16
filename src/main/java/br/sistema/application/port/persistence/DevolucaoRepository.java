package br.sistema.application.port.persistence;

import br.sistema.domain.model.devolucao.Devolucao;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Persistência de devoluções/trocas.
 */
public interface DevolucaoRepository {

    /**
     * Grava a devolução e devolve os itens ao estoque <b>na mesma transação</b>
     * (incremento de saldo + movimentação ENTRADA + sincronização da quantidade
     * no produto). Se qualquer parte falhar, nada é gravado — nunca pode
     * existir devolução registrada sem estoque ajustado, nem o contrário.
     */
    Devolucao registrar(Devolucao devolucao);

    List<Devolucao> listarPorVenda(Long vendaId);

    List<Devolucao> listarRecentes(int limite);

    /**
     * Quanto de cada item da venda já voltou, indexado por {@code itemVendaId}.
     * É a base da regra "não devolver mais do que foi vendido".
     */
    Map<Long, Integer> quantidadesDevolvidasPorItem(Long vendaId);

    /** Total devolvido num intervalo — usado no fechamento do dia e no dashboard. */
    ResumoDevolucoes resumoPeriodo(Instant inicio, Instant fim);

    /**
     * @param quantidade número de operações de devolução/troca
     * @param unidades   peças devolvidas (soma dos itens)
     * @param valorTotal valor devolvido
     */
    record ResumoDevolucoes(long quantidade, long unidades, BigDecimal valorTotal) {

        public static final ResumoDevolucoes VAZIO =
                new ResumoDevolucoes(0, 0, BigDecimal.ZERO);
    }
}
