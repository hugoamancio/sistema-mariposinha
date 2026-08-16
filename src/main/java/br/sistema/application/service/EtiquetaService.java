package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.impressao.CodigoBarrasPort;
import br.sistema.application.port.impressao.DadosEtiquetaImpressao;
import br.sistema.application.port.persistence.EtiquetaRepository;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.domain.model.etiqueta.Etiqueta;
import br.sistema.domain.model.etiqueta.EtiquetaRegras;
import br.sistema.domain.model.produto.Produto;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class EtiquetaService {

    private final EtiquetaRepository etiquetaRepository;
    private final ProdutoRepository produtoRepository;
    private final CodigoBarrasPort codigoBarrasPort;
    private final AuthorizationService authorizationService;
    private final SessionManager sessionManager;
    private final AuditoriaService auditoriaService;

    public EtiquetaService(
            EtiquetaRepository etiquetaRepository,
            ProdutoRepository produtoRepository,
            CodigoBarrasPort codigoBarrasPort,
            AuthorizationService authorizationService,
            SessionManager sessionManager,
            AuditoriaService auditoriaService
    ) {
        this.etiquetaRepository = etiquetaRepository;
        this.produtoRepository = produtoRepository;
        this.codigoBarrasPort = codigoBarrasPort;
        this.authorizationService = authorizationService;
        this.sessionManager = sessionManager;
        this.auditoriaService = auditoriaService;
    }

    public Etiqueta gerarParaProduto(Long produtoId) {
        authorizationService.require(Permissao.GERENCIAR_PRODUTOS);
        SessionContext session = sessionManager.requireCurrent();

        Produto produto = produtoRepository.findById(produtoId)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado"));
        EtiquetaRegras.validarProdutoParaEtiqueta(produto.status(), produto.nome());

        String codigo = EtiquetaRegras.gerarCodigoEtiqueta(
                produto.id(),
                produto.identificadorEtiqueta());
        EtiquetaRegras.validarCodigoUnico(etiquetaRepository.existsByCodigo(codigo));

        Instant agora = Instant.now();
        Etiqueta nova = new Etiqueta(null, Optional.of(produtoId), codigo, agora, Optional.empty());
        Etiqueta saved = etiquetaRepository.save(nova);
        auditoriaService.registrarEtiqueta(session, AuditoriaService.ACAO_ETIQUETA_GERADA, saved.id(), "codigo=" + codigo);
        return saved;
    }

    public DadosEtiquetaImpressao prepararImpressao(Long etiquetaId, boolean reimpressao) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);

        Etiqueta etiqueta = etiquetaRepository.findById(etiquetaId)
                .orElseThrow(() -> new IllegalArgumentException("Etiqueta não encontrada"));
        Long produtoId = etiqueta.produtoId()
                .orElseThrow(() -> new IllegalArgumentException("Etiqueta sem produto associado"));
        Produto produto = produtoRepository.findById(produtoId)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado"));

        if (reimpressao) {
            EtiquetaRegras.validarPodeReimprimir(etiqueta.impressaEm());
        } else {
            EtiquetaRegras.validarPodeImprimir(etiqueta.impressaEm());
        }

        String conteudo = EtiquetaRegras.resolverConteudoCodigoBarras(produto.codigoBarras(), produto.codigo());
        EtiquetaRegras.validarConteudoCodigoBarras(conteudo);
        byte[] png = codigoBarrasPort.gerarCode128Png(conteudo, 600, 160);

        return new DadosEtiquetaImpressao(
                etiqueta.id(),
                etiqueta.codigo(),
                produto.nome(),
                produto.codigo(),
                produto.precoVenda(),
                png
        );
    }

    /**
     * Prepara os dados de uma etiqueta para geração de PDF. Diferente de
     * {@link #prepararImpressao}, é somente-leitura e não aplica a trava de
     * "imprimir uma única vez" — um PDF pode ser gerado quantas vezes for preciso.
     */
    public DadosEtiquetaImpressao prepararDadosPdf(Long etiquetaId) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);

        Etiqueta etiqueta = etiquetaRepository.findById(etiquetaId)
                .orElseThrow(() -> new IllegalArgumentException("Etiqueta não encontrada"));
        Long produtoId = etiqueta.produtoId()
                .orElseThrow(() -> new IllegalArgumentException("Etiqueta sem produto associado"));
        Produto produto = produtoRepository.findById(produtoId)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado"));

        String conteudo = EtiquetaRegras.resolverConteudoCodigoBarras(produto.codigoBarras(), produto.codigo());
        EtiquetaRegras.validarConteudoCodigoBarras(conteudo);
        byte[] png = codigoBarrasPort.gerarCode128Png(conteudo, 600, 160);

        return new DadosEtiquetaImpressao(
                etiqueta.id(),
                etiqueta.codigo(),
                produto.nome(),
                produto.codigo(),
                produto.precoVenda(),
                png
        );
    }

    public void registrarImpressaoConcluida(Long etiquetaId, boolean reimpressao) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        SessionContext session = sessionManager.requireCurrent();

        Etiqueta etiqueta = etiquetaRepository.findById(etiquetaId)
                .orElseThrow(() -> new IllegalArgumentException("Etiqueta não encontrada"));

        if (!reimpressao && etiqueta.impressaEm().isEmpty()) {
            Etiqueta atualizada = new Etiqueta(
                    etiqueta.id(),
                    etiqueta.produtoId(),
                    etiqueta.codigo(),
                    etiqueta.geradaEm(),
                    Optional.of(Instant.now())
            );
            etiquetaRepository.save(atualizada);
            auditoriaService.registrarEtiqueta(
                    session, AuditoriaService.ACAO_ETIQUETA_IMPRESSA, etiquetaId, "primeira impressão");
        } else {
            auditoriaService.registrarEtiqueta(
                    session, AuditoriaService.ACAO_ETIQUETA_REIMPRESSA, etiquetaId, "reimpressão");
        }
    }

    public List<Etiqueta> listarRecentes(int limite) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        return etiquetaRepository.listarRecentes(limite);
    }

    public List<Etiqueta> listarPorProduto(Long produtoId, int limite) {
        authorizationService.require(Permissao.CONSULTAR_PRODUTO);
        return etiquetaRepository.listarPorProduto(produtoId, limite);
    }
}
