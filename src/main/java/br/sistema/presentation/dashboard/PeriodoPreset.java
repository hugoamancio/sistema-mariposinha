package br.sistema.presentation.dashboard;

import br.sistema.application.dto.PeriodoDashboard;

import java.time.LocalDate;

/**
 * Períodos prontos do seletor do painel.
 *
 * <p>Cada um sabe se resolver em um {@link PeriodoDashboard} a partir da data de
 * hoje, de modo que a tela não repita aritmética de calendário.
 * {@link #PERSONALIZADO} é o único que depende dos dois campos de data.
 */
enum PeriodoPreset {

    HOJE("Hoje") {
        @Override
        PeriodoDashboard resolver(LocalDate hoje) {
            return PeriodoDashboard.dia(hoje);
        }
    },
    ONTEM("Ontem") {
        @Override
        PeriodoDashboard resolver(LocalDate hoje) {
            return PeriodoDashboard.dia(hoje.minusDays(1));
        }
    },
    ULTIMOS_7_DIAS("Últimos 7 dias") {
        @Override
        PeriodoDashboard resolver(LocalDate hoje) {
            return PeriodoDashboard.de(hoje.minusDays(6), hoje);
        }
    },
    ULTIMOS_30_DIAS("Últimos 30 dias") {
        @Override
        PeriodoDashboard resolver(LocalDate hoje) {
            return PeriodoDashboard.de(hoje.minusDays(29), hoje);
        }
    },
    ESTE_MES("Este mês") {
        @Override
        PeriodoDashboard resolver(LocalDate hoje) {
            return PeriodoDashboard.de(hoje.withDayOfMonth(1), hoje);
        }
    },
    MES_ANTERIOR("Mês anterior") {
        @Override
        PeriodoDashboard resolver(LocalDate hoje) {
            LocalDate primeiroDoAnterior = hoje.withDayOfMonth(1).minusMonths(1);
            return PeriodoDashboard.de(
                    primeiroDoAnterior,
                    primeiroDoAnterior.withDayOfMonth(primeiroDoAnterior.lengthOfMonth()));
        }
    },
    ESTE_ANO("Este ano") {
        @Override
        PeriodoDashboard resolver(LocalDate hoje) {
            return PeriodoDashboard.de(hoje.withDayOfYear(1), hoje);
        }
    },
    PERSONALIZADO("Personalizado") {
        @Override
        PeriodoDashboard resolver(LocalDate hoje) {
            // Sem datas escolhidas ainda: cai no mês corrente até o usuário informar.
            return ESTE_MES.resolver(hoje);
        }

        @Override
        boolean exigeDatas() {
            return true;
        }
    };

    private final String rotulo;

    PeriodoPreset(String rotulo) {
        this.rotulo = rotulo;
    }

    abstract PeriodoDashboard resolver(LocalDate hoje);

    /** Se este preset revela os campos de data inicial/final. */
    boolean exigeDatas() {
        return false;
    }

    @Override
    public String toString() {
        return rotulo;
    }
}
