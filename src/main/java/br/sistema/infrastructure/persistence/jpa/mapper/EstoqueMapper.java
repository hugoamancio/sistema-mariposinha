package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.estoque.Estoque;
import br.sistema.infrastructure.persistence.jpa.entity.EstoqueEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;

public final class EstoqueMapper {

    private EstoqueMapper() {
    }

    public static Estoque toDomain(EstoqueEntity entity) {
        return new Estoque(
                entity.getId(),
                entity.getProduto().getId(),
                entity.getQuantidade(),
                entity.getQuantidadeMinima(),
                entity.getAtualizadoEm()
        );
    }

    public static EstoqueEntity toEntity(Estoque domain, ProdutoEntity produto) {
        EstoqueEntity entity = new EstoqueEntity();
        entity.setId(domain.id());
        entity.setProduto(produto);
        entity.setQuantidade(domain.quantidade());
        entity.setQuantidadeMinima(domain.quantidadeMinima());
        entity.setAtualizadoEm(domain.atualizadoEm());
        return entity;
    }
}
