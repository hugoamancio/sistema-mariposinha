package br.sistema.domain.model.fiscal;

import java.time.Instant;
import java.util.Optional;

/**
 * Uma nota fiscal registrada localmente.
 *
 * <p>Os nove primeiros componentes são os originais; os seguintes existem
 * porque a emissão real devolve mais do que uma chave: sem protocolo de
 * autorização não se comprova a autorização, sem QR Code não se imprime o DANFE
 * da NFC-e, e sem o motivo da rejeição o operador não tem como corrigir o que
 * deu errado.
 *
 * <p>O construtor reduzido preserva as chamadas que antecedem a integração
 * fiscal — elas continuam válidas e produzem uma nota em
 * {@link AmbienteFiscal#HOMOLOGACAO} sem destinatário identificado.
 */
public record NotaFiscal(
        Long id,
        Long vendaId,
        String numero,
        String serie,
        StatusNotaFiscal status,
        Optional<String> chaveAcesso,
        Optional<String> xmlPath,
        Optional<Instant> emitidaEm,
        Instant criadoEm,
        AmbienteFiscal ambiente,
        Optional<String> protocoloAutorizacao,
        Optional<String> qrCode,
        Optional<String> urlConsulta,
        Optional<String> motivoRejeicao,
        DestinatarioNota destinatario
) {

    public NotaFiscal {
        ambiente = ambiente == null ? AmbienteFiscal.HOMOLOGACAO : ambiente;
        destinatario = destinatario == null ? DestinatarioNota.naoIdentificado() : destinatario;
        chaveAcesso = ouVazio(chaveAcesso);
        xmlPath = ouVazio(xmlPath);
        protocoloAutorizacao = ouVazio(protocoloAutorizacao);
        qrCode = ouVazio(qrCode);
        urlConsulta = ouVazio(urlConsulta);
        motivoRejeicao = ouVazio(motivoRejeicao);
        emitidaEm = emitidaEm == null ? Optional.empty() : emitidaEm;
    }

    /**
     * Forma reduzida, sem os campos de integração real. Mantida para não obrigar
     * cada chamada existente a informar dados que o emissor simulado não produz.
     */
    public NotaFiscal(
            Long id,
            Long vendaId,
            String numero,
            String serie,
            StatusNotaFiscal status,
            Optional<String> chaveAcesso,
            Optional<String> xmlPath,
            Optional<Instant> emitidaEm,
            Instant criadoEm
    ) {
        this(id, vendaId, numero, serie, status, chaveAcesso, xmlPath, emitidaEm, criadoEm,
                AmbienteFiscal.HOMOLOGACAO,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                DestinatarioNota.naoIdentificado());
    }

    /** {@code true} se esta nota comprova autorização (tem protocolo e chave). */
    public boolean comprovadamenteAutorizada() {
        return status.autorizada() && protocoloAutorizacao.isPresent() && chaveAcesso.isPresent();
    }

    /** Chave formatada em grupos de 4, como no DANFE. */
    public Optional<String> chaveAcessoFormatada() {
        return chaveAcesso.map(chave -> String.join(" ", chave.split("(?<=\\G.{4})")));
    }

    private static Optional<String> ouVazio(Optional<String> valor) {
        if (valor == null || valor.isEmpty()) {
            return Optional.empty();
        }
        String limpo = valor.get().trim();
        return limpo.isEmpty() ? Optional.empty() : Optional.of(limpo);
    }
}
