package br.sistema.domain.model.fiscal;

import br.sistema.domain.model.venda.FormaPagamento;

/**
 * Tradução das formas de pagamento do sistema para o código {@code tPag} do
 * layout da NF-e/NFC-e.
 *
 * <p>É tradução, não equivalência: o enum interno foi desenhado para o caixa,
 * a tabela da SEFAZ para o fisco. Dois casos não têm correspondente exato e
 * estão documentados abaixo — ambos merecem confirmação do contador da loja
 * antes de emitir em produção.
 */
public final class FormaPagamentoFiscal {

    /** 01 — Dinheiro. */
    public static final String DINHEIRO = "01";
    /** 03 — Cartão de Crédito. */
    public static final String CARTAO_CREDITO = "03";
    /** 04 — Cartão de Débito. */
    public static final String CARTAO_DEBITO = "04";
    /** 05 — Crédito Loja. */
    public static final String CREDITO_LOJA = "05";
    /** 17 — Pagamento Instantâneo (PIX). */
    public static final String PIX = "17";
    /** 99 — Outros. */
    public static final String OUTROS = "99";

    private FormaPagamentoFiscal() {
    }

    /**
     * Código {@code tPag} correspondente.
     *
     * <p>Duas escolhas não são óbvias:
     * <ul>
     *   <li>{@code VALE} vira <b>05 (Crédito Loja)</b>, a leitura mais provável de
     *       um vale emitido pela própria loja. Se na prática for vale-presente de
     *       terceiro ou vale-alimentação, o código correto é outro (12 ou 10).</li>
     *   <li>{@code MISTO} vira <b>99 (Outros)</b> como rede de segurança. No XML
     *       cada forma vai discriminada em sua própria linha, então MISTO não
     *       deveria chegar aqui — ele é um agregado da interface, não um meio de
     *       pagamento real.</li>
     * </ul>
     */
    public static String codigoSefaz(FormaPagamento forma) {
        if (forma == null) {
            return OUTROS;
        }
        return switch (forma) {
            case DINHEIRO -> DINHEIRO;
            case PIX -> PIX;
            case DEBITO -> CARTAO_DEBITO;
            case CREDITO -> CARTAO_CREDITO;
            case VALE -> CREDITO_LOJA;
            case MISTO -> OUTROS;
        };
    }

    /**
     * {@code true} quando a tradução é uma aproximação e não um mapeamento
     * exato — a interface usa isso para avisar antes da emissão em produção.
     */
    public static boolean traducaoAproximada(FormaPagamento forma) {
        return forma == FormaPagamento.VALE || forma == FormaPagamento.MISTO;
    }
}
