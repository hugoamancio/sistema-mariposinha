package br.sistema.application.service;

import br.sistema.application.auth.AccessDeniedException;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.dto.BlocoDashboard;
import br.sistema.application.dto.CategoriaResumo;
import br.sistema.application.dto.MetricaDashboard;
import br.sistema.application.dto.PagamentoFormaResumo;
import br.sistema.application.dto.PeriodoDashboard;
import br.sistema.application.dto.PontoDashboard;
import br.sistema.application.dto.ProdutoRankingLinha;
import br.sistema.application.dto.VendaResumoLinha;
import br.sistema.application.dto.VisaoDashboard;
import br.sistema.application.port.persistence.DashboardRepository;
import br.sistema.application.port.persistence.EstoqueRepository;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.application.port.persistence.VendaAgregadaLinha;
import br.sistema.domain.model.dashboard.Granularidade;
import br.sistema.domain.model.usuario.PapelUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardServiceTest {

    private static final ZoneId ZONE = ZoneId.systemDefault();

    private FakeDashboardRepository dashboardRepo;
    private FakeEstoqueRepository estoqueRepo;
    private DashboardService service;
    private SessionManager sessionManager;

    @BeforeEach
    void setUp() {
        dashboardRepo = new FakeDashboardRepository();
        estoqueRepo = new FakeEstoqueRepository();
        sessionManager = new SessionManager();
        AuthorizationService auth = new AuthorizationService(sessionManager);
        service = new DashboardService(dashboardRepo, estoqueRepo, auth);
        loginAdmin();
    }

    @Test
    void indicadoresSaemDasVendasDoPeriodo() {
        LocalDate hoje = LocalDate.now();
        dashboardRepo.vendas = List.of(
                venda(hoje, 10, "100.00", 2),
                venda(hoje, 11, "50.00", 3),
                venda(hoje, 15, "30.00", 1));

        VisaoDashboard visao = service.carregarVisao(PeriodoDashboard.dia(hoje), Set.of());

        assertEquals(new BigDecimal("180.00"), visao.atual().faturamento());
        assertEquals(3L, visao.atual().vendas());
        assertEquals(new BigDecimal("60.00"), visao.atual().ticketMedio());
        assertEquals(6L, visao.atual().unidades());
        assertFalse(visao.vazio());
    }

    @Test
    void periodoSemVendasFicaVazioEmVezDeQuebrar() {
        VisaoDashboard visao = service.carregarVisao(PeriodoDashboard.dia(LocalDate.now()), Set.of());

        assertTrue(visao.vazio());
        assertEquals(BigDecimal.ZERO.setScale(2), visao.atual().faturamento());
        assertEquals(0L, visao.atual().vendas());
        assertEquals(BigDecimal.ZERO.setScale(2), visao.atual().ticketMedio());
        // A série continua existindo (24 horas zeradas): a tela decide mostrar o
        // estado vazio, mas não recebe uma lista nula.
        assertEquals(24, visao.serie().size());
    }

    @Test
    void hojeUsaGranularidadePorHora() {
        LocalDate hoje = LocalDate.now();
        dashboardRepo.vendas = List.of(venda(hoje, 8, "40.00", 1), venda(hoje, 8, "60.00", 2));

        VisaoDashboard visao = service.carregarVisao(PeriodoDashboard.dia(hoje), Set.of());

        assertEquals(Granularidade.HORA, visao.granularidade());
        assertEquals(24, visao.serie().size());
        PontoDashboard oitoHoras = visao.serie().get(8);
        assertEquals("08h", oitoHoras.rotulo());
        assertEquals(new BigDecimal("100.00"), oitoHoras.faturamento());
        assertEquals(2L, oitoHoras.vendas());
        assertEquals(3L, oitoHoras.unidades());
        assertEquals(new BigDecimal("50.00"), oitoHoras.ticketMedio());
    }

    @Test
    void trintaDiasUsaGranularidadePorDiaEIncluiDiasSemVenda() {
        LocalDate hoje = LocalDate.now();
        PeriodoDashboard periodo = PeriodoDashboard.de(hoje.minusDays(29), hoje);
        dashboardRepo.vendas = List.of(venda(hoje, 12, "80.00", 4));

        VisaoDashboard visao = service.carregarVisao(periodo, Set.of());

        assertEquals(Granularidade.DIA, visao.granularidade());
        assertEquals(30, visao.serie().size());
        assertEquals(new BigDecimal("80.00"), visao.serie().get(29).faturamento());
        assertEquals(BigDecimal.ZERO.setScale(2), visao.serie().get(0).faturamento());
    }

    @Test
    void anoInteiroUsaGranularidadePorMes() {
        LocalDate fim = LocalDate.of(2026, 12, 31);
        VisaoDashboard visao = service.carregarVisao(
                PeriodoDashboard.de(LocalDate.of(2026, 1, 1), fim), Set.of());

        assertEquals(Granularidade.MES, visao.granularidade());
        assertEquals(12, visao.serie().size());
    }

    @Test
    void asQuatroMetricasSaemDaMesmaCargaSemNovaConsulta() {
        LocalDate hoje = LocalDate.now();
        dashboardRepo.vendas = List.of(venda(hoje, 9, "100.00", 5));

        VisaoDashboard visao = service.carregarVisao(PeriodoDashboard.dia(hoje), Set.of());
        int consultasAposCarga = dashboardRepo.chamadasListarVendas;

        for (MetricaDashboard metrica : MetricaDashboard.values()) {
            assertNotNull(metrica.valor(visao.atual()));
            assertNotNull(metrica.valor(visao.serie().get(9)));
        }
        assertEquals(consultasAposCarga, dashboardRepo.chamadasListarVendas,
                "trocar de métrica não pode voltar ao banco");
    }

    @Test
    void umaConsultaDeVendasPorPeriodoAtualEAnterior() {
        service.carregarVisao(PeriodoDashboard.dia(LocalDate.now()), Set.of());

        assertEquals(2, dashboardRepo.chamadasListarVendas);
    }

    @Test
    void comparacaoUsaPeriodoAnteriorDeMesmaDuracao() {
        LocalDate hoje = LocalDate.now();
        dashboardRepo.vendasPorJanela = true;
        dashboardRepo.vendas = List.of(venda(hoje, 10, "120.00", 1));
        dashboardRepo.vendasAnteriores = List.of(venda(hoje.minusDays(1), 10, "100.00", 1));

        VisaoDashboard visao = service.carregarVisao(PeriodoDashboard.dia(hoje), Set.of());

        assertEquals(new BigDecimal("100.00"), visao.anterior().faturamento());
        assertEquals(new BigDecimal("20.0"), visao.variacao(MetricaDashboard.FATURAMENTO).orElseThrow());
    }

    @Test
    void semPeriodoAnteriorNaoInventaPercentual() {
        LocalDate hoje = LocalDate.now();
        dashboardRepo.vendasPorJanela = true;
        dashboardRepo.vendas = List.of(venda(hoje, 10, "120.00", 1));
        dashboardRepo.vendasAnteriores = List.of();

        VisaoDashboard visao = service.carregarVisao(PeriodoDashboard.dia(hoje), Set.of());

        assertTrue(visao.variacao(MetricaDashboard.FATURAMENTO).isEmpty());
    }

    @Test
    void blocoNaoSelecionadoNaoGeraConsulta() {
        service.carregarVisao(PeriodoDashboard.dia(LocalDate.now()), Set.of());

        assertEquals(0, dashboardRepo.chamadasTopProdutos);
        assertEquals(0, dashboardRepo.chamadasUltimasVendas);
        assertEquals(0, dashboardRepo.chamadasPagamentos);
        assertEquals(0, dashboardRepo.chamadasCategorias);
        assertEquals(0, estoqueRepo.chamadasEstoqueBaixo);
    }

    @Test
    void blocoSelecionadoTrazSeusDados() {
        VisaoDashboard visao = service.carregarVisao(
                PeriodoDashboard.dia(LocalDate.now()),
                Set.of(BlocoDashboard.TOP_PRODUTOS, BlocoDashboard.ULTIMAS_VENDAS));

        assertEquals(1, visao.topProdutosPorQuantidade().size());
        assertEquals(1, visao.topProdutosPorValor().size());
        assertEquals(1, visao.ultimasVendas().size());
        assertTrue(visao.formasPagamento().isEmpty());
        assertTrue(visao.estoqueBaixo().isEmpty());
    }

    @Test
    void horariosDePicoNaoCustamConsultaExtra() {
        LocalDate hoje = LocalDate.now();
        dashboardRepo.vendas = List.of(
                venda(hoje, 14, "10.00", 1),
                venda(hoje, 14, "20.00", 1),
                venda(hoje, 9, "30.00", 1));

        VisaoDashboard visao = service.carregarVisao(
                PeriodoDashboard.dia(hoje), Set.of(BlocoDashboard.HORARIOS_PICO));

        assertEquals(2, dashboardRepo.chamadasListarVendas);
        assertEquals(2, visao.horarios().size());
        assertEquals(14, visao.horarios().get(0).hora(), "hora de maior movimento vem primeiro");
        assertEquals(2L, visao.horarios().get(0).vendas());
    }

    @Test
    void acimaDoLimiteDeBlocosRejeita() {
        assertThrows(IllegalArgumentException.class, () -> service.carregarVisao(
                PeriodoDashboard.dia(LocalDate.now()),
                Set.of(BlocoDashboard.TOP_PRODUTOS,
                        BlocoDashboard.ULTIMAS_VENDAS,
                        BlocoDashboard.CATEGORIAS)));
    }

    @Test
    void semPermissaoRejeita() {
        sessionManager.close();
        loginVendedor();
        PeriodoDashboard periodo = PeriodoDashboard.dia(LocalDate.now());
        assertThrows(AccessDeniedException.class, () -> service.carregarVisao(periodo, Set.of()));
    }

    private void loginAdmin() {
        sessionManager.open(new SessionContext(1L, "admin", "Admin", PapelUsuario.ADMINISTRADOR, Instant.now()));
    }

    private void loginVendedor() {
        sessionManager.open(new SessionContext(2L, "vend", "Vendedor", PapelUsuario.VENDEDOR, Instant.now()));
    }

    private static VendaAgregadaLinha venda(LocalDate dia, int hora, String total, long unidades) {
        Instant instante = LocalDateTime.of(dia, java.time.LocalTime.of(hora, 30)).atZone(ZONE).toInstant();
        return new VendaAgregadaLinha(instante, new BigDecimal(total), unidades);
    }

    private static final class FakeDashboardRepository implements DashboardRepository {

        private List<VendaAgregadaLinha> vendas = List.of();
        private List<VendaAgregadaLinha> vendasAnteriores = List.of();
        /** Quando true, a segunda chamada devolve {@code vendasAnteriores}. */
        private boolean vendasPorJanela;
        private int chamadasListarVendas;
        private int chamadasTopProdutos;
        private int chamadasUltimasVendas;
        private int chamadasPagamentos;
        private int chamadasCategorias;

        @Override
        public List<VendaAgregadaLinha> listarVendasDoPeriodo(Instant inicio, Instant fim) {
            chamadasListarVendas++;
            if (vendasPorJanela && chamadasListarVendas > 1) {
                return vendasAnteriores;
            }
            if (chamadasListarVendas > 1) {
                return List.of();
            }
            return new ArrayList<>(vendas);
        }

        @Override
        public BigDecimal somarFaturamento(Instant inicio, Instant fim) {
            return new BigDecimal("150.00");
        }

        @Override
        public long contarVendas(Instant inicio, Instant fim) {
            return 3L;
        }

        @Override
        public BigDecimal calcularTicketMedio(Instant inicio, Instant fim) {
            return new BigDecimal("50.00");
        }

        @Override
        public List<ProdutoRankingLinha> topProdutosPorQuantidade(int limite, Instant inicio, Instant fim) {
            chamadasTopProdutos++;
            return List.of(new ProdutoRankingLinha(1L, "Prod A", 5L, new BigDecimal("100.00")));
        }

        @Override
        public List<ProdutoRankingLinha> topProdutosPorValor(int limite, Instant inicio, Instant fim) {
            chamadasTopProdutos++;
            return List.of(new ProdutoRankingLinha(2L, "Prod B", 2L, new BigDecimal("400.00")));
        }

        @Override
        public List<VendaResumoLinha> ultimasVendas(int limite) {
            return List.of(new VendaResumoLinha(1L, 100L, new BigDecimal("50.00"), Instant.now(), "Admin"));
        }

        @Override
        public List<VendaResumoLinha> ultimasVendasDoPeriodo(int limite, Instant inicio, Instant fim) {
            chamadasUltimasVendas++;
            return List.of(new VendaResumoLinha(1L, 100L, new BigDecimal("50.00"), Instant.now(), "Admin"));
        }

        @Override
        public List<CategoriaResumo> categoriasMaisVendidas(int limite, Instant inicio, Instant fim) {
            chamadasCategorias++;
            return List.of(new CategoriaResumo("Camisetas", 8L, new BigDecimal("240.00")));
        }

        @Override
        public long contarUsuariosComVendaNoPeriodo(Instant inicio, Instant fim) {
            return 1L;
        }

        @Override
        public List<PagamentoFormaResumo> resumoPagamentosPorForma(Instant inicio, Instant fim) {
            chamadasPagamentos++;
            return List.of(new PagamentoFormaResumo("DINHEIRO", new BigDecimal("150.00"), 2L));
        }
    }

    private static final class FakeEstoqueRepository implements EstoqueRepository {

        private int chamadasEstoqueBaixo;

        @Override
        public java.util.Optional<br.sistema.domain.model.estoque.Estoque> findByProdutoId(long produtoId) {
            return java.util.Optional.empty();
        }

        @Override
        public br.sistema.domain.model.estoque.Estoque save(br.sistema.domain.model.estoque.Estoque estoque) {
            return estoque;
        }

        @Override
        public br.sistema.domain.model.estoque.Estoque persistirAlteracaoCompleta(
                br.sistema.domain.model.estoque.Estoque estoque,
                br.sistema.domain.model.estoque.Movimentacao movimentacao,
                br.sistema.domain.model.produto.Produto produtoSync
        ) {
            return estoque;
        }

        @Override
        public List<EstoqueResumo> listarTodosOrdenadosPorProdutoNome() {
            return List.of();
        }

        @Override
        public List<EstoqueResumo> listarEstoqueBaixo() {
            chamadasEstoqueBaixo++;
            return List.of(new EstoqueResumo(1L, 1L, "P1", "Baixo", "Cat", 2, 5, Instant.now()));
        }

        @Override
        public List<EstoqueResumo> listarSemEstoque() {
            return List.of(new EstoqueResumo(2L, 2L, "P2", "Zerado", "Cat", 0, 1, Instant.now()));
        }

        @Override
        public List<EstoqueResumo> pesquisar(String termo) {
            return List.of();
        }

        @Override
        public boolean existsByProdutoId(long produtoId) {
            return false;
        }
    }
}
