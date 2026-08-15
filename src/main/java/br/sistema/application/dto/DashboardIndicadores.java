package br.sistema.application.dto;

import java.math.BigDecimal;

public record DashboardIndicadores(
        BigDecimal faturamentoDia,
        BigDecimal faturamentoMes,
        long vendasDia,
        BigDecimal ticketMedioDia,
        long usuariosAtivosDia
) {
}
