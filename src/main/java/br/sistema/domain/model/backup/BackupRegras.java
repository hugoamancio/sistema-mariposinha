package br.sistema.domain.model.backup;

import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Regras de backup local automático (SDD §26.1): retenção, diretório e agendamento.
 */
public final class BackupRegras {

    public static final int RETENCAO_PADRAO = 7;
    public static final int RETENCAO_MIN = 1;
    public static final int RETENCAO_MAX = 365;

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault());

    private BackupRegras() {
    }

    public static void validarRetencao(int manter) {
        if (manter < RETENCAO_MIN || manter > RETENCAO_MAX) {
            throw new IllegalArgumentException(
                    "Retenção de backups deve estar entre " + RETENCAO_MIN + " e " + RETENCAO_MAX);
        }
    }

    public static void validarDiretorio(Path dir) {
        if (dir == null) {
            throw new IllegalArgumentException("Diretório de backup é obrigatório");
        }
    }

    public static void validarHoraAgendada(int hour) {
        if (hour < 0 || hour > 23) {
            throw new IllegalArgumentException("Hora de agendamento deve estar entre 0 e 23");
        }
    }

    public static String nomeArquivoBackup(String versao, Instant quando) {
        String versaoSanitizada = versao == null || versao.isBlank()
                ? "dev"
                : versao.replaceAll("[^a-zA-Z0-9._-]", "-");
        return "sistema-" + versaoSanitizada + "-" + TIMESTAMP.format(quando) + ".zip";
    }
}
