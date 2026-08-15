package br.sistema.domain.model.venda;

import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.ProdutoRegras;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Pure sale/cart business rules (SDD §10.2–§10.3).
 */
public final class VendaRegras {

    private static final int SCALE = 4;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private VendaRegras() {
    }

    public static BigDecimal calcularTotalLinha(int quantidade, BigDecimal precoUnitario, BigDecimal descontoLinha) {
        BigDecimal desconto = descontoLinha != null ? descontoLinha : BigDecimal.ZERO;
        return precoUnitario.multiply(BigDecimal.valueOf(quantidade))
                .subtract(desconto)
                .setScale(SCALE, ROUNDING);
    }

    public static BigDecimal calcularSubtotal(List<BigDecimal> totaisLinha) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal total : totaisLinha) {
            sum = sum.add(total != null ? total : BigDecimal.ZERO);
        }
        return sum.setScale(SCALE, ROUNDING);
    }

    public static BigDecimal calcularTotal(BigDecimal subtotal, BigDecimal descontoVenda) {
        BigDecimal sub = subtotal != null ? subtotal : BigDecimal.ZERO;
        BigDecimal desc = descontoVenda != null ? descontoVenda : BigDecimal.ZERO;
        BigDecimal total = sub.subtract(desc);
        if (total.signum() < 0) {
            return BigDecimal.ZERO.setScale(SCALE, ROUNDING);
        }
        return total.setScale(SCALE, ROUNDING);
    }

    /**
     * @param maxPercent maximum discount as percent of subtotal; supplied by application layer
     *                   (default 20 until configuracao module exists).
     */
    public static void validarDescontoVenda(BigDecimal desconto, BigDecimal subtotal, BigDecimal maxPercent) {
        BigDecimal desc = desconto != null ? desconto : BigDecimal.ZERO;
        if (desc.signum() < 0) {
            throw new IllegalArgumentException("Desconto não pode ser negativo");
        }
        BigDecimal sub = subtotal != null ? subtotal : BigDecimal.ZERO;
        if (sub.signum() <= 0) {
            if (desc.signum() > 0) {
                throw new IllegalArgumentException("Desconto não permitido com subtotal zero");
            }
            return;
        }
        BigDecimal limite = sub.multiply(maxPercent)
                .divide(new BigDecimal("100"), SCALE, ROUNDING);
        if (desc.compareTo(limite) > 0) {
            throw new IllegalArgumentException(
                    "Desconto excede o máximo permitido (" + maxPercent + "% do subtotal)");
        }
    }

    public static void validarCarrinhoNaoVazio(int quantidadeItens) {
        if (quantidadeItens <= 0) {
            throw new IllegalArgumentException("Carrinho não pode estar vazio");
        }
    }

    public static void validarQuantidadeParaVenda(
            int quantidadeSolicitada,
            int quantidadeJaNoCarrinho,
            int estoqueDisponivel
    ) {
        if (quantidadeSolicitada <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser maior que zero");
        }
        if (quantidadeSolicitada + quantidadeJaNoCarrinho > estoqueDisponivel) {
            throw new IllegalArgumentException(
                    "Quantidade indisponível em estoque (disponível: " + estoqueDisponivel + ")");
        }
    }

    public static void validarProdutoVendavel(Produto produto) {
        if (!ProdutoRegras.ehVendavel(produto)) {
            throw new IllegalArgumentException(
                    "Produto não pode ser vendido: " + produto.nome() + " (" + produto.codigo() + ")");
        }
    }
}
