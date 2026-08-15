package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.auditoria.LogAuditoria;
import br.sistema.infrastructure.persistence.jpa.entity.LogAuditoriaEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;

import java.util.Optional;

public final class LogAuditoriaMapper {

    private LogAuditoriaMapper() {
    }

    public static LogAuditoria toDomain(LogAuditoriaEntity entity) {
        return new LogAuditoria(
                entity.getId(),
                Optional.ofNullable(entity.getUsuario()).map(UsuarioEntity::getId),
                entity.getAcao(),
                entity.getEntidade(),
                entity.getEntidadeId(),
                entity.getResultado(),
                entity.getMaquina(),
                entity.getDetalhes(),
                entity.getCriadoEm()
        );
    }

    public static LogAuditoriaEntity toEntity(LogAuditoria domain, UsuarioEntity usuario) {
        LogAuditoriaEntity entity = new LogAuditoriaEntity();
        entity.setId(domain.id());
        entity.setUsuario(usuario);
        entity.setAcao(domain.acao());
        entity.setEntidade(domain.entidade());
        entity.setEntidadeId(domain.entidadeId());
        entity.setResultado(domain.resultado());
        entity.setMaquina(domain.maquina());
        entity.setDetalhes(domain.detalhes());
        entity.setCriadoEm(domain.criadoEm());
        return entity;
    }
}
