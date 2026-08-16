package br.sistema.domain.model.devolucao;

import br.sistema.domain.model.venda.StatusVenda;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Regras puras de devolução/troca — sem I/O, sem framework.
 */
public final class DevolucaoRegras {

    private DevolucaoRegras() {
    }

    /** Só venda concluída tem o que devolver. */
    public static void validarVendaElegivel(StatusVenda status) {
        if (status != StatusVenda.CONCLUIDA) {
            throw new IllegalArgumentException(
                    "Devolução só é possível para venda concluída (status atual: " + status + ")");
        }
    }

    /**
     * O teto de devolução de cada linha é o que foi vendido menos o que já
     * voltou. É esta soma que impede a mesma peça de ser "devolvida" duas vezes
     * — o golpe mais comum contra sistemas de troca.
     */
    public static void validarQuantidade(int aDevolver, int vendida, int jaDevolvida) {
        if (aDevolver <= 0) {
            throw new IllegalArgumentException("Quantidade a devolver deve ser maior que zero");
        }
        int disponivel = vendida - jaDevolvida;
        if (aDevolver > disponivel) {
            throw new IllegalArgumentException(
                    "Quantidade a devolver (" + aDevolver + ") maior que o disponível ("
                            + disponivel + " de " + vendida + " vendida(s), "
                            + jaDevolvida + " já devolvida(s))");
        }
    }

    public static void validarTemItens(List<ItemDevolucao> itens) {
        if (itens == null || itens.isEmpty()) {
            throw new IllegalArgumentException("Selecione ao menos um item para devolver");
        }
    }

    /**
     * Valor a devolver por uma parte da linha, proporcional ao que foi pago.
     *
     * <p>Usa o total da linha (que já embute o desconto), não o preço unitário
     * de tabela: numa linha de 3 peças por 100,00 com 10,00 de desconto,
     * devolver 1 peça vale 30,00 — um terço do que o cliente pagou — e não
     * 33,33 do preço cheio.
     */
    public static BigDecimal calcularValorDevolucao(
            BigDecimal totalLinhaVenda, int quantidadeVendida, int quantidadeADevolver) {
        if (quantidadeVendida <= 0) {
            throw new IllegalArgumentException("Quantidade vendida inválida");
        }
        BigDecimal totalSeguro = totalLinhaVenda == null ? BigDecimal.ZERO : totalLinhaVenda;
        return totalSeguro
                .multiply(BigDecimal.valueOf(quantidadeADevolver))
                .divide(BigDecimal.valueOf(quantidadeVendida), 2, RoundingMode.HALF_UP);
    }

    /** Valor unitário efetivamente pago (total da linha ÷ quantidade). */
    public static BigDecimal valorUnitarioPago(BigDecimal totalLinhaVenda, int quantidadeVendida) {
        return calcularValorDevolucao(totalLinhaVenda, quantidadeVendida, 1);
    }
}
