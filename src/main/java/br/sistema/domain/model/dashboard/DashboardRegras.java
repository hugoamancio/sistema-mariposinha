package br.sistema.domain.model.dashboard;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Regras de consulta do painel administrativo (SDD §14.3).
 * <p>
 * Indicadores financeiros exigem {@code VER_RELATORIO_FINANCEIRO} na camada de aplicação.
 */
public final class DashboardRegras {

    public static final int LIMITE_MAX = 100;
    public static final int PERIODO_MAX_DIAS = 366;

    /** Acima disso, o eixo por dia fica ilegível e passamos a agrupar por mês. */
    public static final int MAX_DIAS_POR_DIA = 62;

    /** Blocos complementares simultâneos. Mais que isso e o painel volta a poluir. */
    public static final int MAX_BLOCOS_SECUNDARIOS = 2;

    private DashboardRegras() {
    }

    /**
     * Passo do eixo do tempo para um período.
     *
     * <p>Um único dia (hoje, ontem) rende poucos pontos e se lê melhor por hora;
     * até ~2 meses cabe por dia; períodos longos como "este ano" só ficam legíveis
     * agrupados por mês.
     */
    public static Granularidade granularidadePara(LocalDate inicio, LocalDate fim) {
        validarPeriodo(inicio, fim);
        long dias = ChronoUnit.DAYS.between(inicio, fim) + 1;
        if (dias <= 1) {
            return Granularidade.HORA;
        }
        if (dias <= MAX_DIAS_POR_DIA) {
            return Granularidade.DIA;
        }
        return Granularidade.MES;
    }

    /**
     * Variação percentual entre dois períodos.
     *
     * <p>Devolve vazio quando o período anterior é zero: não existe "x% a mais que
     * nada", e inventar 100% mentiria sobre um dado real. A tela simplesmente não
     * mostra comparação nesse caso.
     */
    public static java.util.Optional<java.math.BigDecimal> variacaoPercentual(
            java.math.BigDecimal atual, java.math.BigDecimal anterior) {
        if (atual == null || anterior == null || anterior.signum() == 0) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(atual.subtract(anterior)
                .multiply(new java.math.BigDecimal("100"))
                .divide(anterior.abs(), 1, java.math.RoundingMode.HALF_UP));
    }

    /** Rejeita mais blocos complementares do que o painel comporta. */
    public static void validarQuantidadeBlocos(int quantidade) {
        if (quantidade < 0) {
            throw new IllegalArgumentException("Quantidade de blocos não pode ser negativa");
        }
        if (quantidade > MAX_BLOCOS_SECUNDARIOS) {
            throw new IllegalArgumentException(
                    "No máximo " + MAX_BLOCOS_SECUNDARIOS + " blocos complementares por vez");
        }
    }

    public static void validarPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio == null || fim == null) {
            throw new IllegalArgumentException("Datas de início e fim são obrigatórias");
        }
        if (fim.isBefore(inicio)) {
            throw new IllegalArgumentException("Data fim não pode ser anterior à data início");
        }
        long dias = ChronoUnit.DAYS.between(inicio, fim) + 1;
        if (dias > PERIODO_MAX_DIAS) {
            throw new IllegalArgumentException(
                    "Período não pode exceder " + PERIODO_MAX_DIAS + " dias");
        }
    }

    public static void validarLimiteConsulta(int limite) {
        if (limite < 1 || limite > LIMITE_MAX) {
            throw new IllegalArgumentException(
                    "Limite de consulta deve estar entre 1 e " + LIMITE_MAX);
        }
    }

    public static void validarDataReferencia(LocalDate data) {
        if (data == null) {
            throw new IllegalArgumentException("Data de referência é obrigatória");
        }
        LocalDate limite = LocalDate.now().plusDays(1);
        if (data.isAfter(limite)) {
            throw new IllegalArgumentException("Data de referência não pode estar no futuro distante");
        }
    }
}
