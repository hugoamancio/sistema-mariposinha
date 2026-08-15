package br.sistema.application.dto;

import java.math.BigDecimal;

/**
 * O que o gráfico principal está mostrando.
 *
 * <p>O painel tem <b>um</b> gráfico; trocar de métrica troca a série exibida, não
 * o gráfico. Por isso cada métrica sabe extrair seu valor de um
 * {@link PontoDashboard} — o mesmo ponto alimenta as quatro.
 */
public enum MetricaDashboard {

    FATURAMENTO("Faturamento", true) {
        @Override
        public BigDecimal valor(PontoDashboard ponto) {
            return ponto.faturamento();
        }

        @Override
        public BigDecimal valor(IndicadoresPeriodo indicadores) {
            return indicadores.faturamento();
        }
    },
    VENDAS("Vendas", false) {
        @Override
        public BigDecimal valor(PontoDashboard ponto) {
            return BigDecimal.valueOf(ponto.vendas());
        }

        @Override
        public BigDecimal valor(IndicadoresPeriodo indicadores) {
            return BigDecimal.valueOf(indicadores.vendas());
        }
    },
    PRODUTOS_VENDIDOS("Produtos", false) {
        @Override
        public BigDecimal valor(PontoDashboard ponto) {
            return BigDecimal.valueOf(ponto.unidades());
        }

        @Override
        public BigDecimal valor(IndicadoresPeriodo indicadores) {
            return BigDecimal.valueOf(indicadores.unidades());
        }
    },
    TICKET_MEDIO("Ticket médio", true) {
        @Override
        public BigDecimal valor(PontoDashboard ponto) {
            return ponto.ticketMedio();
        }

        @Override
        public BigDecimal valor(IndicadoresPeriodo indicadores) {
            return indicadores.ticketMedio();
        }
    };

    private final String rotulo;
    private final boolean monetaria;

    MetricaDashboard(String rotulo, boolean monetaria) {
        this.rotulo = rotulo;
        this.monetaria = monetaria;
    }

    public String rotulo() {
        return rotulo;
    }

    /** Se o valor é dinheiro (formata como R$) ou contagem (número inteiro). */
    public boolean monetaria() {
        return monetaria;
    }

    public abstract BigDecimal valor(PontoDashboard ponto);

    public abstract BigDecimal valor(IndicadoresPeriodo indicadores);
}
