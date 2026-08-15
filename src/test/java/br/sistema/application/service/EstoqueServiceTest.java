package br.sistema.application.service;

import br.sistema.application.auth.AccessDeniedException;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.persistence.EstoqueRepository;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.application.port.persistence.MovimentacaoRepository;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.domain.model.estoque.Estoque;
import br.sistema.domain.model.estoque.Movimentacao;
import br.sistema.domain.model.estoque.TipoMovimentacao;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.domain.model.usuario.PapelUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EstoqueServiceTest {

    private FakeEstoqueRepository estoqueRepository;
    private FakeMovimentacaoRepository movimentacaoRepository;
    private FakeProdutoRepository produtoRepository;
    private SessionManager sessionManager;
    private EstoqueService estoqueService;

    @BeforeEach
    void setUp() {
        produtoRepository = new FakeProdutoRepository();
        movimentacaoRepository = new FakeMovimentacaoRepository();
        estoqueRepository = new FakeEstoqueRepository(produtoRepository, movimentacaoRepository);
        sessionManager = new SessionManager();
        AuthorizationService authorizationService = new AuthorizationService(sessionManager);
        AuditoriaService auditoriaService = new AuditoriaService(new br.sistema.application.support.InMemoryAuditoriaRepository());
        estoqueService = new EstoqueService(
                estoqueRepository,
                movimentacaoRepository,
                produtoRepository,
                authorizationService,
                sessionManager,
                auditoriaService
        );
        produtoRepository.seed(produto(1L, "P-001", 10));
        estoqueRepository.seed(new Estoque(1L, 1L, 10, 2, Instant.now()));
    }

    @Test
    void entradaIncreasesBalance() {
        openAdmin();
        EstoqueResumo resumo = estoqueService.registrarEntrada(1L, 3, "compra");
        assertEquals(13, resumo.quantidade());
        assertEquals(13, produtoRepository.findById(1L).orElseThrow().quantidade());
    }

    @Test
    void saidaThrowsWhenInsufficient() {
        openAdmin();
        assertThrows(IllegalArgumentException.class, () -> estoqueService.registrarSaidaManual(1L, 20, "teste"));
    }

    @Test
    void transferMovesQuantity() {
        openAdmin();
        produtoRepository.seed(produto(2L, "P-002", 5));
        estoqueRepository.seed(new Estoque(2L, 2L, 5, 0, Instant.now()));
        estoqueService.registrarTransferencia(1L, 2L, 4, "troca");
        assertEquals(6, estoqueRepository.findByProdutoId(1L).orElseThrow().quantidade());
        assertEquals(9, estoqueRepository.findByProdutoId(2L).orElseThrow().quantidade());
    }

    @Test
    void inventarioSetsAbsoluteQty() {
        openAdmin();
        EstoqueResumo resumo = estoqueService.registrarInventario(1L, 7, "contagem");
        assertEquals(7, resumo.quantidade());
    }

    @Test
    void vendedorCannotRegistrarEntrada() {
        openVendedor();
        assertThrows(AccessDeniedException.class, () -> estoqueService.registrarEntrada(1L, 1, "x"));
    }

    @Test
    void listarAllowedForVendedor() {
        openVendedor();
        List<EstoqueResumo> list = estoqueService.listar("");
        assertEquals(1, list.size());
    }

    private void openAdmin() {
        sessionManager.open(new SessionContext(1L, "admin", "Admin", PapelUsuario.ADMINISTRADOR, Instant.now()));
    }

    private void openVendedor() {
        sessionManager.open(new SessionContext(2L, "vend", "Vendedor", PapelUsuario.VENDEDOR, Instant.now()));
    }

    private static Produto produto(long id, String codigo, int qty) {
        return new Produto(
                id,
                "Produto " + codigo,
                codigo,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                qty,
                BigDecimal.ZERO,
                BigDecimal.TEN,
                Optional.empty(),
                Optional.empty(),
                StatusProduto.ATIVO,
                Optional.empty(),
                Optional.empty(),
                Instant.now(),
                Instant.now()
        );
    }

    private static final class FakeEstoqueRepository implements EstoqueRepository {
        private final AtomicLong ids = new AtomicLong(1);
        private final List<Estoque> rows = new ArrayList<>();
        private final FakeProdutoRepository produtoRepository;
        private final FakeMovimentacaoRepository movimentacaoRepository;

        FakeEstoqueRepository(
                FakeProdutoRepository produtoRepository,
                FakeMovimentacaoRepository movimentacaoRepository
        ) {
            this.produtoRepository = produtoRepository;
            this.movimentacaoRepository = movimentacaoRepository;
        }

        void seed(Estoque estoque) {
            rows.add(estoque);
        }

        @Override
        public Optional<Estoque> findByProdutoId(long produtoId) {
            return rows.stream().filter(e -> e.produtoId() == produtoId).findFirst();
        }

        @Override
        public Estoque save(Estoque estoque) {
            if (estoque.id() == null) {
                Estoque saved = new Estoque(ids.getAndIncrement(), estoque.produtoId(),
                        estoque.quantidade(), estoque.quantidadeMinima(), estoque.atualizadoEm());
                rows.add(saved);
                return saved;
            }
            rows.removeIf(e -> e.id().equals(estoque.id()));
            rows.add(estoque);
            return estoque;
        }

        @Override
        public Estoque persistirAlteracaoCompleta(Estoque estoque, Movimentacao movimentacao, Produto produtoSync) {
            Estoque saved = save(estoque);
            produtoRepository.save(produtoSync);
            movimentacaoRepository.save(movimentacao);
            return saved;
        }

        @Override
        public List<EstoqueResumo> listarTodosOrdenadosPorProdutoNome() {
            return rows.stream()
                    .map(e -> {
                        Produto p = produtoRepository.findById(e.produtoId()).orElseThrow();
                        return new EstoqueResumo(
                                e.id(), e.produtoId(), p.codigo(), p.nome(),
                                p.categoria().orElse(""), e.quantidade(), e.quantidadeMinima(), e.atualizadoEm());
                    })
                    .toList();
        }

        @Override
        public List<EstoqueResumo> listarEstoqueBaixo() {
            return List.of();
        }

        @Override
        public List<EstoqueResumo> listarSemEstoque() {
            return List.of();
        }

        @Override
        public List<EstoqueResumo> pesquisar(String termo) {
            return List.of();
        }

        @Override
        public boolean existsByProdutoId(long produtoId) {
            return findByProdutoId(produtoId).isPresent();
        }
    }

    private static final class FakeMovimentacaoRepository implements MovimentacaoRepository {
        private final List<Movimentacao> movs = new ArrayList<>();

        @Override
        public Movimentacao save(Movimentacao movimentacao) {
            movs.add(movimentacao);
            return movimentacao;
        }

        @Override
        public List<Movimentacao> listarPorProduto(long produtoId, int limite) {
            return movs.stream().filter(m -> m.produtoId() == produtoId).limit(limite).toList();
        }

        @Override
        public List<Movimentacao> listarRecentes(int limite) {
            return movs.stream().limit(limite).toList();
        }
    }

    private static final class FakeProdutoRepository implements ProdutoRepository {
        private final List<Produto> produtos = new ArrayList<>();

        void seed(Produto produto) {
            produtos.add(produto);
        }

        @Override
        public Optional<Produto> findById(Long id) {
            return produtos.stream().filter(p -> p.id().equals(id)).findFirst();
        }

        @Override
        public Optional<Produto> findByCodigo(String codigo) {
            return Optional.empty();
        }

        @Override
        public Optional<Produto> findByCodigoBarras(String codigoBarras) {
            return Optional.empty();
        }

        @Override
        public Produto save(Produto produto) {
            produtos.removeIf(p -> p.id().equals(produto.id()));
            produtos.add(produto);
            return produto;
        }

        @Override
        public List<Produto> findAllAtivos() {
            return List.of();
        }

        @Override
        public List<Produto> findAllOrdenadosPorNome() {
            return List.of();
        }

        @Override
        public List<Produto> pesquisar(String termo) {
            return List.of();
        }

        @Override
        public boolean existsByCodigo(String codigo, Long excluirId) {
            return false;
        }

        @Override
        public boolean existsByCodigoBarras(String codigoBarras, Long excluirId) {
            return false;
        }
    }
}
