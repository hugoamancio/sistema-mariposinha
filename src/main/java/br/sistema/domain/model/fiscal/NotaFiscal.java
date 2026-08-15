package br.sistema.domain.model.fiscal;

import java.time.Instant;
import java.util.Optional;

public record NotaFiscal(
        Long id,
        Long vendaId,
        String numero,
        String serie,
        StatusNotaFiscal status,
        Optional<String> chaveAcesso,
        Optional<String> xmlPath,
        Optional<Instant> emitidaEm,
        Instant criadoEm
) {
}
