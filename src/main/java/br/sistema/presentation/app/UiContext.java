package br.sistema.presentation.app;

import br.sistema.application.auth.AuthenticationService;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.service.DevolucaoService;
import br.sistema.application.service.EmitenteService;
import br.sistema.application.service.EstoqueService;
import br.sistema.application.service.ProdutoService;
import br.sistema.application.port.impressao.EtiquetaImpressaoPort;
import br.sistema.application.service.DashboardService;
import br.sistema.application.service.EtiquetaService;
import br.sistema.application.service.NotaFiscalService;
import br.sistema.application.service.RelatorioService;
import br.sistema.application.service.AuditoriaConsultaService;
import br.sistema.application.service.BackupService;
import br.sistema.application.service.VendaService;
import br.sistema.config.AppConfig;
import br.sistema.config.AppContext;
import br.sistema.config.AuthConfig;

import java.util.Objects;

/**
 * JavaFX-facing facade for {@link AppContext} (composition root stays in config).
 */
public final class UiContext {

    private static volatile UiContext instance;

    private final AppContext appContext;

    private UiContext(AppContext appContext) {
        this.appContext = Objects.requireNonNull(appContext, "appContext");
    }

    public static UiContext init(AppContext ctx) {
        Objects.requireNonNull(ctx, "ctx");
        if (instance != null) {
            throw new IllegalStateException("UiContext already initialized");
        }
        instance = new UiContext(ctx);
        return instance;
    }

    public static UiContext get() {
        UiContext ctx = instance;
        return Objects.requireNonNull(ctx, "UiContext not initialized");
    }

    public static void clear() {
        instance = null;
    }

    public AuthenticationService authenticationService() {
        return appContext.authenticationService();
    }

    public AuthorizationService authorizationService() {
        return appContext.authorizationService();
    }

    public SessionManager sessionManager() {
        return appContext.sessionManager();
    }

    public AuthConfig getAuthConfig() {
        return appContext.getAuthConfig();
    }

    public AppConfig getConfig() {
        return appContext.getConfig();
    }

    public String appName() {
        return appContext.getConfig().appName();
    }

    public String appVersion() {
        return appContext.getConfig().appVersion();
    }

    public int dashboardRefreshSeconds() {
        return appContext.getConfig().dashboardRefreshSeconds();
    }

    public long vendaNumero(long vendaId) {
        return appContext.vendaRepository()
                .findById(vendaId)
                .map(v -> v.numero())
                .orElse(0L);
    }

    /** Busca a venda (com itens) por id — usado para gerar documentos (ex.: PDF da nota). */
    public java.util.Optional<br.sistema.domain.model.venda.Venda> buscarVenda(long vendaId) {
        return appContext.vendaRepository().findById(vendaId);
    }

    public AppContext appContext() {
        return appContext;
    }

    public ProdutoService produtoService() {
        return appContext.produtoService();
    }

    public EstoqueService estoqueService() {
        return appContext.estoqueService();
    }

    public VendaService vendaService() {
        return appContext.vendaService();
    }

    public NotaFiscalService notaFiscalService() {
        return appContext.notaFiscalService();
    }

    public EmitenteService emitenteService() {
        return appContext.emitenteService();
    }

    public DevolucaoService devolucaoService() {
        return appContext.devolucaoService();
    }

    public EtiquetaService etiquetaService() {
        return appContext.etiquetaService();
    }

    public EtiquetaImpressaoPort etiquetaImpressaoPort() {
        return appContext.etiquetaImpressaoPort();
    }

    public DashboardService dashboardService() {
        return appContext.dashboardService();
    }

    public RelatorioService relatorioService() {
        return appContext.relatorioService();
    }

    public BackupService backupService() {
        return appContext.backupService();
    }

    public AuditoriaConsultaService auditoriaConsultaService() {
        return appContext.auditoriaConsultaService();
    }
}
