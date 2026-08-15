package br.sistema.application.service;

import br.sistema.application.auth.AccessDeniedException;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.impressao.CodigoBarrasPort;
import br.sistema.application.port.impressao.DadosEtiquetaImpressao;
import br.sistema.application.port.persistence.EtiquetaRepository;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.domain.model.etiqueta.Etiqueta;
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
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EtiquetaServiceTest {

    private FakeEtiquetaRepository etiquetaRepo;
    private FakeProdutoRepository produtoRepo;
    private AtomicReference<String> lastAudit;
    private EtiquetaService service;
    private SessionManager sessionManager;

    @BeforeEach
    void setUp() {
        etiquetaRepo = new FakeEtiquetaRepository();
        produtoRepo = new FakeProdutoRepository();
        lastAudit = new AtomicReference<>();
        sessionManager = new SessionManager();
        AuthorizationService auth = new AuthorizationService(sessionManager);
        AuditoriaService auditoria = new AuditoriaService(
                new br.sistema.application.support.InMemoryAuditoriaRepository(
                        e -> lastAudit.set(e.acao())));
        CodigoBarrasPort codigoBarras = (c, w, h) -> new byte[]{(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};
        service = new EtiquetaService(etiquetaRepo, produtoRepo, codigoBarras, auth, sessionManager, auditoria);
        loginAdmin();
        produtoRepo.produto = produtoAtivo();
    }

    @Test
    void gerarSuccess() {
        Etiqueta etiqueta = service.gerarParaProduto(1L);
        assertNotNull(etiqueta.id());
        assertTrue(etiqueta.codigo().startsWith("ETQ-1-"));
        assertEquals(AuditoriaService.ACAO_ETIQUETA_GERADA, lastAudit.get());
    }

    @Test
    void gerarDuplicateCodigoRejeita() {
        etiquetaRepo.existsByCodigo = true;
        assertThrows(IllegalArgumentException.class, () -> service.gerarParaProduto(1L));
    }

    @Test
    void gerarProdutoInativoRejeita() {
        Produto ativo = produtoAtivo();
        produtoRepo.produto = new Produto(
                ativo.id(), ativo.nome(), ativo.codigo(), ativo.codigoBarras(),
                ativo.categoria(), ativo.marca(), ativo.cor(), ativo.tamanho(),
                ativo.quantidade(), ativo.precoCusto(), ativo.precoVenda(), ativo.margemLucro(),
                ativo.descricao(), StatusProduto.INATIVO, ativo.imagemPath(),
                ativo.identificadorEtiqueta(), ativo.criadoEm(), ativo.atualizadoEm());
        assertThrows(IllegalArgumentException.class, () -> service.gerarParaProduto(1L));
    }

    @Test
    void prepararImpressaoPrimeiraOk() {
        Etiqueta etiqueta = service.gerarParaProduto(1L);
        DadosEtiquetaImpressao dados = service.prepararImpressao(etiqueta.id(), false);
        assertTrue(dados.barcodePng().length > 0);
    }

    @Test
    void prepararReimpressaoSemImpressaEmRejeita() {
        Etiqueta etiqueta = service.gerarParaProduto(1L);
        assertThrows(IllegalArgumentException.class, () -> service.prepararImpressao(etiqueta.id(), true));
    }

    @Test
    void semPermissaoGerarRejeita() {
        sessionManager.close();
        loginVendedor();
        assertThrows(AccessDeniedException.class, () -> service.gerarParaProduto(1L));
    }

    private void loginAdmin() {
        sessionManager.open(new SessionContext(1L, "admin", "Admin", PapelUsuario.ADMINISTRADOR, Instant.now()));
    }

    private void loginVendedor() {
        sessionManager.open(new SessionContext(2L, "vend", "Vendedor", PapelUsuario.VENDEDOR, Instant.now()));
    }

    private static Produto produtoAtivo() {
        Instant now = Instant.now();
        return new Produto(
                1L,
                "Produto Teste",
                "COD-1",
                Optional.of("7891234567890"),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                10,
                BigDecimal.ZERO,
                new BigDecimal("12.50"),
                Optional.empty(),
                Optional.empty(),
                StatusProduto.ATIVO,
                Optional.empty(),
                Optional.empty(),
                now,
                now
        );
    }

    private static final class FakeEtiquetaRepository implements EtiquetaRepository {
        private final List<Etiqueta> store = new ArrayList<>();
        private long nextId = 1;
        boolean existsByCodigo;

        @Override
        public Optional<Etiqueta> findById(Long id) {
            return store.stream().filter(e -> e.id().equals(id)).findFirst();
        }

        @Override
        public Optional<Etiqueta> findByCodigo(String codigo) {
            return store.stream().filter(e -> e.codigo().equals(codigo)).findFirst();
        }

        @Override
        public boolean existsByCodigo(String codigo) {
            return existsByCodigo || store.stream().anyMatch(e -> e.codigo().equals(codigo));
        }

        @Override
        public Etiqueta save(Etiqueta etiqueta) {
            if (etiqueta.id() == null) {
                Etiqueta saved = new Etiqueta(
                        nextId++,
                        etiqueta.produtoId(),
                        etiqueta.codigo(),
                        etiqueta.geradaEm(),
                        etiqueta.impressaEm()
                );
                store.add(saved);
                return saved;
            }
            store.removeIf(e -> e.id().equals(etiqueta.id()));
            store.add(etiqueta);
            return etiqueta;
        }

        @Override
        public List<Etiqueta> listarPorProduto(Long produtoId, int limite) {
            return store.stream().filter(e -> e.produtoId().map(produtoId::equals).orElse(false)).toList();
        }

        @Override
        public List<Etiqueta> listarRecentes(int limite) {
            return List.copyOf(store);
        }
    }

    private static final class FakeProdutoRepository implements ProdutoRepository {
        Produto produto;

        @Override
        public Optional<Produto> findById(Long id) {
            return produto != null && produto.id().equals(id) ? Optional.of(produto) : Optional.empty();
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
