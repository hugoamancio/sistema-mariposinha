package br.sistema.application.port.persistence;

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
}
