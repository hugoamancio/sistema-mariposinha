package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.infrastructure.persistence.jpa.entity.NotaFiscalEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;

import java.util.Optional;

public final class NotaFiscalMapper {

    private NotaFiscalMapper() {
    }

    public static NotaFiscal toDomain(NotaFiscalEntity entity) {
        return new NotaFiscal(
                entity.getId(),
                entity.getVenda().getId(),
                entity.getNumero(),
                entity.getSerie(),
                entity.getStatus(),
                Optional.ofNullable(entity.getChaveAcesso()),
                Optional.ofNullable(entity.getXmlPath()),
                Optional.ofNullable(entity.getEmitidaEm()),
                entity.getCriadoEm()
        );
    }

    public static NotaFiscalEntity toEntity(NotaFiscal domain, VendaEntity venda) {
        NotaFiscalEntity entity = new NotaFiscalEntity();
        entity.setId(domain.id());
        entity.setVenda(venda);
        entity.setNumero(domain.numero());
        entity.setSerie(domain.serie());
        entity.setStatus(domain.status());
        entity.setChaveAcesso(domain.chaveAcesso().orElse(null));
        entity.setXmlPath(domain.xmlPath().orElse(null));
        entity.setEmitidaEm(domain.emitidaEm().orElse(null));
        entity.setCriadoEm(domain.criadoEm());
        return entity;
    }
}
