package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.dto.DashboardIndicadores;
import br.sistema.application.dto.DashboardSnapshot;
import br.sistema.application.port.persistence.DashboardRepository;
import br.sistema.application.port.persistence.EstoqueRepository;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.domain.model.dashboard.DashboardRegras;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

public final class DashboardService {

    private static final int LIMITE_TOP_PRODUTOS = 10;
    private static final int LIMITE_ULTIMAS_VENDAS = 10;
    private static final int LIMITE_ALERTAS_ESTOQUE = 20;
    private static final int DIAS_TOP_PRODUTOS = 7;

    private final DashboardRepository dashboardRepository;
    private final EstoqueRepository estoqueRepository;
    private final AuthorizationService authorizationService;

    public DashboardService(
            DashboardRepository dashboardRepository,
            EstoqueRepository estoqueRepository,
            AuthorizationService authorizationService
    ) {
        this.dashboardRepository = dashboardRepository;
        this.estoqueRepository = estoqueRepository;
        this.authorizationService = authorizationService;
    }

    public DashboardSnapshot carregarSnapshot() {
        authorizationService.require(Permissao.VER_RELATORIO_FINANCEIRO);

        ZoneId zone = ZoneId.systemDefault();
        LocalDate hoje = LocalDate.now(zone);
        DashboardRegras.validarDataReferencia(hoje);

        Instant inicioDia = hoje.atStartOfDay(zone).toInstant();
        Instant fimDia = hoje.plusDays(1).atStartOfDay(zone).toInstant();
        Instant inicioMes = hoje.withDayOfMonth(1).atStartOfDay(zone).toInstant();
        Instant fimMes = fimDia;

        Instant inicioTop = hoje.minusDays(DIAS_TOP_PRODUTOS - 1L).atStartOfDay(zone).toInstant();

        DashboardRegras.validarLimiteConsulta(LIMITE_TOP_PRODUTOS);
        DashboardRegras.validarLimiteConsulta(LIMITE_ULTIMAS_VENDAS);

        BigDecimal faturamentoDia = dashboardRepository.somarFaturamento(inicioDia, fimDia);
        BigDecimal faturamentoMes = dashboardRepository.somarFaturamento(inicioMes, fimMes);
        long vendasDia = dashboardRepository.contarVendas(inicioDia, fimDia);
        BigDecimal ticketMedio = dashboardRepository.calcularTicketMedio(inicioDia, fimDia);
        long usuariosAtivos = dashboardRepository.contarUsuariosComVendaNoPeriodo(inicioDia, fimDia);

        DashboardIndicadores indicadores = new DashboardIndicadores(
                scaleMoney(faturamentoDia),
                scaleMoney(faturamentoMes),
                vendasDia,
                scaleMoney(ticketMedio),
                usuariosAtivos
        );

        return new DashboardSnapshot(
                indicadores,
                dashboardRepository.topProdutosPorQuantidade(LIMITE_TOP_PRODUTOS, inicioTop, fimDia),
                dashboardRepository.ultimasVendas(LIMITE_ULTIMAS_VENDAS),
                dashboardRepository.resumoPagamentosPorForma(inicioDia, fimDia),
                cap(estoqueRepository.listarEstoqueBaixo()),
                cap(estoqueRepository.listarSemEstoque()),
                Instant.now()
        );
    }

    private static BigDecimal scaleMoney(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static List<EstoqueResumo> cap(List<EstoqueResumo> list) {
        if (list.size() <= LIMITE_ALERTAS_ESTOQUE) {
            return list;
        }
        return list.subList(0, LIMITE_ALERTAS_ESTOQUE);
    }
}
