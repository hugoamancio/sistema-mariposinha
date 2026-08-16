package br.sistema.application.port.persistence;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Agregações de custo de mercadoria.
 *
 * <p>Todas as contas seguem a convenção da V6: <b>custo zero = custo não
 * informado</b>, e o produto fica <b>fora</b> do cálculo. Incluí-lo como custo
 * zero inflaria o lucro aparente — pior que não ter o número é ter um número
 * que parece bom e está errado.
 */
public interface CmvRepository {

    /**
     * CMV do período: soma de (quantidade vendida × custo do produto) das
     * vendas concluídas, <b>menos</b> o que voltou por devolução no mesmo
     * período. Só produtos com custo informado.
     */
    BigDecimal cmvPeriodo(Instant inicio, Instant fim);

    /** Valor do estoque atual a preço de custo (só produtos com custo informado). */
    BigDecimal valorEstoqueACusto();

    /** Produtos ativos sem custo informado — o "fora da conta" que a tela avisa. */
    long contarProdutosAtivosSemCusto();

    /** Produtos ativos com custo informado. */
    long contarProdutosAtivosComCusto();
}
