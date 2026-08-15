package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.configuracao.Configuracao;
import br.sistema.infrastructure.persistence.jpa.entity.ConfiguracaoEntity;

public final class ConfiguracaoMapper {

    private ConfiguracaoMapper() {
    }

    public static Configuracao toDomain(ConfiguracaoEntity entity) {
        return new Configuracao(
                entity.getId(),
                entity.getChave(),
                entity.getValor(),
                entity.getDescricao(),
                entity.getAtualizadoEm()
        );
    }

    public static ConfiguracaoEntity toEntity(Configuracao domain) {
        ConfiguracaoEntity entity = new ConfiguracaoEntity();
        entity.setId(domain.id());
        entity.setChave(domain.chave());
        entity.setValor(domain.valor());
        entity.setDescricao(domain.descricao());
        entity.setAtualizadoEm(domain.atualizadoEm());
        return entity;
    }
}
