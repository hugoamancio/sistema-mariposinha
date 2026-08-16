package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.dto.BlocoDashboard;
import br.sistema.application.dto.CategoriaResumo;
import br.sistema.application.dto.HoraMovimento;
import br.sistema.application.dto.IndicadoresPeriodo;
import br.sistema.application.dto.PagamentoFormaResumo;
import br.sistema.application.dto.PeriodoDashboard;
import br.sistema.application.dto.PontoDashboard;
import br.sistema.application.dto.ProdutoRankingLinha;
import br.sistema.application.dto.VendaResumoLinha;
import br.sistema.application.dto.VisaoDashboard;
import br.sistema.application.port.persistence.DashboardRepository;
import br.sistema.application.port.persistence.EstoqueRepository;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.application.port.persistence.VendaAgregadaLinha;
import br.sistema.domain.model.dashboard.DashboardRegras;
import br.sistema.domain.model.dashboard.Granularidade;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Leituras do painel.
 *
 * <p><b>Uma consulta por período.</b> Faturamento, número de vendas, ticket médio,
 * unidades vendidas, a série do gráfico e os horários de pico saem todos da mesma
 * lista de vendas concluídas ({@link VendaAgregadaLinha}). Consultar cada
 * indicador separadamente daria os mesmos números pagando seis vezes o preço — e
 * abriria espaço para que dois cards discordassem entre si.
 *
 * <p><b>Blocos sob demanda.</b> Produtos mais vendidos, categorias, formas de
 * pagamento e estoque baixo só são consultados quando a tela pede. Bloco
 * escondido não custa consulta.
 */
public final class DashboardService {

    private static final int LIMITE_TOP_PRODUTOS = 8;
    private static final int LIMITE_ULTIMAS_VENDAS = 8;
    private static final int LIMITE_CATEGORIAS = 8;
    private static final int LIMITE_ALERTAS_ESTOQUE = 12;
    private static final int HORAS_DO_DIA = 24;

    private static final DateTimeFormatter ROTULO_DIA = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter ROTULO_MES =
            DateTimeFormatter.ofPattern("MMM/yy", Locale.forLanguageTag("pt-BR"));

    private final DashboardRepository dashboardRepository;
    private final EstoqueRepository estoqueRepository;
    private final AuthorizationService authorizationService;
    /** Opcionais (injetados por setter): sem eles, fechamento e CMV degradam para zero. */
    private br.sistema.application.port.persistence.DevolucaoRepository devolucaoRepository;
    private br.sistema.application.port.persistence.CmvRepository cmvRepository;

    public DashboardService(
            DashboardRepository dashboardRepository,
            EstoqueRepository estoqueRepository,
            AuthorizationService authorizationService
    ) {
        this.dashboardRepository = dashboardRepository;
        this.estoqueRepository = estoqueRepository;
        this.authorizationService = authorizationService;
    }

    public void setDevolucaoRepository(
            br.sistema.application.port.persistence.DevolucaoRepository devolucaoRepository) {
        this.devolucaoRepository = devolucaoRepository;
    }

    public void setCmvRepository(br.sistema.application.port.persistence.CmvRepository cmvRepository) {
        this.cmvRepository = cmvRepository;
    }

    /**
     * Total de vendas concluídas por dia, dentro do intervalo escolhido.
     * Usado pela tela de Auditoria (ex.: soma das vendas do dia 15).
     */
    public java.util.List<TotalDiarioVendas> totaisDiariosDeVendas(
            java.time.LocalDate inicio, java.time.LocalDate fim) {
        authorizationService.require(Permissao.VER_RELATORIO_FINANCEIRO);
        if (inicio == null || fim == null) {
            throw new IllegalArgumentException("Informe as datas inicial e final");
        }
        if (inicio.isAfter(fim)) {
            throw new IllegalArgumentException("A data inicial não pode ser posterior à final");
        }
        java.time.ZoneId zona = java.time.ZoneId.systemDefault();
        java.time.Instant ini = inicio.atStartOfDay(zona).toInstant();
        java.time.Instant f = fim.plusDays(1).atStartOfDay(zona).toInstant();

        java.util.Map<java.time.LocalDate, long[]> qtd = new java.util.TreeMap<>();
        java.util.Map<java.time.LocalDate, java.math.BigDecimal> soma = new java.util.HashMap<>();
        for (br.sistema.application.port.persistence.VendaAgregadaLinha v
                : dashboardRepository.listarVendasDoPeriodo(ini, f)) {
            java.time.LocalDate dia = java.time.LocalDate.ofInstant(v.concluidaEm(), zona);
            qtd.computeIfAbsent(dia, d -> new long[1])[0]++;
            soma.merge(dia, v.total() != null ? v.total() : java.math.BigDecimal.ZERO,
                    java.math.BigDecimal::add);
        }
        java.util.List<TotalDiarioVendas> resultado = new java.util.ArrayList<>();
        for (var e : qtd.entrySet()) {
            resultado.add(new TotalDiarioVendas(e.getKey(), e.getValue()[0],
                    soma.getOrDefault(e.getKey(), java.math.BigDecimal.ZERO)));
        }
        return resultado;
    }

    /** Total de vendas de um dia (data, quantidade de vendas e soma dos valores). */
    public record TotalDiarioVendas(
            java.time.LocalDate data, long quantidade, java.math.BigDecimal total) {
    }

    /**
     * Fechamento de um dia: as vendas uma a uma, a quebra por forma de pagamento
     * e os produtos que saíram.
     *
     * <p>Existe para o PDF de fechamento diário da Auditoria. A quebra por forma
     * é o miolo: é ela que responde "quanto entrou em dinheiro na gaveta" versus
     * "quanto veio pela maquininha" — a conferência que se faz ao fechar o caixa.
     */
    public FechamentoDiario fechamentoDoDia(java.time.LocalDate dia) {
        authorizationService.require(Permissao.VER_RELATORIO_FINANCEIRO);
        if (dia == null) {
            throw new IllegalArgumentException("Informe o dia");
        }
        java.time.ZoneId zona = java.time.ZoneId.systemDefault();
        java.time.Instant inicio = dia.atStartOfDay(zona).toInstant();
        java.time.Instant fim = dia.plusDays(1).atStartOfDay(zona).toInstant();

        java.util.List<br.sistema.application.dto.VendaResumoLinha> vendas =
                dashboardRepository.ultimasVendasDoPeriodo(LIMITE_VENDAS_FECHAMENTO, inicio, fim);
        java.util.List<br.sistema.application.dto.PagamentoFormaResumo> pagamentos =
                dashboardRepository.resumoPagamentosPorForma(inicio, fim);
        java.util.List<br.sistema.application.dto.ProdutoRankingLinha> produtos =
                dashboardRepository.topProdutosPorQuantidade(LIMITE_PRODUTOS_FECHAMENTO, inicio, fim);

        java.math.BigDecimal total = java.math.BigDecimal.ZERO;
        long unidades = 0;
        for (br.sistema.application.port.persistence.VendaAgregadaLinha v
                : dashboardRepository.listarVendasDoPeriodo(inicio, fim)) {
            total = total.add(v.total() != null ? v.total() : java.math.BigDecimal.ZERO);
            unidades += v.unidades();
        }
        long quantidade = dashboardRepository.contarVendas(inicio, fim);
        java.math.BigDecimal ticket = quantidade == 0
                ? java.math.BigDecimal.ZERO
                : total.divide(java.math.BigDecimal.valueOf(quantidade), 2, java.math.RoundingMode.HALF_UP);

        var devolucoes = devolucaoRepository == null
                ? br.sistema.application.port.persistence.DevolucaoRepository.ResumoDevolucoes.VAZIO
                : devolucaoRepository.resumoPeriodo(inicio, fim);

        return new FechamentoDiario(dia, quantidade, total, ticket, unidades,
                vendas, pagamentos, produtos,
                devolucoes.quantidade(), devolucoes.valorTotal());
    }

    /**
     * Resumo de custo para a tela de Estoque: CMV do período, valor do estoque
     * a custo e quantos produtos estão fora da conta por não terem custo.
     *
     * <p>Exige a permissão financeira: custo e margem revelam o lucro da loja,
     * informação do dono, não do balcão.
     */
    public ResumoCmv resumoCmv(java.time.LocalDate inicio, java.time.LocalDate fim) {
        authorizationService.require(Permissao.VER_RELATORIO_FINANCEIRO);
        if (cmvRepository == null) {
            return new ResumoCmv(java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, 0, 0);
        }
        java.time.ZoneId zona = java.time.ZoneId.systemDefault();
        java.time.Instant ini = inicio.atStartOfDay(zona).toInstant();
        java.time.Instant f = fim.plusDays(1).atStartOfDay(zona).toInstant();
        return new ResumoCmv(
                cmvRepository.cmvPeriodo(ini, f),
                cmvRepository.valorEstoqueACusto(),
                cmvRepository.contarProdutosAtivosComCusto(),
                cmvRepository.contarProdutosAtivosSemCusto());
    }

    /** Números de custo prontos para a tela. */
    public record ResumoCmv(
            java.math.BigDecimal cmvPeriodo,
            java.math.BigDecimal valorEstoqueACusto,
            long produtosComCusto,
            long produtosSemCusto
    ) {
        /** {@code true} se há base para mostrar CMV (algum produto tem custo). */
        public boolean temBase() {
            return produtosComCusto > 0;
        }
    }

    /**
     * Teto de vendas listadas individualmente no PDF de fechamento. Um dia de
     * varejo não passa disso; se passar, o PDF avisa que a lista foi cortada em
     * vez de omitir em silêncio.
     */
    private static final int LIMITE_VENDAS_FECHAMENTO = 500;
    private static final int LIMITE_PRODUTOS_FECHAMENTO = 20;

    /** Fechamento de um dia, pronto para virar PDF. */
    public record FechamentoDiario(
            java.time.LocalDate dia,
            long quantidadeVendas,
            java.math.BigDecimal total,
            java.math.BigDecimal ticketMedio,
            long unidadesVendidas,
            java.util.List<br.sistema.application.dto.VendaResumoLinha> vendas,
            java.util.List<br.sistema.application.dto.PagamentoFormaResumo> pagamentosPorForma,
            java.util.List<br.sistema.application.dto.ProdutoRankingLinha> produtos,
            long devolucoesQuantidade,
            java.math.BigDecimal devolucoesValor
    ) {
        /** {@code true} se a listagem de vendas foi truncada pelo limite. */
        public boolean listaTruncada() {
            return vendas.size() >= LIMITE_VENDAS_FECHAMENTO;
        }

        /** O que de fato ficou no dia: vendas menos devoluções. */
        public java.math.BigDecimal totalLiquido() {
            return total.subtract(devolucoesValor);
        }
    }

    /**
     * Carrega o painel para um período.
     *
     * @param blocos blocos complementares que a tela quer exibir; no máximo
     *               {@link DashboardRegras#MAX_BLOCOS_SECUNDARIOS}. Os demais
     *               voltam vazios e não geram consulta.
     */
    public VisaoDashboard carregarVisao(PeriodoDashboard periodo, Set<BlocoDashboard> blocos) {
        authorizationService.require(Permissao.VER_RELATORIO_FINANCEIRO);
        if (periodo == null) {
            throw new IllegalArgumentException("Período é obrigatório");
        }
        Set<BlocoDashboard> selecionados = blocos == null ? Set.of() : blocos;
        DashboardRegras.validarQuantidadeBlocos(selecionados.size());
        DashboardRegras.validarDataReferencia(periodo.inicio());

        ZoneId zone = ZoneId.systemDefault();
        Instant inicio = periodo.inicioEm(zone);
        Instant fim = periodo.fimEm(zone);

        PeriodoDashboard anterior = periodo.anterior();
        List<VendaAgregadaLinha> vendasAtuais =
                dashboardRepository.listarVendasDoPeriodo(inicio, fim);
        List<VendaAgregadaLinha> vendasAnteriores =
                dashboardRepository.listarVendasDoPeriodo(anterior.inicioEm(zone), anterior.fimEm(zone));

        // Devoluções descontam do faturamento e das peças. Sem isso, uma venda
        // devolvida inteira continuaria "faturada" no painel — e o dono tomaria
        // decisão em cima de dinheiro que já saiu pela porta.
        var devolucoesAtuais = resumoDevolucoes(inicio, fim);
        var devolucoesAnteriores = resumoDevolucoes(anterior.inicioEm(zone), anterior.fimEm(zone));

        Granularidade granularidade = DashboardRegras.granularidadePara(periodo.inicio(), periodo.fim());

        return new VisaoDashboard(
                periodo,
                granularidade,
                liquido(totalizar(vendasAtuais), devolucoesAtuais),
                liquido(totalizar(vendasAnteriores), devolucoesAnteriores),
                devolucoesAtuais.quantidade(),
                devolucoesAtuais.valorTotal(),
                montarSerie(vendasAtuais, periodo, granularidade, zone),
                selecionados.contains(BlocoDashboard.TOP_PRODUTOS)
                        ? dashboardRepository.topProdutosPorQuantidade(LIMITE_TOP_PRODUTOS, inicio, fim)
                        : List.<ProdutoRankingLinha>of(),
                selecionados.contains(BlocoDashboard.TOP_PRODUTOS)
                        ? dashboardRepository.topProdutosPorValor(LIMITE_TOP_PRODUTOS, inicio, fim)
                        : List.<ProdutoRankingLinha>of(),
                selecionados.contains(BlocoDashboard.ULTIMAS_VENDAS)
                        ? dashboardRepository.ultimasVendasDoPeriodo(LIMITE_ULTIMAS_VENDAS, inicio, fim)
                        : List.<VendaResumoLinha>of(),
                selecionados.contains(BlocoDashboard.FORMAS_PAGAMENTO)
                        ? dashboardRepository.resumoPagamentosPorForma(inicio, fim)
                        : List.<PagamentoFormaResumo>of(),
                selecionados.contains(BlocoDashboard.CATEGORIAS)
                        ? dashboardRepository.categoriasMaisVendidas(LIMITE_CATEGORIAS, inicio, fim)
                        : List.<CategoriaResumo>of(),
                // Horários saem das vendas já carregadas — sem consulta extra.
                selecionados.contains(BlocoDashboard.HORARIOS_PICO)
                        ? montarHorarios(vendasAtuais, zone)
                        : List.<HoraMovimento>of(),
                selecionados.contains(BlocoDashboard.ESTOQUE_BAIXO)
                        ? cap(estoqueRepository.listarEstoqueBaixo())
                        : List.<EstoqueResumo>of(),
                Instant.now()
        );
    }

    // ----------------------------------------------------------------------
    // Derivações puras sobre as vendas do período
    // ----------------------------------------------------------------------

    private br.sistema.application.port.persistence.DevolucaoRepository.ResumoDevolucoes resumoDevolucoes(
            Instant inicio, Instant fim) {
        return devolucaoRepository == null
                ? br.sistema.application.port.persistence.DevolucaoRepository.ResumoDevolucoes.VAZIO
                : devolucaoRepository.resumoPeriodo(inicio, fim);
    }

    /**
     * Aplica as devoluções aos indicadores: faturamento e peças ficam líquidos.
     *
     * <p>O que fica <b>bruto</b>, de propósito: o nº de vendas (a venda
     * aconteceu; a devolução não apaga o evento) e o ticket médio (é o valor
     * médio por venda no balcão — dividir o líquido pelas vendas produziria um
     * número que não corresponde a nenhuma venda real).
     */
    private static IndicadoresPeriodo liquido(
            IndicadoresPeriodo bruto,
            br.sistema.application.port.persistence.DevolucaoRepository.ResumoDevolucoes devolucoes) {
        if (devolucoes.valorTotal().signum() == 0 && devolucoes.unidades() == 0) {
            return bruto;
        }
        return new IndicadoresPeriodo(
                escala(bruto.faturamento().subtract(devolucoes.valorTotal())),
                bruto.vendas(),
                bruto.ticketMedio(),
                Math.max(0, bruto.unidades() - devolucoes.unidades()));
    }

    private static IndicadoresPeriodo totalizar(List<VendaAgregadaLinha> vendas) {
        if (vendas.isEmpty()) {
            return IndicadoresPeriodo.vazio();
        }
        BigDecimal faturamento = BigDecimal.ZERO;
        long unidades = 0;
        for (VendaAgregadaLinha venda : vendas) {
            faturamento = faturamento.add(venda.total());
            unidades += venda.unidades();
        }
        long quantidade = vendas.size();
        return new IndicadoresPeriodo(
                escala(faturamento),
                quantidade,
                ticket(faturamento, quantidade),
                unidades);
    }

    /**
     * Distribui as vendas nos intervalos do eixo do tempo.
     *
     * <p>Todos os intervalos do período aparecem, inclusive os sem venda: um dia
     * parado é informação (a linha desce), não um buraco no gráfico.
     */
    private static List<PontoDashboard> montarSerie(
            List<VendaAgregadaLinha> vendas,
            PeriodoDashboard periodo,
            Granularidade granularidade,
            ZoneId zone
    ) {
        Map<String, Acumulador> baldes = baldesVazios(periodo, granularidade);
        for (VendaAgregadaLinha venda : vendas) {
            String chave = chaveDe(venda.concluidaEm(), granularidade, zone);
            Acumulador acumulador = baldes.get(chave);
            if (acumulador != null) {
                acumulador.somar(venda);
            }
        }
        List<PontoDashboard> serie = new ArrayList<>(baldes.size());
        for (Map.Entry<String, Acumulador> entrada : baldes.entrySet()) {
            serie.add(entrada.getValue().paraPonto(entrada.getKey()));
        }
        return serie;
    }

    /** Intervalos do período, na ordem, todos zerados. */
    private static Map<String, Acumulador> baldesVazios(PeriodoDashboard periodo, Granularidade granularidade) {
        Map<String, Acumulador> baldes = new LinkedHashMap<>();
        switch (granularidade) {
            case HORA -> {
                for (int hora = 0; hora < HORAS_DO_DIA; hora++) {
                    baldes.put(String.format("%02dh", hora), new Acumulador());
                }
            }
            case DIA -> {
                for (LocalDate dia = periodo.inicio(); !dia.isAfter(periodo.fim()); dia = dia.plusDays(1)) {
                    baldes.put(ROTULO_DIA.format(dia), new Acumulador());
                }
            }
            case MES -> {
                YearMonth fim = YearMonth.from(periodo.fim());
                for (YearMonth mes = YearMonth.from(periodo.inicio());
                     !mes.isAfter(fim);
                     mes = mes.plusMonths(1)) {
                    baldes.put(ROTULO_MES.format(mes), new Acumulador());
                }
            }
        }
        return baldes;
    }

    private static String chaveDe(Instant instante, Granularidade granularidade, ZoneId zone) {
        LocalDateTime local = LocalDateTime.ofInstant(instante, zone);
        return switch (granularidade) {
            case HORA -> String.format("%02dh", local.getHour());
            case DIA -> ROTULO_DIA.format(local.toLocalDate());
            case MES -> ROTULO_MES.format(YearMonth.from(local));
        };
    }

    /** Movimento por hora do dia, somando todos os dias do período. */
    private static List<HoraMovimento> montarHorarios(List<VendaAgregadaLinha> vendas, ZoneId zone) {
        long[] contagem = new long[HORAS_DO_DIA];
        BigDecimal[] faturamento = new BigDecimal[HORAS_DO_DIA];
        java.util.Arrays.fill(faturamento, BigDecimal.ZERO);
        for (VendaAgregadaLinha venda : vendas) {
            int hora = LocalDateTime.ofInstant(venda.concluidaEm(), zone).getHour();
            contagem[hora]++;
            faturamento[hora] = faturamento[hora].add(venda.total());
        }
        List<HoraMovimento> horarios = new ArrayList<>();
        for (int hora = 0; hora < HORAS_DO_DIA; hora++) {
            if (contagem[hora] > 0) {
                horarios.add(new HoraMovimento(hora, contagem[hora], escala(faturamento[hora])));
            }
        }
        horarios.sort((a, b) -> Long.compare(b.vendas(), a.vendas()));
        return horarios;
    }

    private static BigDecimal ticket(BigDecimal faturamento, long vendas) {
        if (vendas <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return faturamento.divide(BigDecimal.valueOf(vendas), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal escala(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private static List<EstoqueResumo> cap(List<EstoqueResumo> list) {
        if (list.size() <= LIMITE_ALERTAS_ESTOQUE) {
            return list;
        }
        return list.subList(0, LIMITE_ALERTAS_ESTOQUE);
    }

    /** Soma parcial de um intervalo do eixo do tempo. */
    private static final class Acumulador {
        private BigDecimal faturamento = BigDecimal.ZERO;
        private long vendas;
        private long unidades;

        void somar(VendaAgregadaLinha venda) {
            faturamento = faturamento.add(venda.total());
            vendas++;
            unidades += venda.unidades();
        }

        PontoDashboard paraPonto(String rotulo) {
            return new PontoDashboard(
                    rotulo,
                    escala(faturamento),
                    vendas,
                    unidades,
                    ticket(faturamento, vendas));
        }
    }
}
