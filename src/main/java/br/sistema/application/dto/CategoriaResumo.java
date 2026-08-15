package br.sistema.application.dto;

import java.math.BigDecimal;

/** Quanto uma categoria de produto vendeu no período. */
public record CategoriaResumo(String categoria, long quantidade, BigDecimal valorTotal) {
}
