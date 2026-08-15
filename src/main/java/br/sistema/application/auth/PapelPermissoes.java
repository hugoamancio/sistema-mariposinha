package br.sistema.application.auth;

import br.sistema.domain.model.usuario.PapelUsuario;

import java.util.EnumSet;
import java.util.Set;

/**
 * Static RBAC matrix per SDD §15.1.
 */
public final class PapelPermissoes {

    private static final Set<Permissao> ADMIN_PERMISSOES = EnumSet.allOf(Permissao.class);

    private static final Set<Permissao> VENDEDOR_PERMISSOES = EnumSet.of(
            Permissao.REALIZAR_VENDA,
            Permissao.CONSULTAR_PRODUTO,
            Permissao.EMITIR_NOTA
    );

    private PapelPermissoes() {
    }

    public static boolean possui(PapelUsuario papel, Permissao permissao) {
        return de(papel).contains(permissao);
    }

    public static Set<Permissao> de(PapelUsuario papel) {
        return switch (papel) {
            case ADMINISTRADOR -> Set.copyOf(ADMIN_PERMISSOES);
            case VENDEDOR -> Set.copyOf(VENDEDOR_PERMISSOES);
        };
    }
}
