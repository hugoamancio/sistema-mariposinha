package br.sistema.application.port.persistence;

import br.sistema.application.dto.CategoriaResumo;
import br.sistema.application.dto.PagamentoFormaResumo;
import br.sistema.application.dto.ProdutoRankingLinha;
import br.sistema.application.dto.VendaResumoLinha;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Agregações de leitura para o painel (SDD §14.2).
 * Limites e períodos devem ser validados via {@link br.sistema.domain.model.dashboard.DashboardRegras}.
 */
public interface DashboardRepository {

    BigDecimal somarFaturamento(Instant inicio, Instant fim);

    long contarVendas(Instant inicio, Instant fim);

    BigDecimal calcularTicketMedio(Instant inicio, Instant fim);

    List<ProdutoRankingLinha> topProdutosPorQuantidade(int limite, Instant inicio, Instant fim);

    List<VendaResumoLinha> ultimasVendas(int limite);

    long contarUsuariosComVendaNoPeriodo(Instant inicio, Instant fim);

    List<PagamentoFormaResumo> resumoPagamentosPorForma(Instant inicio, Instant fim);

    /**
     * Vendas concluídas do período, uma linha por venda, com as unidades já
     * somadas.
     *
     * <p>Base única dos quatro indicadores, da série do gráfico e dos horários de
     * pico — ver {@link VendaAgregadaLinha}.
     */
    List<VendaAgregadaLinha> listarVendasDoPeriodo(Instant inicio, Instant fim);

    /** Produtos mais vendidos por faturamento (o ranking por quantidade pode ser outro). */
    List<ProdutoRankingLinha> topProdutosPorValor(int limite, Instant inicio, Instant fim);

    /** Últimas vendas dentro do período escolhido, e não as últimas em geral. */
    List<VendaResumoLinha> ultimasVendasDoPeriodo(int limite, Instant inicio, Instant fim);

    List<CategoriaResumo> categoriasMaisVendidas(int limite, Instant inicio, Instant fim);
}
