package br.sistema.application.dto;

import java.math.BigDecimal;

/**
 * Um ponto do gráfico principal — um intervalo do eixo do tempo (uma hora, um
 * dia ou um mês) com as quatro métricas já calculadas.
 *
 * <p>As quatro viajam juntas de propósito: elas vêm do mesmo conjunto de vendas,
 * então trocar de métrica no painel é só ler outro campo, sem nova consulta ao
 * banco.
 */
public record PontoDashboard(
        String rotulo,
        BigDecimal faturamento,
        long vendas,
        long unidades,
        BigDecimal ticketMedio
) {
}
