package br.sistema.application.port.fiscal;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record DadosEmissaoFiscal(
        Long vendaId,
        long numeroVenda,
        String numeroNota,
        Optional<String> serie,
        BigDecimal totalVenda,
        Instant dataEmissao,
        List<LinhaEmissaoFiscal> linhas
) {

    public record LinhaEmissaoFiscal(
            String produtoCodigo,
            String descricao,
            int quantidade,
            BigDecimal valorLinha
    ) {
    }
}
