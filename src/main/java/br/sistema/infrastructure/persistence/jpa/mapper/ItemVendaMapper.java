package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.infrastructure.persistence.jpa.entity.ItemVendaEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;

public final class ItemVendaMapper {

    private ItemVendaMapper() {
    }

    public static ItemVenda toDomain(ItemVendaEntity entity) {
        return new ItemVenda(
                entity.getId(),
                entity.getVenda().getId(),
                entity.getProduto().getId(),
                entity.getQuantidade(),
                entity.getPrecoUnitario(),
                entity.getDescontoLinha(),
                entity.getTotalLinha()
        );
    }

    public static ItemVendaEntity toEntity(ItemVenda domain, VendaEntity venda, ProdutoEntity produto) {
        ItemVendaEntity entity = new ItemVendaEntity();
        entity.setId(domain.id());
        entity.setVenda(venda);
        entity.setProduto(produto);
        entity.setQuantidade(domain.quantidade());
        entity.setPrecoUnitario(domain.precoUnitario());
        entity.setDescontoLinha(domain.descontoLinha());
        entity.setTotalLinha(domain.totalLinha());
        return entity;
    }
}
