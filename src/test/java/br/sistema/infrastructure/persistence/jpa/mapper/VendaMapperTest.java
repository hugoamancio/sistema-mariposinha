package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Pagamento;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.domain.model.venda.Venda;
import br.sistema.domain.model.usuario.PapelUsuario;
import br.sistema.domain.model.usuario.Usuario;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VendaMapperTest {

    @Test
    void roundTripsVendaWithItemsAndTotals() {
        Instant now = Instant.now();
        Venda original = new Venda(
                null,
                100L,
                1L,
                StatusVenda.ABERTA,
                new BigDecimal("50.00"),
                BigDecimal.ZERO,
                new BigDecimal("50.00"),
                now,
                Optional.empty(),
                List.of(
                        new ItemVenda(null, null, 10L, 2, new BigDecimal("20.00"), BigDecimal.ZERO, new BigDecimal("40.00")),
                        new ItemVenda(null, null, 11L, 1, new BigDecimal("10.00"), BigDecimal.ZERO, new BigDecimal("10.00"))
                ),
                List.of(
                        new Pagamento(null, null, FormaPagamento.PIX, new BigDecimal("50.00"), 1, BigDecimal.ZERO, now)
                )
        );

        UsuarioEntity usuario = UsuarioMapper.toEntity(new Usuario(
                1L, "Vendedor", "vend", PapelUsuario.VENDEDOR, true, 0,
                Optional.empty(), now, now
        ), "hash");
        ProdutoEntity p10 = new ProdutoEntity();
        p10.setId(10L);
        ProdutoEntity p11 = new ProdutoEntity();
        p11.setId(11L);

        var entity = VendaMapper.toEntity(original, usuario, Map.of(10L, p10, 11L, p11));
        Venda restored = VendaMapper.toDomain(entity);

        assertEquals(2, restored.itens().size());
        assertEquals(new BigDecimal("50.00"), restored.total());
        assertEquals(1, restored.pagamentos().size());
    }
}
