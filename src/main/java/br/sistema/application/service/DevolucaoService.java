package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.persistence.DevolucaoRepository;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.application.port.persistence.VendaRepository;
import br.sistema.domain.model.devolucao.Devolucao;
import br.sistema.domain.model.devolucao.DevolucaoRegras;
import br.sistema.domain.model.devolucao.FormaReembolso;
import br.sistema.domain.model.devolucao.GarantiaRegras;
import br.sistema.domain.model.devolucao.ItemDevolucao;
import br.sistema.domain.model.devolucao.TipoDevolucao;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Venda;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Devoluções e trocas.
 *
 * <p>O fluxo tem duas fases deliberadas. {@link #consultarVenda(long)} monta a
 * fotografia da venda para o balcão — o que foi vendido, o que ainda pode
 * voltar, a situação da garantia de cada item — sem alterar nada.
 * {@link #registrar} é a única operação com efeito, e delega ao repositório a
 * transação que grava a devolução e devolve o estoque de uma vez.
 *
 * <p>A garantia é informativa: aparece na consulta, mas não bloqueia a
 * operação. Defeito segue o CDC, gosto segue a política da loja — quem decide
 * é o operador com o cliente na frente.
 */
public final class DevolucaoService {

    private static final Logger log = LoggerFactory.getLogger(DevolucaoService.class);

    private final DevolucaoRepository devolucaoRepository;
    private final VendaRepository vendaRepository;
    private final ProdutoRepository produtoRepository;
    private final AuthorizationService authorizationService;
    private final SessionManager sessionManager;
    private final AuditoriaService auditoriaService;
    /** Necessário só para a troca com produto novo (gera venda nova). */
    private br.sistema.application.port.persistence.ConcluirVendaPort concluirVendaPort;
    /** Opcional: quando presente, a venda gerada pela troca também emite nota. */
    private NotaFiscalService notaFiscalService;

    public DevolucaoService(
            DevolucaoRepository devolucaoRepository,
            VendaRepository vendaRepository,
            ProdutoRepository produtoRepository,
            AuthorizationService authorizationService,
            SessionManager sessionManager,
            AuditoriaService auditoriaService
    ) {
        this.devolucaoRepository = devolucaoRepository;
        this.vendaRepository = vendaRepository;
        this.produtoRepository = produtoRepository;
        this.authorizationService = authorizationService;
        this.sessionManager = sessionManager;
        this.auditoriaService = auditoriaService;
    }

    public void setConcluirVendaPort(
            br.sistema.application.port.persistence.ConcluirVendaPort concluirVendaPort) {
        this.concluirVendaPort = concluirVendaPort;
    }

    public void setNotaFiscalService(NotaFiscalService notaFiscalService) {
        this.notaFiscalService = notaFiscalService;
    }

    /**
     * Fotografia da venda para a tela de devoluções: cada item com o que ainda
     * pode voltar e a situação da garantia. Não altera nada.
     *
     * @throws IllegalArgumentException se a venda não existe ou não está concluída
     */
    public ConsultaVenda consultarVenda(long numeroVenda) {
        authorizationService.require(Permissao.REALIZAR_VENDA);

        Venda venda = vendaRepository.findByNumero(numeroVenda)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Venda nº " + numeroVenda + " não encontrada"));
        DevolucaoRegras.validarVendaElegivel(venda.status());

        Map<Long, Integer> jaDevolvidas = devolucaoRepository.quantidadesDevolvidasPorItem(venda.id());
        ZoneId zona = ZoneId.systemDefault();
        LocalDate hoje = LocalDate.now();

        List<ItemConsulta> itens = new ArrayList<>();
        for (ItemVenda item : venda.itens()) {
            Optional<Produto> produto = produtoRepository.findById(item.produtoId());
            String nomeProduto = produto.map(Produto::nome).orElse("Produto " + item.produtoId());
            int devolvida = jaDevolvidas.getOrDefault(item.id(), 0);
            Optional<LocalDate> vencimento = GarantiaRegras.vencimento(
                    venda.concluidaEm(),
                    produto.flatMap(Produto::garantiaDias),
                    zona);
            itens.add(new ItemConsulta(
                    item.id(),
                    item.produtoId(),
                    nomeProduto,
                    item.quantidade(),
                    devolvida,
                    item.quantidade() - devolvida,
                    DevolucaoRegras.valorUnitarioPago(item.totalLinha(), item.quantidade()),
                    GarantiaRegras.descrever(vencimento, hoje),
                    GarantiaRegras.vigente(vencimento, hoje)
            ));
        }
        return new ConsultaVenda(venda, itens, devolucaoRepository.listarPorVenda(venda.id()));
    }

    /**
     * Registra a devolução/troca. O valor é sempre calculado aqui, proporcional
     * ao que foi pago — nunca vem da tela, para que nenhum erro de digitação
     * (ou má-fé) infle o reembolso.
     *
     * @param quantidadesPorItem itemVendaId → quantidade a devolver
     */
    public Devolucao registrar(
            long numeroVenda,
            Map<Long, Integer> quantidadesPorItem,
            TipoDevolucao tipo,
            FormaReembolso formaReembolso,
            String motivo
    ) {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        SessionContext session = sessionManager.requireCurrent();

        Venda venda = vendaRepository.findByNumero(numeroVenda)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Venda nº " + numeroVenda + " não encontrada"));
        DevolucaoRegras.validarVendaElegivel(venda.status());

        Map<Long, Integer> jaDevolvidas = devolucaoRepository.quantidadesDevolvidasPorItem(venda.id());

        List<ItemDevolucao> itens = new ArrayList<>();
        BigDecimal valorTotal = BigDecimal.ZERO;
        for (ItemVenda item : venda.itens()) {
            Integer aDevolver = quantidadesPorItem.get(item.id());
            if (aDevolver == null || aDevolver == 0) {
                continue;
            }
            DevolucaoRegras.validarQuantidade(
                    aDevolver, item.quantidade(), jaDevolvidas.getOrDefault(item.id(), 0));
            BigDecimal totalLinha = DevolucaoRegras.calcularValorDevolucao(
                    item.totalLinha(), item.quantidade(), aDevolver);
            itens.add(new ItemDevolucao(
                    null,
                    item.id(),
                    item.produtoId(),
                    aDevolver,
                    DevolucaoRegras.valorUnitarioPago(item.totalLinha(), item.quantidade()),
                    totalLinha));
            valorTotal = valorTotal.add(totalLinha);
        }
        DevolucaoRegras.validarTemItens(itens);

        Devolucao devolucao = new Devolucao(
                null,
                venda.id(),
                session.usuarioId(),
                tipo,
                formaReembolso,
                motivo == null || motivo.isBlank() ? Optional.empty() : Optional.of(motivo.trim()),
                valorTotal,
                Instant.now(),
                itens
        );
        Devolucao registrada = devolucaoRepository.registrar(devolucao);

        auditoriaService.registrarVenda(
                session,
                AuditoriaService.ACAO_VENDA_DEVOLUCAO,
                venda.id(),
                tipo.name() + "; reembolso=" + formaReembolso.name()
                        + "; itens=" + itens.size() + "; valor=" + valorTotal
                        + (registrada.motivo().map(m -> "; motivo=" + truncar(m, 120)).orElse("")));
        log.info("{} registrada: venda #{} — {} item(ns), {}",
                tipo.rotulo(), numeroVenda, itens.size(), valorTotal);
        return registrada;
    }

    /**
     * Troca completa: devolve os itens escolhidos E leva produtos novos do
     * estoque, na mesma operação.
     *
     * <p>O modelo contábil é deliberado — a troca vira <b>duas</b> coisas que o
     * sistema já sabe medir: uma devolução (crédito) e uma <b>venda nova</b>
     * dos produtos levados, paga com esse crédito ({@code VALE}) mais a
     * diferença em dinheiro/cartão quando os novos custam mais. Assim o
     * estoque, o fechamento do dia, o dashboard e o CMV batem sem nenhum caso
     * especial: a venda nova conta como venda, a devolução desconta, e o que
     * ficou na gaveta é exatamente a diferença.
     *
     * <p>São duas transações. Se a venda nova falhar após a devolução gravada,
     * o crédito do cliente <b>existe de verdade</b> (a mercadoria voltou) — a
     * exceção diz isso com clareza e a nova compra pode ser refeita no PDV.
     *
     * @param quantidadesDevolvidas itemVendaId → quantidade devolvida
     * @param produtosNovos         produtoId → quantidade levada em troca
     * @param formaDiferenca        como o cliente paga se os novos custam mais
     * @param formaSobra            como recebe de volta se custam menos
     */
    public ResultadoTroca registrarTroca(
            long numeroVenda,
            Map<Long, Integer> quantidadesDevolvidas,
            Map<Long, Integer> produtosNovos,
            br.sistema.domain.model.venda.FormaPagamento formaDiferenca,
            FormaReembolso formaSobra,
            String motivo
    ) {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        SessionContext session = sessionManager.requireCurrent();
        if (concluirVendaPort == null) {
            throw new IllegalStateException("Troca com produto novo não está configurada nesta instalação");
        }
        if (produtosNovos == null || produtosNovos.isEmpty()) {
            throw new IllegalArgumentException("Selecione ao menos um produto novo para a troca");
        }

        // Valida os produtos novos ANTES de gravar a devolução: descobrir que o
        // produto novo está sem estoque depois de já ter gerado o crédito
        // deixaria a operação pela metade sem necessidade.
        List<ItemNovo> novos = new ArrayList<>();
        BigDecimal totalNovos = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entrada : produtosNovos.entrySet()) {
            int quantidade = entrada.getValue() == null ? 0 : entrada.getValue();
            if (quantidade <= 0) {
                continue;
            }
            Produto produto = produtoRepository.findById(entrada.getKey())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Produto não encontrado: " + entrada.getKey()));
            br.sistema.domain.model.venda.VendaRegras.validarProdutoVendavel(produto);
            if (quantidade > produto.quantidade()) {
                throw new IllegalArgumentException(
                        "Estoque insuficiente de " + produto.nome()
                                + " (" + produto.quantidade() + " disponível)");
            }
            BigDecimal totalLinha = produto.precoVenda().multiply(BigDecimal.valueOf(quantidade));
            novos.add(new ItemNovo(produto, quantidade, totalLinha));
            totalNovos = totalNovos.add(totalLinha);
        }
        if (novos.isEmpty()) {
            throw new IllegalArgumentException("Selecione ao menos um produto novo para a troca");
        }

        // 1. A devolução (crédito). A forma de reembolso registrada é a da
        //    SOBRA quando o crédito supera os produtos novos; caso contrário o
        //    crédito inteiro virou produto.
        //    (o valor é recalculado dentro de registrar, como sempre)
        Devolucao devolucao = registrar(
                numeroVenda, quantidadesDevolvidas, TipoDevolucao.TROCA,
                FormaReembolso.TROCA_POR_PRODUTO, motivo);
        BigDecimal credito = devolucao.valorTotal();
        BigDecimal diferenca = totalNovos.subtract(credito);

        // 2. A venda nova, paga com o crédito (VALE) + diferença se houver.
        Venda novaVenda;
        try {
            novaVenda = concluirVendaDaTroca(session, novos, totalNovos, credito, diferenca, formaDiferenca);
        } catch (RuntimeException ex) {
            log.error("Devolução {} gravada, mas a venda da troca falhou", devolucao.id(), ex);
            throw new IllegalStateException(
                    "A devolução foi registrada (crédito de " + credito
                            + " vale como vale-troca), mas a nova venda falhou: "
                            + (ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage())
                            + ". Registre a compra dos produtos novos pelo PDV.", ex);
        }

        auditoriaService.registrarVenda(
                session,
                AuditoriaService.ACAO_VENDA_CONCLUIDA,
                novaVenda.id(),
                "numero=" + novaVenda.numero() + "; total=" + novaVenda.total()
                        + "; troca da venda #" + numeroVenda + "; credito=" + credito);

        // Nota fiscal da venda nova, no mesmo espírito do PDV: falha não derruba a troca.
        if (notaFiscalService != null) {
            try {
                notaFiscalService.emitirParaVenda(novaVenda.id());
            } catch (Exception ex) {
                log.error("Falha ao emitir nota da venda de troca {}", novaVenda.id(), ex);
            }
        }

        log.info("Troca completa: venda #{} → devolução {} (crédito {}), nova venda #{} ({}), diferença {}",
                numeroVenda, devolucao.id(), credito, novaVenda.numero(), totalNovos, diferenca);
        return new ResultadoTroca(devolucao, novaVenda, credito, totalNovos, diferenca,
                diferenca.signum() < 0 ? formaSobra : null);
    }

    private Venda concluirVendaDaTroca(
            SessionContext session,
            List<ItemNovo> novos,
            BigDecimal totalNovos,
            BigDecimal credito,
            BigDecimal diferenca,
            br.sistema.domain.model.venda.FormaPagamento formaDiferenca
    ) {
        Instant agora = Instant.now();
        long numero = vendaRepository.proximoNumero();

        List<ItemVenda> itens = novos.stream()
                .map(novo -> new ItemVenda(null, null, novo.produto().id(), novo.quantidade(),
                        novo.produto().precoVenda(), BigDecimal.ZERO, novo.totalLinha()))
                .toList();

        // Persiste ABERTA primeiro (gera os ids), como o PDV faz.
        Venda aberta = vendaRepository.save(new Venda(
                null, numero, session.usuarioId(),
                br.sistema.domain.model.venda.StatusVenda.ABERTA,
                totalNovos, BigDecimal.ZERO, totalNovos,
                agora, Optional.empty(), itens, List.of()));

        List<br.sistema.domain.model.venda.Pagamento> pagamentos = new ArrayList<>();
        BigDecimal valorVale = credito.min(totalNovos);
        if (valorVale.signum() > 0) {
            pagamentos.add(new br.sistema.domain.model.venda.Pagamento(
                    null, aberta.id(), br.sistema.domain.model.venda.FormaPagamento.VALE,
                    valorVale, 1, BigDecimal.ZERO, agora));
        }
        if (diferenca.signum() > 0) {
            pagamentos.add(new br.sistema.domain.model.venda.Pagamento(
                    null, aberta.id(), formaDiferenca == null
                            ? br.sistema.domain.model.venda.FormaPagamento.DINHEIRO : formaDiferenca,
                    diferenca, 1, BigDecimal.ZERO, agora));
        }

        Venda concluida = new Venda(
                aberta.id(), aberta.numero(), aberta.usuarioId(),
                br.sistema.domain.model.venda.StatusVenda.CONCLUIDA,
                aberta.subtotal(), aberta.desconto(), aberta.total(),
                aberta.criadoEm(), Optional.of(agora), aberta.itens(), pagamentos);

        List<br.sistema.application.port.persistence.ConcluirVendaPort.ItemBaixaEstoque> baixas =
                aberta.itens().stream()
                        .map(item -> new br.sistema.application.port.persistence.ConcluirVendaPort.ItemBaixaEstoque(
                                item.produtoId(), item.quantidade(), aberta.id(), session.usuarioId()))
                        .toList();
        return concluirVendaPort.concluir(concluida, baixas);
    }

    private record ItemNovo(Produto produto, int quantidade, BigDecimal totalLinha) {
    }

    /** Desfecho da troca completa, pronto para a tela narrar. */
    public record ResultadoTroca(
            Devolucao devolucao,
            Venda novaVenda,
            BigDecimal credito,
            BigDecimal totalNovos,
            BigDecimal diferenca,
            FormaReembolso formaSobra
    ) {
        /** Valor que o cliente pagou agora (zero se o crédito cobriu tudo). */
        public BigDecimal pagoPeloCliente() {
            return diferenca.signum() > 0 ? diferenca : BigDecimal.ZERO;
        }

        /** Valor devolvido ao cliente agora (zero se não sobrou crédito). */
        public BigDecimal devolvidoAoCliente() {
            return diferenca.signum() < 0 ? diferenca.negate() : BigDecimal.ZERO;
        }
    }

    public List<Devolucao> listarRecentes(int limite) {
        authorizationService.require(Permissao.REALIZAR_VENDA);
        return devolucaoRepository.listarRecentes(limite);
    }

    private static String truncar(String texto, int max) {
        return texto.length() <= max ? texto : texto.substring(0, max);
    }

    /** Venda + estado devolvível de cada item, pronto para a tela. */
    public record ConsultaVenda(
            Venda venda,
            List<ItemConsulta> itens,
            List<Devolucao> devolucoesAnteriores
    ) {
        /** {@code true} se ainda existe alguma peça devolvível. */
        public boolean temItensDisponiveis() {
            return itens.stream().anyMatch(i -> i.disponivel() > 0);
        }
    }

    /** Um item da venda visto pelo balcão de trocas. */
    public record ItemConsulta(
            Long itemVendaId,
            Long produtoId,
            String produtoNome,
            int vendida,
            int jaDevolvida,
            int disponivel,
            BigDecimal valorUnitarioPago,
            String garantiaDescricao,
            boolean garantiaVigente
    ) {
    }
}
