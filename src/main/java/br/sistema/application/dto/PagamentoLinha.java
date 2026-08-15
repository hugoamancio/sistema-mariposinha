package br.sistema.application.dto;

import br.sistema.domain.model.venda.FormaPagamento;

import java.math.BigDecimal;

public record PagamentoLinha(
        FormaPagamento forma,
        BigDecimal valorAlocado,
        BigDecimal valorRecebido,
        int parcelas
) {
}
