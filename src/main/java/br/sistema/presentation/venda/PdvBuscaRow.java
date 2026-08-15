package br.sistema.presentation.venda;

import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.ProdutoRegras;

import java.text.NumberFormat;
import java.util.Locale;

public record PdvBuscaRow(
        long id,
        String codigo,
        String nome,
        String precoFmt,
        int quantidade,
        boolean vendavel
) {

    private static final NumberFormat BRL = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));

    public static PdvBuscaRow from(Produto produto) {
        return new PdvBuscaRow(
                produto.id(),
                produto.codigo(),
                produto.nome(),
                BRL.format(produto.precoVenda()),
                produto.quantidade(),
                ProdutoRegras.ehVendavel(produto)
        );
    }
}
