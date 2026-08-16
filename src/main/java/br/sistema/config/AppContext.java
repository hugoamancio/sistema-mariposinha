package br.sistema.config;

import br.sistema.application.auth.AuthenticationService;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.application.port.persistence.UsuarioRepository;
import br.sistema.application.port.persistence.VendaRepository;
import br.sistema.application.service.AuditoriaConsultaService;
import br.sistema.application.service.AuditoriaService;
import br.sistema.application.service.BackupService;
import br.sistema.application.service.DevolucaoService;
import br.sistema.application.service.EmitenteService;
import br.sistema.application.service.EstoqueService;
import br.sistema.application.service.ProdutoService;
import br.sistema.application.service.UsuarioService;
import br.sistema.application.port.impressao.EtiquetaImpressaoPort;
import br.sistema.application.service.DashboardService;
import br.sistema.application.service.EtiquetaService;
import br.sistema.application.service.NotaFiscalService;
import br.sistema.application.service.RelatorioService;
import br.sistema.application.service.VendaService;
import br.sistema.infrastructure.persistence.ConnectionHealthCheck;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.port.DataSourceProvider;

/**
 * Thin facade for presentation and bootstrap entry points.
 */
public final class AppContext {

    private final ServiceRegistry registry;

    private AppContext(ServiceRegistry registry) {
        this.registry = registry;
    }

    public static AppContext create() {
        return create(false);
    }

    public static AppContext create(boolean forceMigrate) {
        return new AppContext(ServiceRegistry.create(forceMigrate));
    }

    public AppConfig getConfig() {
        return registry.getConfig();
    }

    public AuthConfig getAuthConfig() {
        return registry.getAuthConfig();
    }

    public DataSourceProvider getDataSourceProvider() {
        return registry.getDataSourceProvider();
    }

    public ConnectionHealthCheck getHealthCheck() {
        return registry.getHealthCheck();
    }

    public EntityManagerFactoryProvider entityManagerFactoryProvider() {
        return registry.getEntityManagerFactoryProvider();
    }

    public JpaUnitOfWork unitOfWork() {
        return registry.getUnitOfWork();
    }

    public ProdutoRepository produtoRepository() {
        return registry.getProdutoRepository();
    }

    public UsuarioRepository usuarioRepository() {
        return registry.getUsuarioRepository();
    }

    public VendaRepository vendaRepository() {
        return registry.getVendaRepository();
    }

    public br.sistema.application.port.persistence.ConcluirVendaPort concluirVendaPort() {
        return registry.getConcluirVendaPort();
    }

    public br.sistema.application.port.persistence.EtiquetaRepository etiquetaRepository() {
        return registry.getEtiquetaRepository();
    }

    public br.sistema.application.port.persistence.NotaFiscalRepository notaFiscalRepository() {
        return registry.getNotaFiscalRepository();
    }

    public br.sistema.application.port.persistence.AuditoriaRepository auditoriaRepository() {
        return registry.getAuditoriaRepository();
    }

    public SessionManager sessionManager() {
        return registry.getSessionManager();
    }

    public AuthenticationService authenticationService() {
        return registry.getAuthenticationService();
    }

    public AuthorizationService authorizationService() {
        return registry.getAuthorizationService();
    }

    public UsuarioService usuarioService() {
        return registry.getUsuarioService();
    }

    public ProdutoService produtoService() {
        return registry.getProdutoService();
    }

    public EstoqueService estoqueService() {
        return registry.getEstoqueService();
    }

    public VendaService vendaService() {
        return registry.getVendaService();
    }

    public NotaFiscalService notaFiscalService() {
        return registry.getNotaFiscalService();
    }

    public EmitenteService emitenteService() {
        return registry.getEmitenteService();
    }

    public DevolucaoService devolucaoService() {
        return registry.getDevolucaoService();
    }

    public EtiquetaService etiquetaService() {
        return registry.getEtiquetaService();
    }

    public EtiquetaImpressaoPort etiquetaImpressaoPort() {
        return registry.getEtiquetaImpressaoPort();
    }

    public DashboardService dashboardService() {
        return registry.getDashboardService();
    }

    public RelatorioService relatorioService() {
        return registry.getRelatorioService();
    }

    public AuditoriaService auditoriaService() {
        return registry.getAuditoriaService();
    }

    public BackupService backupService() {
        return registry.getBackupService();
    }

    public AuditoriaConsultaService auditoriaConsultaService() {
        return registry.getAuditoriaConsultaService();
    }

    public void startBackupScheduler() {
        registry.startBackupScheduler();
    }

    public void shutdown() {
        registry.shutdown();
    }
}
