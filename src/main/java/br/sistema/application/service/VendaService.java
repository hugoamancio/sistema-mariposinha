package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.dto.PagamentoLinha;
import br.sistema.application.port.persistence.ConcluirVendaPort;
import br.sistema.application.port.persistence.EtiquetaRepository;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.application.port.persistence.VendaRepository;
import br.sistema.domain.model.etiqueta.Etiqueta;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.ProdutoRegras;
import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Pagamento;
import br.sistema.domain.model.venda.PagamentoRegras;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.domain.model.venda.Venda;
import br.sistema.domain.model.venda.VendaRegras;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class VendaService {

    public static final BigDecimal DEFAULT_DESCONTO_MAX_PERCENT = new BigDecimal("20");
    public static final int DEFAULT_MAX_PARCELAS = 12;

    private static final Logger log = LoggerFactory.getLogger(VendaService.class);

    private final VendaRepository vendaRepository;
    private final ProdutoRepository produtoRepository;
    private final EtiquetaRepository etiquetaRepository;
    private final ConcluirVendaPort concluirVendaPort;
    private final AuthorizationService authorizationService;
    private final SessionManager sessionManager;
    private final AuditoriaService auditoriaService;
    private final NotaFiscalService notaFiscalService;

    public VendaService(
            VendaRepository vendaRepository,
            ProdutoRepository produtoRepository,
            EtiquetaRepository etiquetaRepository,
            ConcluirVendaPort concluirVendaPort,
            AuthorizationService authorizationService,
            SessionManager sessionManager,
            AuditoriaService auditoriaService,
            NotaFiscalService notaFiscalService
    ) {
        this.vendaRepository = vendaRepository;
        this.produtoRepository = produtoRepository;
        this.etiquetaRepository = etiquetaRepository;
        this.concluirVendaPort = concluirVendaPort;
        this.authorizationService = authorizationService;
        this.sessionManager = sessionManager;
        this.auditoriaService = auditoriaService;
        this.notaFiscalService = notaFiscalService;
    }

    public Venda obterOuIniciarVendaAberta() {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        SessionContext session = sessionManager.requireCurrent();
        Optional<Venda> existing = vendaRepository.findAbertaPorUsuario(session.usuarioId());
        if (existing.isPresent()) {
            return existing.get();
        }
        Instant now = Instant.now();
        Venda nova = new Venda(
                null,
                vendaRepository.proximoNumero(),
                session.usuarioId(),
                StatusVenda.ABERTA,
                BigDecimal.ZERO.setScale(4),
                BigDecimal.ZERO.setScale(4),
                BigDecimal.ZERO.setScale(4),
                now,
                Optional.empty(),
                List.of(),
                List.of()
        );
        Venda saved = vendaRepository.save(nova);
        auditoriaService.registrarVenda(session, AuditoriaService.ACAO_VENDA_INICIADA, saved.id(), "numero=" + saved.numero());
        return saved;
    }

    public Venda adicionarPorCodigoBarras(String codigoBarras) {
        if (codigoBarras == null || codigoBarras.isBlank()) {
            throw new IllegalArgumentException("Informe o código de barras");
        }
        Produto produto = produtoRepository.findByCodigoBarras(codigoBarras.trim())
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado"));
        return adicionarProduto(produto, 1);
    }

    /**
     * Resolve um identificador digitado ou bipado no PDV em um produto.
     *
     * <p>A ordem de resolução é fixa e as consultas são preguiçosas ({@code or}),
     * de modo que nenhuma consulta extra é feita depois que um identificador casa:
     *
     * <ol>
     *   <li>código da etiqueta ({@code etiqueta.codigo} → produto associado);</li>
     *   <li>código de barras do produto;</li>
     *   <li>código interno / SKU (normalizado para maiúsculas).</li>
     * </ol>
     *
     * <p>A ordem importa quando o mesmo texto existe em mais de um campo: a
     * etiqueta é o identificador mais específico (é o que está fisicamente colado
     * na peça), por isso vence. Busca por nome/descrição <em>não</em> entra aqui —
     * é ambígua por natureza e fica a cargo de {@code ProdutoService.listar},
     * que devolve sugestões para o operador escolher.
     */
    public Optional<Produto> localizarPorCodigo(String codigo) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        if (codigo == null || codigo.isBlank()) {
            return Optional.empty();
        }
        String limpo = codigo.trim();
        return produtoPorEtiqueta(limpo)
                .or(() -> produtoRepository.findByCodigoBarras(limpo))
                .or(() -> produtoRepository.findByCodigo(ProdutoRegras.normalizeCodigo(limpo)));
    }

    /**
     * Adiciona ao carrinho o produto identificado por {@code codigo}, resolvido
     * conforme {@link #localizarPorCodigo}. Se o produto já estiver no carrinho a
     * quantidade é incrementada em 1 em vez de criar uma segunda linha (regra em
     * {@link #adicionarProduto}).
     */
    public Venda adicionarPorCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException("Informe o código do produto");
        }
        String limpo = codigo.trim();
        Produto produto = localizarPorCodigo(limpo)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado: " + limpo));
        return adicionarProduto(produto, 1);
    }

    private Optional<Produto> produtoPorEtiqueta(String codigoEtiqueta) {
        return etiquetaRepository.findByCodigo(codigoEtiqueta)
                .flatMap(Etiqueta::produtoId)
                .flatMap(produtoRepository::findById);
    }

    public Venda adicionarPorProdutoId(long produtoId, int quantidade) {
        Produto produto = produtoRepository.findById(produtoId)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado"));
        return adicionarProduto(produto, quantidade);
    }

    public Venda removerItem(long itemId) {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        SessionContext session = sessionManager.requireCurrent();
        Venda venda = obterOuIniciarVendaAberta();
        List<ItemVenda> itens = new ArrayList<>(venda.itens());
        Optional<ItemVenda> removed = itens.stream().filter(i -> java.util.Objects.equals(itemId, i.id())).findFirst();
        if (removed.isEmpty()) {
            throw new IllegalArgumentException("Item não encontrado no carrinho");
        }
        itens.removeIf(i -> java.util.Objects.equals(itemId, i.id()));
        Venda updated = recalcularESalvar(copyVenda(venda, itens, venda.desconto()));
        auditoriaService.registrarVenda(
                session,
                AuditoriaService.ACAO_VENDA_ITEM_REMOVIDO,
                updated.id(),
                "produtoId=" + removed.get().produtoId());
        return updated;
    }

    public Venda alterarQuantidadeItem(long itemId, int novaQuantidade) {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        SessionContext session = sessionManager.requireCurrent();
        Venda venda = obterOuIniciarVendaAberta();
        List<ItemVenda> itens = new ArrayList<>();
        boolean found = false;
        for (ItemVenda item : venda.itens()) {
            if (!java.util.Objects.equals(itemId, item.id())) {
                itens.add(item);
                continue;
            }
            found = true;
            Produto produto = produtoRepository.findById(item.produtoId())
                    .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado"));
            int jaNoCarrinho = quantidadeNoCarrinho(venda.itens(), produto.id(), item.id());
            VendaRegras.validarQuantidadeParaVenda(novaQuantidade, jaNoCarrinho, produto.quantidade());
            BigDecimal totalLinha = VendaRegras.calcularTotalLinha(
                    novaQuantidade, item.precoUnitario(), item.descontoLinha());
            itens.add(new ItemVenda(
                    item.id(),
                    item.vendaId(),
                    item.produtoId(),
                    novaQuantidade,
                    item.precoUnitario(),
                    item.descontoLinha(),
                    totalLinha
            ));
        }
        if (!found) {
            throw new IllegalArgumentException("Item não encontrado no carrinho");
        }
        Venda updated = recalcularESalvar(copyVenda(venda, itens, venda.desconto()));
        auditoriaService.registrarVenda(
                session,
                AuditoriaService.ACAO_VENDA_ITEM_ADICIONADO,
                updated.id(),
                "itemId=" + itemId + "; qty=" + novaQuantidade);
        return updated;
    }

    public Venda aplicarDescontoVenda(BigDecimal desconto) {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        SessionContext session = sessionManager.requireCurrent();
        Venda venda = obterOuIniciarVendaAberta();
        VendaRegras.validarCarrinhoNaoVazio(venda.itens().size());
        BigDecimal subtotal = VendaRegras.calcularSubtotal(totaisLinha(venda.itens()));
        VendaRegras.validarDescontoVenda(desconto, subtotal, DEFAULT_DESCONTO_MAX_PERCENT);
        Venda updated = recalcularESalvar(copyVenda(venda, venda.itens(), desconto));
        auditoriaService.registrarVenda(
                session,
                AuditoriaService.ACAO_VENDA_DESCONTO,
                updated.id(),
                "desconto=" + desconto);
        return updated;
    }

    public void cancelarVendaAtual() {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        SessionContext session = sessionManager.requireCurrent();
        vendaRepository.findAbertaPorUsuario(session.usuarioId()).ifPresent(venda -> {
            vendaRepository.cancelarAberta(venda.id());
            auditoriaService.registrarVenda(
                    session,
                    AuditoriaService.ACAO_VENDA_CANCELADA,
                    venda.id(),
                    "numero=" + venda.numero());
        });
    }

    public Optional<Venda> vendaAbertaAtual() {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        return vendaRepository.findAbertaPorUsuario(sessionManager.requireCurrent().usuarioId());
    }

    public Venda concluirVenda(List<PagamentoLinha> linhas) {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        SessionContext session = sessionManager.requireCurrent();
        Venda venda = obterOuIniciarVendaAberta();
        VendaRegras.validarCarrinhoNaoVazio(venda.itens().size());
        PagamentoRegras.validarListaNaoVazia(linhas.size());

        Instant now = Instant.now();
        List<Pagamento> pagamentos = new ArrayList<>();
        List<BigDecimal> valoresAlocados = new ArrayList<>();

        for (PagamentoLinha linha : linhas) {
            PagamentoRegras.validarFormaLinha(linha.forma());
            PagamentoRegras.validarParcelas(linha.forma(), linha.parcelas(), DEFAULT_MAX_PARCELAS);
            BigDecimal valorAlocado = linha.valorAlocado();
            if (valorAlocado == null || valorAlocado.signum() <= 0) {
                throw new IllegalArgumentException("Valor do pagamento deve ser maior que zero");
            }
            BigDecimal troco = BigDecimal.ZERO.setScale(4);
            if (linha.forma() == FormaPagamento.DINHEIRO && linha.valorRecebido() != null) {
                troco = PagamentoRegras.calcularTroco(linha.valorRecebido(), valorAlocado);
            }
            PagamentoRegras.validarTrocoSomenteDinheiro(linha.forma(), troco);
            valoresAlocados.add(valorAlocado);
            pagamentos.add(new Pagamento(
                    null,
                    venda.id(),
                    linha.forma(),
                    valorAlocado,
                    linha.parcelas(),
                    troco,
                    now
            ));
        }

        BigDecimal somaAlocada = PagamentoRegras.calcularSomaAlocada(valoresAlocados);
        PagamentoRegras.validarPagamentoSuficiente(venda.total(), somaAlocada);

        for (ItemVenda item : venda.itens()) {
            Produto produto = produtoRepository.findById(item.produtoId())
                    .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado"));
            int jaNoCarrinho = quantidadeNoCarrinho(venda.itens(), produto.id(), item.id());
            VendaRegras.validarQuantidadeParaVenda(item.quantidade(), jaNoCarrinho, produto.quantidade());
        }

        List<ConcluirVendaPort.ItemBaixaEstoque> baixas = venda.itens().stream()
                .map(item -> new ConcluirVendaPort.ItemBaixaEstoque(
                        item.produtoId(),
                        item.quantidade(),
                        venda.id(),
                        session.usuarioId()))
                .toList();

        Venda vendaConcluida = new Venda(
                venda.id(),
                venda.numero(),
                venda.usuarioId(),
                StatusVenda.CONCLUIDA,
                venda.subtotal(),
                venda.desconto(),
                venda.total(),
                venda.criadoEm(),
                Optional.of(now),
                venda.itens(),
                pagamentos
        );

        Venda resultado = concluirVendaPort.concluir(vendaConcluida, baixas);
        log.debug("Venda concluída id={} numero={}", resultado.id(), resultado.numero());

        String formasResumo = pagamentos.stream()
                .map(p -> p.forma().name() + "=" + p.valor())
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        auditoriaService.registrarVenda(
                session,
                AuditoriaService.ACAO_VENDA_PAGAMENTO,
                resultado.id(),
                "formas=" + formasResumo + "; soma=" + somaAlocada);
        auditoriaService.registrarVenda(
                session,
                AuditoriaService.ACAO_VENDA_CONCLUIDA,
                resultado.id(),
                "numero=" + resultado.numero() + "; total=" + resultado.total());

        try {
            notaFiscalService.emitirParaVenda(resultado.id());
        } catch (Exception ex) {
            log.error("Falha ao emitir nota fiscal para venda {}", resultado.id(), ex);
        }

        return resultado;
    }

    void validarCarrinhoNaoVazioParaFinalizacao(Venda venda) {
        VendaRegras.validarCarrinhoNaoVazio(venda.itens().size());
    }

    private Venda adicionarProduto(Produto produto, int quantidade) {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        SessionContext session = sessionManager.requireCurrent();
        VendaRegras.validarProdutoVendavel(produto);
        Venda venda = obterOuIniciarVendaAberta();
        int jaNoCarrinho = quantidadeNoCarrinho(venda.itens(), produto.id(), null);
        VendaRegras.validarQuantidadeParaVenda(quantidade, jaNoCarrinho, produto.quantidade());

        List<ItemVenda> itens = new ArrayList<>(venda.itens());
        Optional<ItemVenda> existing = itens.stream()
                .filter(i -> produto.id().equals(i.produtoId()))
                .findFirst();
        if (existing.isPresent()) {
            ItemVenda item = existing.get();
            int novaQty = item.quantidade() + quantidade;
            VendaRegras.validarQuantidadeParaVenda(quantidade, item.quantidade(), produto.quantidade());
            BigDecimal totalLinha = VendaRegras.calcularTotalLinha(
                    novaQty, item.precoUnitario(), item.descontoLinha());
            itens.remove(item);
            itens.add(new ItemVenda(
                    item.id(),
                    item.vendaId(),
                    item.produtoId(),
                    novaQty,
                    item.precoUnitario(),
                    item.descontoLinha(),
                    totalLinha
            ));
        } else {
            BigDecimal preco = produto.precoVenda();
            BigDecimal descontoLinha = BigDecimal.ZERO;
            BigDecimal totalLinha = VendaRegras.calcularTotalLinha(quantidade, preco, descontoLinha);
            itens.add(new ItemVenda(
                    null,
                    venda.id(),
                    produto.id(),
                    quantidade,
                    preco,
                    descontoLinha,
                    totalLinha
            ));
        }

        Venda updated = recalcularESalvar(copyVenda(venda, itens, venda.desconto()));
        log.debug("Item added vendaId={} produtoId={}", updated.id(), produto.id());
        auditoriaService.registrarVenda(
                session,
                AuditoriaService.ACAO_VENDA_ITEM_ADICIONADO,
                updated.id(),
                "produtoId=" + produto.id() + "; qty=" + quantidade);
        return updated;
    }

    private Venda recalcularESalvar(Venda draft) {
        List<BigDecimal> totais = totaisLinha(draft.itens());
        BigDecimal subtotal = VendaRegras.calcularSubtotal(totais);
        BigDecimal desconto = draft.desconto() != null ? draft.desconto() : BigDecimal.ZERO;
        if (desconto.signum() > 0) {
            VendaRegras.validarDescontoVenda(desconto, subtotal, DEFAULT_DESCONTO_MAX_PERCENT);
        }
        BigDecimal total = VendaRegras.calcularTotal(subtotal, desconto);
        Venda recalculada = new Venda(
                draft.id(),
                draft.numero(),
                draft.usuarioId(),
                draft.status(),
                subtotal,
                desconto.setScale(4),
                total,
                draft.criadoEm(),
                draft.concluidaEm(),
                draft.itens(),
                draft.pagamentos()
        );
        return vendaRepository.save(recalculada);
    }

    private static List<BigDecimal> totaisLinha(List<ItemVenda> itens) {
        return itens.stream().map(ItemVenda::totalLinha).toList();
    }

    private static int quantidadeNoCarrinho(List<ItemVenda> itens, long produtoId, Long excluirItemId) {
        return itens.stream()
                .filter(i -> produtoId == i.produtoId() && (excluirItemId == null || !excluirItemId.equals(i.id())))
                .mapToInt(ItemVenda::quantidade)
                .sum();
    }

    private static Venda copyVenda(Venda venda, List<ItemVenda> itens, BigDecimal desconto) {
        return new Venda(
                venda.id(),
                venda.numero(),
                venda.usuarioId(),
                venda.status(),
                venda.subtotal(),
                desconto != null ? desconto : BigDecimal.ZERO,
                venda.total(),
                venda.criadoEm(),
                venda.concluidaEm(),
                itens,
                venda.pagamentos()
        );
    }
}
