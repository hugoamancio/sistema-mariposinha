package br.sistema.domain.model.auditoria;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Regras de consulta do log de auditoria (SDD §27.2).
 * <p>
 * Consultas utilizam o índice {@code idx_log_auditoria_criado} em {@code log_auditoria}.
 */
public final class AuditoriaRegras {

    public static final int LIMITE_MAX = 500;
    public static final int PERIODO_MAX_DIAS = 366;

    private AuditoriaRegras() {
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

    public static void validarLimite(int limite) {
        if (limite < 1 || limite > LIMITE_MAX) {
            throw new IllegalArgumentException(
                    "Limite de consulta deve estar entre 1 e " + LIMITE_MAX);
        }
    }
}
