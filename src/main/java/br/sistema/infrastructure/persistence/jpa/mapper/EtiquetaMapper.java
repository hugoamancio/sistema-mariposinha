package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.etiqueta.Etiqueta;
import br.sistema.infrastructure.persistence.jpa.entity.EtiquetaEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;

import java.util.Optional;

public final class EtiquetaMapper {

    private EtiquetaMapper() {
    }

    public static Etiqueta toDomain(EtiquetaEntity entity) {
        return new Etiqueta(
                entity.getId(),
                Optional.ofNullable(entity.getProduto()).map(ProdutoEntity::getId),
                entity.getCodigo(),
                entity.getGeradaEm(),
                Optional.ofNullable(entity.getImpressaEm())
        );
    }

    public static EtiquetaEntity toEntity(Etiqueta domain, ProdutoEntity produto) {
        EtiquetaEntity entity = new EtiquetaEntity();
        entity.setId(domain.id());
        entity.setProduto(produto);
        entity.setCodigo(domain.codigo());
        entity.setGeradaEm(domain.geradaEm());
        entity.setImpressaEm(domain.impressaEm().orElse(null));
        return entity;
    }
}
