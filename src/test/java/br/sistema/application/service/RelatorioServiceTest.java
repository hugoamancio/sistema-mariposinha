package br.sistema.application.service;

import br.sistema.application.auth.AccessDeniedException;
import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.reports.RelatorioExportPort;
import br.sistema.application.port.reports.TipoRelatorio;
import br.sistema.domain.model.usuario.PapelUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RelatorioServiceTest {

    private static final byte[] PDF_STUB = new byte[200];

    private FakeRelatorioExportPort exportPort;
    private AtomicReference<String> lastAudit;
    private RelatorioService service;
    private SessionManager sessionManager;

    @BeforeEach
    void setUp() {
        exportPort = new FakeRelatorioExportPort();
        lastAudit = new AtomicReference<>();
        sessionManager = new SessionManager();
        AuthorizationService auth = new AuthorizationService(sessionManager);
        AuditoriaService auditoria = new AuditoriaService(
                new br.sistema.application.support.InMemoryAuditoriaRepository(
                        e -> lastAudit.set(e.acao())));
        service = new RelatorioService(exportPort, auth, sessionManager, auditoria);
        loginAdmin();
    }

    @Test
    void gerarRelatorioVendas_chamaPortComParametros() {
        LocalDate inicio = LocalDate.of(2026, 5, 1);
        LocalDate fim = LocalDate.of(2026, 5, 24);
        byte[] pdf = service.gerarRelatorioVendas(inicio, fim);
        assertArrayEquals(PDF_STUB, pdf);
        assertEquals(TipoRelatorio.VENDAS_PERIODO, exportPort.lastTipo);
        assertTrue(exportPort.lastParams.containsKey("DATA_INICIO"));
        assertTrue(exportPort.lastParams.containsKey("DATA_FIM"));
        assertEquals(AuditoriaService.ACAO_RELATORIO_GERADO, lastAudit.get());
    }

    @Test
    void gerarRelatorioEstoque_audita() {
        byte[] pdf = service.gerarRelatorioEstoque();
        assertArrayEquals(PDF_STUB, pdf);
        assertEquals(TipoRelatorio.ESTOQUE_ATUAL, exportPort.lastTipo);
        assertEquals(AuditoriaService.ACAO_RELATORIO_GERADO, lastAudit.get());
    }

    @Test
    void semPermissaoRejeita() {
        sessionManager.close();
        loginVendedor();
        assertThrows(AccessDeniedException.class,
                () -> service.gerarRelatorioEstoque());
    }

    private void loginAdmin() {
        sessionManager.open(new SessionContext(1L, "admin", "Admin", PapelUsuario.ADMINISTRADOR, Instant.now()));
    }

    private void loginVendedor() {
        sessionManager.open(new SessionContext(2L, "vend", "Vendedor", PapelUsuario.VENDEDOR, Instant.now()));
    }

    private static final class FakeRelatorioExportPort implements RelatorioExportPort {
        TipoRelatorio lastTipo;
        Map<String, Object> lastParams;

        @Override
        public byte[] gerarPdf(TipoRelatorio tipo, Map<String, Object> parametros) {
            lastTipo = tipo;
            lastParams = parametros;
            return PDF_STUB;
        }
    }
}
