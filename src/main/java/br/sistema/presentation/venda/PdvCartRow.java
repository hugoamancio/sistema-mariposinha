package br.sistema.presentation.venda;

import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.venda.ItemVenda;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public record PdvCartRow(
        long itemId,
        long produtoId,
        String codigo,
        String nome,
        int quantidade,
        String precoUnitarioFmt,
        String totalLinhaFmt,
        BigDecimal precoUnitario,
        BigDecimal totalLinha
) {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));

    public static PdvCartRow from(ItemVenda item, Produto produto) {
        return new PdvCartRow(
                item.id(),
                item.produtoId(),
                produto.codigo(),
                produto.nome(),
                item.quantidade(),
                BRL.format(item.precoUnitario()),
                BRL.format(item.totalLinha()),
                item.precoUnitario(),
                item.totalLinha()
        );
    }
}
