package br.sistema.application.port.persistence;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Uma venda concluída, reduzida ao que o painel precisa.
 *
 * <p>É a linha bruta a partir da qual o serviço deriva faturamento, número de
 * vendas, ticket médio, unidades vendidas, a série do gráfico e os horários de
 * pico. Como tudo sai desta mesma lista, o painel inteiro custa uma consulta por
 * período em vez de uma por indicador.
 */
public record VendaAgregadaLinha(Instant concluidaEm, BigDecimal total, long unidades) {
}
