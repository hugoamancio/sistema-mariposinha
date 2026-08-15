package br.sistema.domain.model.etiqueta;

import java.time.Instant;
import java.util.Optional;

public record Etiqueta(
        Long id,
        Optional<Long> produtoId,
        String codigo,
        Instant geradaEm,
        Optional<Instant> impressaEm
) {
}
