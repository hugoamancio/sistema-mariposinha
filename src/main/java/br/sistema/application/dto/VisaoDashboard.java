package br.sistema.application.dto;

import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.domain.model.dashboard.DashboardRegras;
import br.sistema.domain.model.dashboard.Granularidade;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Tudo que o painel precisa para uma escolha de período, em uma única carga.
 *
 * <p>Os quatro indicadores, a comparação com o período anterior e a série do
 * gráfico saem do mesmo conjunto de vendas; os blocos complementares só vêm
 * preenchidos se a tela os pediu. Trocar a métrica do gráfico não exige recarga
 * nenhuma — é o mesmo {@code serie} lido por outro campo.
 */
public record VisaoDashboard(
        PeriodoDashboard periodo,
        Granularidade granularidade,
        IndicadoresPeriodo atual,
        IndicadoresPeriodo anterior,
        long devolucoesQuantidade,
        BigDecimal devolucoesValor,
        List<PontoDashboard> serie,
        List<ProdutoRankingLinha> topProdutosPorQuantidade,
        List<ProdutoRankingLinha> topProdutosPorValor,
        List<VendaResumoLinha> ultimasVendas,
        List<PagamentoFormaResumo> formasPagamento,
        List<CategoriaResumo> categorias,
        List<HoraMovimento> horarios,
        List<EstoqueResumo> estoqueBaixo,
        Instant geradoEm
) {

    public VisaoDashboard {
        devolucoesValor = devolucoesValor == null ? BigDecimal.ZERO : devolucoesValor;
        serie = imutavel(serie);
        topProdutosPorQuantidade = imutavel(topProdutosPorQuantidade);
        topProdutosPorValor = imutavel(topProdutosPorValor);
        ultimasVendas = imutavel(ultimasVendas);
        formasPagamento = imutavel(formasPagamento);
        categorias = imutavel(categorias);
        horarios = imutavel(horarios);
        estoqueBaixo = imutavel(estoqueBaixo);
    }

    /** Nenhuma venda no período: a tela mostra estado vazio, não gráfico quebrado. */
    public boolean vazio() {
        return atual.semMovimento();
    }

    /**
     * Variação da métrica contra o período anterior, ou vazio quando não há base
     * de comparação (período anterior sem movimento).
     */
    public Optional<BigDecimal> variacao(MetricaDashboard metrica) {
        return DashboardRegras.variacaoPercentual(metrica.valor(atual), metrica.valor(anterior));
    }

    private static <T> List<T> imutavel(List<T> lista) {
        return lista == null ? List.of() : List.copyOf(lista);
    }
}
