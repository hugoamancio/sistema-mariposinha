package br.sistema.domain.model.devolucao;

import br.sistema.domain.model.venda.StatusVenda;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DevolucaoRegrasTest {

    @Test
    void soVendaConcluidaAceitaDevolucao() {
        DevolucaoRegras.validarVendaElegivel(StatusVenda.CONCLUIDA);
        assertThrows(IllegalArgumentException.class,
                () -> DevolucaoRegras.validarVendaElegivel(StatusVenda.ABERTA));
        assertThrows(IllegalArgumentException.class,
                () -> DevolucaoRegras.validarVendaElegivel(StatusVenda.CANCELADA));
    }

    @Test
    void aceitaDevolverAteODisponivel() {
        DevolucaoRegras.validarQuantidade(1, 3, 0);
        DevolucaoRegras.validarQuantidade(3, 3, 0);
        DevolucaoRegras.validarQuantidade(1, 3, 2);
    }

    /**
     * A soma com o já devolvido é a defesa contra a mesma peça ser "devolvida"
     * duas vezes — a fraude clássica de balcão.
     */
    @Test
    void recusaDevolverMaisQueODisponivel() {
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> DevolucaoRegras.validarQuantidade(2, 3, 2));
        assertTrue(erro.getMessage().contains("já devolvida"));

        assertThrows(IllegalArgumentException.class,
                () -> DevolucaoRegras.validarQuantidade(4, 3, 0));
        assertThrows(IllegalArgumentException.class,
                () -> DevolucaoRegras.validarQuantidade(1, 3, 3));
    }

    @Test
    void recusaQuantidadeZeroOuNegativa() {
        assertThrows(IllegalArgumentException.class,
                () -> DevolucaoRegras.validarQuantidade(0, 3, 0));
        assertThrows(IllegalArgumentException.class,
                () -> DevolucaoRegras.validarQuantidade(-1, 3, 0));
    }

    @Test
    void exigePeloMenosUmItem() {
        assertThrows(IllegalArgumentException.class,
                () -> DevolucaoRegras.validarTemItens(List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> DevolucaoRegras.validarTemItens(null));
    }

    /**
     * O reembolso é proporcional ao PAGO, não ao preço de tabela: linha de 3
     * peças por 90,00 (já com desconto) devolve 30,00 por peça.
     */
    @ParameterizedTest
    @CsvSource({
            "90.00, 3, 1, 30.00",
            "90.00, 3, 3, 90.00",
            "100.00, 3, 1, 33.33",
            "100.00, 3, 2, 66.67",
            "49.90, 1, 1, 49.90"
    })
    void calculaValorProporcionalAoPago(
            BigDecimal totalLinha, int vendida, int aDevolver, BigDecimal esperado) {
        assertEquals(0, esperado.compareTo(
                DevolucaoRegras.calcularValorDevolucao(totalLinha, vendida, aDevolver)));
    }

    @Test
    void valorUnitarioPagoEhOTotalDivididoPelaQuantidade() {
        assertEquals(0, new BigDecimal("30.00").compareTo(
                DevolucaoRegras.valorUnitarioPago(new BigDecimal("90.00"), 3)));
    }

    @Test
    void totalNuloContaComoZero() {
        assertEquals(0, BigDecimal.ZERO.compareTo(
                DevolucaoRegras.calcularValorDevolucao(null, 2, 1)));
    }

    @Test
    void quantidadeVendidaInvalidaEstoura() {
        assertThrows(IllegalArgumentException.class,
                () -> DevolucaoRegras.calcularValorDevolucao(BigDecimal.TEN, 0, 1));
    }
}
