package br.sistema.application.port.reports;

public enum TipoRelatorio {
    VENDAS_PERIODO("/reports/relatorio_vendas.jrxml"),
    ESTOQUE_ATUAL("/reports/relatorio_estoque.jrxml");

    private final String templateClasspath;

    TipoRelatorio(String templateClasspath) {
        this.templateClasspath = templateClasspath;
    }

    public String templateClasspath() {
        return templateClasspath;
    }
}
