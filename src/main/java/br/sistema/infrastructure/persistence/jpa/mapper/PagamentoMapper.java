package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.venda.Pagamento;
import br.sistema.infrastructure.persistence.jpa.entity.PagamentoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;

import java.math.BigDecimal;

public final class PagamentoMapper {

    private PagamentoMapper() {
    }

    public static Pagamento toDomain(PagamentoEntity entity) {
        return new Pagamento(
                entity.getId(),
                entity.getVenda().getId(),
                entity.getForma(),
                entity.getValor(),
                entity.getParcelas() != null ? entity.getParcelas() : 1,
                entity.getTroco() != null ? entity.getTroco() : BigDecimal.ZERO,
                entity.getCriadoEm()
        );
    }

    public static PagamentoEntity toEntity(Pagamento domain, VendaEntity venda) {
        PagamentoEntity entity = new PagamentoEntity();
        entity.setId(domain.id());
        entity.setVenda(venda);
        entity.setForma(domain.forma());
        entity.setValor(domain.valor());
        entity.setParcelas(domain.parcelas());
        entity.setTroco(domain.troco());
        entity.setCriadoEm(domain.criadoEm());
        return entity;
    }
}
