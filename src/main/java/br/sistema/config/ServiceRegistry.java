package br.sistema.config;

import br.sistema.application.auth.AuthenticationService;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.persistence.AuditoriaRepository;
import br.sistema.application.port.persistence.CmvRepository;
import br.sistema.application.port.persistence.ConfiguracaoRepository;
import br.sistema.application.port.persistence.DevolucaoRepository;
import br.sistema.application.port.persistence.EstoqueRepository;
import br.sistema.application.port.persistence.MovimentacaoRepository;
import br.sistema.application.port.persistence.ConcluirVendaPort;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.application.port.persistence.UsuarioRepository;
import br.sistema.application.port.fiscal.FiscalEmissorPort;
import br.sistema.application.port.fiscal.NotaFiscalImpressaoPort;
import br.sistema.application.port.impressao.CodigoBarrasPort;
import br.sistema.application.port.impressao.EtiquetaImpressaoPort;
import br.sistema.application.port.persistence.DashboardRepository;
import br.sistema.application.port.persistence.EtiquetaRepository;
import br.sistema.application.port.persistence.NotaFiscalRepository;
import br.sistema.application.port.persistence.VendaRepository;
import br.sistema.application.port.reports.ExportacaoDadosPort;
import br.sistema.application.port.reports.RelatorioExportPort;
import br.sistema.application.port.security.PasswordHasher;
import br.sistema.application.port.backup.BackupExternoPort;
import br.sistema.application.port.backup.LocalBackupPort;
import br.sistema.application.service.AuditoriaConsultaService;
import br.sistema.application.service.AuditoriaService;
import br.sistema.application.service.BackupService;
import br.sistema.application.service.DevolucaoService;
import br.sistema.application.service.EmitenteService;
import br.sistema.application.service.EstoqueService;
import br.sistema.application.service.DashboardService;
import br.sistema.application.service.EtiquetaService;
import br.sistema.application.service.NotaFiscalService;
import br.sistema.application.service.RelatorioService;
import br.sistema.application.service.ProdutoService;
import br.sistema.application.service.UsuarioService;
import br.sistema.application.service.VendaService;
import br.sistema.infrastructure.backup.BackupScheduler;
import br.sistema.infrastructure.backup.LoggingBackupExternoAdapter;
import br.sistema.infrastructure.backup.NoOpBackupExternoAdapter;
import br.sistema.infrastructure.backup.SqliteBackupAdapter;
import br.sistema.infrastructure.fiscal.LoggingNotaFiscalImpressaoAdapter;
import br.sistema.infrastructure.fiscal.StubFiscalEmissorAdapter;
import br.sistema.infrastructure.impressao.JavaFxEtiquetaImpressaoAdapter;
import br.sistema.infrastructure.impressao.JavaFxNotaFiscalImpressaoAdapter;
import br.sistema.infrastructure.impressao.LoggingEtiquetaImpressaoAdapter;
import br.sistema.infrastructure.impressao.ZxingCodigoBarrasAdapter;
import br.sistema.infrastructure.persistence.ConnectionHealthCheck;
import br.sistema.infrastructure.persistence.HikariDataSourceProvider;
import br.sistema.infrastructure.persistence.flyway.FlywayMigrator;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaProperties;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.repository.JpaAuditoriaRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaConcluirVendaRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaCmvRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaConfiguracaoRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaDevolucaoRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaEstoqueRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaMovimentacaoRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaProdutoRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaUsuarioRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaDashboardRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaEtiquetaRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaNotaFiscalRepository;
import br.sistema.infrastructure.persistence.jpa.repository.JpaVendaRepository;
import br.sistema.reports.JasperRelatorioExportAdapter;
import br.sistema.reports.XlsxExportacaoDadosAdapter;
import br.sistema.infrastructure.persistence.port.DataSourceProvider;
import br.sistema.security.crypto.BcryptPasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Composition root: wires configuration, connection pool, persistence, and infrastructure services.
 */
public final class ServiceRegistry {

    private static final Logger log = LoggerFactory.getLogger(ServiceRegistry.class);

    private final AppConfig config;
    private final AuthConfig authConfig;
    private final DataSourceProvider dataSourceProvider;
    private final ConnectionHealthCheck healthCheck;
    private final EntityManagerFactoryProvider entityManagerFactoryProvider;
    private final JpaUnitOfWork unitOfWork;
    private final ProdutoRepository produtoRepository;
    private final EstoqueRepository estoqueRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final VendaRepository vendaRepository;
    private final ConcluirVendaPort concluirVendaPort;
    private final PasswordHasher passwordHasher;
    private final SessionManager sessionManager;
    private final AuditoriaService auditoriaService;
    private final AuthenticationService authenticationService;
    private final AuthorizationService authorizationService;
    private final UsuarioService usuarioService;
    private final EstoqueService estoqueService;
    private final ProdutoService produtoService;
    private final VendaService vendaService;
    private final NotaFiscalService notaFiscalService;
    private final EmitenteService emitenteService;
    private final DevolucaoService devolucaoService;
    private final EtiquetaService etiquetaService;
    private final EtiquetaImpressaoPort etiquetaImpressaoPort;
    private final DashboardRepository dashboardRepository;
    private final DashboardService dashboardService;
    private final RelatorioExportPort relatorioExportPort;
    private final RelatorioService relatorioService;
    private final BackupService backupService;
    private final AuditoriaConsultaService auditoriaConsultaService;
    private final BackupScheduler backupScheduler;
    private final EtiquetaRepository etiquetaRepository;
    private final NotaFiscalRepository notaFiscalRepository;
    private final AuditoriaRepository auditoriaRepository;

    private ServiceRegistry(
            AppConfig config,
            AuthConfig authConfig,
            DataSourceProvider dataSourceProvider,
            ConnectionHealthCheck healthCheck,
            EntityManagerFactoryProvider entityManagerFactoryProvider,
            JpaUnitOfWork unitOfWork,
            ProdutoRepository produtoRepository,
            EstoqueRepository estoqueRepository,
            MovimentacaoRepository movimentacaoRepository,
            UsuarioRepository usuarioRepository,
            VendaRepository vendaRepository,
            ConcluirVendaPort concluirVendaPort,
            PasswordHasher passwordHasher,
            SessionManager sessionManager,
            AuditoriaService auditoriaService,
            AuthenticationService authenticationService,
            AuthorizationService authorizationService,
            UsuarioService usuarioService,
            EstoqueService estoqueService,
            ProdutoService produtoService,
            VendaService vendaService,
            NotaFiscalService notaFiscalService,
            EmitenteService emitenteService,
            DevolucaoService devolucaoService,
            EtiquetaService etiquetaService,
            EtiquetaImpressaoPort etiquetaImpressaoPort,
            DashboardRepository dashboardRepository,
            DashboardService dashboardService,
            RelatorioExportPort relatorioExportPort,
            RelatorioService relatorioService,
            BackupService backupService,
            AuditoriaConsultaService auditoriaConsultaService,
            BackupScheduler backupScheduler,
            EtiquetaRepository etiquetaRepository,
            NotaFiscalRepository notaFiscalRepository,
            AuditoriaRepository auditoriaRepository
    ) {
        this.etiquetaRepository = etiquetaRepository;
        this.notaFiscalRepository = notaFiscalRepository;
        this.auditoriaRepository = auditoriaRepository;
        this.config = config;
        this.authConfig = authConfig;
        this.dataSourceProvider = dataSourceProvider;
        this.healthCheck = healthCheck;
        this.entityManagerFactoryProvider = entityManagerFactoryProvider;
        this.unitOfWork = unitOfWork;
        this.produtoRepository = produtoRepository;
        this.estoqueRepository = estoqueRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.vendaRepository = vendaRepository;
        this.concluirVendaPort = concluirVendaPort;
        this.passwordHasher = passwordHasher;
        this.sessionManager = sessionManager;
        this.auditoriaService = auditoriaService;
        this.authenticationService = authenticationService;
        this.authorizationService = authorizationService;
        this.usuarioService = usuarioService;
        this.estoqueService = estoqueService;
        this.produtoService = produtoService;
        this.vendaService = vendaService;
        this.notaFiscalService = notaFiscalService;
        this.emitenteService = emitenteService;
        this.devolucaoService = devolucaoService;
        this.etiquetaService = etiquetaService;
        this.etiquetaImpressaoPort = etiquetaImpressaoPort;
        this.dashboardRepository = dashboardRepository;
        this.dashboardService = dashboardService;
        this.relatorioExportPort = relatorioExportPort;
        this.relatorioService = relatorioService;
        this.backupService = backupService;
        this.auditoriaConsultaService = auditoriaConsultaService;
        this.backupScheduler = backupScheduler;
    }

    public static ServiceRegistry create() {
        return create(false);
    }

    public static ServiceRegistry create(boolean forceMigrate) {
        AppConfig config = ConfigLoader.load();
        AuthConfig authConfig = AuthPropertiesLoader.load();
        DataSourceProvider dataSourceProvider = new HikariDataSourceProvider(config.database());
        ConnectionHealthCheck healthCheck = new ConnectionHealthCheck(dataSourceProvider);

        if (config.migrateOnStartup() || forceMigrate) {
            try {
                new FlywayMigrator(dataSourceProvider.getDataSource()).migrate();
            } catch (RuntimeException e) {
                log.warn("Flyway migration skipped or failed: {}", e.getMessage());
                if (forceMigrate) {
                    throw e;
                }
            }
        }

        JpaProperties jpaProperties = JpaProperties.load();
        EntityManagerFactoryProvider emfProvider = new EntityManagerFactoryProvider(
                dataSourceProvider.getDataSource(),
                jpaProperties
        );
        JpaUnitOfWork unitOfWork = new JpaUnitOfWork(emfProvider);
        ProdutoRepository produtoRepository = new JpaProdutoRepository(emfProvider, unitOfWork);
        JpaMovimentacaoRepository movimentacaoRepository = new JpaMovimentacaoRepository(emfProvider, unitOfWork);
        JpaEstoqueRepository jpaEstoqueRepository = new JpaEstoqueRepository(emfProvider, unitOfWork, movimentacaoRepository);
        EstoqueRepository estoqueRepository = jpaEstoqueRepository;
        UsuarioRepository usuarioRepository = new JpaUsuarioRepository(emfProvider, unitOfWork);
        VendaRepository vendaRepository = new JpaVendaRepository(emfProvider, unitOfWork);
        ConcluirVendaPort concluirVendaPort = new JpaConcluirVendaRepository(
                emfProvider, unitOfWork, movimentacaoRepository, jpaEstoqueRepository);

        PasswordHasher passwordHasher = new BcryptPasswordHasher(authConfig.bcryptCost());
        SessionManager sessionManager = new SessionManager();
        AuditoriaRepository auditoriaRepository = new JpaAuditoriaRepository(emfProvider, unitOfWork);
        AuditoriaService auditoriaService = new AuditoriaService(auditoriaRepository);
        AuthorizationService authorizationService = new AuthorizationService(sessionManager);
        AuthenticationService authenticationService = new AuthenticationService(
                usuarioRepository,
                passwordHasher,
                sessionManager,
                auditoriaService,
                authConfig.maxTentativas(),
                authConfig.bloqueioMinutos()
        );
        UsuarioService usuarioService = new UsuarioService(
                usuarioRepository,
                passwordHasher,
                authorizationService,
                sessionManager
        );
        EstoqueService estoqueService = new EstoqueService(
                estoqueRepository,
                movimentacaoRepository,
                produtoRepository,
                authorizationService,
                sessionManager,
                auditoriaService
        );
        ProdutoService produtoService = new ProdutoService(
                produtoRepository,
                authorizationService,
                auditoriaService,
                sessionManager
        );
        produtoService.setEstoqueService(estoqueService);
        EtiquetaRepository etiquetaRepository = new JpaEtiquetaRepository(emfProvider, unitOfWork);
        CodigoBarrasPort codigoBarrasPort = new ZxingCodigoBarrasAdapter();
        EtiquetaImpressaoPort etiquetaImpressaoPort = config.printEnabled()
                ? new JavaFxEtiquetaImpressaoAdapter(config.printLabelWidthMm(), config.printShowDialog())
                : new LoggingEtiquetaImpressaoAdapter();
        EtiquetaService etiquetaService = new EtiquetaService(
                etiquetaRepository,
                produtoRepository,
                codigoBarrasPort,
                authorizationService,
                sessionManager,
                auditoriaService
        );
        NotaFiscalRepository notaFiscalRepository = new JpaNotaFiscalRepository(emfProvider, unitOfWork);
        ConfiguracaoRepository configuracaoRepository = new JpaConfiguracaoRepository(emfProvider, unitOfWork);
        EmitenteService emitenteService = new EmitenteService(
                configuracaoRepository,
                authorizationService,
                sessionManager,
                auditoriaService
        );
        // Ponto único de troca de provedor fiscal. Quando o adaptador da API
        // real existir, é aqui — e só aqui — que ele entra, selecionado por
        // configuração, no mesmo padrão já usado para impressão e backup.
        FiscalEmissorPort fiscalEmissorPort = new StubFiscalEmissorAdapter();
        NotaFiscalImpressaoPort notaFiscalImpressaoPort = config.printEnabled()
                ? new JavaFxNotaFiscalImpressaoAdapter(config.printLabelWidthMm(), config.printShowDialog())
                : new LoggingNotaFiscalImpressaoAdapter();
        NotaFiscalService notaFiscalService = new NotaFiscalService(
                notaFiscalRepository,
                vendaRepository,
                produtoRepository,
                fiscalEmissorPort,
                notaFiscalImpressaoPort,
                authorizationService,
                sessionManager,
                auditoriaService
        );
        notaFiscalService.setEmitenteService(emitenteService);
        VendaService vendaService = new VendaService(
                vendaRepository,
                produtoRepository,
                etiquetaRepository,
                concluirVendaPort,
                authorizationService,
                sessionManager,
                auditoriaService,
                notaFiscalService
        );
        DevolucaoRepository devolucaoRepository = new JpaDevolucaoRepository(
                emfProvider, unitOfWork, movimentacaoRepository, jpaEstoqueRepository);
        DevolucaoService devolucaoService = new DevolucaoService(
                devolucaoRepository,
                vendaRepository,
                produtoRepository,
                authorizationService,
                sessionManager,
                auditoriaService
        );
        // Troca com produto novo gera venda nova pelo mesmo caminho do PDV.
        devolucaoService.setConcluirVendaPort(concluirVendaPort);
        devolucaoService.setNotaFiscalService(notaFiscalService);
        CmvRepository cmvRepository = new JpaCmvRepository(emfProvider);
        DashboardRepository dashboardRepository = new JpaDashboardRepository(emfProvider);
        DashboardService dashboardService = new DashboardService(
                dashboardRepository,
                estoqueRepository,
                authorizationService
        );
        dashboardService.setDevolucaoRepository(devolucaoRepository);
        dashboardService.setCmvRepository(cmvRepository);
        RelatorioExportPort relatorioExportPort = new JasperRelatorioExportAdapter(
                dataSourceProvider.getDataSource());
        ExportacaoDadosPort exportacaoDadosPort = new XlsxExportacaoDadosAdapter(
                dataSourceProvider.getDataSource());
        RelatorioService relatorioService = new RelatorioService(
                relatorioExportPort,
                authorizationService,
                sessionManager,
                auditoriaService
        );
        relatorioService.setExportacaoDadosPort(exportacaoDadosPort);

        LocalBackupPort localBackupPort = new SqliteBackupAdapter();
        BackupExternoPort backupExternoPort = "logging".equalsIgnoreCase(config.backupExternoMode())
                ? new LoggingBackupExternoAdapter()
                : new NoOpBackupExternoAdapter();
        BackupService backupService = new BackupService(
                localBackupPort,
                backupExternoPort,
                config.database(),
                config,
                auditoriaService,
                authorizationService
        );
        AuditoriaConsultaService auditoriaConsultaService = new AuditoriaConsultaService(
                auditoriaRepository,
                authorizationService
        );
        BackupScheduler backupScheduler = new BackupScheduler(
                backupService,
                config.backupEnabled(),
                config.backupHour()
        );

        return new ServiceRegistry(
                config,
                authConfig,
                dataSourceProvider,
                healthCheck,
                emfProvider,
                unitOfWork,
                produtoRepository,
                estoqueRepository,
                movimentacaoRepository,
                usuarioRepository,
                vendaRepository,
                concluirVendaPort,
                passwordHasher,
                sessionManager,
                auditoriaService,
                authenticationService,
                authorizationService,
                usuarioService,
                estoqueService,
                produtoService,
                vendaService,
                notaFiscalService,
                emitenteService,
                devolucaoService,
                etiquetaService,
                etiquetaImpressaoPort,
                dashboardRepository,
                dashboardService,
                relatorioExportPort,
                relatorioService,
                backupService,
                auditoriaConsultaService,
                backupScheduler,
                etiquetaRepository,
                notaFiscalRepository,
                auditoriaRepository
        );
    }

    public void startBackupScheduler() {
        backupScheduler.start();
    }

    public AppConfig getConfig() {
        return config;
    }

    public AuthConfig getAuthConfig() {
        return authConfig;
    }

    public DataSourceProvider getDataSourceProvider() {
        return dataSourceProvider;
    }

    public ConnectionHealthCheck getHealthCheck() {
        return healthCheck;
    }

    public EntityManagerFactoryProvider getEntityManagerFactoryProvider() {
        return entityManagerFactoryProvider;
    }

    public JpaUnitOfWork getUnitOfWork() {
        return unitOfWork;
    }

    public ProdutoRepository getProdutoRepository() {
        return produtoRepository;
    }

    public UsuarioRepository getUsuarioRepository() {
        return usuarioRepository;
    }

    public VendaRepository getVendaRepository() {
        return vendaRepository;
    }

    public PasswordHasher getPasswordHasher() {
        return passwordHasher;
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }

    public AuditoriaService getAuditoriaService() {
        return auditoriaService;
    }

    public AuthenticationService getAuthenticationService() {
        return authenticationService;
    }

    public AuthorizationService getAuthorizationService() {
        return authorizationService;
    }

    public UsuarioService getUsuarioService() {
        return usuarioService;
    }

    public EstoqueRepository getEstoqueRepository() {
        return estoqueRepository;
    }

    public EstoqueService getEstoqueService() {
        return estoqueService;
    }

    public ProdutoService getProdutoService() {
        return produtoService;
    }

    public VendaService getVendaService() {
        return vendaService;
    }

    public NotaFiscalService getNotaFiscalService() {
        return notaFiscalService;
    }

    public EmitenteService getEmitenteService() {
        return emitenteService;
    }

    public DevolucaoService getDevolucaoService() {
        return devolucaoService;
    }

    public EtiquetaService getEtiquetaService() {
        return etiquetaService;
    }

    public EtiquetaImpressaoPort getEtiquetaImpressaoPort() {
        return etiquetaImpressaoPort;
    }

    public DashboardRepository getDashboardRepository() {
        return dashboardRepository;
    }

    public DashboardService getDashboardService() {
        return dashboardService;
    }

    public RelatorioService getRelatorioService() {
        return relatorioService;
    }

    public BackupService getBackupService() {
        return backupService;
    }

    public AuditoriaConsultaService getAuditoriaConsultaService() {
        return auditoriaConsultaService;
    }

    public ConcluirVendaPort getConcluirVendaPort() {
        return concluirVendaPort;
    }

    public EtiquetaRepository getEtiquetaRepository() {
        return etiquetaRepository;
    }

    public NotaFiscalRepository getNotaFiscalRepository() {
        return notaFiscalRepository;
    }

    public AuditoriaRepository getAuditoriaRepository() {
        return auditoriaRepository;
    }

    public BackupScheduler getBackupScheduler() {
        return backupScheduler;
    }

    public void shutdown() {
        backupScheduler.shutdown();
        entityManagerFactoryProvider.close();
        dataSourceProvider.shutdown();
    }
}
