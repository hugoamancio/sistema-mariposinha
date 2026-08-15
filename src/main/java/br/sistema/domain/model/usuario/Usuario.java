package br.sistema.domain.model.usuario;

import java.time.Instant;
import java.util.Optional;

public record Usuario(
        Long id,
        String nome,
        String login,
        PapelUsuario papel,
        boolean ativo,
        int tentativasFalha,
        Optional<Instant> bloqueadoAte,
        Instant criadoEm,
        Instant atualizadoEm
) {
}
