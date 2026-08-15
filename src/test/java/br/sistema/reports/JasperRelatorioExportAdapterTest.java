package br.sistema.reports;

import br.sistema.application.port.reports.TipoRelatorio;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class JasperRelatorioExportAdapterTest {

    @Test
    void compilaTemplatesDoClasspath() throws Exception {
        JasperRelatorioExportAdapter adapter = new JasperRelatorioExportAdapter(null);
        assertNotNull(adapter.compileReport(TipoRelatorio.VENDAS_PERIODO));
        assertNotNull(adapter.compileReport(TipoRelatorio.ESTOQUE_ATUAL));
    }
}
