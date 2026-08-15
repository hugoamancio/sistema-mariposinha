package br.sistema.application.service;

import br.sistema.application.auth.AccessDeniedException;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.persistence.AuditoriaRepository;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.domain.model.auditoria.LogAuditoria;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProdutoServiceTest {

    private FakeProdutoRepository repository;
    private SessionManager sessionManager;
    private ProdutoService produtoService;

    @BeforeEach
    void setUp() {
        repository = new FakeProdutoRepository();
        sessionManager = new SessionManager();
        AuthorizationService authorizationService = new AuthorizationService(sessionManager);
        AuditoriaService auditoriaService = new AuditoriaService(new br.sistema.application.support.InMemoryAuditoriaRepository());
        produtoService = new ProdutoService(repository, authorizationService, auditoriaService, sessionManager);
    }

    @Test
    void vendedorCannotCriar() {
        openVendedor();
        assertThrows(AccessDeniedException.class, () -> produtoService.criar(sampleCadastro("VEND-001")));
    }

    @Test
    void adminCriarSucceeds() {
        openAdmin();
        Produto created = produtoService.criar(sampleCadastro("ADM-001"));
        assertEquals("ADM-001", created.codigo());
        assertEquals(StatusProduto.ATIVO, created.status());
    }

    @Test
    void duplicateCodigoRejected() {
        openAdmin();
        produtoService.criar(sampleCadastro("DUP-001"));
        assertThrows(IllegalArgumentException.class, () -> produtoService.criar(sampleCadastro("DUP-001")));
    }

    @Test
    void inativarSetsInativo() {
        openAdmin();
        Produto created = produtoService.criar(sampleCadastro("INA-001"));
        produtoService.inativar(created.id());
        Produto loaded = produtoService.buscarPorId(created.id());
        assertEquals(StatusProduto.INATIVO, loaded.status());
    }

    @Test
    void ehVendavelFalseWhenQtyZero() {
        openAdmin();
        Produto created = produtoService.criar(new ProdutoService.ProdutoCadastro(
                "Item",
                "ZERO-001",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                0,
                BigDecimal.ZERO,
                BigDecimal.TEN,
                Optional.empty(),
                Optional.empty(),
                StatusProduto.ATIVO,
                Optional.empty(),
                Optional.empty()
        ));
        assertFalse(produtoService.ehVendavel(created.id()));
    }

    @Test
    void listarAllowedForVendedor() {
        openAdmin();
        produtoService.criar(sampleCadastro("LST-001"));
        sessionManager.close();
        openVendedor();
        List<Produto> list = produtoService.listar("");
        assertEquals(1, list.size());
    }

    private static ProdutoService.ProdutoCadastro sampleCadastro(String codigo) {
        return new ProdutoService.ProdutoCadastro(
                "Produto Teste",
                codigo,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                5,
                new BigDecimal("10"),
                new BigDecimal("20"),
                Optional.empty(),
                Optional.empty(),
                StatusProduto.ATIVO,
                Optional.empty(),
                Optional.empty()
        );
    }

    private void openAdmin() {
        sessionManager.open(new SessionContext(1L, "admin", "Admin", PapelUsuario.ADMINISTRADOR, Instant.now()));
    }

    private void openVendedor() {
        sessionManager.open(new SessionContext(2L, "vend", "Vend", PapelUsuario.VENDEDOR, Instant.now()));
    }

    private static final class FakeProdutoRepository implements ProdutoRepository {
        private final List<Produto> products = new ArrayList<>();
        private final AtomicLong ids = new AtomicLong(1);

        @Override
        public Optional<Produto> findById(Long id) {
            return products.stream().filter(p -> id.equals(p.id())).findFirst();
        }

        @Override
        public Optional<Produto> findByCodigo(String codigo) {
            return products.stream().filter(p -> codigo.equals(p.codigo())).findFirst();
        }

        @Override
        public Optional<Produto> findByCodigoBarras(String codigoBarras) {
            return Optional.empty();
        }

        @Override
        public Produto save(Produto produto) {
            if (produto.id() == null) {
                Produto saved = new Produto(
                        ids.getAndIncrement(),
                        produto.nome(),
                        produto.codigo(),
                        produto.codigoBarras(),
                        produto.categoria(),
                        produto.marca(),
                        produto.cor(),
                        produto.tamanho(),
                        produto.quantidade(),
                        produto.precoCusto(),
                        produto.precoVenda(),
                        produto.margemLucro(),
                        produto.descricao(),
                        produto.status(),
                        produto.imagemPath(),
                        produto.identificadorEtiqueta(),
                        produto.criadoEm(),
                        produto.atualizadoEm()
                );
                products.add(saved);
                return saved;
            }
            products.removeIf(p -> p.id().equals(produto.id()));
            products.add(produto);
            return produto;
        }

        @Override
        public List<Produto> findAllAtivos() {
            return products.stream().filter(p -> p.status() == StatusProduto.ATIVO).toList();
        }

        @Override
        public List<Produto> findAllOrdenadosPorNome() {
            return List.copyOf(products);
        }

        @Override
        public List<Produto> pesquisar(String termo) {
            String t = termo.toLowerCase();
            return products.stream()
                    .filter(p -> p.nome().toLowerCase().contains(t) || p.codigo().toLowerCase().contains(t))
                    .toList();
        }

        @Override
        public boolean existsByCodigo(String codigo, Long excluirId) {
            return products.stream()
                    .anyMatch(p -> codigo.equals(p.codigo()) && (excluirId == null || !excluirId.equals(p.id())));
        }

        @Override
        public boolean existsByCodigoBarras(String codigoBarras, Long excluirId) {
            return false;
        }
    }
}
