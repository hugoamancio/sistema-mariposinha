package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.venda.Venda;
import br.sistema.infrastructure.persistence.jpa.entity.ItemVendaEntity;
import br.sistema.infrastructure.persistence.jpa.entity.PagamentoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class VendaMapper {

    private VendaMapper() {
    }

    public static Venda toDomain(VendaEntity entity) {
        List<br.sistema.domain.model.venda.ItemVenda> itens = entity.getItens().stream()
                .map(ItemVendaMapper::toDomain)
                .toList();
        List<br.sistema.domain.model.venda.Pagamento> pagamentos = entity.getPagamentos().stream()
                .map(PagamentoMapper::toDomain)
                .toList();
        return new Venda(
                entity.getId(),
                entity.getNumero(),
                entity.getUsuario().getId(),
                entity.getStatus(),
                entity.getSubtotal(),
                entity.getDesconto(),
                entity.getTotal(),
                entity.getCriadoEm(),
                Optional.ofNullable(entity.getConcluidaEm()),
                itens,
                pagamentos
        );
    }

    public static VendaEntity toEntity(
            Venda domain,
            UsuarioEntity usuario,
            Map<Long, ProdutoEntity> produtosById
    ) {
        VendaEntity entity = new VendaEntity();
        entity.setId(domain.id());
        entity.setNumero(domain.numero());
        entity.setUsuario(usuario);
        entity.setStatus(domain.status());
        entity.setSubtotal(domain.subtotal());
        entity.setDesconto(domain.desconto());
        entity.setTotal(domain.total());
        entity.setCriadoEm(domain.criadoEm());
        entity.setConcluidaEm(domain.concluidaEm().orElse(null));

        List<ItemVendaEntity> itens = new ArrayList<>();
        for (var item : domain.itens()) {
            ProdutoEntity produto = produtosById.get(item.produtoId());
            if (produto == null) {
                produto = new ProdutoEntity();
                produto.setId(item.produtoId());
            }
            itens.add(ItemVendaMapper.toEntity(item, entity, produto));
        }
        entity.setItens(itens);

        List<PagamentoEntity> pagamentos = domain.pagamentos().stream()
                .map(p -> PagamentoMapper.toEntity(p, entity))
                .collect(Collectors.toCollection(ArrayList::new));
        entity.setPagamentos(pagamentos);

        return entity;
    }

    public static Map<Long, ProdutoEntity> produtoRefs(Map<Long, ProdutoEntity> loaded, Iterable<Long> ids) {
        return java.util.stream.StreamSupport.stream(ids.spliterator(), false)
                .collect(Collectors.toMap(Function.identity(), id -> {
                    ProdutoEntity p = loaded.get(id);
                    if (p != null) {
                        return p;
                    }
                    ProdutoEntity ref = new ProdutoEntity();
                    ref.setId(id);
                    return ref;
                }));
    }
}
