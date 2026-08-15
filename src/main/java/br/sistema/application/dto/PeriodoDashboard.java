package br.sistema.application.dto;

import br.sistema.domain.model.dashboard.DashboardRegras;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * Intervalo de datas do painel, inclusivo nas duas pontas.
 *
 * <p>Sabe também produzir o {@linkplain #anterior() período anterior} de mesma
 * duração, que é a base das comparações "↑ 8,4% vs. período anterior" — sem isso
 * cada tela inventaria a sua própria janela de comparação.
 */
public record PeriodoDashboard(LocalDate inicio, LocalDate fim) {

    public PeriodoDashboard {
        DashboardRegras.validarPeriodo(inicio, fim);
    }

    public static PeriodoDashboard de(LocalDate inicio, LocalDate fim) {
        return new PeriodoDashboard(inicio, fim);
    }

    public static PeriodoDashboard dia(LocalDate dia) {
        return new PeriodoDashboard(dia, dia);
    }

    /** Quantidade de dias cobertos, contando início e fim. */
    public long dias() {
        return ChronoUnit.DAYS.between(inicio, fim) + 1;
    }

    /** Instante inicial (00:00 do primeiro dia). */
    public Instant inicioEm(ZoneId zone) {
        return inicio.atStartOfDay(zone).toInstant();
    }

    /** Instante final <b>exclusivo</b> (00:00 do dia seguinte ao fim). */
    public Instant fimEm(ZoneId zone) {
        return fim.plusDays(1).atStartOfDay(zone).toInstant();
    }

    /**
     * Janela imediatamente anterior, de mesma duração — 30 dias comparam com os 30
     * dias anteriores, hoje compara com ontem.
     */
    public PeriodoDashboard anterior() {
        long dias = dias();
        return new PeriodoDashboard(inicio.minusDays(dias), inicio.minusDays(1));
    }
}
