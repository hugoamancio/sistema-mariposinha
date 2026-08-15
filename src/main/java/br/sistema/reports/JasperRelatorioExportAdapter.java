package br.sistema.reports;

import br.sistema.application.port.reports.RelatorioExportPort;
import br.sistema.application.port.reports.TipoRelatorio;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.io.InputStream;
import java.sql.Connection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class JasperRelatorioExportAdapter implements RelatorioExportPort {

    private static final Logger log = LoggerFactory.getLogger(JasperRelatorioExportAdapter.class);

    private final DataSource dataSource;
    private final ConcurrentHashMap<TipoRelatorio, JasperReport> compiledCache = new ConcurrentHashMap<>();

    public JasperRelatorioExportAdapter(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public byte[] gerarPdf(TipoRelatorio tipo, Map<String, Object> parametros) {
        try {
            JasperReport report = compiledCache.computeIfAbsent(tipo, this::compileReport);
            try (Connection connection = dataSource.getConnection()) {
                JasperPrint print = JasperFillManager.fillReport(report, parametros, connection);
                return JasperExportManager.exportReportToPdf(print);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao gerar PDF: " + tipo.name(), e);
        }
    }

    public JasperReport compileReport(TipoRelatorio tipo) {
        String path = tipo.templateClasspath();
        try (InputStream in = JasperRelatorioExportAdapter.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Template não encontrado: " + path);
            }
            JasperReport report = JasperCompileManager.compileReport(in);
            log.debug("Compiled Jasper template: {}", path);
            return report;
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao compilar template: " + path, e);
        }
    }
}
