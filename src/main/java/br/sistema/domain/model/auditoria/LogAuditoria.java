package br.sistema.domain.model.auditoria;

import java.time.Instant;
import java.util.Optional;

public record LogAuditoria(
        Long id,
        Optional<Long> usuarioId,
        String acao,
        String entidade,
        Long entidadeId,
        String resultado,
        String maquina,
        String detalhes,
        Instant criadoEm
) {
}
