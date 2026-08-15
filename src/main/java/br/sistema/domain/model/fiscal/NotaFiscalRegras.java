package br.sistema.domain.model.fiscal;

import br.sistema.domain.model.venda.StatusVenda;

import java.util.Optional;

/**
 * Pure fiscal business rules (SDD §12.2).
 */
public final class NotaFiscalRegras {

    private static final int NUMERO_WIDTH = 9;

    private NotaFiscalRegras() {
    }

    /**
     * Nota fiscal somente após venda concluída e com pelo menos um pagamento registrado.
     */
    public static void validarVendaElegivelParaEmissao(StatusVenda statusVenda, int quantidadePagamentos) {
        if (statusVenda != StatusVenda.CONCLUIDA) {
            throw new IllegalArgumentException(
                    "Nota fiscal só pode ser emitida para venda concluída (status atual: " + statusVenda + ")");
        }
        if (quantidadePagamentos < 1) {
            throw new IllegalArgumentException(
                    "Nota fiscal só pode ser emitida após o pagamento da venda");
        }
    }

    /**
     * Uma emissão ativa (EMITIDA) por venda; PENDENTE/ERRO permitem nova tentativa.
     */
    public static void validarPodeEmitirNova(Optional<StatusNotaFiscal> statusExistente) {
        if (statusExistente.isPresent() && statusExistente.get() == StatusNotaFiscal.EMITIDA) {
            throw new IllegalArgumentException(
                    "Já existe nota fiscal emitida para esta venda");
        }
    }

    public static void validarPodeReimprimir(StatusNotaFiscal status) {
        if (status != StatusNotaFiscal.EMITIDA) {
            throw new IllegalArgumentException(
                    "Reimpressão permitida apenas para nota emitida (status atual: " + status + ")");
        }
    }

    public static void validarNumeroNaoVazio(String numero) {
        if (numero == null || numero.isBlank()) {
            throw new IllegalArgumentException("Número da nota fiscal não pode ser vazio");
        }
    }

    public static String formatarNumeroSequencial(long seq) {
        return String.format("%0" + NUMERO_WIDTH + "d", seq);
    }
}
