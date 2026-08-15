package br.sistema;

import br.sistema.application.service.VendaService;
import br.sistema.application.auth.AuthenticationService;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Smoke test ensuring the Maven build pipeline is wired.
 */
class BuildVerificationTest {

    @Test
    void flywayMigrationsOnClasspath() {
        var v1 = getClass().getClassLoader().getResource("db/migration/V1__initial_schema.sql");
        assertNotNull(v1, "V1__initial_schema.sql must be on classpath");
        var v2 = getClass().getClassLoader().getResource("db/migration/V2__seed_admin_user.sql");
        assertNotNull(v2, "V2__seed_admin_user.sql must be on classpath");
    }

    @Test
    void authTypesOnClasspath() {
        assertNotNull(AuthenticationService.class);
        assertNotNull(AuthorizationService.class);
        assertNotNull(SessionManager.class);
    }

    @Test
    void phase12LoggingAuditBackupPackagingArtifacts() throws ReflectiveOperationException {
        assertNotNull(Class.forName("br.sistema.domain.model.backup.BackupRegras"));
        assertNotNull(Class.forName("br.sistema.domain.model.auditoria.AuditoriaRegras"));
        assertNotNull(Class.forName("br.sistema.application.port.backup.LocalBackupPort"));
        assertNotNull(Class.forName("br.sistema.infrastructure.backup.SqliteBackupAdapter"));
        assertNotNull(Class.forName("br.sistema.application.service.BackupService"));
        assertNotNull(Class.forName("br.sistema.application.port.backup.BackupExternoPort"));
        assertNotNull(Class.forName("br.sistema.application.service.AuditoriaConsultaService"));
        assertNotNull(getClass().getClassLoader().getResource("fxml/configuracoes.fxml"));
        assertNotNull(Class.forName("br.sistema.presentation.configuracao.ConfiguracoesController"));
        assertNotNull(getClass().getClassLoader().getResource("version.properties"));
        assertTrue(java.nio.file.Files.exists(
                java.nio.file.Path.of("packaging/windows-installer.md")),
                "packaging/windows-installer.md must exist");
        System.out.println("Phase 12 logging audit backup packaging artifacts present");
    }

    @Test
    void phase11DashboardReportsArtifacts() throws ReflectiveOperationException {
        assertNotNull(Class.forName("br.sistema.domain.model.dashboard.DashboardRegras"));
        assertNotNull(Class.forName("br.sistema.application.port.persistence.DashboardRepository"));
        assertNotNull(Class.forName("br.sistema.infrastructure.persistence.jpa.repository.JpaDashboardRepository"));
        assertNotNull(Class.forName("br.sistema.application.service.DashboardService"));
        assertNotNull(Class.forName("br.sistema.application.dto.VisaoDashboard"));
        assertNotNull(Class.forName("br.sistema.application.dto.PeriodoDashboard"));
        assertNotNull(Class.forName("br.sistema.application.dto.MetricaDashboard"));
        assertNotNull(Class.forName("br.sistema.domain.model.dashboard.Granularidade"));
        assertNotNull(Class.forName("br.sistema.application.port.reports.RelatorioExportPort"));
        assertNotNull(Class.forName("br.sistema.reports.JasperRelatorioExportAdapter"));
        assertNotNull(Class.forName("br.sistema.application.service.RelatorioService"));
        assertNotNull(getClass().getClassLoader().getResource("fxml/dashboard.fxml"));
        assertNotNull(Class.forName("br.sistema.presentation.dashboard.DashboardController"));
        assertNotNull(getClass().getClassLoader().getResource("reports/relatorio_vendas.jrxml"));
        assertNotNull(getClass().getClassLoader().getResource("reports/relatorio_estoque.jrxml"));
        System.out.println("Phase 11 dashboard reports artifacts present");
    }

    @Test
    void phase10LabelsThermalArtifacts() throws ReflectiveOperationException {
        assertNotNull(Class.forName("br.sistema.domain.model.etiqueta.EtiquetaRegras"));
        assertNotNull(Class.forName("br.sistema.application.port.impressao.CodigoBarrasPort"));
        assertNotNull(Class.forName("br.sistema.infrastructure.impressao.ZxingCodigoBarrasAdapter"));
        assertNotNull(Class.forName("br.sistema.application.port.persistence.EtiquetaRepository"));
        assertNotNull(Class.forName("br.sistema.infrastructure.persistence.jpa.repository.JpaEtiquetaRepository"));
        assertNotNull(Class.forName("br.sistema.application.service.EtiquetaService"));
        assertNotNull(Class.forName("br.sistema.application.port.impressao.EtiquetaImpressaoPort"));
        assertNotNull(getClass().getClassLoader().getResource("fxml/etiquetas.fxml"));
        assertNotNull(Class.forName("br.sistema.presentation.etiqueta.EtiquetasController"));
        System.out.println("Phase 10 labels thermal artifacts present");
    }

    @Test
    void phase9FiscalNotesArtifacts() throws ReflectiveOperationException {
        assertNotNull(Class.forName("br.sistema.domain.model.fiscal.NotaFiscalRegras"));
        assertNotNull(Class.forName("br.sistema.application.port.fiscal.FiscalEmissorPort"));
        assertNotNull(Class.forName("br.sistema.application.port.persistence.NotaFiscalRepository"));
        assertNotNull(Class.forName("br.sistema.infrastructure.fiscal.StubFiscalEmissorAdapter"));
        assertNotNull(Class.forName("br.sistema.infrastructure.persistence.jpa.repository.JpaNotaFiscalRepository"));
        assertNotNull(Class.forName("br.sistema.application.service.NotaFiscalService"));
        assertNotNull(getClass().getClassLoader().getResource("fxml/notas-fiscais.fxml"));
        assertNotNull(Class.forName("br.sistema.presentation.fiscal.NotasFiscaisController"));
        var concluir = VendaService.class.getMethod("concluirVenda", java.util.List.class);
        assertNotNull(concluir);
        System.out.println("Phase 9 fiscal notes artifacts present");
    }

    @Test
    void phase8PaymentsCheckoutArtifacts() throws ReflectiveOperationException {
        assertNotNull(Class.forName("br.sistema.domain.model.venda.PagamentoRegras"));
        assertNotNull(Class.forName("br.sistema.application.dto.PagamentoLinha"));
        assertNotNull(Class.forName("br.sistema.application.port.persistence.ConcluirVendaPort"));
        assertNotNull(Class.forName("br.sistema.infrastructure.persistence.jpa.repository.JpaConcluirVendaRepository"));
        assertNotNull(getClass().getClassLoader().getResource("fxml/pagamento-dialog.fxml"));
        assertNotNull(Class.forName("br.sistema.presentation.venda.PagamentoDialogController"));
        var concluir = VendaService.class.getMethod("concluirVenda", java.util.List.class);
        assertNotNull(concluir);
        System.out.println("Phase 8 payments checkout artifacts present");
    }

    @Test
    void phase7SalesPdvArtifacts() throws ReflectiveOperationException {
        assertNotNull(Class.forName("br.sistema.application.service.VendaService"));
        assertNotNull(Class.forName("br.sistema.domain.model.venda.VendaRegras"));
        assertNotNull(getClass().getClassLoader().getResource("fxml/pdv.fxml"));
        // A busca de produto é feita pelo campo unificado dentro de pdv.fxml;
        // o antigo pdv-busca.fxml (diálogo separado) foi removido.
        assertNull(getClass().getClassLoader().getResource("fxml/pdv-busca.fxml"),
                "pdv-busca.fxml deve permanecer removido — a busca é unificada no PDV");
        var okSound = getClass().getClassLoader().getResource("sounds/pdv-ok.wav");
        if (okSound == null) {
            System.out.println("WARN: sounds/pdv-ok.wav missing — PdvAudioFeedback degrades gracefully");
        }
        System.out.println("Phase 7 sales PDV artifacts present");
    }

    @Test
    void phase6InventoryModuleArtifacts() throws ReflectiveOperationException {
        assertNotNull(Class.forName("br.sistema.application.service.EstoqueService"));
        assertNotNull(Class.forName("br.sistema.domain.model.estoque.EstoqueRegras"));
        assertNotNull(getClass().getClassLoader().getResource("fxml/estoque.fxml"));
        assertNotNull(getClass().getClassLoader().getResource("fxml/estoque-movimento.fxml"));
        assertNotNull(getClass().getClassLoader().getResource("db/migration/V3__backfill_estoque.sql"));
        System.out.println("Phase 6 inventory module artifacts present");
    }

    @Test
    void phase5ProductsModuleArtifacts() throws ReflectiveOperationException {
        assertNotNull(Class.forName("br.sistema.application.service.ProdutoService"));
        assertNotNull(Class.forName("br.sistema.domain.model.produto.ProdutoRegras"));
        assertNotNull(getClass().getClassLoader().getResource("fxml/produtos.fxml"));
        System.out.println("Phase 5 products module artifacts present");
    }

    @Test
    void sistemaAppIsJavaFxApplication() throws ReflectiveOperationException {
        Class<?> appClass = Class.forName("br.sistema.presentation.app.SistemaApp");
        Class<?> javafxApp = Class.forName("javafx.application.Application");
        assertNotNull(appClass);
        org.junit.jupiter.api.Assertions.assertTrue(javafxApp.isAssignableFrom(appClass));
    }
}
