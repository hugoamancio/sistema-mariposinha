package br.sistema.domain.model.fiscal;

/**
 * Situação de uma nota fiscal.
 *
 * <p>Os quatro primeiros valores são os originais e <b>não podem ser
 * renomeados</b>: são gravados como texto na coluna {@code nota_fiscal.status}
 * ({@code EnumType.STRING}), então renomear invalidaria as notas já existentes.
 * Em particular {@link #EMITIDA} significa "autorizada pela SEFAZ" — a interface
 * já a exibe com esse rótulo.
 *
 * <p>Os demais existem porque a emissão real não é síncrona nem irreversível: a
 * SEFAZ pode responder depois ({@link #EM_PROCESSAMENTO}), a loja pode precisar
 * vender sem internet ({@link #CONTINGENCIA}) e um número consumido sem
 * autorização precisa ser formalmente descartado ({@link #INUTILIZADA}).
 */
public enum StatusNotaFiscal {

    /** Criada localmente, ainda não transmitida. */
    PENDENTE,

    /** Autorizada pela SEFAZ. Estado final feliz. */
    EMITIDA,

    /** Cancelada por evento aceito pela SEFAZ, dentro do prazo legal. */
    CANCELADA,

    /** Falha local ou de comunicação — permite nova tentativa. */
    ERRO,

    /** Transmitida, aguardando retorno assíncrono da SEFAZ (recibo/lote). */
    EM_PROCESSAMENTO,

    /** Recusada pela SEFAZ com código e motivo. Exige correção do cadastro. */
    REJEITADA,

    /** Emitida offline; precisa ser transmitida quando a conexão voltar. */
    CONTINGENCIA,

    /** Numeração descartada formalmente — número queimado sem nota autorizada. */
    INUTILIZADA;

    /** {@code true} se a nota tem valor fiscal neste momento. */
    public boolean autorizada() {
        return this == EMITIDA;
    }

    /** {@code true} se ainda se espera um desfecho (transmitir ou consultar). */
    public boolean emAndamento() {
        return this == PENDENTE || this == EM_PROCESSAMENTO || this == CONTINGENCIA;
    }

    /** {@code true} se cabe nova tentativa de emissão para a mesma venda. */
    public boolean permiteNovaTentativa() {
        return this == ERRO || this == REJEITADA || this == PENDENTE;
    }

    /** Rótulo para o operador — evita jargão de enum na interface. */
    public String rotulo() {
        return switch (this) {
            case EMITIDA -> "Autorizada";
            case PENDENTE -> "Em processamento";
            case EM_PROCESSAMENTO -> "Aguardando SEFAZ";
            case ERRO -> "Rejeitada";
            case REJEITADA -> "Rejeitada pela SEFAZ";
            case CANCELADA -> "Cancelada";
            case CONTINGENCIA -> "Contingência (offline)";
            case INUTILIZADA -> "Numeração inutilizada";
        };
    }

    /** Classe CSS do badge correspondente em {@code components.css}. */
    public String estiloBadge() {
        return switch (this) {
            case EMITIDA -> "badge-success";
            case PENDENTE, EM_PROCESSAMENTO, CONTINGENCIA -> "badge-warning";
            case ERRO, REJEITADA -> "badge-danger";
            case CANCELADA, INUTILIZADA -> "badge-neutral";
        };
    }
}
