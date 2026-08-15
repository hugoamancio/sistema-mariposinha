package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.persistence.EstoqueRepository;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.application.port.persistence.MovimentacaoRepository;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.domain.model.estoque.Estoque;
import br.sistema.domain.model.estoque.EstoqueRegras;
import br.sistema.domain.model.estoque.Movimentacao;
import br.sistema.domain.model.estoque.TipoMovimentacao;
import br.sistema.domain.model.produto.Produto;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class EstoqueService {

    private final EstoqueRepository estoqueRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final ProdutoRepository produtoRepository;
    private final AuthorizationService authorizationService;
    private final SessionManager sessionManager;
    private final AuditoriaService auditoriaService;

    public EstoqueService(
            EstoqueRepository estoqueRepository,
            MovimentacaoRepository movimentacaoRepository,
            ProdutoRepository produtoRepository,
            AuthorizationService authorizationService,
            SessionManager sessionManager,
            AuditoriaService auditoriaService
    ) {
        this.estoqueRepository = estoqueRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.produtoRepository = produtoRepository;
        this.authorizationService = authorizationService;
        this.sessionManager = sessionManager;
        this.auditoriaService = auditoriaService;
    }

    public void inicializarEstoque(long produtoId, int quantidadeInicial, int quantidadeMinima) {
        if (estoqueRepository.existsByProdutoId(produtoId)) {
            return;
        }
        Instant now = Instant.now();
        Estoque estoque = new Estoque(null, produtoId, quantidadeInicial, quantidadeMinima, now);
        estoqueRepository.save(estoque);
    }

    public EstoqueResumo registrarEntrada(long produtoId, int quantidade, String observacao) {
        authorizationService.require(Permissao.GERENCIAR_ESTOQUE);
        EstoqueRegras.validarQuantidadeMovimento(quantidade);
        return aplicarMovimento(produtoId, TipoMovimentacao.ENTRADA, quantidade, observacao, Optional.empty());
    }

    public EstoqueResumo registrarSaidaManual(long produtoId, int quantidade, String observacao) {
        authorizationService.require(Permissao.GERENCIAR_ESTOQUE);
        EstoqueRegras.validarQuantidadeMovimento(quantidade);
        return aplicarMovimento(produtoId, TipoMovimentacao.SAIDA, quantidade, observacao, Optional.empty());
    }

    public EstoqueResumo registrarAjuste(long produtoId, int deltaQuantidade, String observacao) {
        authorizationService.require(Permissao.GERENCIAR_ESTOQUE);
        if (deltaQuantidade == 0) {
            throw new IllegalArgumentException("Ajuste deve alterar a quantidade");
        }
        return aplicarMovimento(produtoId, TipoMovimentacao.AJUSTE, deltaQuantidade, observacao, Optional.empty());
    }

    public void registrarTransferencia(
            long produtoOrigemId,
            long produtoDestinoId,
            int quantidade,
            String observacao
    ) {
        authorizationService.require(Permissao.GERENCIAR_ESTOQUE);
        if (produtoOrigemId == produtoDestinoId) {
            throw new IllegalArgumentException("Produto de origem e destino devem ser diferentes");
        }
        Estoque origem = findEstoqueOrThrow(produtoOrigemId);
        EstoqueRegras.validarTransferencia(origem.quantidade(), quantidade);
        String obs = observacao != null ? observacao : "";
        aplicarTransferenciaLado(produtoOrigemId, TipoMovimentacao.SAIDA, quantidade,
                "Transferência saída → " + produtoDestinoId + (obs.isBlank() ? "" : ": " + obs));
        aplicarTransferenciaLado(produtoDestinoId, TipoMovimentacao.ENTRADA, quantidade,
                "Transferência entrada ← " + produtoOrigemId + (obs.isBlank() ? "" : ": " + obs));
        registrarAuditoria(AuditoriaService.ACAO_ESTOQUE_TRANSFERENCIA, produtoOrigemId, quantidade,
                "destino=" + produtoDestinoId + "; " + obs);
    }

    public EstoqueResumo registrarInventario(long produtoId, int contagemFisica, String observacao) {
        authorizationService.require(Permissao.GERENCIAR_ESTOQUE);
        if (contagemFisica < 0) {
            throw new IllegalArgumentException("Contagem física não pode ser negativa");
        }
        Estoque estoque = findEstoqueOrThrow(produtoId);
        int divergencia = EstoqueRegras.calcularDivergenciaInventario(estoque.quantidade(), contagemFisica);
        String obs = (observacao != null ? observacao : "")
                + (observacao != null && !observacao.isBlank() ? "; " : "")
                + "divergencia=" + divergencia;
        return aplicarMovimento(produtoId, TipoMovimentacao.INVENTARIO, contagemFisica, obs, Optional.empty());
    }

    public EstoqueResumo registrarSaidaVenda(long produtoId, int quantidade, long vendaId, long usuarioId) {
        EstoqueRegras.validarQuantidadeMovimento(quantidade);
        return aplicarMovimentoSistema(produtoId, quantidade, vendaId, usuarioId);
    }

    public List<EstoqueResumo> listar(String termo) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        if (termo == null || termo.isBlank()) {
            return estoqueRepository.listarTodosOrdenadosPorProdutoNome();
        }
        return estoqueRepository.pesquisar(termo);
    }

    public List<Movimentacao> historico(long produtoId, int limite) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        return movimentacaoRepository.listarPorProduto(produtoId, limite);
    }

    public List<EstoqueResumo> alertasEstoqueBaixo() {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        return estoqueRepository.listarEstoqueBaixo();
    }

    public List<EstoqueResumo> alertasSemEstoque() {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        return estoqueRepository.listarSemEstoque();
    }

    private EstoqueResumo aplicarMovimento(
            long produtoId,
            TipoMovimentacao tipo,
            int quantidade,
            String observacao,
            Optional<Long> vendaId
    ) {
        long usuarioId = currentUsuarioId();
        return aplicarMovimentoInterno(produtoId, tipo, quantidade, observacao, vendaId, usuarioId, true);
    }

    private EstoqueResumo aplicarMovimentoSistema(
            long produtoId,
            int quantidade,
            long vendaId,
            long usuarioId
    ) {
        return aplicarMovimentoInterno(
                produtoId,
                TipoMovimentacao.SAIDA,
                quantidade,
                "Saída automática venda",
                Optional.of(vendaId),
                usuarioId,
                false
        );
    }

    private EstoqueResumo aplicarMovimentoInterno(
            long produtoId,
            TipoMovimentacao tipo,
            int quantidade,
            String observacao,
            Optional<Long> vendaId,
            long usuarioId,
            boolean auditar
    ) {
        Produto produto = findProdutoOrThrow(produtoId);
        Estoque estoque = findEstoqueOrThrow(produtoId);
        int novaQuantidade = switch (tipo) {
            case INVENTARIO -> EstoqueRegras.calcularSaldoInventario(estoque.quantidade(), quantidade);
            case AJUSTE -> EstoqueRegras.calcularSaldoApos(estoque.quantidade(), tipo, quantidade);
            default -> {
                EstoqueRegras.validarQuantidadeMovimento(quantidade);
                yield EstoqueRegras.calcularSaldoApos(estoque.quantidade(), tipo, quantidade);
            }
        };
        Instant now = Instant.now();
        Estoque estoqueAtualizado = new Estoque(
                estoque.id(),
                produtoId,
                novaQuantidade,
                estoque.quantidadeMinima(),
                now
        );
        Produto produtoSync = produtoComQuantidade(produto, novaQuantidade, now);
        int qtyMov = tipo == TipoMovimentacao.AJUSTE ? Math.abs(quantidade) : quantidade;
        Movimentacao movimentacao = new Movimentacao(
                null,
                produtoId,
                tipo,
                qtyMov,
                usuarioId,
                vendaId,
                observacao,
                now
        );
        Estoque saved = estoqueRepository.persistirAlteracaoCompleta(estoqueAtualizado, movimentacao, produtoSync);
        if (auditar) {
            registrarAuditoriaMovimento(tipo, produtoId, qtyMov, observacao);
        }
        return toResumo(saved, produtoSync);
    }

    private void aplicarTransferenciaLado(
            long produtoId,
            TipoMovimentacao calculoTipo,
            int quantidade,
            String observacao
    ) {
        Produto produto = findProdutoOrThrow(produtoId);
        Estoque estoque = findEstoqueOrThrow(produtoId);
        int novaQuantidade = EstoqueRegras.calcularSaldoApos(estoque.quantidade(), calculoTipo, quantidade);
        Instant now = Instant.now();
        Estoque estoqueAtualizado = new Estoque(
                estoque.id(), produtoId, novaQuantidade, estoque.quantidadeMinima(), now);
        Produto produtoSync = produtoComQuantidade(produto, novaQuantidade, now);
        Movimentacao movimentacao = new Movimentacao(
                null,
                produtoId,
                TipoMovimentacao.TRANSFERENCIA,
                quantidade,
                currentUsuarioId(),
                Optional.empty(),
                observacao,
                now
        );
        estoqueRepository.persistirAlteracaoCompleta(estoqueAtualizado, movimentacao, produtoSync);
    }

    private void registrarAuditoriaMovimento(TipoMovimentacao tipo, long produtoId, int quantidade, String detalhes) {
        String acao = switch (tipo) {
            case ENTRADA -> AuditoriaService.ACAO_ESTOQUE_ENTRADA;
            case SAIDA -> AuditoriaService.ACAO_ESTOQUE_SAIDA;
            case AJUSTE -> AuditoriaService.ACAO_ESTOQUE_AJUSTE;
            case INVENTARIO -> AuditoriaService.ACAO_ESTOQUE_INVENTARIO;
            case TRANSFERENCIA -> AuditoriaService.ACAO_ESTOQUE_TRANSFERENCIA;
        };
        registrarAuditoria(acao, produtoId, quantidade, detalhes);
    }

    private void registrarAuditoria(String acao, long produtoId, int quantidade, String detalhes) {
        sessionManager.current().ifPresent(session ->
                auditoriaService.registrarMovimentacaoEstoque(session, acao, produtoId, quantidade, detalhes));
    }

    private long currentUsuarioId() {
        return sessionManager.current()
                .map(SessionContext::usuarioId)
                .orElseThrow(() -> new IllegalStateException("Sessão não encontrada"));
    }

    private Estoque findEstoqueOrThrow(long produtoId) {
        return estoqueRepository.findByProdutoId(produtoId)
                .orElseGet(() -> {
                    Produto produto = findProdutoOrThrow(produtoId);
                    inicializarEstoque(produtoId, produto.quantidade(), 0);
                    return estoqueRepository.findByProdutoId(produtoId)
                            .orElseThrow(() -> new IllegalStateException("Falha ao inicializar estoque"));
                });
    }

    private Produto findProdutoOrThrow(long produtoId) {
        return produtoRepository.findById(produtoId)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado: " + produtoId));
    }

    private static Produto produtoComQuantidade(Produto produto, int quantidade, Instant atualizadoEm) {
        return new Produto(
                produto.id(),
                produto.nome(),
                produto.codigo(),
                produto.codigoBarras(),
                produto.categoria(),
                produto.marca(),
                produto.cor(),
                produto.tamanho(),
                quantidade,
                produto.precoCusto(),
                produto.precoVenda(),
                produto.margemLucro(),
                produto.descricao(),
                produto.status(),
                produto.imagemPath(),
                produto.identificadorEtiqueta(),
                produto.criadoEm(),
                atualizadoEm
        );
    }

    private static EstoqueResumo toResumo(Estoque estoque, Produto produto) {
        return new EstoqueResumo(
                estoque.id(),
                estoque.produtoId(),
                produto.codigo(),
                produto.nome(),
                produto.categoria().orElse(""),
                estoque.quantidade(),
                estoque.quantidadeMinima(),
                estoque.atualizadoEm()
        );
    }
}
