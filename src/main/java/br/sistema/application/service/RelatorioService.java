package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.reports.RelatorioExportPort;
import br.sistema.application.port.reports.TipoRelatorio;
import br.sistema.domain.model.dashboard.DashboardRegras;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

public final class RelatorioService {

    private final RelatorioExportPort relatorioExportPort;
    private final AuthorizationService authorizationService;
    private final SessionManager sessionManager;
    private final AuditoriaService auditoriaService;

    public RelatorioService(
            RelatorioExportPort relatorioExportPort,
            AuthorizationService authorizationService,
            SessionManager sessionManager,
            AuditoriaService auditoriaService
    ) {
        this.relatorioExportPort = relatorioExportPort;
        this.authorizationService = authorizationService;
        this.sessionManager = sessionManager;
        this.auditoriaService = auditoriaService;
    }

    public byte[] gerarRelatorioVendas(LocalDate inicio, LocalDate fim) {
        authorizationService.require(Permissao.VER_RELATORIO_FINANCEIRO);
        DashboardRegras.validarPeriodo(inicio, fim);

        ZoneId zone = ZoneId.systemDefault();
        Timestamp dataInicio = Timestamp.from(inicio.atStartOfDay(zone).toInstant());
        Timestamp dataFim = Timestamp.from(fim.plusDays(1).atStartOfDay(zone).toInstant());

        Map<String, Object> params = new HashMap<>();
        params.put("DATA_INICIO", dataInicio);
        params.put("DATA_FIM", dataFim);

        byte[] pdf = relatorioExportPort.gerarPdf(TipoRelatorio.VENDAS_PERIODO, params);
        audit(TipoRelatorio.VENDAS_PERIODO.name(), "inicio=" + inicio + "; fim=" + fim);
        return pdf;
    }

    public byte[] gerarRelatorioEstoque() {
        authorizationService.require(Permissao.VER_RELATORIO_FINANCEIRO);

        Map<String, Object> params = new HashMap<>();
        params.put("TITULO", "Relatório de Estoque");

        byte[] pdf = relatorioExportPort.gerarPdf(TipoRelatorio.ESTOQUE_ATUAL, params);
        audit(TipoRelatorio.ESTOQUE_ATUAL.name(), "snapshot=atual");
        return pdf;
    }

    private void audit(String tipo, String detalhes) {
        SessionContext session = sessionManager.current()
                .orElseThrow(() -> new IllegalStateException("Sessão não encontrada para auditoria de relatório"));
        auditoriaService.registrarRelatorio(session, tipo, detalhes);
    }
}
