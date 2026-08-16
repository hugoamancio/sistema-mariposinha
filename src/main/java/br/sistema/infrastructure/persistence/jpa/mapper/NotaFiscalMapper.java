package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.fiscal.AmbienteFiscal;
import br.sistema.domain.model.fiscal.DestinatarioNota;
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
                entity.getCriadoEm(),
                // Nota gravada antes da coluna existir não tem ambiente: tratá-la
                // como homologação é o único palpite seguro — o oposto afirmaria
                // valor fiscal que ela não tem.
                entity.getAmbiente() == null ? AmbienteFiscal.HOMOLOGACAO : entity.getAmbiente(),
                Optional.ofNullable(entity.getProtocoloAutorizacao()),
                Optional.ofNullable(entity.getQrCode()),
                Optional.ofNullable(entity.getUrlConsulta()),
                Optional.ofNullable(entity.getMotivoRejeicao()),
                new DestinatarioNota(
                        Optional.ofNullable(entity.getDestinatarioDocumento()),
                        Optional.ofNullable(entity.getDestinatarioNome()))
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
        entity.setAmbiente(domain.ambiente());
        entity.setProtocoloAutorizacao(domain.protocoloAutorizacao().orElse(null));
        entity.setQrCode(domain.qrCode().orElse(null));
        entity.setUrlConsulta(domain.urlConsulta().orElse(null));
        entity.setMotivoRejeicao(domain.motivoRejeicao().orElse(null));
        entity.setDestinatarioDocumento(domain.destinatario().documento().orElse(null));
        entity.setDestinatarioNome(domain.destinatario().nome().orElse(null));
        return entity;
    }
}
