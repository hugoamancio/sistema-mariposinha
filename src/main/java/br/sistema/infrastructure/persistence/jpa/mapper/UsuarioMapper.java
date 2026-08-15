package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.usuario.Usuario;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;

import java.util.Optional;

public final class UsuarioMapper {

    private UsuarioMapper() {
    }

    public static Usuario toDomain(UsuarioEntity entity) {
        return new Usuario(
                entity.getId(),
                entity.getNome(),
                entity.getLogin(),
                entity.getPapel(),
                entity.isAtivo(),
                entity.getTentativasFalha(),
                Optional.ofNullable(entity.getBloqueadoAte()),
                entity.getCriadoEm(),
                entity.getAtualizadoEm()
        );
    }

    public static UsuarioEntity toEntity(Usuario domain) {
        return toEntity(domain, "UNSET");
    }

    public static UsuarioEntity toEntity(Usuario domain, String senhaHash) {
        UsuarioEntity entity = new UsuarioEntity();
        entity.setId(domain.id());
        entity.setNome(domain.nome());
        entity.setLogin(domain.login());
        entity.setSenhaHash(senhaHash);
        entity.setPapel(domain.papel());
        entity.setAtivo(domain.ativo());
        entity.setTentativasFalha(domain.tentativasFalha());
        entity.setBloqueadoAte(domain.bloqueadoAte().orElse(null));
        entity.setCriadoEm(domain.criadoEm());
        entity.setAtualizadoEm(domain.atualizadoEm());
        return entity;
    }
}
