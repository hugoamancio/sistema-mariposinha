package br.sistema.application.service;

import br.sistema.application.auth.NotAuthenticatedException;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.fiscal.DadosEmissaoFiscal;
import br.sistema.application.port.fiscal.FiscalEmissorPort;
import br.sistema.application.port.fiscal.NotaFiscalImpressaoPort;
import br.sistema.application.port.fiscal.ResultadoEmissaoFiscal;
import br.sistema.application.port.persistence.NotaFiscalRepository;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.application.port.persistence.VendaRepository;
import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.domain.model.fiscal.StatusNotaFiscal;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.domain.model.usuario.PapelUsuario;
import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Pagamento;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.domain.model.venda.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotaFiscalServiceTest {

    private FakeNotaFiscalRepository notaRepo;
    private FakeVendaRepository vendaRepo;
    private FakeProdutoRepository produtoRepo;
    private FakeFiscalEmissor emissor;
    private AtomicBoolean impressaoChamada;
    private NotaFiscalService service;
    private SessionManager sessionManager;

    @BeforeEach
    void setUp() {
        notaRepo = new FakeNotaFiscalRepository();
        vendaRepo = new FakeVendaRepository();
        produtoRepo = new FakeProdutoRepository();
        emissor = new FakeFiscalEmissor();
        impressaoChamada = new AtomicBoolean(false);
        sessionManager = new SessionManager();
        AuthorizationService auth = new AuthorizationService(sessionManager);
        AuditoriaService auditoria = new AuditoriaService(new br.sistema.application.support.InMemoryAuditoriaRepository());
        service = new NotaFiscalService(
                notaRepo,
                vendaRepo,
                produtoRepo,
                emissor,
                (nota, xml) -> impressaoChamada.set(true),
                auth,
                sessionManager,
                auditoria
        );
        openVendedor();
        seedVendaConcluida();
    }

    @Test
    void emitSuccess() {
        Optional<NotaFiscal> result = service.emitirParaVenda(1L);
        assertTrue(result.isPresent());
        assertEquals(StatusNotaFiscal.EMITIDA, result.get().status());
        assertEquals(StatusNotaFiscal.EMITIDA, notaRepo.findByVendaId(1L).orElseThrow().status());
    }

    @Test
    void emitirNaoImprime() {
        // Regressão do PDV: emitir a nota junto com a conclusão da venda disparava
        // a impressora sozinho, ou seja, confirmar o pagamento já imprimia. Emissão
        // e impressão são passos separados; só o operador dispara o segundo.
        service.emitirParaVenda(1L);

        assertFalse(impressaoChamada.get());
    }

    @Test
    void imprimirNotaDaVendaImprimeNotaJaEmitida() {
        service.emitirParaVenda(1L);
        assertFalse(impressaoChamada.get());

        assertTrue(service.imprimirNotaDaVenda(1L));

        assertTrue(impressaoChamada.get());
    }

    @Test
    void imprimirNotaDaVendaPodeRepetirSemEmitirNovamente() {
        // "Tentar imprimir novamente" não pode gerar uma segunda nota.
        service.emitirParaVenda(1L);
        String numeroEmitido = notaRepo.findByVendaId(1L).orElseThrow().numero();

        assertTrue(service.imprimirNotaDaVenda(1L));
        assertTrue(service.imprimirNotaDaVenda(1L));

        NotaFiscal depois = notaRepo.findByVendaId(1L).orElseThrow();
        assertEquals(numeroEmitido, depois.numero());
        assertEquals(StatusNotaFiscal.EMITIDA, depois.status());
    }

    @Test
    void imprimirNotaDaVendaSemNotaEmitidaNaoFaz() {
        emissor.fail = true;
        service.emitirParaVenda(1L);

        assertFalse(service.imprimirNotaDaVenda(1L));
        assertFalse(impressaoChamada.get());
    }

    @Test
    void emitAdapterFailure() {
        emissor.fail = true;
        Optional<NotaFiscal> result = service.emitirParaVenda(1L);
        assertTrue(result.isEmpty());
        assertEquals(StatusNotaFiscal.ERRO, notaRepo.findByVendaId(1L).orElseThrow().status());
    }

    @Test
    void emissorLancandoExcecaoAindaRegistraNotaComErro() {
        // Regressão: antes, uma exceção do emissor escapava e a venda ficava
        // concluída sem nenhuma linha em nota_fiscal — invisível na tela de Notas
        // fiscais e impossível de reprocessar.
        emissor.throwOnEmit = true;

        Optional<NotaFiscal> result = service.emitirParaVenda(1L);

        assertTrue(result.isEmpty());
        NotaFiscal registrada = notaRepo.findByVendaId(1L).orElseThrow();
        assertEquals(StatusNotaFiscal.ERRO, registrada.status());
    }

    @Test
    void falhaDeImpressaoNaoInvalidaNotaEmitida() {
        // Nota autorizada não pode ser perdida por causa de impressora offline: o
        // erro sobe para a tela oferecer nova tentativa, mas a nota segue emitida.
        NotaFiscalImpressaoPort impressoraQuebrada = (nota, xml) -> {
            throw new IllegalStateException("impressora offline");
        };
        NotaFiscalService comImpressoraQuebrada = new NotaFiscalService(
                notaRepo, vendaRepo, produtoRepo, emissor, impressoraQuebrada,
                new AuthorizationService(sessionManager), sessionManager,
                new AuditoriaService(new br.sistema.application.support.InMemoryAuditoriaRepository()));

        Optional<NotaFiscal> result = comImpressoraQuebrada.emitirParaVenda(1L);
        assertTrue(result.isPresent());
        assertEquals(StatusNotaFiscal.EMITIDA, result.get().status());

        assertThrows(IllegalStateException.class, () -> comImpressoraQuebrada.imprimirNotaDaVenda(1L));

        assertEquals(StatusNotaFiscal.EMITIDA, notaRepo.findByVendaId(1L).orElseThrow().status());
    }

    @Test
    void statusIntegracaoRefleteOAdaptador() {
        assertTrue(service.statusIntegracao().integracaoReal());
    }

    @Test
    void emitWhenEmitidaExistsThrows() {
        notaRepo.save(nota(StatusNotaFiscal.EMITIDA));
        assertThrows(IllegalArgumentException.class, () -> service.emitirParaVenda(1L));
    }

    @Test
    void reimprimirEmitida() {
        NotaFiscal emitida = notaRepo.save(nota(StatusNotaFiscal.EMITIDA));
        service.reimprimir(emitida.id());
        assertTrue(impressaoChamada.get());
    }

    @Test
    void reimprimirErroThrows() {
        NotaFiscal erro = notaRepo.save(nota(StatusNotaFiscal.ERRO));
        assertThrows(IllegalArgumentException.class, () -> service.reimprimir(erro.id()));
    }

    @Test
    void semSessao() {
        sessionManager.close();
        assertThrows(NotAuthenticatedException.class, () -> service.emitirParaVenda(1L));
    }

    private void seedVendaConcluida() {
        Instant now = Instant.now();
        produtoRepo.save(produto(10L, "SKU-10"));
        Venda venda = new Venda(
                1L,
                100L,
                1L,
                StatusVenda.CONCLUIDA,
                new BigDecimal("10.0000"),
                BigDecimal.ZERO,
                new BigDecimal("10.0000"),
                now,
                Optional.of(now),
                List.of(new ItemVenda(1L, 1L, 10L, 1, new BigDecimal("10.00"), BigDecimal.ZERO, new BigDecimal("10.0000"))),
                List.of(new Pagamento(1L, 1L, FormaPagamento.PIX, new BigDecimal("10.0000"), 1, BigDecimal.ZERO, now))
        );
        vendaRepo.save(venda);
    }

    private NotaFiscal nota(StatusNotaFiscal status) {
        return new NotaFiscal(
                5L,
                1L,
                "000000001",
                "1",
                status,
                Optional.of("1".repeat(44)),
                Optional.of("/tmp/x.xml"),
                Optional.of(Instant.now()),
                Instant.now()
        );
    }

    private void openVendedor() {
        sessionManager.open(new SessionContext(2L, "vend", "Vendedor", PapelUsuario.VENDEDOR, Instant.now()));
    }

    private static Produto produto(long id, String codigo) {
        Instant now = Instant.now();
        return new Produto(
                id, "Prod " + codigo, codigo, Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), 5,
                BigDecimal.ZERO, new BigDecimal("10.00"), Optional.empty(),
                Optional.empty(), StatusProduto.ATIVO, Optional.empty(), Optional.empty(),
                now, now
        );
    }

    private static final class FakeNotaFiscalRepository implements NotaFiscalRepository {
        private final AtomicLong ids = new AtomicLong(1);
        private final List<NotaFiscal> store = new ArrayList<>();

        @Override
        public Optional<NotaFiscal> findByVendaId(Long vendaId) {
            return store.stream().filter(n -> vendaId.equals(n.vendaId())).findFirst();
        }

        @Override
        public Optional<NotaFiscal> findById(Long id) {
            return store.stream().filter(n -> id.equals(n.id())).findFirst();
        }

        @Override
        public NotaFiscal save(NotaFiscal nota) {
            long id = nota.id() != null ? nota.id() : ids.getAndIncrement();
            NotaFiscal saved = new NotaFiscal(
                    id, nota.vendaId(), nota.numero(), nota.serie(), nota.status(),
                    nota.chaveAcesso(), nota.xmlPath(), nota.emitidaEm(), nota.criadoEm());
            store.removeIf(n -> id == n.id() || nota.vendaId().equals(n.vendaId()));
            store.add(saved);
            return saved;
        }

        @Override
        public long proximoNumero() {
            return store.size() + 1L;
        }

        @Override
        public List<NotaFiscal> listarRecentes(int limite) {
            return store.stream().limit(limite).toList();
        }
    }

    private static final class FakeVendaRepository implements VendaRepository {

        @Override
        public java.util.Optional<br.sistema.domain.model.venda.Venda> findByNumero(long numero) {
            return venda != null && venda.numero() == numero ? Optional.of(venda) : Optional.empty();
        }
        private Venda venda;

        @Override
        public Optional<Venda> findById(Long id) {
            return venda != null && id.equals(venda.id()) ? Optional.of(venda) : Optional.empty();
        }

        @Override
        public Venda save(Venda venda) {
            this.venda = venda;
            return venda;
        }

        @Override
        public long proximoNumero() {
            return 1;
        }

        @Override
        public Optional<Venda> findAbertaPorUsuario(long usuarioId) {
            return Optional.empty();
        }

        @Override
        public void cancelarAberta(long vendaId) {
        }
    }

    private static final class FakeProdutoRepository implements ProdutoRepository {
        private final List<Produto> produtos = new ArrayList<>();

        @Override
        public Optional<Produto> findById(Long id) {
            return produtos.stream().filter(p -> id.equals(p.id())).findFirst();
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
            produtos.removeIf(p -> produto.id() != null && produto.id().equals(p.id()));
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

    private static final class FakeFiscalEmissor implements FiscalEmissorPort {
        boolean fail;
        boolean throwOnEmit;

        @Override
        public ResultadoEmissaoFiscal emit(DadosEmissaoFiscal dados) {
            if (throwOnEmit) {
                throw new IllegalStateException("conexão com a SEFAZ indisponível");
            }
            if (fail) {
                return new ResultadoEmissaoFiscal(false, Optional.empty(), Optional.empty(), Optional.of("erro stub"));
            }
            return new ResultadoEmissaoFiscal(
                    true,
                    Optional.of("1".repeat(44)),
                    Optional.of("/tmp/test.xml"),
                    Optional.empty());
        }
    }
}
