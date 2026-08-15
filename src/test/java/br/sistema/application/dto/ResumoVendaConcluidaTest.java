package br.sistema.application.dto;

import br.sistema.domain.model.venda.FormaPagamento;
import br.sistema.domain.model.venda.ItemVenda;
import br.sistema.domain.model.venda.Pagamento;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.domain.model.venda.Venda;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cenários da tela de venda concluída. Cobrem o que o operador precisa ler de
 * relance: total, valor pago, troco (quando existe) e as formas de pagamento.
 */
class ResumoVendaConcluidaTest {

    private static final Instant CONCLUIDA = Instant.parse("2026-08-15T17:42:00Z");

    @Test
    void vendaComPixNaoTemTroco() {
        Venda venda = venda(
                new BigDecimal("185.9000"),
                List.of(item(1L, 2, "50.0000", "100.0000"), item(2L, 1, "85.9000", "85.9000")),
                List.of(pagamento(FormaPagamento.PIX, "185.9000", "0.0000", 1)));

        ResumoVendaConcluida resumo = ResumoVendaConcluida.de(venda);

        assertEquals(new BigDecimal("185.90"), resumo.total());
        assertEquals(new BigDecimal("185.90"), resumo.valorPago());
        assertEquals(new BigDecimal("0.00"), resumo.troco());
        assertFalse(resumo.temTroco(), "PIX não deve ocupar espaço mostrando troco zero");
        assertFalse(resumo.pagamentoMisto());
        assertEquals("PIX", resumo.formas().get(0).rotulo());
    }

    @Test
    void vendaEmDinheiroComTrocoDestacaValorPagoETroco() {
        Venda venda = venda(
                new BigDecimal("185.9000"),
                List.of(item(1L, 1, "185.9000", "185.9000")),
                List.of(pagamento(FormaPagamento.DINHEIRO, "185.9000", "14.1000", 1)));

        ResumoVendaConcluida resumo = ResumoVendaConcluida.de(venda);

        assertTrue(resumo.temTroco());
        assertEquals(new BigDecimal("200.00"), resumo.valorPago());
        assertEquals(new BigDecimal("14.10"), resumo.troco());
    }

    @Test
    void pagamentoExatoEmDinheiroNaoMostraTroco() {
        Venda venda = venda(
                new BigDecimal("50.0000"),
                List.of(item(1L, 1, "50.0000", "50.0000")),
                List.of(pagamento(FormaPagamento.DINHEIRO, "50.0000", "0.0000", 1)));

        ResumoVendaConcluida resumo = ResumoVendaConcluida.de(venda);

        assertFalse(resumo.temTroco());
        assertEquals(new BigDecimal("50.00"), resumo.valorPago());
    }

    @Test
    void multiplasFormasSaoListadasSeparadamente() {
        Venda venda = venda(
                new BigDecimal("185.9000"),
                List.of(item(1L, 1, "185.9000", "185.9000")),
                List.of(
                        pagamento(FormaPagamento.PIX, "100.0000", "0.0000", 1),
                        pagamento(FormaPagamento.DINHEIRO, "85.9000", "0.0000", 1)));

        ResumoVendaConcluida resumo = ResumoVendaConcluida.de(venda);

        assertTrue(resumo.pagamentoMisto());
        assertEquals(2, resumo.formas().size());
        assertEquals("PIX", resumo.formas().get(0).rotulo());
        assertEquals(new BigDecimal("100.00"), resumo.formas().get(0).valor());
        assertEquals("Dinheiro", resumo.formas().get(1).rotulo());
        assertEquals(new BigDecimal("85.90"), resumo.formas().get(1).valor());
        assertEquals(new BigDecimal("185.90"), resumo.valorPago());
    }

    @Test
    void pagamentosDaMesmaFormaSaoAgrupadosEmUmaLinha() {
        Venda venda = venda(
                new BigDecimal("150.0000"),
                List.of(item(1L, 1, "150.0000", "150.0000")),
                List.of(
                        pagamento(FormaPagamento.PIX, "100.0000", "0.0000", 1),
                        pagamento(FormaPagamento.PIX, "50.0000", "0.0000", 1)));

        ResumoVendaConcluida resumo = ResumoVendaConcluida.de(venda);

        assertEquals(1, resumo.formas().size());
        assertEquals(new BigDecimal("150.00"), resumo.formas().get(0).valor());
        assertFalse(resumo.pagamentoMisto());
    }

    @Test
    void creditoParceladoMostraNumeroDeParcelas() {
        Venda venda = venda(
                new BigDecimal("300.0000"),
                List.of(item(1L, 1, "300.0000", "300.0000")),
                List.of(pagamento(FormaPagamento.CREDITO, "300.0000", "0.0000", 3)));

        ResumoVendaConcluida resumo = ResumoVendaConcluida.de(venda);

        assertEquals("Cartão de Crédito 3x", resumo.formas().get(0).rotulo());
    }

    @Test
    void contaProdutosEUnidadesSeparadamente() {
        Venda venda = venda(
                new BigDecimal("120.0000"),
                List.of(
                        item(1L, 4, "10.0000", "40.0000"),
                        item(2L, 1, "50.0000", "50.0000"),
                        item(3L, 1, "30.0000", "30.0000")),
                List.of(pagamento(FormaPagamento.DEBITO, "120.0000", "0.0000", 1)));

        ResumoVendaConcluida resumo = ResumoVendaConcluida.de(venda);

        assertEquals(3, resumo.quantidadeProdutos());
        assertEquals(6, resumo.quantidadeUnidades());
        assertEquals("3 produtos • 6 unidades", resumo.descricaoItens());
    }

    @Test
    void itemUnicoUsaSingular() {
        Venda venda = venda(
                new BigDecimal("10.0000"),
                List.of(item(1L, 1, "10.0000", "10.0000")),
                List.of(pagamento(FormaPagamento.PIX, "10.0000", "0.0000", 1)));

        assertEquals("1 produto • 1 unidade", ResumoVendaConcluida.de(venda).descricaoItens());
    }

    @Test
    void resumirDuasVezesNaoAlteraNadaNaVenda() {
        // O resumo é derivação pura: remontá-lo (ex.: ao tentar imprimir de novo)
        // não pode registrar venda nem mudar valores.
        Venda venda = venda(
                new BigDecimal("185.9000"),
                List.of(item(1L, 1, "185.9000", "185.9000")),
                List.of(pagamento(FormaPagamento.DINHEIRO, "185.9000", "14.1000", 1)));

        ResumoVendaConcluida primeiro = ResumoVendaConcluida.de(venda);
        ResumoVendaConcluida segundo = ResumoVendaConcluida.de(venda);

        assertEquals(primeiro, segundo);
        assertEquals(StatusVenda.CONCLUIDA, venda.status());
        assertEquals(new BigDecimal("185.9000"), venda.total());
    }

    @Test
    void usaDataDeConclusaoQuandoDisponivel() {
        Venda venda = venda(
                new BigDecimal("10.0000"),
                List.of(item(1L, 1, "10.0000", "10.0000")),
                List.of(pagamento(FormaPagamento.PIX, "10.0000", "0.0000", 1)));

        assertEquals(CONCLUIDA, ResumoVendaConcluida.de(venda).concluidaEm());
    }

    @Test
    void nomeAmigavelCobreTodasAsFormas() {
        for (FormaPagamento forma : FormaPagamento.values()) {
            String nome = ResumoVendaConcluida.nomeAmigavel(forma);
            assertFalse(nome.isBlank());
            assertFalse(nome.equals(forma.name()) && forma != FormaPagamento.PIX,
                    "forma " + forma + " deveria ter rótulo amigável");
        }
    }

    // ------------------------------------------------------------------
    // fixtures
    // ------------------------------------------------------------------

    private static Venda venda(BigDecimal total, List<ItemVenda> itens, List<Pagamento> pagamentos) {
        return new Venda(
                1L,
                123L,
                7L,
                StatusVenda.CONCLUIDA,
                total,
                BigDecimal.ZERO.setScale(4),
                total,
                CONCLUIDA.minusSeconds(300),
                Optional.of(CONCLUIDA),
                itens,
                pagamentos);
    }

    private static ItemVenda item(long produtoId, int quantidade, String unitario, String totalLinha) {
        return new ItemVenda(
                produtoId,
                1L,
                produtoId,
                quantidade,
                new BigDecimal(unitario),
                BigDecimal.ZERO.setScale(4),
                new BigDecimal(totalLinha));
    }

    private static Pagamento pagamento(FormaPagamento forma, String valor, String troco, int parcelas) {
        return new Pagamento(
                null,
                1L,
                forma,
                new BigDecimal(valor),
                parcelas,
                new BigDecimal(troco),
                CONCLUIDA);
    }
}
