package br.sistema.application.dto;

import java.math.BigDecimal;

/**
 * Os quatro números do topo do painel para uma janela de tempo.
 *
 * <p>É usado tanto para o período escolhido quanto para o período anterior — a
 * comparação percentual é a diferença entre duas instâncias destas.
 */
public record IndicadoresPeriodo(
        BigDecimal faturamento,
        long vendas,
        BigDecimal ticketMedio,
        long unidades
) {

    public static IndicadoresPeriodo vazio() {
        return new IndicadoresPeriodo(
                BigDecimal.ZERO.setScale(2),
                0L,
                BigDecimal.ZERO.setScale(2),
                0L);
    }

    /** Sem nenhuma venda no período: a tela mostra estado vazio em vez de gráfico. */
    public boolean semMovimento() {
        return vendas == 0;
    }
}
