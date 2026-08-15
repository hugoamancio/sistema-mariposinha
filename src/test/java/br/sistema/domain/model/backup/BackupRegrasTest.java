package br.sistema.domain.model.backup;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackupRegrasTest {

    @Test
    void validarRetencao_limites() {
        BackupRegras.validarRetencao(1);
        BackupRegras.validarRetencao(365);
        BackupRegras.validarRetencao(BackupRegras.RETENCAO_PADRAO);
    }

    @Test
    void validarRetencao_zeroRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> BackupRegras.validarRetencao(0));
    }

    @Test
    void validarRetencao_acimaMaxRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> BackupRegras.validarRetencao(366));
    }

    @Test
    void validarHoraAgendada_0e23() {
        BackupRegras.validarHoraAgendada(0);
        BackupRegras.validarHoraAgendada(23);
    }

    @Test
    void validarHoraAgendada_negativaRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> BackupRegras.validarHoraAgendada(-1));
    }

    @Test
    void validarHoraAgendada_24Rejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> BackupRegras.validarHoraAgendada(24));
    }

    @Test
    void validarDiretorio_nullRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> BackupRegras.validarDiretorio(null));
    }

    @Test
    void validarDiretorio_absolutoOk() {
        assertDoesNotThrow(() -> BackupRegras.validarDiretorio(Path.of("C:/temp/backups").toAbsolutePath()));
    }

    @Test
    void nomeArquivoBackup_contemVersaoETimestamp() {
        Instant quando = Instant.parse("2026-05-24T02:00:01Z");
        String nome = BackupRegras.nomeArquivoBackup("1.0-SNAPSHOT", quando);
        assertTrue(nome.startsWith("sistema-1.0-SNAPSHOT-"));
        assertTrue(nome.endsWith(".zip"));
        assertTrue(nome.matches("sistema-1\\.0-SNAPSHOT-\\d{8}-\\d{6}\\.zip"));
    }
}
