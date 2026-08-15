package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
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
import br.sistema.domain.model.fiscal.NotaFiscalRegras;
import br.sistema.domain.model.fiscal.StatusNotaFiscal;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Venda;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class NotaFiscalService {

    private static final Logger log = LoggerFactory.getLogger(NotaFiscalService.class);
    private static final String SERIE_PADRAO = "1";

    private final NotaFiscalRepository notaFiscalRepository;
    private final VendaRepository vendaRepository;
    private final ProdutoRepository produtoRepository;
    private final FiscalEmissorPort fiscalEmissorPort;
    private final NotaFiscalImpressaoPort impressaoPort;
    private final AuthorizationService authorizationService;
    private final SessionManager sessionManager;
    private final AuditoriaService auditoriaService;

    public NotaFiscalService(
            NotaFiscalRepository notaFiscalRepository,
            VendaRepository vendaRepository,
            ProdutoRepository produtoRepository,
            FiscalEmissorPort fiscalEmissorPort,
            NotaFiscalImpressaoPort impressaoPort,
            AuthorizationService authorizationService,
            SessionManager sessionManager,
            AuditoriaService auditoriaService
    ) {
        this.notaFiscalRepository = notaFiscalRepository;
        this.vendaRepository = vendaRepository;
        this.produtoRepository = produtoRepository;
        this.fiscalEmissorPort = fiscalEmissorPort;
        this.impressaoPort = impressaoPort;
        this.authorizationService = authorizationService;
        this.sessionManager = sessionManager;
        this.auditoriaService = auditoriaService;
    }

    public Optional<NotaFiscal> emitirParaVenda(Long vendaId) {
        authorizationService.require(Permissao.EMITIR_NOTA);
        SessionContext session = sessionManager.requireCurrent();

        Venda venda = vendaRepository.findById(vendaId)
                .orElseThrow(() -> new IllegalArgumentException("Venda não encontrada"));
        NotaFiscalRegras.validarVendaElegivelParaEmissao(venda.status(), venda.pagamentos().size());

        Optional<NotaFiscal> existente = notaFiscalRepository.findByVendaId(vendaId);
        NotaFiscalRegras.validarPodeEmitirNova(existente.map(NotaFiscal::status));

        long seq = notaFiscalRepository.proximoNumero();
        String numero = NotaFiscalRegras.formatarNumeroSequencial(seq);
        NotaFiscalRegras.validarNumeroNaoVazio(numero);

        Instant agora = Instant.now();
        DadosEmissaoFiscal dados = montarDadosEmissao(venda, numero, agora);
        ResultadoEmissaoFiscal resultado = fiscalEmissorPort.emit(dados);

        Instant criadoEm = existente.map(NotaFiscal::criadoEm).orElse(agora);
        Long notaId = existente.map(NotaFiscal::id).orElse(null);

        if (resultado.sucesso()) {
            NotaFiscal emitida = new NotaFiscal(
                    notaId,
                    vendaId,
                    numero,
                    SERIE_PADRAO,
                    StatusNotaFiscal.EMITIDA,
                    resultado.chaveAcesso(),
                    resultado.xmlPath(),
                    Optional.of(agora),
                    criadoEm
            );
            NotaFiscal saved = notaFiscalRepository.save(emitida);
            impressaoPort.imprimir(saved, resultado.xmlPath());
            String chave = resultado.chaveAcesso().orElse("");
            auditoriaService.registrarNotaFiscal(
                    session,
                    AuditoriaService.ACAO_NOTA_FISCAL_EMITIDA,
                    saved.id(),
                    "numero=" + saved.numero() + "; chave=" + truncar(chave, 80),
                    AuditoriaService.RESULTADO_SUCESSO);
            return Optional.of(saved);
        }

        String erro = resultado.mensagemErro().orElse("Falha na emissão fiscal");
        NotaFiscal comErro = new NotaFiscal(
                notaId,
                vendaId,
                numero,
                SERIE_PADRAO,
                StatusNotaFiscal.ERRO,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                criadoEm
        );
        NotaFiscal saved = notaFiscalRepository.save(comErro);
        log.error("Falha ao emitir nota fiscal para venda {}: {}", vendaId, erro);
        auditoriaService.registrarNotaFiscal(
                session,
                AuditoriaService.ACAO_NOTA_FISCAL_ERRO,
                saved.id(),
                truncar(erro, 200),
                AuditoriaService.RESULTADO_FALHA);
        return Optional.empty();
    }

    public void reimprimir(Long notaId) {
        authorizationService.require(Permissao.EMITIR_NOTA);
        SessionContext session = sessionManager.requireCurrent();

        NotaFiscal nota = notaFiscalRepository.findById(notaId)
                .orElseThrow(() -> new IllegalArgumentException("Nota fiscal não encontrada"));
        NotaFiscalRegras.validarPodeReimprimir(nota.status());
        impressaoPort.imprimir(nota, nota.xmlPath());
        auditoriaService.registrarNotaFiscal(
                session,
                AuditoriaService.ACAO_NOTA_FISCAL_REIMPRESSA,
                nota.id(),
                "numero=" + nota.numero(),
                AuditoriaService.RESULTADO_SUCESSO);
    }

    public List<NotaFiscal> listarHistorico(int limite) {
        authorizationService.require(Permissao.EMITIR_NOTA);
        return notaFiscalRepository.listarRecentes(limite);
    }

    public Optional<NotaFiscal> obterPorVenda(Long vendaId) {
        authorizationService.require(Permissao.EMITIR_NOTA);
        return notaFiscalRepository.findByVendaId(vendaId);
    }

    private DadosEmissaoFiscal montarDadosEmissao(Venda venda, String numeroNota, Instant dataEmissao) {
        List<DadosEmissaoFiscal.LinhaEmissaoFiscal> linhas = new ArrayList<>();
        for (ItemVenda item : venda.itens()) {
            Produto produto = produtoRepository.findById(item.produtoId())
                    .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado"));
            linhas.add(new DadosEmissaoFiscal.LinhaEmissaoFiscal(
                    produto.codigo(),
                    produto.nome(),
                    item.quantidade(),
                    item.totalLinha()));
        }
        return new DadosEmissaoFiscal(
                venda.id(),
                venda.numero(),
                numeroNota,
                Optional.of(SERIE_PADRAO),
                venda.total(),
                dataEmissao,
                linhas
        );
    }

    private static String truncar(String texto, int max) {
        if (texto == null) {
            return "";
        }
        return texto.length() <= max ? texto : texto.substring(0, max);
    }
}
