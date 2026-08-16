package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.devolucao.Devolucao;
import br.sistema.domain.model.devolucao.ItemDevolucao;
import br.sistema.infrastructure.persistence.jpa.entity.DevolucaoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ItemDevolucaoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class DevolucaoMapper {

    private DevolucaoMapper() {
    }

    public static Devolucao toDomain(DevolucaoEntity entity) {
        List<ItemDevolucao> itens = new ArrayList<>();
        for (ItemDevolucaoEntity item : entity.getItens()) {
            itens.add(new ItemDevolucao(
                    item.getId(),
                    item.getItemVendaId(),
                    item.getProdutoId(),
                    item.getQuantidade(),
                    item.getValorUnitario(),
                    item.getTotalLinha()));
        }
        return new Devolucao(
                entity.getId(),
                entity.getVenda().getId(),
                entity.getUsuario().getId(),
                entity.getTipo(),
                entity.getFormaReembolso(),
                Optional.ofNullable(entity.getMotivo()),
                entity.getValorTotal(),
                entity.getCriadoEm(),
                itens
        );
    }

    public static DevolucaoEntity toEntity(Devolucao domain, VendaEntity venda, UsuarioEntity usuario) {
        DevolucaoEntity entity = new DevolucaoEntity();
        entity.setId(domain.id());
        entity.setVenda(venda);
        entity.setUsuario(usuario);
        entity.setTipo(domain.tipo());
        entity.setFormaReembolso(domain.formaReembolso());
        entity.setMotivo(domain.motivo().orElse(null));
        entity.setValorTotal(domain.valorTotal());
        entity.setCriadoEm(domain.criadoEm());
        for (ItemDevolucao item : domain.itens()) {
            ItemDevolucaoEntity itemEntity = new ItemDevolucaoEntity();
            itemEntity.setDevolucao(entity);
            itemEntity.setItemVendaId(item.itemVendaId());
            itemEntity.setProdutoId(item.produtoId());
            itemEntity.setQuantidade(item.quantidade());
            itemEntity.setValorUnitario(item.valorUnitario());
            itemEntity.setTotalLinha(item.totalLinha());
            entity.getItens().add(itemEntity);
        }
        return entity;
    }
}
