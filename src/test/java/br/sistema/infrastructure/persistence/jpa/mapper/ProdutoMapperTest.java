package br.sistema.infrastructure.persistence.jpa.mapper;

import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProdutoMapperTest {

    @Test
    void roundTripsProdutoFields() {
        Produto original = new Produto(
                1L,
                "Camiseta",
                "CAM-001",
                Optional.of("789"),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                5,
                BigDecimal.ONE,
                BigDecimal.TEN,
                Optional.empty(),
                Optional.empty(),
                StatusProduto.ATIVO,
                Optional.empty(),
                Optional.empty(),
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-02T00:00:00Z")
        );

        var entity = ProdutoMapper.toEntity(original);
        Produto restored = ProdutoMapper.toDomain(entity);

        assertEquals(original.nome(), restored.nome());
        assertEquals(original.codigo(), restored.codigo());
        assertEquals(original.precoVenda(), restored.precoVenda());
    }
}
