package br.sistema.application.dto;

import java.math.BigDecimal;

/**
 * Movimento de uma hora do dia (0–23), somando todos os dias do período.
 *
 * <p>Derivado das mesmas vendas que alimentam os indicadores e o gráfico — não
 * custa consulta adicional.
 */
public record HoraMovimento(int hora, long vendas, BigDecimal faturamento) {

    /** Rótulo de eixo/lista: "08h". */
    public String rotulo() {
        return String.format("%02dh", hora);
    }
}
