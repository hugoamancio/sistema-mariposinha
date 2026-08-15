package br.sistema.application.dto;

import java.math.BigDecimal;

public record PagamentoFormaResumo(
        String forma,
        BigDecimal valorTotal,
        long quantidade
) {
}
