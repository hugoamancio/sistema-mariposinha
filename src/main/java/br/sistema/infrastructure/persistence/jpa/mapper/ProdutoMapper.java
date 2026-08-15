package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.produto.Produto;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;

import java.util.Optional;

public final class ProdutoMapper {

    private ProdutoMapper() {
    }

    public static Produto toDomain(ProdutoEntity entity) {
        return new Produto(
                entity.getId(),
                entity.getNome(),
                entity.getCodigo(),
                Optional.ofNullable(entity.getCodigoBarras()),
                Optional.ofNullable(entity.getCategoria()),
                Optional.ofNullable(entity.getMarca()),
                Optional.ofNullable(entity.getCor()),
                Optional.ofNullable(entity.getTamanho()),
                entity.getQuantidade(),
                entity.getPrecoCusto(),
                entity.getPrecoVenda(),
                Optional.ofNullable(entity.getMargemLucro()),
                Optional.ofNullable(entity.getDescricao()),
                entity.getStatus(),
                Optional.ofNullable(entity.getImagemPath()),
                Optional.ofNullable(entity.getIdentificadorEtiqueta()),
                entity.getCriadoEm(),
                entity.getAtualizadoEm()
        );
    }

    public static ProdutoEntity toEntity(Produto domain) {
        ProdutoEntity entity = new ProdutoEntity();
        entity.setId(domain.id());
        entity.setNome(domain.nome());
        entity.setCodigo(domain.codigo());
        entity.setCodigoBarras(domain.codigoBarras().orElse(null));
        entity.setCategoria(domain.categoria().orElse(null));
        entity.setMarca(domain.marca().orElse(null));
        entity.setCor(domain.cor().orElse(null));
        entity.setTamanho(domain.tamanho().orElse(null));
        entity.setQuantidade(domain.quantidade());
        entity.setPrecoCusto(domain.precoCusto());
        entity.setPrecoVenda(domain.precoVenda());
        entity.setMargemLucro(domain.margemLucro().orElse(null));
        entity.setDescricao(domain.descricao().orElse(null));
        entity.setStatus(domain.status());
        entity.setImagemPath(domain.imagemPath().orElse(null));
        entity.setIdentificadorEtiqueta(domain.identificadorEtiqueta().orElse(null));
        entity.setCriadoEm(domain.criadoEm());
        entity.setAtualizadoEm(domain.atualizadoEm());
        return entity;
    }
}
