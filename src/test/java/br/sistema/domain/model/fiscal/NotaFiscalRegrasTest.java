package br.sistema.domain.model.fiscal;

import br.sistema.domain.model.venda.StatusVenda;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NotaFiscalRegrasTest {

    @Test
    void validarVendaElegivelParaEmissao_concluidaComPagamento() {
        NotaFiscalRegras.validarVendaElegivelParaEmissao(StatusVenda.CONCLUIDA, 1);
    }

    @Test
    void validarVendaElegivelParaEmissao_abertaRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> NotaFiscalRegras.validarVendaElegivelParaEmissao(StatusVenda.ABERTA, 1));
    }

    @Test
    void validarVendaElegivelParaEmissao_semPagamentosRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> NotaFiscalRegras.validarVendaElegivelParaEmissao(StatusVenda.CONCLUIDA, 0));
    }

    @Test
    void validarPodeEmitirNova_semNotaExistente() {
        NotaFiscalRegras.validarPodeEmitirNova(Optional.empty());
    }

    @Test
    void validarPodeEmitirNova_statusErroPermiteRetentar() {
        NotaFiscalRegras.validarPodeEmitirNova(Optional.of(StatusNotaFiscal.ERRO));
    }

    @Test
    void validarPodeEmitirNova_statusPendentePermiteRetentar() {
        NotaFiscalRegras.validarPodeEmitirNova(Optional.of(StatusNotaFiscal.PENDENTE));
    }

    @Test
    void validarPodeEmitirNova_statusEmitidaRejeita() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> NotaFiscalRegras.validarPodeEmitirNova(Optional.of(StatusNotaFiscal.EMITIDA)));
        assert ex.getMessage().toLowerCase().contains("venda");
    }

    @Test
    void validarPodeReimprimir_emitida() {
        NotaFiscalRegras.validarPodeReimprimir(StatusNotaFiscal.EMITIDA);
    }

    @Test
    void validarPodeReimprimir_pendenteRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> NotaFiscalRegras.validarPodeReimprimir(StatusNotaFiscal.PENDENTE));
    }

    @Test
    void validarPodeReimprimir_erroRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> NotaFiscalRegras.validarPodeReimprimir(StatusNotaFiscal.ERRO));
    }

    @Test
    void validarPodeReimprimir_canceladaRejeita() {
        assertThrows(IllegalArgumentException.class,
                () -> NotaFiscalRegras.validarPodeReimprimir(StatusNotaFiscal.CANCELADA));
    }

    @Test
    void validarNumeroNaoVazio_blankRejeita() {
        assertThrows(IllegalArgumentException.class, () -> NotaFiscalRegras.validarNumeroNaoVazio("  "));
    }

    @Test
    void formatarNumeroSequencial() {
        assertEquals("000000042", NotaFiscalRegras.formatarNumeroSequencial(42));
    }
}
