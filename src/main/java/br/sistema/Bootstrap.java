package br.sistema;

import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.application.service.EstoqueService;
import br.sistema.application.service.ProdutoService;
import br.sistema.application.dto.PagamentoLinha;
import br.sistema.application.dto.BlocoDashboard;
import br.sistema.application.dto.PeriodoDashboard;
import br.sistema.application.dto.VisaoDashboard;
import br.sistema.application.service.DashboardService;
import br.sistema.application.service.EtiquetaService;
import br.sistema.application.service.NotaFiscalService;
import br.sistema.application.service.BackupService;
import br.sistema.application.service.RelatorioService;
import br.sistema.application.service.VendaService;
import br.sistema.domain.model.etiqueta.Etiqueta;
import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.domain.model.fiscal.StatusNotaFiscal;
import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.domain.model.venda.Venda;
import br.sistema.domain.model.estoque.Movimentacao;
import br.sistema.config.AppContext;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import br.sistema.infrastructure.persistence.ConnectionHealthCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Application entry point for foundation bootstrap (CLI mode until JavaFX in Phase 4).
 */
public final class Bootstrap {

    private static final Logger log = LoggerFactory.getLogger(Bootstrap.class);
    private static final char[] SEED_PASSWORD = "Admin@123".toCharArray();
    private static volatile AppContext runtimeContext;

    private Bootstrap() {
    }

    public static void main(String[] args) {
        installUncaughtExceptionHandler();
        boolean checkOnly = false;
        boolean forceMigrate = false;
        boolean authTest = false;
        boolean produtoTest = false;
        boolean estoqueTest = false;
        boolean vendaTest = false;
        boolean pagamentoTest = false;
        boolean fiscalTest = false;
        boolean etiquetaTest = false;
        boolean dashboardTest = false;
        boolean backupTest = false;
        boolean seedDemo = false;
        boolean gui = false;
        for (String arg : args) {
            if (arg.startsWith("--env=")) {
                System.setProperty("sistema.env", arg.substring("--env=".length()));
            } else if ("--check-only".equals(arg)) {
                checkOnly = true;
            } else if ("--migrate".equals(arg)) {
                forceMigrate = true;
            } else if ("--auth-test".equals(arg)) {
                authTest = true;
                forceMigrate = true;
            } else if ("--produto-test".equals(arg)) {
                produtoTest = true;
                forceMigrate = true;
            } else if ("--estoque-test".equals(arg)) {
                estoqueTest = true;
                forceMigrate = true;
            } else if ("--venda-test".equals(arg)) {
                vendaTest = true;
                forceMigrate = true;
            } else if ("--pagamento-test".equals(arg)) {
                pagamentoTest = true;
                forceMigrate = true;
            } else if ("--fiscal-test".equals(arg)) {
                fiscalTest = true;
                forceMigrate = true;
            } else if ("--etiqueta-test".equals(arg)) {
                etiquetaTest = true;
                forceMigrate = true;
                System.setProperty("sistema.print.enabled", "false");
            } else if ("--dashboard-test".equals(arg)) {
                dashboardTest = true;
                forceMigrate = true;
            } else if ("--backup-test".equals(arg)) {
                backupTest = true;
                forceMigrate = true;
            } else if ("--seed-demo".equals(arg)) {
                seedDemo = true;
                forceMigrate = true;
                // Popular o banco não pode abrir diálogo de impressão de etiqueta.
                System.setProperty("sistema.print.enabled", "false");
            } else if ("--gui".equals(arg)) {
                gui = true;
            }
        }

        if (gui && (authTest || produtoTest || estoqueTest || vendaTest || pagamentoTest || fiscalTest
                || etiquetaTest || dashboardTest || backupTest)) {
            System.err.println("Cannot use --gui with CLI test flags; running CLI test only.");
            gui = false;
        }
        if (backupTest) {
            authTest = false;
            produtoTest = false;
            estoqueTest = false;
            vendaTest = false;
            pagamentoTest = false;
            fiscalTest = false;
            etiquetaTest = false;
            dashboardTest = false;
        } else if (dashboardTest) {
            authTest = false;
            produtoTest = false;
            estoqueTest = false;
            vendaTest = false;
            pagamentoTest = false;
            fiscalTest = false;
            etiquetaTest = false;
        } else if (etiquetaTest) {
            authTest = false;
            produtoTest = false;
            estoqueTest = false;
            vendaTest = false;
            pagamentoTest = false;
            fiscalTest = false;
        } else if (fiscalTest) {
            authTest = false;
            produtoTest = false;
            estoqueTest = false;
            vendaTest = false;
            pagamentoTest = false;
        } else if (pagamentoTest) {
            authTest = false;
            produtoTest = false;
            estoqueTest = false;
            vendaTest = false;
        } else if (vendaTest) {
            authTest = false;
            produtoTest = false;
            estoqueTest = false;
        } else if (estoqueTest) {
            authTest = false;
            produtoTest = false;
        } else if (produtoTest) {
            authTest = false;
        }

        if (gui) {
            log.info("Launch UI: mvn javafx:run or java -jar ... --gui");
            String[] fxArgs = java.util.Arrays.stream(args)
                    .filter(a -> !"--gui".equals(a))
                    .toArray(String[]::new);
            javafx.application.Application.launch(
                    br.sistema.presentation.app.SistemaApp.class, fxArgs);
            return;
        }

        AppContext context = AppContext.create(forceMigrate);
        runtimeContext = context;
        Runtime.getRuntime().addShutdownHook(new Thread(context::shutdown, "sistema-shutdown"));

        var config = context.getConfig();
        log.info("Starting {} (environment={})", config.appName(), config.environment());
        log.info("Connection pool: SistemaPool");

        if (checkOnly) {
            log.info("Flyway: skipped (check-only)");
            log.info("EMF: not initialized (check-only)");
        } else {
            if (config.migrateOnStartup() || forceMigrate) {
                log.info("Flyway: migrate requested (startup or --migrate)");
            } else {
                log.info("Flyway: skipped (app.db.migrateOnStartup=false)");
            }
            try {
                var emf = context.entityManagerFactoryProvider().getEntityManagerFactory();
                log.info("EMF: initialized (open={})", emf.isOpen());
            } catch (RuntimeException e) {
                log.warn("EMF: not initialized — {}", e.getMessage());
                if (forceMigrate || authTest || produtoTest || estoqueTest || vendaTest || pagamentoTest
                        || fiscalTest || etiquetaTest || dashboardTest || backupTest) {
                    context.shutdown();
                    System.exit(1);
                }
            }
        }

        ConnectionHealthCheck.HealthResult health = context.getHealthCheck().check();
        if (health.ok()) {
            log.info("Database health: OK ({} ms)", health.latencyMs());
        } else {
            log.warn("Database health: {} ({} ms)", health.message(), health.latencyMs());
            if (authTest || produtoTest || estoqueTest || vendaTest || pagamentoTest || fiscalTest
                    || etiquetaTest || dashboardTest || backupTest) {
                System.err.println("Database unavailable — apply migrations (java -jar ... --migrate) before CLI tests");
                context.shutdown();
                System.exit(1);
            }
        }

        if (authTest) {
            runAuthTest(context);
            context.shutdown();
            System.exit(0);
        }

        if (produtoTest) {
            runProdutoTest(context);
            context.shutdown();
            System.exit(0);
        }

        if (estoqueTest) {
            runEstoqueTest(context);
            context.shutdown();
            System.exit(0);
        }

        if (vendaTest) {
            runVendaTest(context);
            context.shutdown();
            System.exit(0);
        }

        if (pagamentoTest) {
            runPagamentoTest(context);
            context.shutdown();
            System.exit(0);
        }

        if (fiscalTest) {
            runFiscalTest(context);
            context.shutdown();
            System.exit(0);
        }

        if (etiquetaTest) {
            runEtiquetaTest(context);
            context.shutdown();
            System.exit(0);
        }

        if (dashboardTest) {
            runDashboardTest(context);
            context.shutdown();
            System.exit(0);
        }

        if (backupTest) {
            runBackupTest(context);
            context.shutdown();
            System.exit(0);
        }

        if (seedDemo) {
            runSeedDemo(context);
            context.shutdown();
            System.exit(0);
        }

        if (!checkOnly && context.getConfig().backupEnabled()) {
            context.startBackupScheduler();
        }

        if (checkOnly) {
            context.shutdown();
            System.exit(0);
        }

        System.out.println("Persistence layer ready — mvn javafx:run or --gui; CLI tests: --backup-test, --dashboard-test");
        context.shutdown();
        System.exit(0);
    }

    private static void installUncaughtExceptionHandler() {
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            log.error("Exceção não tratada em {}: {}", thread.getName(), throwable.toString(), throwable);
            throwable.printStackTrace(System.err);
            AppContext ctx = runtimeContext;
            if (ctx != null) {
                try {
                    String msg = thread.getName() + ": " + throwable.getMessage();
                    ctx.auditoriaService().registrarErroSistema(msg);
                } catch (RuntimeException auditFail) {
                    log.warn("Falha ao registrar erro de sistema na auditoria: {}", auditFail.getMessage());
                }
            }
        });
    }

    private static void runBackupTest(AppContext context) {
        String login = context.getAuthConfig().seedLogin();
        try {
            SessionContext session = context.authenticationService().login(login, SEED_PASSWORD.clone());
            System.out.println("Backup test: logged in as " + session.nome());
            BackupService.ResultadoBackup resultado = context.backupService().executarBackupManual(session);
            System.out.println("backup-test OK — arquivo=" + resultado.arquivo());
            context.authenticationService().logout();
        } catch (RuntimeException e) {
            System.err.println("Backup test failed: " + e.getMessage());
            System.err.println("Ensure the data/ folder is writable and migrations were applied (--migrate).");
            throw e;
        }
    }

    private static void runAuthTest(AppContext context) {
        String login = context.getAuthConfig().seedLogin();
        try {
            SessionContext session = context.authenticationService().login(login, SEED_PASSWORD.clone());
            System.out.println("Auth test: logged in as " + session.nome() + " (" + session.papel() + ")");
            context.authorizationService().require(Permissao.VER_RELATORIO_FINANCEIRO);
            System.out.println("Auth test: permission VER_RELATORIO_FINANCEIRO OK");
            context.authenticationService().logout();
            System.out.println("Auth test: logout OK");
        } catch (RuntimeException e) {
            System.err.println("Auth test failed: " + e.getMessage());
            System.err.println("Ensure the SQLite database exists and the V2 seed migration was applied.");
            System.err.println("Dev seed login: " + login + " (password documented in V2 migration comment)");
            throw e;
        }
    }

    private static void runProdutoTest(AppContext context) {
        String login = context.getAuthConfig().seedLogin();
        String codigo = "TEST-" + System.nanoTime();
        try {
            SessionContext session = context.authenticationService().login(login, SEED_PASSWORD.clone());
            System.out.println("Produto test: logged in as " + session.nome());
            ProdutoService.ProdutoCadastro cadastro = new ProdutoService.ProdutoCadastro(
                    "Produto CLI Test",
                    codigo,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    3,
                    BigDecimal.ZERO,
                    new BigDecimal("19.90"),
                    Optional.empty(),
                    Optional.empty(),
                    StatusProduto.ATIVO,
                    Optional.empty(),
                    Optional.empty()
            );
            Produto created = context.produtoService().criar(cadastro);
            System.out.println("Produto test: criado id=" + created.id() + " codigo=" + created.codigo());
            List<Produto> found = context.produtoService().listar(codigo);
            if (found.stream().noneMatch(p -> codigo.equals(p.codigo()))) {
                throw new IllegalStateException("Produto test: pesquisa não encontrou " + codigo);
            }
            System.out.println("Produto test: pesquisa OK");
            context.produtoService().inativar(created.id());
            System.out.println("Produto test: inativado OK");
            context.authenticationService().logout();
            System.out.println("Produto test: logout OK");
        } catch (RuntimeException e) {
            System.err.println("Produto test failed: " + e.getMessage());
            System.err.println("Ensure migrations were applied (java -jar ... --migrate)");
            throw e;
        }
    }

    private static void runEstoqueTest(AppContext context) {
        String login = context.getAuthConfig().seedLogin();
        String codigo = "EST-" + System.nanoTime();
        try {
            SessionContext session = context.authenticationService().login(login, SEED_PASSWORD.clone());
            System.out.println("Estoque test: logged in as " + session.nome());
            ProdutoService.ProdutoCadastro cadastro = new ProdutoService.ProdutoCadastro(
                    "Produto Estoque CLI",
                    codigo,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    5,
                    BigDecimal.ZERO,
                    new BigDecimal("15.00"),
                    Optional.empty(),
                    Optional.empty(),
                    StatusProduto.ATIVO,
                    Optional.empty(),
                    Optional.empty()
            );
            Produto created = context.produtoService().criar(cadastro);
            EstoqueService estoqueService = context.estoqueService();
            EstoqueResumo aposEntrada = estoqueService.registrarEntrada(created.id(), 3, "teste entrada");
            if (aposEntrada.quantidade() != 8) {
                throw new IllegalStateException("Estoque test: esperado 8 após entrada, obtido " + aposEntrada.quantidade());
            }
            System.out.println("Estoque test: entrada OK (qty=8)");
            EstoqueResumo aposSaida = estoqueService.registrarSaidaManual(created.id(), 2, "teste saída");
            if (aposSaida.quantidade() != 6) {
                throw new IllegalStateException("Estoque test: esperado 6 após saída, obtido " + aposSaida.quantidade());
            }
            System.out.println("Estoque test: saída OK (qty=6)");
            List<Movimentacao> historico = estoqueService.historico(created.id(), 10);
            if (historico.size() < 2) {
                throw new IllegalStateException("Estoque test: histórico insuficiente");
            }
            System.out.println("Estoque test: histórico OK (" + historico.size() + " movimentos)");
            context.authenticationService().logout();
            System.out.println("Estoque test: logout OK");
        } catch (RuntimeException e) {
            System.err.println("Estoque test failed: " + e.getMessage());
            System.err.println("Ensure migrations were applied (java -jar ... --migrate)");
            throw e;
        }
    }

    private static void runPagamentoTest(AppContext context) {
        String login = context.getAuthConfig().seedLogin();
        String codigo = "PAG-" + System.nanoTime();
        String barras = "890" + (System.nanoTime() % 1_000_000_000L);
        try {
            SessionContext session = context.authenticationService().login(login, SEED_PASSWORD.clone());
            System.out.println("Pagamento test: logged in as " + session.nome());
            ProdutoService.ProdutoCadastro cadastro = new ProdutoService.ProdutoCadastro(
                    "Produto Pagamento CLI",
                    codigo,
                    Optional.of(barras),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    5,
                    BigDecimal.ZERO,
                    new BigDecimal("15.00"),
                    Optional.empty(),
                    Optional.empty(),
                    StatusProduto.ATIVO,
                    Optional.empty(),
                    Optional.empty()
            );
            Produto created = context.produtoService().criar(cadastro);
            if (created.quantidade() < 2) {
                context.estoqueService().registrarEntrada(created.id(), 5, "pagamento-test");
            }
            int qtyAntes = context.produtoService().buscarPorId(created.id()).quantidade();
            VendaService vendaService = context.vendaService();
            vendaService.obterOuIniciarVendaAberta();
            Venda venda = vendaService.adicionarPorCodigoBarras(barras);
            if (venda.itens().isEmpty()) {
                throw new IllegalStateException("Pagamento test: carrinho vazio");
            }
            Venda concluida = vendaService.concluirVenda(List.of(
                    new PagamentoLinha(FormaPagamento.PIX, venda.total(), null, 1)));
            if (concluida.status() != StatusVenda.CONCLUIDA) {
                throw new IllegalStateException("Pagamento test: status esperado CONCLUIDA");
            }
            if (vendaService.vendaAbertaAtual().isPresent()) {
                throw new IllegalStateException("Pagamento test: ainda existe venda ABERTA");
            }
            int qtyDepois = context.produtoService().buscarPorId(created.id()).quantidade();
            if (qtyDepois >= qtyAntes) {
                throw new IllegalStateException(
                        "Pagamento test: estoque não diminuiu (antes=" + qtyAntes + ", depois=" + qtyDepois + ")");
            }
            context.authenticationService().logout();
            System.out.println("pagamento-test OK");
        } catch (RuntimeException e) {
            System.err.println("Pagamento test failed: " + e.getMessage());
            System.err.println("Ensure migrations were applied (java -jar ... --migrate)");
            throw e;
        }
    }

    private static void runEtiquetaTest(AppContext context) {
        String login = context.getAuthConfig().seedLogin();
        String codigo = "ETQ-" + System.nanoTime();
        String barras = "790" + (System.nanoTime() % 1_000_000_000L);
        try {
            SessionContext session = context.authenticationService().login(login, SEED_PASSWORD.clone());
            System.out.println("Etiqueta test: logged in as " + session.nome());
            ProdutoService.ProdutoCadastro cadastro = new ProdutoService.ProdutoCadastro(
                    "Produto Etiqueta CLI",
                    codigo,
                    Optional.of(barras),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    3,
                    BigDecimal.ZERO,
                    new BigDecimal("9.90"),
                    Optional.empty(),
                    Optional.empty(),
                    StatusProduto.ATIVO,
                    Optional.empty(),
                    Optional.empty()
            );
            Produto created = context.produtoService().criar(cadastro);
            EtiquetaService etiquetaService = context.etiquetaService();
            Etiqueta etiqueta = etiquetaService.gerarParaProduto(created.id());
            var dados = etiquetaService.prepararImpressao(etiqueta.id(), false);
            if (dados.barcodePng() == null || dados.barcodePng().length < 4) {
                throw new IllegalStateException("Etiqueta test: PNG do código de barras vazio");
            }
            etiquetaService.registrarImpressaoConcluida(etiqueta.id(), false);
            Etiqueta reloaded = context.etiquetaService().listarPorProduto(created.id(), 1).getFirst();
            if (reloaded.impressaEm().isEmpty()) {
                throw new IllegalStateException("Etiqueta test: impressaEm não registrada");
            }
            context.authenticationService().logout();
            System.out.println("etiqueta-test OK — etiqueta " + etiqueta.codigo());
        } catch (RuntimeException e) {
            System.err.println("Etiqueta test failed: " + e.getMessage());
            System.err.println("Ensure migrations were applied (java -jar ... --migrate)");
            throw e;
        }
    }

    /**
     * Popula o banco com um mês de operação fictícia (--seed-demo).
     *
     * <p>Só faz sentido sobre um banco recém-migrado: não limpa nada antes, para
     * não existir aqui um caminho capaz de apagar dados reais por engano. Para
     * recomeçar do zero, apague {@code data/sistema.db*} e rode {@code --migrate}.
     */
    private static void runSeedDemo(AppContext context) {
        String login = context.getAuthConfig().seedLogin();
        try {
            SessionContext session = context.authenticationService().login(login, SEED_PASSWORD.clone());
            System.out.println("Seed demo: logado como " + session.nome());

            long vendasExistentes = context.vendaRepository().proximoNumero() - 1;
            if (vendasExistentes > 0) {
                System.out.println("Seed demo: já existem " + vendasExistentes
                        + " vendas neste banco; populando por cima delas");
            }

            java.time.LocalDate ultimoDia = java.time.LocalDate.now();
            String dataArg = System.getProperty("sistema.seed.ultimoDia");
            if (dataArg != null && !dataArg.isBlank()) {
                ultimoDia = java.time.LocalDate.parse(dataArg.trim());
            }
            int dias = Integer.getInteger("sistema.seed.dias", 30);
            int vendas = Integer.getInteger("sistema.seed.vendas", 200);

            long inicio = System.currentTimeMillis();
            br.sistema.seed.DemoSeeder.Resultado resultado =
                    new br.sistema.seed.DemoSeeder(context, ultimoDia, dias, vendas).executar(session);
            long duracao = System.currentTimeMillis() - inicio;

            System.out.println("Seed demo: período " + ultimoDia.minusDays(dias - 1L) + ".." + ultimoDia);
            System.out.println("Seed demo: " + resultado.produtos() + " produtos, "
                    + resultado.etiquetas() + " etiquetas (" + resultado.etiquetasImpressas() + " impressas)");
            System.out.println("Seed demo: " + resultado.vendas() + " vendas, "
                    + resultado.itens() + " itens, " + resultado.unidades() + " unidades, "
                    + resultado.notas() + " notas fiscais");
            System.out.println("Seed demo: faturamento R$ " + resultado.faturamento());
            context.authenticationService().logout();
            System.out.println("seed-demo OK em " + duracao + " ms");
        } catch (RuntimeException e) {
            System.err.println("Seed demo failed: " + e.getMessage());
            throw e;
        }
    }

    private static void runDashboardTest(AppContext context) {
        String login = context.getAuthConfig().seedLogin();
        try {
            SessionContext session = context.authenticationService().login(login, SEED_PASSWORD.clone());
            System.out.println("Dashboard test: logged in as " + session.nome());
            context.authorizationService().require(Permissao.VER_RELATORIO_FINANCEIRO);
            DashboardService dashboardService = context.dashboardService();
            java.time.LocalDate hoje = java.time.LocalDate.now();

            // Um período de cada granularidade: exercita o agrupamento por hora,
            // por dia e por mês contra o banco real.
            for (PeriodoDashboard periodo : java.util.List.of(
                    PeriodoDashboard.dia(hoje),
                    PeriodoDashboard.de(hoje.minusDays(29), hoje),
                    PeriodoDashboard.de(hoje.withDayOfYear(1), hoje))) {
                VisaoDashboard visao = dashboardService.carregarVisao(periodo, java.util.Set.of());
                if (visao.serie().isEmpty()) {
                    throw new IllegalStateException(
                            "Dashboard test: série vazia para " + periodo.inicio() + ".." + periodo.fim());
                }
                System.out.println("Dashboard test: " + periodo.inicio() + ".." + periodo.fim()
                        + " vendas=" + visao.atual().vendas()
                        + " faturamento=" + visao.atual().faturamento()
                        + " unidades=" + visao.atual().unidades()
                        + " ticket=" + visao.atual().ticketMedio()
                        + " pontos=" + visao.serie().size()
                        + " granularidade=" + visao.granularidade());
            }

            // Cada bloco complementar dispara a sua própria consulta; percorrer
            // todos garante que nenhuma delas está com JPQL inválido.
            PeriodoDashboard mes = PeriodoDashboard.de(hoje.minusDays(29), hoje);
            for (BlocoDashboard bloco : BlocoDashboard.values()) {
                VisaoDashboard visao = dashboardService.carregarVisao(mes, java.util.Set.of(bloco));
                System.out.println("Dashboard test: bloco " + bloco + " OK ("
                        + switch (bloco) {
                            case TOP_PRODUTOS -> visao.topProdutosPorQuantidade().size() + " por qtd, "
                                    + visao.topProdutosPorValor().size() + " por valor";
                            case ULTIMAS_VENDAS -> visao.ultimasVendas().size() + " vendas";
                            case FORMAS_PAGAMENTO -> visao.formasPagamento().size() + " formas";
                            case CATEGORIAS -> visao.categorias().size() + " categorias";
                            case HORARIOS_PICO -> visao.horarios().size() + " horários";
                            case ESTOQUE_BAIXO -> visao.estoqueBaixo().size() + " alertas";
                        } + ")");
            }
            RelatorioService relatorioService = context.relatorioService();
            byte[] pdfEstoque = relatorioService.gerarRelatorioEstoque();
            if (pdfEstoque == null || pdfEstoque.length < 100) {
                throw new IllegalStateException("Dashboard test: PDF estoque inválido (bytes=" +
                        (pdfEstoque == null ? 0 : pdfEstoque.length) + ")");
            }
            new br.sistema.reports.JasperRelatorioExportAdapter(
                    context.getDataSourceProvider().getDataSource())
                    .compileReport(br.sistema.application.port.reports.TipoRelatorio.VENDAS_PERIODO);
            context.authenticationService().logout();
            System.out.println("dashboard-test OK — visão do período + PDF estoque");
        } catch (RuntimeException e) {
            System.err.println("Dashboard test failed: " + e.getMessage());
            System.err.println("Ensure migrations were applied (java -jar ... --migrate)");
            throw e;
        }
    }

    private static void runFiscalTest(AppContext context) {
        String login = context.getAuthConfig().seedLogin();
        String codigo = "FIS-" + System.nanoTime();
        String barras = "891" + (System.nanoTime() % 1_000_000_000L);
        try {
            SessionContext session = context.authenticationService().login(login, SEED_PASSWORD.clone());
            System.out.println("Fiscal test: logged in as " + session.nome());
            ProdutoService.ProdutoCadastro cadastro = new ProdutoService.ProdutoCadastro(
                    "Produto Fiscal CLI",
                    codigo,
                    Optional.of(barras),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    5,
                    BigDecimal.ZERO,
                    new BigDecimal("18.00"),
                    Optional.empty(),
                    Optional.empty(),
                    StatusProduto.ATIVO,
                    Optional.empty(),
                    Optional.empty()
            );
            Produto created = context.produtoService().criar(cadastro);
            if (created.quantidade() < 2) {
                context.estoqueService().registrarEntrada(created.id(), 5, "fiscal-test");
            }
            VendaService vendaService = context.vendaService();
            vendaService.obterOuIniciarVendaAberta();
            Venda venda = vendaService.adicionarPorCodigoBarras(barras);
            Venda concluida = vendaService.concluirVenda(List.of(
                    new PagamentoLinha(FormaPagamento.PIX, venda.total(), null, 1)));
            NotaFiscalService notaFiscalService = context.notaFiscalService();
            Optional<NotaFiscal> nota = notaFiscalService.obterPorVenda(concluida.id());
            if (nota.isEmpty() || nota.get().status() != StatusNotaFiscal.EMITIDA) {
                throw new IllegalStateException(
                        "Fiscal test: nota não emitida (status="
                                + nota.map(n -> n.status().name()).orElse("ausente") + ")");
            }
            System.out.println("fiscal-test OK — nota " + nota.get().numero()
                    + " chave=" + nota.get().chaveAcesso().orElse("?"));
            context.authenticationService().logout();
        } catch (RuntimeException e) {
            System.err.println("Fiscal test failed: " + e.getMessage());
            System.err.println("Ensure migrations were applied (java -jar ... --migrate)");
            throw e;
        }
    }

    private static void runVendaTest(AppContext context) {
        String login = context.getAuthConfig().seedLogin();
        String codigo = "VND-" + System.nanoTime();
        String barras = "789" + (System.nanoTime() % 1_000_000_000L);
        try {
            SessionContext session = context.authenticationService().login(login, SEED_PASSWORD.clone());
            System.out.println("Venda test: logged in as " + session.nome());
            ProdutoService.ProdutoCadastro cadastro = new ProdutoService.ProdutoCadastro(
                    "Produto Venda CLI",
                    codigo,
                    Optional.of(barras),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    5,
                    BigDecimal.ZERO,
                    new BigDecimal("12.50"),
                    Optional.empty(),
                    Optional.empty(),
                    StatusProduto.ATIVO,
                    Optional.empty(),
                    Optional.empty()
            );
            Produto created = context.produtoService().criar(cadastro);
            if (created.quantidade() <= 0) {
                context.estoqueService().registrarEntrada(created.id(), 5, "venda-test");
            }
            VendaService vendaService = context.vendaService();
            Venda venda = vendaService.obterOuIniciarVendaAberta();
            venda = vendaService.adicionarPorCodigoBarras(barras);
            if (venda.itens().isEmpty() || venda.total().signum() <= 0) {
                throw new IllegalStateException("Venda test: carrinho vazio ou total inválido");
            }
            System.out.println("Venda test: item adicionado total=" + venda.total());
            BigDecimal desconto = new BigDecimal("1.00");
            venda = vendaService.aplicarDescontoVenda(desconto);
            if (venda.total().compareTo(venda.subtotal().subtract(desconto)) > 0) {
                throw new IllegalStateException("Venda test: desconto não aplicado");
            }
            System.out.println("Venda test: desconto OK total=" + venda.total());
            vendaService.cancelarVendaAtual();
            System.out.println("Venda test: cancelada OK");
            context.authenticationService().logout();
            System.out.println("venda-test OK");
        } catch (RuntimeException e) {
            System.err.println("Venda test failed: " + e.getMessage());
            System.err.println("Ensure migrations were applied (java -jar ... --migrate)");
            throw e;
        }
    }
}
