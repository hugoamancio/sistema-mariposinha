package br.sistema.application.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record VendaResumoLinha(
        long vendaId,
        long numero,
        BigDecimal total,
        Instant concluidaEm,
        String vendedorNome
) {
}
