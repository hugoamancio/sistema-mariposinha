package br.sistema.application.auth;

import br.sistema.domain.model.usuario.PapelUsuario;
import br.sistema.domain.model.usuario.Usuario;

import java.time.Instant;
import java.util.Objects;

public record SessionContext(
        long usuarioId,
        String login,
        String nome,
        PapelUsuario papel,
        Instant autenticadoEm
) {

    public static SessionContext from(Usuario usuario) {
        Objects.requireNonNull(usuario, "usuario");
        Long id = Objects.requireNonNull(usuario.id(), "usuario id");
        return new SessionContext(
                id,
                usuario.login(),
                usuario.nome(),
                usuario.papel(),
                Instant.now()
        );
    }
}
