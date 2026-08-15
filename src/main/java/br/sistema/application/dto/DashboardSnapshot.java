package br.sistema.application.dto;

import br.sistema.application.port.persistence.EstoqueResumo;

import java.time.Instant;
import java.util.List;

public record DashboardSnapshot(
        DashboardIndicadores indicadores,
        List<ProdutoRankingLinha> topProdutos,
        List<VendaResumoLinha> ultimasVendas,
        List<PagamentoFormaResumo> pagamentosHoje,
        List<EstoqueResumo> estoqueBaixo,
        List<EstoqueResumo> semEstoque,
        Instant geradoEm
) {
}
