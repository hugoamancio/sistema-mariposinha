package br.sistema.application.port.fiscal;

import br.sistema.domain.model.fiscal.StatusNotaFiscal;

import java.util.Optional;

/**
 * Retorno de uma tentativa de emissão.
 *
 * <p>A versão original só sabia dizer "deu certo" ou "deu errado". A emissão
 * real tem um terceiro desfecho — <b>aceito para processamento</b>, com resposta
 * assíncrona — e distingue rejeição (dado errado, corrigir e reenviar) de falha
 * técnica (rede caiu, tentar de novo). Tratar os quatro como dois perdia
 * exatamente a informação de que o operador precisa para agir.
 *
 * <p>Use as fábricas em vez do construtor: elas garantem que o status combine
 * com o conteúdo.
 */
public record ResultadoEmissaoFiscal(
        boolean sucesso,
        Optional<String> chaveAcesso,
        Optional<String> xmlPath,
        Optional<String> mensagemErro,
        StatusNotaFiscal statusSugerido,
        Optional<String> protocoloAutorizacao,
        Optional<String> qrCode,
        Optional<String> urlConsulta,
        Optional<String> codigoRetorno
) {

    public ResultadoEmissaoFiscal {
        statusSugerido = statusSugerido == null
                ? (sucesso ? StatusNotaFiscal.EMITIDA : StatusNotaFiscal.ERRO)
                : statusSugerido;
    }

    /** Forma reduzida — mantém as chamadas anteriores à integração real. */
    public ResultadoEmissaoFiscal(
            boolean sucesso,
            Optional<String> chaveAcesso,
            Optional<String> xmlPath,
            Optional<String> mensagemErro
    ) {
        this(sucesso, chaveAcesso, xmlPath, mensagemErro,
                sucesso ? StatusNotaFiscal.EMITIDA : StatusNotaFiscal.ERRO,
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    /** Autorizada pela SEFAZ. */
    public static ResultadoEmissaoFiscal autorizada(
            String chaveAcesso, String protocolo, String xmlPath, String qrCode, String urlConsulta) {
        return new ResultadoEmissaoFiscal(
                true,
                Optional.ofNullable(chaveAcesso),
                Optional.ofNullable(xmlPath),
                Optional.empty(),
                StatusNotaFiscal.EMITIDA,
                Optional.ofNullable(protocolo),
                Optional.ofNullable(qrCode),
                Optional.ofNullable(urlConsulta),
                Optional.empty());
    }

    /**
     * Aceita para processamento — a SEFAZ responderá depois. Não é sucesso: a
     * nota ainda não vale nada até a consulta confirmar.
     */
    public static ResultadoEmissaoFiscal emProcessamento(String recibo, String chaveAcesso) {
        return new ResultadoEmissaoFiscal(
                false,
                Optional.ofNullable(chaveAcesso),
                Optional.empty(),
                Optional.empty(),
                StatusNotaFiscal.EM_PROCESSAMENTO,
                Optional.ofNullable(recibo),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
    }

    /** Recusada pela SEFAZ: o dado está errado, reenviar igual não adianta. */
    public static ResultadoEmissaoFiscal rejeitada(String codigo, String motivo) {
        return new ResultadoEmissaoFiscal(
                false,
                Optional.empty(),
                Optional.empty(),
                Optional.ofNullable(motivo),
                StatusNotaFiscal.REJEITADA,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.ofNullable(codigo));
    }

    /** Falha técnica (rede, timeout, provedor fora do ar): cabe nova tentativa. */
    public static ResultadoEmissaoFiscal falhaTecnica(String motivo) {
        return new ResultadoEmissaoFiscal(
                false,
                Optional.empty(),
                Optional.empty(),
                Optional.ofNullable(motivo),
                StatusNotaFiscal.ERRO,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
    }

    /** Mensagem completa para o operador, com o código quando houver. */
    public String descricaoErro() {
        String motivo = mensagemErro.orElse("Falha na emissão fiscal");
        return codigoRetorno.map(codigo -> codigo + " — " + motivo).orElse(motivo);
    }
}
