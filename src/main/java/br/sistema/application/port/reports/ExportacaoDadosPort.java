package br.sistema.application.port.reports;

/**
 * Exportação completa dos dados da loja em planilha.
 *
 * <p>Diferente de {@link RelatorioExportPort}, que produz relatórios prontos com
 * layout fixo, aqui a intenção é entregar os <b>dados brutos</b>: o cliente abre
 * no Excel e faz a conferência que quiser. É também o caminho de saída dos dados
 * caso ele um dia troque de sistema — não ficar refém do formato do banco é uma
 * garantia razoável de quem instala software na máquina dos outros.
 */
public interface ExportacaoDadosPort {

    /** Planilha .xlsx com uma aba por assunto (produtos, vendas, notas, etc.). */
    byte[] exportarTudoXlsx();
}
