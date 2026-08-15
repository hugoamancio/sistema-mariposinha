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

    private DashboardRegras() {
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
