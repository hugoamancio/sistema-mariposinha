package br.sistema.application.dto;

import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Pagamento;
import br.sistema.domain.model.venda.Venda;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Retrato de uma venda <b>já concluída</b>, pronto para a tela de conclusão.
 *
 * <p>É só leitura e derivação: recebe a {@link Venda} que a persistência devolveu
 * e calcula os números que o operador precisa ver. Não conclui venda, não emite
 * nota e não imprime nada — de modo que montar (ou remontar) este resumo nunca
 * pode registrar a venda uma segunda vez.
 *
 * <p>Valores em escala 2, que é como o dinheiro é exibido; a venda em si continua
 * guardada em escala 4.
 */
public record ResumoVendaConcluida(
        Long vendaId,
        long numero,
        Instant concluidaEm,
        BigDecimal subtotal,
        BigDecimal desconto,
        BigDecimal total,
        BigDecimal valorPago,
        BigDecimal troco,
        int quantidadeProdutos,
        int quantidadeUnidades,
        List<FormaResumo> formas
) {

    private static final int SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    public ResumoVendaConcluida {
        formas = formas == null ? List.of() : List.copyOf(formas);
    }

    /** Uma forma de pagamento usada na venda, com o que foi alocado nela. */
    public record FormaResumo(FormaPagamento forma, BigDecimal valor, int parcelas, BigDecimal troco) {

        /** Rótulo pronto para a tela: "Crédito 3x", "PIX", "Dinheiro". */
        public String rotulo() {
            String base = nomeAmigavel(forma);
            return parcelas > 1 ? base + " " + parcelas + "x" : base;
        }
    }

    /**
     * Troco só interessa quando existe. Em PIX, cartão ou dinheiro com valor
     * exato o bloco de troco não deve ocupar espaço na tela.
     */
    public boolean temTroco() {
        return troco != null && troco.signum() > 0;
    }

    /** Mais de uma forma de pagamento — a tela lista todas em vez de destacar uma. */
    public boolean pagamentoMisto() {
        return formas.size() > 1;
    }

    /** Descrição curta do carrinho: "4 produtos • 6 unidades". */
    public String descricaoItens() {
        String produtos = quantidadeProdutos + (quantidadeProdutos == 1 ? " produto" : " produtos");
        String unidades = quantidadeUnidades + (quantidadeUnidades == 1 ? " unidade" : " unidades");
        return produtos + " • " + unidades;
    }

    /**
     * Deriva o resumo de uma venda concluída.
     *
     * <p>O valor pago é o que saiu da mão do cliente: o alocado em cada pagamento
     * mais o troco devolvido (em dinheiro, {@code recebido = alocado + troco}).
     * Pagamentos da mesma forma e mesmo número de parcelas são somados numa linha
     * só, para a tela não repetir "PIX / PIX / PIX".
     */
    public static ResumoVendaConcluida de(Venda venda) {
        if (venda == null) {
            throw new IllegalArgumentException("venda é obrigatória");
        }

        int unidades = 0;
        for (ItemVenda item : venda.itens()) {
            unidades += item.quantidade();
        }

        BigDecimal alocado = BigDecimal.ZERO;
        BigDecimal trocoTotal = BigDecimal.ZERO;
        Map<String, FormaResumo> agrupadas = new LinkedHashMap<>();
        for (Pagamento pagamento : venda.pagamentos()) {
            BigDecimal valor = zeroSeNulo(pagamento.valor());
            BigDecimal troco = zeroSeNulo(pagamento.troco());
            alocado = alocado.add(valor);
            trocoTotal = trocoTotal.add(troco);

            String chave = pagamento.forma().name() + "#" + pagamento.parcelas();
            FormaResumo existente = agrupadas.get(chave);
            agrupadas.put(chave, existente == null
                    ? new FormaResumo(pagamento.forma(), escala(valor), pagamento.parcelas(), escala(troco))
                    : new FormaResumo(
                            existente.forma(),
                            escala(existente.valor().add(valor)),
                            existente.parcelas(),
                            escala(existente.troco().add(troco))));
        }

        return new ResumoVendaConcluida(
                venda.id(),
                venda.numero(),
                venda.concluidaEm().orElse(venda.criadoEm()),
                escala(zeroSeNulo(venda.subtotal())),
                escala(zeroSeNulo(venda.desconto())),
                escala(zeroSeNulo(venda.total())),
                escala(alocado.add(trocoTotal)),
                escala(trocoTotal),
                venda.itens().size(),
                unidades,
                new ArrayList<>(agrupadas.values())
        );
    }

    /** Nome exibível da forma de pagamento (o enum é em caixa alta). */
    public static String nomeAmigavel(FormaPagamento forma) {
        if (forma == null) {
            return "—";
        }
        return switch (forma) {
            case DINHEIRO -> "Dinheiro";
            case PIX -> "PIX";
            case DEBITO -> "Cartão de Débito";
            case CREDITO -> "Cartão de Crédito";
            case VALE -> "Vale";
            case MISTO -> "Misto";
        };
    }

    private static BigDecimal zeroSeNulo(BigDecimal valor) {
        return valor != null ? valor : BigDecimal.ZERO;
    }

    private static BigDecimal escala(BigDecimal valor) {
        return valor.setScale(SCALE, ROUNDING);
    }
}
