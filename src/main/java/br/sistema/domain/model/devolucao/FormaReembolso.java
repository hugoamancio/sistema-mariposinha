package br.sistema.domain.model.devolucao;

/**
 * Como o valor devolvido saiu (ou não saiu) do caixa.
 *
 * <p>{@link #TROCA_POR_PRODUTO} existe para a troca direta: nenhum dinheiro
 * muda de mãos, o registro serve ao estoque e ao histórico. {@link #VALE_TROCA}
 * registra crédito prometido ao cliente — o sistema ainda não controla o saldo
 * desses vales; o registro documenta a promessa.
 */
public enum FormaReembolso {

    DINHEIRO("Dinheiro"),
    PIX("PIX"),
    VALE_TROCA("Vale-troca"),
    TROCA_POR_PRODUTO("Troca por outro produto");

    private final String rotulo;

    FormaReembolso(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }

    /** {@code true} quando a devolução tira dinheiro do caixa agora. */
    public boolean saiDinheiroDoCaixa() {
        return this == DINHEIRO || this == PIX;
    }

    @Override
    public String toString() {
        return rotulo;
    }
}
