package br.sistema.application.dto;

/**
 * Blocos complementares que o usuário pode exibir abaixo do gráfico.
 *
 * <p>Nenhum deles é carregado por padrão: o serviço só consulta o que a tela
 * pediu. Assim, esconder um bloco não é só cosmético — economiza a consulta.
 */
public enum BlocoDashboard {

    TOP_PRODUTOS("Produtos mais vendidos"),
    ULTIMAS_VENDAS("Últimas vendas"),
    ESTOQUE_BAIXO("Estoque baixo"),
    FORMAS_PAGAMENTO("Formas de pagamento"),
    CATEGORIAS("Categorias mais vendidas"),
    HORARIOS_PICO("Horários de maior movimento");

    private final String rotulo;

    BlocoDashboard(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }
}
