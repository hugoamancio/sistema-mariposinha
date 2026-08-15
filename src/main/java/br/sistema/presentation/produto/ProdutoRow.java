package br.sistema.presentation.produto;

import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.ProdutoRegras;
import br.sistema.domain.model.produto.StatusProduto;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public record ProdutoRow(
        long id,
        String codigo,
        String nome,
        String categoria,
        String precoVendaFormatado,
        int quantidade,
        String statusLabel,
        String vendavelSimNao
) {

    private static final NumberFormat MOEDA = NumberFormat.getCurrencyInstance(new Locale("pt", "BR"));

    public static ProdutoRow from(Produto produto) {
        String categoria = produto.categoria().map(String::trim).filter(s -> !s.isEmpty()).orElse("-");
        String status = produto.status() == StatusProduto.ATIVO ? "Ativo" : "Inativo";
        String vendavel = ProdutoRegras.ehVendavel(produto) ? "Sim" : "Não";
        BigDecimal venda = produto.precoVenda() != null ? produto.precoVenda() : BigDecimal.ZERO;
        return new ProdutoRow(
                produto.id(),
                produto.codigo(),
                produto.nome(),
                categoria,
                MOEDA.format(venda),
                produto.quantidade(),
                status,
                vendavel
        );
    }
}
