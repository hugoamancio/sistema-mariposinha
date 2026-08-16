package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.dto.PagamentoLinha;
import br.sistema.application.port.fiscal.ResultadoEmissaoFiscal;
import br.sistema.application.port.persistence.ConcluirVendaPort;
import br.sistema.application.port.persistence.EtiquetaRepository;
import br.sistema.application.port.persistence.NotaFiscalRepository;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.application.port.persistence.VendaRepository;
import br.sistema.domain.model.etiqueta.Etiqueta;
import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.domain.model.usuario.PapelUsuario;
import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.domain.model.venda.Venda;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VendaServiceTest {

    private FakeVendaRepository vendaRepository;
    private FakeProdutoRepository produtoRepository;
    private FakeEtiquetaRepository etiquetaRepository;
    private FakeConcluirVendaPort concluirVendaPort;
    private SessionManager sessionManager;
    private VendaService vendaService;

    @BeforeEach
    void setUp() {
        vendaRepository = new FakeVendaRepository();
        produtoRepository = new FakeProdutoRepository();
        etiquetaRepository = new FakeEtiquetaRepository();
        concluirVendaPort = new FakeConcluirVendaPort();
        sessionManager = new SessionManager();
        AuthorizationService authorizationService = new AuthorizationService(sessionManager);
        AuditoriaService auditoriaService = new AuditoriaService(new br.sistema.application.support.InMemoryAuditoriaRepository());
        NotaFiscalService notaFiscalService = new NotaFiscalService(
                new InMemoryNotaFiscalRepository(),
                vendaRepository,
                produtoRepository,
                dados -> new ResultadoEmissaoFiscal(
                        true,
                        Optional.of("1".repeat(44)),
                        Optional.of("/tmp/nf.xml"),
                        Optional.empty()),
                (nota, xml) -> {},
                authorizationService,
                sessionManager,
                auditoriaService
        );
        vendaService = new VendaService(
                vendaRepository,
                produtoRepository,
                etiquetaRepository,
                concluirVendaPort,
                authorizationService,
                sessionManager,
                auditoriaService,
                notaFiscalService
        );
        openVendedor();
    }

    @Test
    void adicionarPorCodigoBarrasAddsItemAndSubtotal() {
        Produto produto = produtoAtivo("789", "BC-789", 10, new BigDecimal("25.00"));
        produtoRepository.save(produto);
        Venda venda = vendaService.adicionarPorCodigoBarras("BC-789");
        assertEquals(1, venda.itens().size());
        assertTrue(venda.subtotal().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    void mergeSameProductIncrementsQty() {
        Produto produto = produtoAtivo("A1", "BC-A1", 10, new BigDecimal("10.00"));
        produtoRepository.save(produto);
        vendaService.adicionarPorCodigoBarras("BC-A1");
        Venda venda = vendaService.adicionarPorCodigoBarras("BC-A1");
        assertEquals(1, venda.itens().size());
        assertEquals(2, venda.itens().getFirst().quantidade());
    }

    @Test
    void inactiveProductThrows() {
        Produto inativo = new Produto(
                null,
                "Inativo",
                "IN-001",
                Optional.of("BC-IN"),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                5,
                BigDecimal.ZERO,
                new BigDecimal("10"),
                Optional.empty(),
                Optional.empty(),
                StatusProduto.INATIVO,
                Optional.empty(),
                Optional.empty(),
                Instant.now(),
                Instant.now()
        );
        produtoRepository.save(inativo);
        assertThrows(IllegalArgumentException.class, () -> vendaService.adicionarPorCodigoBarras("BC-IN"));
    }

    @Test
    void qtyAboveStockThrows() {
        produtoRepository.save(produtoAtivo("ST", "BC-ST", 1, new BigDecimal("10")));
        vendaService.adicionarPorCodigoBarras("BC-ST");
        assertThrows(IllegalArgumentException.class, () -> vendaService.adicionarPorCodigoBarras("BC-ST"));
    }

    @Test
    void descontoAboveMaxThrows() {
        produtoRepository.save(produtoAtivo("D1", "BC-D1", 5, new BigDecimal("100")));
        vendaService.adicionarPorCodigoBarras("BC-D1");
        assertThrows(IllegalArgumentException.class,
                () -> vendaService.aplicarDescontoVenda(new BigDecimal("30")));
    }

    @Test
    void cancelarStartsNewNumeroOnNextOpen() {
        produtoRepository.save(produtoAtivo("C1", "BC-C1", 5, new BigDecimal("10")));
        Venda first = vendaService.adicionarPorCodigoBarras("BC-C1");
        long firstNumero = first.numero();
        vendaService.cancelarVendaAtual();
        Venda second = vendaService.obterOuIniciarVendaAberta();
        assertTrue(second.numero() > firstNumero);
        assertTrue(second.itens().isEmpty());
    }

    @Test
    void semSessaoThrowsNotAuthenticated() {
        sessionManager.close();
        assertThrows(br.sistema.application.auth.NotAuthenticatedException.class,
                () -> vendaService.obterOuIniciarVendaAberta());
    }

    @Test
    void blankBarcodeThrows() {
        assertThrows(IllegalArgumentException.class, () -> vendaService.adicionarPorCodigoBarras("  "));
    }

    @Test
    void concluirVendaPixExactTotal() {
        produtoRepository.save(produtoAtivo("P1", "BC-P1", 10, new BigDecimal("50.00")));
        vendaService.adicionarPorCodigoBarras("BC-P1");
        Venda venda = vendaService.concluirVenda(List.of(
                new PagamentoLinha(FormaPagamento.PIX, new BigDecimal("50.0000"), null, 1)));
        assertEquals(StatusVenda.CONCLUIDA, venda.status());
        assertEquals(1, concluirVendaPort.invocations.get());
    }

    @Test
    void concluirVendaInsufficientPaymentThrows() {
        produtoRepository.save(produtoAtivo("P2", "BC-P2", 10, new BigDecimal("100.00")));
        vendaService.adicionarPorCodigoBarras("BC-P2");
        assertThrows(IllegalArgumentException.class, () -> vendaService.concluirVenda(List.of(
                new PagamentoLinha(FormaPagamento.PIX, new BigDecimal("50.0000"), null, 1))));
        assertEquals(0, concluirVendaPort.invocations.get());
    }

    @Test
    void concluirVendaCreditoParcelasExceedsMax() {
        produtoRepository.save(produtoAtivo("P3", "BC-P3", 10, new BigDecimal("100.00")));
        vendaService.adicionarPorCodigoBarras("BC-P3");
        assertThrows(IllegalArgumentException.class, () -> vendaService.concluirVenda(List.of(
                new PagamentoLinha(FormaPagamento.CREDITO, new BigDecimal("100.0000"), null, 13))));
    }

    @Test
    void concluirVendaEmptyLinesThrows() {
        produtoRepository.save(produtoAtivo("P4", "BC-P4", 10, new BigDecimal("10.00")));
        vendaService.adicionarPorCodigoBarras("BC-P4");
        assertThrows(IllegalArgumentException.class, () -> vendaService.concluirVenda(List.of()));
    }

    // ------------------------------------------------------------------
    // Campo unificado do PDV: etiqueta, código de barras, SKU e scanner
    // Cada teste confirma que o item REALMENTE entra no carrinho.
    // ------------------------------------------------------------------

    @Test
    void codigoDeEtiquetaAdicionaAoCarrinho() {
        Produto produto = produtoRepository.save(produtoAtivo("ETQP", "BC-ETQP", 10, new BigDecimal("30.00")));
        etiquetaRepository.registrar("ETQ-7-991122", produto.id());

        Venda venda = vendaService.adicionarPorCodigo("ETQ-7-991122");

        assertEquals(1, venda.itens().size());
        assertEquals(produto.id(), venda.itens().getFirst().produtoId());
        assertEquals(1, venda.itens().getFirst().quantidade());
    }

    @Test
    void codigoDeBarrasAdicionaAoCarrinho() {
        Produto produto = produtoRepository.save(produtoAtivo("BARP", "789123456", 10, new BigDecimal("15.00")));

        Venda venda = vendaService.adicionarPorCodigo("789123456");

        assertEquals(1, venda.itens().size());
        assertEquals(produto.id(), venda.itens().getFirst().produtoId());
    }

    @Test
    void codigoInternoAdicionaAoCarrinho() {
        Produto produto = produtoRepository.save(produtoAtivo("SKU-99", "BC-SKU99", 10, new BigDecimal("12.00")));

        Venda venda = vendaService.adicionarPorCodigo("SKU-99");

        assertEquals(1, venda.itens().size());
        assertEquals(produto.id(), venda.itens().getFirst().produtoId());
    }

    @Test
    void codigoInternoResolveIgnorandoCaixaEEspacos() {
        Produto produto = produtoRepository.save(produtoAtivo("SKU-AB", "BC-SKUAB", 10, new BigDecimal("12.00")));

        Venda venda = vendaService.adicionarPorCodigo("  sku-ab  ");

        assertEquals(1, venda.itens().size());
        assertEquals(produto.id(), venda.itens().getFirst().produtoId());
    }

    @Test
    void scannerBipandoVariosProdutosAdicionaTodos() {
        // O scanner envia "código + ENTER"; o PDV enfileira e processa em série,
        // então aqui simulamos quatro leituras consecutivas.
        Produto a = produtoRepository.save(produtoAtivo("SC-A", "BIP-A", 10, new BigDecimal("10.00")));
        Produto b = produtoRepository.save(produtoAtivo("SC-B", "BIP-B", 10, new BigDecimal("20.00")));
        Produto c = produtoRepository.save(produtoAtivo("SC-C", "BIP-C", 10, new BigDecimal("30.00")));
        etiquetaRepository.registrar("ETQ-SC-D", c.id());

        vendaService.adicionarPorCodigo("BIP-A");
        vendaService.adicionarPorCodigo("BIP-B");
        vendaService.adicionarPorCodigo("BIP-C");
        Venda venda = vendaService.adicionarPorCodigo("ETQ-SC-D");

        // 3 linhas: A, B e C — a quarta leitura (etiqueta) aponta para C e incrementa.
        assertEquals(3, venda.itens().size());
        assertEquals(4, venda.itens().stream().mapToInt(i -> i.quantidade()).sum());
        assertEquals(2, venda.itens().stream()
                .filter(i -> i.produtoId().equals(c.id()))
                .findFirst().orElseThrow().quantidade());
        assertTrue(venda.itens().stream().anyMatch(i -> i.produtoId().equals(a.id())));
        assertTrue(venda.itens().stream().anyMatch(i -> i.produtoId().equals(b.id())));
    }

    @Test
    void mesmaEtiquetaDuasVezesIncrementaQuantidadeSemDuplicarLinha() {
        Produto produto = produtoRepository.save(produtoAtivo("DUP", "BC-DUP", 10, new BigDecimal("25.00")));
        etiquetaRepository.registrar("ETQ-DUP", produto.id());

        vendaService.adicionarPorCodigo("ETQ-DUP");
        Venda venda = vendaService.adicionarPorCodigo("ETQ-DUP");

        assertEquals(1, venda.itens().size());
        assertEquals(2, venda.itens().getFirst().quantidade());
    }

    @Test
    void etiquetaTemPrioridadeSobreCodigoInternoHomonimo() {
        // Ambiguidade real: o mesmo texto é o SKU de um produto e o código da
        // etiqueta de outro. A etiqueta vence — é o que está colado na peça.
        Produto comSku = produtoRepository.save(produtoAtivo("CAMISETA", "BC-SKU", 10, new BigDecimal("40.00")));
        Produto daEtiqueta = produtoRepository.save(produtoAtivo("OUTRO", "BC-OUTRO", 10, new BigDecimal("60.00")));
        etiquetaRepository.registrar("CAMISETA", daEtiqueta.id());

        Venda venda = vendaService.adicionarPorCodigo("CAMISETA");

        assertEquals(1, venda.itens().size());
        assertEquals(daEtiqueta.id(), venda.itens().getFirst().produtoId());
        assertTrue(venda.itens().stream().noneMatch(i -> i.produtoId().equals(comSku.id())));
    }

    @Test
    void etiquetaSemProdutoAssociadoNaoResolve() {
        etiquetaRepository.registrar("ETQ-ORFA", null);
        assertThrows(IllegalArgumentException.class, () -> vendaService.adicionarPorCodigo("ETQ-ORFA"));
    }

    @Test
    void codigoInexistenteInformaProdutoNaoEncontrado() {
        IllegalArgumentException erro = assertThrows(
                IllegalArgumentException.class, () -> vendaService.adicionarPorCodigo("NAO-EXISTE-123"));
        assertTrue(erro.getMessage().contains("Produto não encontrado"));
    }

    @Test
    void codigoVazioOuNuloEhRejeitado() {
        assertThrows(IllegalArgumentException.class, () -> vendaService.adicionarPorCodigo("   "));
        assertThrows(IllegalArgumentException.class, () -> vendaService.adicionarPorCodigo(null));
    }

    @Test
    void localizarPorCodigoNaoAdicionaNadaAoCarrinho() {
        Produto produto = produtoRepository.save(produtoAtivo("LOOK", "BC-LOOK", 10, new BigDecimal("10.00")));
        etiquetaRepository.registrar("ETQ-LOOK", produto.id());

        assertTrue(vendaService.localizarPorCodigo("ETQ-LOOK").isPresent());
        assertTrue(vendaService.localizarPorCodigo("  ").isEmpty());
        assertTrue(vendaService.obterOuIniciarVendaAberta().itens().isEmpty());
    }

    private void openVendedor() {
        sessionManager.open(new SessionContext(2L, "vend", "Vend", PapelUsuario.VENDEDOR, Instant.now()));
    }

    static Produto produtoAtivo(String codigo, String barras, int qty, BigDecimal preco) {
        return new Produto(
                null,
                "Produto " + codigo,
                codigo,
                Optional.of(barras),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                qty,
                BigDecimal.ZERO,
                preco,
                Optional.empty(),
                Optional.empty(),
                StatusProduto.ATIVO,
                Optional.empty(),
                Optional.empty(),
                Instant.now(),
                Instant.now()
        );
    }

    static final class FakeConcluirVendaPort implements ConcluirVendaPort {
        final AtomicInteger invocations = new AtomicInteger();

        @Override
        public Venda concluir(Venda vendaAbertaComPagamentos, List<ItemBaixaEstoque> itens) {
            invocations.incrementAndGet();
            if (vendaAbertaComPagamentos.status() != StatusVenda.CONCLUIDA) {
                throw new IllegalStateException("Expected CONCLUIDA status");
            }
            return vendaAbertaComPagamentos;
        }
    }

    static final class FakeVendaRepository implements VendaRepository {

        @Override
        public java.util.Optional<br.sistema.domain.model.venda.Venda> findByNumero(long numero) {
            // Fake para os testes: varre o que está guardado, como o real faria por índice.
            return vendas.stream().filter(v -> v.numero() == numero).findFirst();
        }
        private final List<Venda> vendas = new ArrayList<>();
        private final AtomicLong ids = new AtomicLong(1);
        private final AtomicLong numeros = new AtomicLong(1);

        @Override
        public Optional<Venda> findById(Long id) {
            return vendas.stream().filter(v -> id.equals(v.id())).findFirst();
        }

        @Override
        public Venda save(Venda venda) {
            if (venda.id() == null) {
                long id = ids.getAndIncrement();
                Venda saved = new Venda(
                        id,
                        venda.numero(),
                        venda.usuarioId(),
                        venda.status(),
                        venda.subtotal(),
                        venda.desconto(),
                        venda.total(),
                        venda.criadoEm(),
                        venda.concluidaEm(),
                        assignItemIds(venda.itens(), id),
                        venda.pagamentos()
                );
                vendas.add(saved);
                return saved;
            }
            vendas.removeIf(v -> v.id().equals(venda.id()));
            Venda saved = new Venda(
                    venda.id(),
                    venda.numero(),
                    venda.usuarioId(),
                    venda.status(),
                    venda.subtotal(),
                    venda.desconto(),
                    venda.total(),
                    venda.criadoEm(),
                    venda.concluidaEm(),
                    assignItemIds(venda.itens(), venda.id()),
                    venda.pagamentos()
            );
            vendas.add(saved);
            return saved;
        }

        @Override
        public long proximoNumero() {
            return numeros.getAndIncrement();
        }

        @Override
        public Optional<Venda> findAbertaPorUsuario(long usuarioId) {
            return vendas.stream()
                    .filter(v -> v.status() == StatusVenda.ABERTA && v.usuarioId() == usuarioId)
                    .max((a, b) -> a.criadoEm().compareTo(b.criadoEm()));
        }

        @Override
        public void cancelarAberta(long vendaId) {
            vendas.stream()
                    .filter(v -> java.util.Objects.equals(vendaId, v.id()))
                    .findFirst()
                    .ifPresent(v -> {
                        vendas.remove(v);
                        vendas.add(new Venda(
                                v.id(),
                                v.numero(),
                                v.usuarioId(),
                                StatusVenda.CANCELADA,
                                v.subtotal(),
                                v.desconto(),
                                v.total(),
                                v.criadoEm(),
                                v.concluidaEm(),
                                v.itens(),
                                v.pagamentos()
                        ));
                    });
        }

        private static List<ItemVenda> assignItemIds(List<ItemVenda> itens, long vendaId) {
            AtomicLong itemIds = new AtomicLong(100);
            return itens.stream()
                    .map(i -> new ItemVenda(
                            i.id() != null ? i.id() : itemIds.getAndIncrement(),
                            vendaId,
                            i.produtoId(),
                            i.quantidade(),
                            i.precoUnitario(),
                            i.descontoLinha(),
                            i.totalLinha()
                    ))
                    .toList();
        }
    }

    static final class FakeProdutoRepository implements ProdutoRepository {
        private final List<Produto> products = new ArrayList<>();
        private final AtomicLong ids = new AtomicLong(1);

        @Override
        public Optional<Produto> findById(Long id) {
            return products.stream().filter(p -> id.equals(p.id())).findFirst();
        }

        @Override
        public Optional<Produto> findByCodigo(String codigo) {
            return products.stream()
                    .filter(p -> p.codigo().equalsIgnoreCase(codigo))
                    .findFirst();
        }

        @Override
        public Optional<Produto> findByCodigoBarras(String codigoBarras) {
            return products.stream()
                    .filter(p -> p.codigoBarras().map(cb -> cb.equals(codigoBarras)).orElse(false))
                    .findFirst();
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
            return List.copyOf(products);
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

    static final class FakeEtiquetaRepository implements EtiquetaRepository {
        private final List<Etiqueta> store = new ArrayList<>();
        private final AtomicLong ids = new AtomicLong(1);

        /** Registra uma etiqueta apontando para um produto — atalho para os testes. */
        Etiqueta registrar(String codigo, Long produtoId) {
            Etiqueta etiqueta = new Etiqueta(
                    ids.getAndIncrement(), Optional.ofNullable(produtoId), codigo,
                    Instant.now(), Optional.empty());
            store.add(etiqueta);
            return etiqueta;
        }

        @Override
        public Optional<Etiqueta> findById(Long id) {
            return store.stream().filter(e -> id.equals(e.id())).findFirst();
        }

        @Override
        public Optional<Etiqueta> findByCodigo(String codigo) {
            return store.stream().filter(e -> e.codigo().equals(codigo)).findFirst();
        }

        @Override
        public boolean existsByCodigo(String codigo) {
            return store.stream().anyMatch(e -> e.codigo().equals(codigo));
        }

        @Override
        public Etiqueta save(Etiqueta etiqueta) {
            if (etiqueta.id() == null) {
                Etiqueta saved = new Etiqueta(
                        ids.getAndIncrement(), etiqueta.produtoId(), etiqueta.codigo(),
                        etiqueta.geradaEm(), etiqueta.impressaEm());
                store.add(saved);
                return saved;
            }
            store.removeIf(e -> e.id().equals(etiqueta.id()));
            store.add(etiqueta);
            return etiqueta;
        }

        @Override
        public List<Etiqueta> listarPorProduto(Long produtoId, int limite) {
            return store.stream()
                    .filter(e -> e.produtoId().map(produtoId::equals).orElse(false))
                    .limit(limite)
                    .toList();
        }

        @Override
        public List<Etiqueta> listarRecentes(int limite) {
            return store.stream().limit(limite).toList();
        }
    }

    static final class InMemoryNotaFiscalRepository implements NotaFiscalRepository {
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
            long id = nota.id() != null ? nota.id() : store.size() + 1L;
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
}
