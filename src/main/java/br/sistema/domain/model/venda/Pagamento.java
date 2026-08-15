package br.sistema.domain.model.venda;

import br.sistema.utils.Preconditions;

import java.math.BigDecimal;
import java.time.Instant;

public record Pagamento(
        Long id,
        Long vendaId,
        FormaPagamento forma,
        BigDecimal valor,
        int parcelas,
        BigDecimal troco,
        Instant criadoEm
) {
    public Pagamento {
        Preconditions.checkArgument(valor != null && valor.signum() > 0, "valor", "valor must be > 0");
    }
}
