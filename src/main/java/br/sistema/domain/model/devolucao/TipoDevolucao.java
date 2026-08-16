package br.sistema.domain.model.devolucao;

/**
 * O que o cliente veio fazer no balcão. A distinção importa para o caixa: uma
 * {@link #DEVOLUCAO} tira dinheiro da gaveta (ou gera vale), uma {@link #TROCA}
 * normalmente não — o item volta ao estoque e outro sai numa venda nova.
 */
public enum TipoDevolucao {

    DEVOLUCAO("Devolução"),
    TROCA("Troca");

    private final String rotulo;

    TipoDevolucao(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }

    @Override
    public String toString() {
        return rotulo;
    }
}
