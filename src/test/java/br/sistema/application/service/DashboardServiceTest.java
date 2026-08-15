package br.sistema.application.service;

import br.sistema.application.auth.AccessDeniedException;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.dto.DashboardIndicadores;
import br.sistema.application.dto.DashboardSnapshot;
import br.sistema.application.dto.PagamentoFormaResumo;
import br.sistema.application.dto.ProdutoRankingLinha;
import br.sistema.application.dto.VendaResumoLinha;
import br.sistema.application.port.persistence.DashboardRepository;
import br.sistema.application.port.persistence.EstoqueRepository;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.domain.model.usuario.PapelUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DashboardServiceTest {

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
    void carregarSnapshot_retornaIndicadoresMockados() {
        DashboardSnapshot snapshot = service.carregarSnapshot();
        assertNotNull(snapshot.geradoEm());
        assertEquals(new BigDecimal("150.00"), snapshot.indicadores().faturamentoDia());
        assertEquals(3L, snapshot.indicadores().vendasDia());
        assertEquals(1, snapshot.topProdutos().size());
        assertEquals(1, snapshot.ultimasVendas().size());
        assertEquals(1, snapshot.pagamentosHoje().size());
        assertEquals(1, snapshot.estoqueBaixo().size());
        assertEquals(1, snapshot.semEstoque().size());
    }

    @Test
    void carregarSnapshot_semPermissaoRejeita() {
        sessionManager.close();
        loginVendedor();
        assertThrows(AccessDeniedException.class, () -> service.carregarSnapshot());
    }

    private void loginAdmin() {
        sessionManager.open(new SessionContext(1L, "admin", "Admin", PapelUsuario.ADMINISTRADOR, Instant.now()));
    }

    private void loginVendedor() {
        sessionManager.open(new SessionContext(2L, "vend", "Vendedor", PapelUsuario.VENDEDOR, Instant.now()));
    }

    private static final class FakeDashboardRepository implements DashboardRepository {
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
            return List.of(new ProdutoRankingLinha(1L, "Prod A", 5L, new BigDecimal("100.00")));
        }

        @Override
        public List<VendaResumoLinha> ultimasVendas(int limite) {
            return List.of(new VendaResumoLinha(1L, 100L, new BigDecimal("50.00"), Instant.now(), "Admin"));
        }

        @Override
        public long contarUsuariosComVendaNoPeriodo(Instant inicio, Instant fim) {
            return 1L;
        }

        @Override
        public List<PagamentoFormaResumo> resumoPagamentosPorForma(Instant inicio, Instant fim) {
            return List.of(new PagamentoFormaResumo("DINHEIRO", new BigDecimal("150.00"), 2L));
        }
    }

    private static final class FakeEstoqueRepository implements EstoqueRepository {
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
