package br.sistema.application.port.reports;

import java.util.Map;

public interface RelatorioExportPort {

    byte[] gerarPdf(TipoRelatorio tipo, Map<String, Object> parametros);
}
