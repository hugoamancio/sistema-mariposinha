package br.sistema.application.dto;

import java.time.Instant;
import java.util.Optional;

public record AuditoriaLinha(
        long id,
        Optional<String> usuarioLogin,
        String acao,
        Optional<String> entidade,
        Optional<Long> entidadeId,
        String resultado,
        Optional<String> maquina,
        Optional<String> detalhes,
        Instant criadoEm
) {
}
