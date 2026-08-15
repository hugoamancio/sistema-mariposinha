package br.sistema.domain.model.venda;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Pure payment business rules (SDD §11.2–§11.3).
 */
public final class PagamentoRegras {

    private static final int SCALE = 4;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private PagamentoRegras() {
    }

    public static BigDecimal calcularSomaAlocada(List<BigDecimal> valoresAlocados) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal valor : valoresAlocados) {
            sum = sum.add(valor != null ? valor : BigDecimal.ZERO);
        }
        return sum.setScale(SCALE, ROUNDING);
    }

    public static BigDecimal calcularTroco(BigDecimal valorRecebido, BigDecimal valorAlocado) {
        BigDecimal recebido = valorRecebido != null ? valorRecebido : BigDecimal.ZERO;
        BigDecimal alocado = valorAlocado != null ? valorAlocado : BigDecimal.ZERO;
        if (recebido.compareTo(alocado) < 0) {
            throw new IllegalArgumentException("Valor recebido é menor que o valor alocado");
        }
        return recebido.subtract(alocado).max(BigDecimal.ZERO).setScale(SCALE, ROUNDING);
    }

    public static void validarPagamentoSuficiente(BigDecimal totalVenda, BigDecimal somaAlocada) {
        BigDecimal total = totalVenda != null ? totalVenda : BigDecimal.ZERO;
        BigDecimal soma = somaAlocada != null ? somaAlocada : BigDecimal.ZERO;
        if (soma.compareTo(total) < 0) {
            throw new IllegalArgumentException(
                    "Pagamento insuficiente (total: " + total + ", informado: " + soma + ")");
        }
    }

    /**
     * @param maxParcelas maximum installments; supplied by application layer
     *                    (default 12 until configuracao module exists).
     */
    public static void validarParcelas(FormaPagamento forma, int parcelas, int maxParcelas) {
        if (forma == FormaPagamento.CREDITO) {
            if (parcelas < 1 || parcelas > maxParcelas) {
                throw new IllegalArgumentException(
                        "Parcelas de crédito devem estar entre 1 e " + maxParcelas);
            }
        } else if (parcelas != 1) {
            throw new IllegalArgumentException(
                    "Parcelas só se aplicam a pagamento no crédito");
        }
    }

    public static void validarFormaLinha(FormaPagamento forma) {
        if (forma == null) {
            throw new IllegalArgumentException("Forma de pagamento é obrigatória");
        }
        if (forma == FormaPagamento.MISTO) {
            throw new IllegalArgumentException(
                    "Use linhas separadas para pagamento misto (não selecione MISTO)");
        }
    }

    public static void validarListaNaoVazia(int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("Informe ao menos uma forma de pagamento");
        }
    }

    public static void validarTrocoSomenteDinheiro(FormaPagamento forma, BigDecimal troco) {
        BigDecimal t = troco != null ? troco : BigDecimal.ZERO;
        if (t.signum() > 0 && forma != FormaPagamento.DINHEIRO) {
            throw new IllegalArgumentException("Troco só se aplica a pagamento em dinheiro");
        }
    }
}
