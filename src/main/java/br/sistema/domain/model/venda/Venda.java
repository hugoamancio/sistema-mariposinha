package br.sistema.domain.model.venda;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record Venda(
        Long id,
        long numero,
        Long usuarioId,
        StatusVenda status,
        BigDecimal subtotal,
        BigDecimal desconto,
        BigDecimal total,
        Instant criadoEm,
        Optional<Instant> concluidaEm,
        List<ItemVenda> itens,
        List<Pagamento> pagamentos
) {
    public Venda {
        itens = itens == null ? List.of() : List.copyOf(itens);
        pagamentos = pagamentos == null ? List.of() : List.copyOf(pagamentos);
    }
}
