package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.fiscal.DadosFiscaisProduto;
import br.sistema.domain.model.fiscal.OrigemMercadoria;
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
                entity.getAtualizadoEm(),
                dadosFiscaisDe(entity),
                Optional.ofNullable(entity.getGarantiaDias())
        );
    }

    private static DadosFiscaisProduto dadosFiscaisDe(ProdutoEntity entity) {
        return new DadosFiscaisProduto(
                Optional.ofNullable(entity.getNcm()),
                Optional.ofNullable(entity.getCest()),
                Optional.ofNullable(entity.getCfop()),
                Optional.ofNullable(entity.getUnidadeComercial()),
                origemDe(entity.getOrigemMercadoria()),
                Optional.ofNullable(entity.getCstIcms()),
                Optional.ofNullable(entity.getCstPis()),
                Optional.ofNullable(entity.getCstCofins()),
                Optional.ofNullable(entity.getGtin())
        );
    }

    /**
     * Um código de origem fora da tabela oficial (banco editado à mão, dado
     * corrompido) não pode derrubar a listagem de produtos inteira — cai no
     * valor mais comum e o problema aparece na emissão, não na tela.
     */
    private static OrigemMercadoria origemDe(int codigo) {
        try {
            return OrigemMercadoria.porCodigo(codigo);
        } catch (IllegalArgumentException e) {
            return OrigemMercadoria.NACIONAL;
        }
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

        DadosFiscaisProduto fiscais = domain.dadosFiscais();
        entity.setNcm(fiscais.ncm().orElse(null));
        entity.setCest(fiscais.cest().orElse(null));
        entity.setCfop(fiscais.cfop().orElse(null));
        entity.setUnidadeComercial(fiscais.unidadeComercial().orElse(null));
        entity.setOrigemMercadoria(fiscais.origem().codigo());
        entity.setCstIcms(fiscais.cstIcms().orElse(null));
        entity.setCstPis(fiscais.cstPis().orElse(null));
        entity.setCstCofins(fiscais.cstCofins().orElse(null));
        entity.setGtin(fiscais.gtin().orElse(null));
        entity.setGarantiaDias(domain.garantiaDias().orElse(null));
        return entity;
    }
}
