package br.sistema.seed;

import br.sistema.application.auth.SessionContext;
import br.sistema.application.port.persistence.ConcluirVendaPort;
import br.sistema.application.service.ProdutoService;
import br.sistema.config.AppContext;
import br.sistema.domain.model.auditoria.LogAuditoria;
import br.sistema.domain.model.etiqueta.Etiqueta;
import br.sistema.domain.model.fiscal.DadosFiscaisProduto;
import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.domain.model.fiscal.NotaFiscalRegras;
import br.sistema.domain.model.fiscal.OrigemMercadoria;
import br.sistema.domain.model.fiscal.StatusNotaFiscal;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Pagamento;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.domain.model.venda.Venda;
import br.sistema.domain.model.venda.VendaRegras;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Popula o banco com um mês de operação fictícia, para exercitar painel,
 * relatórios e telas com volume realista.
 *
 * <p><b>Por que não usa {@code VendaService.concluirVenda}.</b> O serviço carimba
 * {@code Instant.now()} na conclusão — todas as vendas nasceriam hoje, e o
 * gráfico do painel seria uma barra única. Aqui as vendas são montadas com a
 * data desejada e entregues a {@link ConcluirVendaPort}, que é exatamente o
 * mesmo caminho de persistência que o serviço usa: uma transação por venda,
 * gravando itens, pagamentos, baixa de estoque e movimentação juntos. As regras
 * de cálculo continuam vindo de {@link VendaRegras}, então os totais fecham como
 * os de uma venda real.
 *
 * <p>Determinístico: mesma semente, mesmos dados. Rodar duas vezes sobre um
 * banco recém-migrado produz exatamente o mesmo resultado.
 */
public final class DemoSeeder {

    /** Semente fixa: o conjunto gerado precisa ser reproduzível. */
    private static final long SEMENTE = 20260816L;
    /** Marca a origem das linhas de auditoria como dados de demonstração. */
    private static final String MAQUINA_SEED = "seed-demo";
    private static final String ENTIDADE_VENDA = "VENDA";
    private static final String ACAO_VENDA_PAGAMENTO = "VENDA_PAGAMENTO";
    private static final String ACAO_VENDA_CONCLUIDA = "VENDA_CONCLUIDA";
    private static final String RESULTADO_SUCESSO = "SUCESSO";
    private static final ZoneId ZONA = ZoneId.systemDefault();
    private static final int ESTOQUE_INICIAL = 600;
    private static final BigDecimal LIMITE_DESCONTO_PERCENT = new BigDecimal("20");

    private final AppContext contexto;
    private final Random sorteio = new Random(SEMENTE);
    private final LocalDate ultimoDia;
    private final int diasDeHistorico;
    private final int totalVendas;

    public DemoSeeder(AppContext contexto, LocalDate ultimoDia, int diasDeHistorico, int totalVendas) {
        this.contexto = contexto;
        this.ultimoDia = ultimoDia;
        this.diasDeHistorico = diasDeHistorico;
        this.totalVendas = totalVendas;
    }

    /** Resumo do que foi criado, para o chamador conferir. */
    public record Resultado(
            int produtos,
            int etiquetas,
            int etiquetasImpressas,
            int vendas,
            int itens,
            int unidades,
            int notas,
            BigDecimal faturamento
    ) {
    }

    public Resultado executar(SessionContext sessao) {
        List<Produto> produtos = criarProdutos();
        int[] etiquetas = criarEtiquetas(produtos);
        VendasCriadas vendas = criarVendas(produtos, sessao);
        int notas = emitirNotas(vendas.ids(), vendas.datas());
        return new Resultado(
                produtos.size(),
                etiquetas[0],
                etiquetas[1],
                vendas.quantidade(),
                vendas.itens(),
                vendas.unidades(),
                notas,
                vendas.faturamento());
    }

    // ------------------------------------------------------------------
    // Catálogo
    // ------------------------------------------------------------------

    private List<Produto> criarProdutos() {
        ProdutoService produtoService = contexto.produtoService();
        List<Produto> criados = new ArrayList<>();
        int sequencia = 1;
        for (ModeloProduto modelo : CATALOGO) {
            ProdutoService.ProdutoCadastro cadastro = new ProdutoService.ProdutoCadastro(
                    modelo.nome(),
                    modelo.sku(),
                    Optional.of(gerarEan13(sequencia)),
                    Optional.of(modelo.categoria()),
                    Optional.of(modelo.marca()),
                    Optional.of(modelo.cor()),
                    Optional.of(modelo.tamanho()),
                    ESTOQUE_INICIAL,
                    modelo.custo(),
                    modelo.preco(),
                    Optional.empty(),
                    Optional.of(modelo.nome() + " — " + modelo.categoria()),
                    StatusProduto.ATIVO,
                    Optional.empty(),
                    Optional.empty(),
                    dadosFiscais(modelo),
                    Optional.of(modelo.garantiaDias()));
            criados.add(produtoService.criar(cadastro));
            sequencia++;
        }
        return criados;
    }

    /**
     * Classificação fiscal completa (NCM, CFOP e CST), para os produtos passarem
     * em {@code completoParaEmissao()} e as notas poderem ser emitidas.
     */
    private static DadosFiscaisProduto dadosFiscais(ModeloProduto modelo) {
        return new DadosFiscaisProduto(
                Optional.of(modelo.ncm()),
                Optional.empty(),
                Optional.of("5102"),
                Optional.of("UN"),
                OrigemMercadoria.NACIONAL,
                Optional.of("102"),
                Optional.of("07"),
                Optional.of("07"),
                Optional.empty());
    }

    /** EAN-13 com dígito verificador correto, para o leitor aceitar o código. */
    private static String gerarEan13(int sequencia) {
        String base = String.format("789%09d", sequencia);
        int soma = 0;
        for (int i = 0; i < 12; i++) {
            int digito = base.charAt(i) - '0';
            soma += (i % 2 == 0) ? digito : digito * 3;
        }
        int verificador = (10 - (soma % 10)) % 10;
        return base + verificador;
    }

    // ------------------------------------------------------------------
    // Etiquetas
    // ------------------------------------------------------------------

    /** @return {@code [geradas, impressas]} */
    private int[] criarEtiquetas(List<Produto> produtos) {
        int geradas = 0;
        int impressas = 0;
        for (Produto produto : produtos) {
            // Duas etiquetas por produto: uma já impressa (foi para a peça) e
            // outra apenas gerada, aguardando impressão.
            for (int i = 0; i < 2; i++) {
                Etiqueta etiqueta = contexto.etiquetaService().gerarParaProduto(produto.id());
                geradas++;
                if (i == 0) {
                    contexto.etiquetaService().registrarImpressaoConcluida(etiqueta.id(), false);
                    impressas++;
                }
            }
        }
        return new int[]{geradas, impressas};
    }

    // ------------------------------------------------------------------
    // Vendas
    // ------------------------------------------------------------------

    private record VendasCriadas(
            List<Long> ids, List<Instant> datas, int quantidade, int itens, int unidades, BigDecimal faturamento) {
    }

    private VendasCriadas criarVendas(List<Produto> produtos, SessionContext sessao) {
        ConcluirVendaPort concluirVendaPort = contexto.concluirVendaPort();
        var vendaRepository = contexto.vendaRepository();

        List<Instant> momentos = sortearMomentos();
        List<Long> ids = new ArrayList<>();
        List<Instant> datas = new ArrayList<>();
        int totalItens = 0;
        int totalUnidades = 0;
        BigDecimal faturamento = BigDecimal.ZERO;

        for (Instant momento : momentos) {
            List<Produto> escolhidos = sortearProdutos(produtos);
            List<ItemVenda> itens = new ArrayList<>();
            List<BigDecimal> totaisLinha = new ArrayList<>();
            for (Produto produto : escolhidos) {
                int quantidade = 1 + sorteio.nextInt(3);
                BigDecimal totalLinha = VendaRegras.calcularTotalLinha(
                        quantidade, produto.precoVenda(), BigDecimal.ZERO);
                itens.add(new ItemVenda(
                        null, null, produto.id(), quantidade,
                        produto.precoVenda(), BigDecimal.ZERO.setScale(4), totalLinha));
                totaisLinha.add(totalLinha);
                totalUnidades += quantidade;
            }
            totalItens += itens.size();

            BigDecimal subtotal = VendaRegras.calcularSubtotal(totaisLinha);
            BigDecimal desconto = sortearDesconto(subtotal);
            BigDecimal total = VendaRegras.calcularTotal(subtotal, desconto);

            // A venda precisa existir antes de ser concluída: é dela que saem o
            // número sequencial e o id que os itens e pagamentos referenciam.
            Venda aberta = vendaRepository.save(new Venda(
                    null,
                    vendaRepository.proximoNumero(),
                    sessao.usuarioId(),
                    StatusVenda.ABERTA,
                    subtotal,
                    desconto,
                    total,
                    momento,
                    Optional.empty(),
                    List.of(),
                    List.of()));

            List<ItemVenda> itensComVenda = new ArrayList<>();
            for (ItemVenda item : itens) {
                itensComVenda.add(new ItemVenda(
                        null, aberta.id(), item.produtoId(), item.quantidade(),
                        item.precoUnitario(), item.descontoLinha(), item.totalLinha()));
            }

            Venda concluida = new Venda(
                    aberta.id(),
                    aberta.numero(),
                    sessao.usuarioId(),
                    StatusVenda.CONCLUIDA,
                    subtotal,
                    desconto,
                    total,
                    momento,
                    Optional.of(momento),
                    itensComVenda,
                    sortearPagamentos(aberta.id(), total, momento));

            List<ConcluirVendaPort.ItemBaixaEstoque> baixas = new ArrayList<>();
            for (ItemVenda item : itensComVenda) {
                baixas.add(new ConcluirVendaPort.ItemBaixaEstoque(
                        item.produtoId(), item.quantidade(), aberta.id(), sessao.usuarioId()));
            }

            Venda salva = concluirVendaPort.concluir(concluida, baixas);
            registrarAuditoriaDaVenda(salva, momento, sessao);
            ids.add(salva.id());
            datas.add(momento);
            faturamento = faturamento.add(total);
        }
        return new VendasCriadas(ids, datas, ids.size(), totalItens, totalUnidades,
                faturamento.setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * Deixa na auditoria o mesmo par de eventos que uma venda real deixaria
     * (pagamento e conclusão), datado no instante da venda.
     *
     * <p>Escreve pelo repositório, e não por {@code AuditoriaService}, porque o
     * serviço carimba {@code Instant.now()}: sem isso, a tela de Auditoria
     * mostraria 200 vendas registradas todas no mesmo segundo de hoje, e o
     * fechamento diário não teria o que exibir.
     */
    private void registrarAuditoriaDaVenda(Venda venda, Instant momento, SessionContext sessao) {
        var repositorio = contexto.auditoriaRepository();
        String formas = venda.pagamentos().stream()
                .map(p -> p.forma().name() + "=" + p.valor().setScale(2, RoundingMode.HALF_UP))
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        repositorio.registrar(new LogAuditoria(
                null, Optional.of(sessao.usuarioId()), ACAO_VENDA_PAGAMENTO, ENTIDADE_VENDA,
                venda.id(), RESULTADO_SUCESSO, MAQUINA_SEED, "formas=" + formas, momento));
        repositorio.registrar(new LogAuditoria(
                null, Optional.of(sessao.usuarioId()), ACAO_VENDA_CONCLUIDA, ENTIDADE_VENDA,
                venda.id(), RESULTADO_SUCESSO, MAQUINA_SEED,
                "numero=" + venda.numero() + "; total=" + venda.total(), momento));
    }

    /**
     * Distribui as vendas no período com um formato plausível: mais movimento no
     * fim de semana e nos horários de pico, nada de madrugada. Um painel com
     * vendas uniformes às 3h da manhã não ajudaria a avaliar nada.
     */
    private List<Instant> sortearMomentos() {
        LocalDate inicio = ultimoDia.minusDays(diasDeHistorico - 1L);
        List<Double> pesos = new ArrayList<>();
        double somaPesos = 0;
        for (int dia = 0; dia < diasDeHistorico; dia++) {
            LocalDate data = inicio.plusDays(dia);
            double peso = switch (data.getDayOfWeek()) {
                case SATURDAY -> 1.9;
                case FRIDAY -> 1.45;
                case SUNDAY -> 0.55;
                default -> 1.0;
            };
            pesos.add(peso);
            somaPesos += peso;
        }

        List<Instant> momentos = new ArrayList<>();
        for (int i = 0; i < totalVendas; i++) {
            double alvo = sorteio.nextDouble() * somaPesos;
            int dia = 0;
            double acumulado = 0;
            for (int d = 0; d < pesos.size(); d++) {
                acumulado += pesos.get(d);
                if (alvo <= acumulado) {
                    dia = d;
                    break;
                }
            }
            momentos.add(LocalDateTime.of(inicio.plusDays(dia), sortearHorario())
                    .atZone(ZONA).toInstant());
        }
        momentos.sort(Instant::compareTo);
        return momentos;
    }

    /** Horário comercial, com picos no meio da manhã e no fim da tarde. */
    private LocalTime sortearHorario() {
        int[] horasPossiveis = {9, 10, 10, 11, 11, 12, 13, 14, 15, 15, 16, 16, 17, 17, 18, 18, 19};
        int hora = horasPossiveis[sorteio.nextInt(horasPossiveis.length)];
        return LocalTime.of(hora, sorteio.nextInt(60), sorteio.nextInt(60));
    }

    private List<Produto> sortearProdutos(List<Produto> produtos) {
        int quantidade = 1 + sorteio.nextInt(4);
        List<Produto> disponiveis = new ArrayList<>(produtos);
        List<Produto> escolhidos = new ArrayList<>();
        for (int i = 0; i < quantidade && !disponiveis.isEmpty(); i++) {
            escolhidos.add(disponiveis.remove(sorteio.nextInt(disponiveis.size())));
        }
        return escolhidos;
    }

    /** Desconto em uma minoria das vendas, sempre dentro do teto permitido. */
    private BigDecimal sortearDesconto(BigDecimal subtotal) {
        if (sorteio.nextInt(100) >= 18) {
            return BigDecimal.ZERO.setScale(4);
        }
        BigDecimal percentual = BigDecimal.valueOf(3 + sorteio.nextInt(8));
        BigDecimal desconto = subtotal.multiply(percentual)
                .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        BigDecimal teto = subtotal.multiply(LIMITE_DESCONTO_PERCENT)
                .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        return desconto.min(teto);
    }

    /**
     * Formas de pagamento com distribuição parecida com a de uma loja de rua, e
     * troco de verdade quando é dinheiro — é o que dá conteúdo ao bloco "Formas
     * de pagamento" e ao resumo da venda concluída.
     */
    private List<Pagamento> sortearPagamentos(Long vendaId, BigDecimal total, Instant momento) {
        List<Pagamento> pagamentos = new ArrayList<>();
        int sorteado = sorteio.nextInt(100);

        if (sorteado < 8 && total.compareTo(new BigDecimal("40")) > 0) {
            // Pagamento misto: parte no PIX, resto em dinheiro.
            BigDecimal parte = total.divide(new BigDecimal("2"), 4, RoundingMode.HALF_UP);
            BigDecimal resto = total.subtract(parte);
            pagamentos.add(new Pagamento(null, vendaId, FormaPagamento.PIX, parte, 1,
                    BigDecimal.ZERO.setScale(4), momento));
            pagamentos.add(new Pagamento(null, vendaId, FormaPagamento.DINHEIRO, resto, 1,
                    BigDecimal.ZERO.setScale(4), momento));
            return pagamentos;
        }

        FormaPagamento forma;
        if (sorteado < 45) {
            forma = FormaPagamento.PIX;
        } else if (sorteado < 66) {
            forma = FormaPagamento.DEBITO;
        } else if (sorteado < 84) {
            forma = FormaPagamento.CREDITO;
        } else {
            forma = FormaPagamento.DINHEIRO;
        }

        BigDecimal troco = BigDecimal.ZERO.setScale(4);
        int parcelas = 1;
        if (forma == FormaPagamento.DINHEIRO) {
            // Cliente paga com nota "redonda" acima do total.
            BigDecimal recebido = arredondarParaCima(total);
            troco = recebido.subtract(total).setScale(4, RoundingMode.HALF_UP);
        } else if (forma == FormaPagamento.CREDITO && total.compareTo(new BigDecimal("150")) > 0) {
            parcelas = 2 + sorteio.nextInt(3);
        }
        pagamentos.add(new Pagamento(null, vendaId, forma, total, parcelas, troco, momento));
        return pagamentos;
    }

    private static BigDecimal arredondarParaCima(BigDecimal total) {
        BigDecimal[] notas = {
                new BigDecimal("20"), new BigDecimal("50"),
                new BigDecimal("100"), new BigDecimal("200")};
        for (BigDecimal nota : notas) {
            if (total.compareTo(nota) < 0) {
                return nota;
            }
        }
        return total.setScale(0, RoundingMode.CEILING);
    }

    // ------------------------------------------------------------------
    // Notas fiscais
    // ------------------------------------------------------------------

    /**
     * Emite uma nota por venda, datada no mesmo instante da venda.
     *
     * <p>Vai direto ao repositório em vez de passar por
     * {@code NotaFiscalService.emitirParaVenda} porque o serviço carimba a
     * emissão com a hora atual — as notas de um mês inteiro sairiam todas com a
     * data de hoje, e a tela de Notas fiscais não teria como ser avaliada.
     */
    private int emitirNotas(List<Long> vendaIds, List<Instant> datas) {
        var repositorio = contexto.notaFiscalRepository();
        int emitidas = 0;
        for (int i = 0; i < vendaIds.size(); i++) {
            long sequencial = repositorio.proximoNumero();
            String numero = NotaFiscalRegras.formatarNumeroSequencial(sequencial);
            Instant momento = datas.get(i);
            repositorio.save(new NotaFiscal(
                    null,
                    vendaIds.get(i),
                    numero,
                    "1",
                    StatusNotaFiscal.EMITIDA,
                    Optional.of(gerarChaveAcesso(numero, i)),
                    Optional.empty(),
                    Optional.of(momento),
                    momento));
            emitidas++;
        }
        return emitidas;
    }

    /** Chave de 44 dígitos no formato esperado; conteúdo simulado. */
    private String gerarChaveAcesso(String numero, int indice) {
        StringBuilder chave = new StringBuilder("3526" + numero.replaceAll("\\D", "") + indice);
        while (chave.length() < 44) {
            chave.append(sorteio.nextInt(10));
        }
        return chave.substring(0, 44);
    }

    // ------------------------------------------------------------------
    // Catálogo fictício
    // ------------------------------------------------------------------

    private record ModeloProduto(
            String nome, String sku, String categoria, String marca, String cor, String tamanho,
            BigDecimal custo, BigDecimal preco, String ncm, int garantiaDias) {
    }

    private static ModeloProduto modelo(
            String nome, String sku, String categoria, String marca, String cor, String tamanho,
            String custo, String preco, String ncm, int garantia) {
        return new ModeloProduto(nome, sku, categoria, marca, cor, tamanho,
                new BigDecimal(custo), new BigDecimal(preco), ncm, garantia);
    }

    private static final List<ModeloProduto> CATALOGO = List.of(
            modelo("Camiseta Básica", "CAM-001", "Camisetas", "Mariposa", "Branco", "M", "18.90", "49.90", "61091000", 30),
            modelo("Camiseta Estampada", "CAM-002", "Camisetas", "Mariposa", "Preto", "G", "22.50", "59.90", "61091000", 30),
            modelo("Regata Canelada", "REG-003", "Camisetas", "Mariposa", "Cinza", "P", "15.00", "39.90", "61091000", 30),
            modelo("Calça Jeans Skinny", "CAL-004", "Calças", "Denim Co", "Azul", "40", "58.00", "159.90", "62034200", 90),
            modelo("Calça Moletom", "CAL-005", "Calças", "Mariposa", "Preto", "M", "42.00", "119.90", "62034300", 90),
            modelo("Short Jeans", "SHO-006", "Shorts", "Denim Co", "Azul Claro", "38", "34.00", "89.90", "62046200", 90),
            modelo("Vestido Midi", "VES-007", "Vestidos", "Flor de Lis", "Verde", "M", "62.00", "179.90", "62044400", 90),
            modelo("Vestido Longo", "VES-008", "Vestidos", "Flor de Lis", "Vinho", "G", "78.00", "229.90", "62044400", 90),
            modelo("Blusa de Tricô", "BLU-009", "Blusas", "Mariposa", "Bege", "M", "45.00", "129.90", "61101100", 60),
            modelo("Jaqueta Corta-Vento", "JAQ-010", "Jaquetas", "Urbano", "Preto", "G", "88.00", "249.90", "62019300", 180),
            modelo("Tênis Casual", "TEN-011", "Calçados", "Passo Certo", "Branco", "39", "95.00", "279.90", "64041900", 180),
            modelo("Sandália Rasteira", "SAN-012", "Calçados", "Passo Certo", "Caramelo", "37", "38.00", "109.90", "64029900", 90),
            modelo("Bolsa Transversal", "BOL-013", "Acessórios", "Urbano", "Preto", "Único", "52.00", "149.90", "42022200", 90),
            modelo("Cinto de Couro", "CIN-014", "Acessórios", "Urbano", "Marrom", "Único", "24.00", "69.90", "42033000", 90),
            modelo("Meia Cano Alto", "MEI-015", "Acessórios", "Mariposa", "Branco", "Único", "6.50", "19.90", "61151000", 0)
    );
}
