package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.estoque.Movimentacao;
import br.sistema.infrastructure.persistence.jpa.entity.MovimentacaoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;

import java.util.Optional;

public final class MovimentacaoMapper {

    private MovimentacaoMapper() {
    }

    public static Movimentacao toDomain(MovimentacaoEntity entity) {
        return new Movimentacao(
                entity.getId(),
                entity.getProduto().getId(),
                entity.getTipo(),
                entity.getQuantidade(),
                entity.getUsuario().getId(),
                Optional.ofNullable(entity.getVenda()).map(VendaEntity::getId),
                entity.getObservacao(),
                entity.getCriadoEm()
        );
    }

    public static MovimentacaoEntity toEntity(
            Movimentacao domain,
            ProdutoEntity produto,
            UsuarioEntity usuario,
            VendaEntity venda
    ) {
        MovimentacaoEntity entity = new MovimentacaoEntity();
        entity.setId(domain.id());
        entity.setProduto(produto);
        entity.setTipo(domain.tipo());
        entity.setQuantidade(domain.quantidade());
        entity.setUsuario(usuario);
        entity.setVenda(venda);
        entity.setObservacao(domain.observacao());
        entity.setCriadoEm(domain.criadoEm());
        return entity;
    }
}
