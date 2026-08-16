package br.sistema.domain.model.fiscal;

import br.sistema.domain.model.venda.StatusVenda;

import java.util.Optional;

/**
 * Regras fiscais puras (SDD §12.2).
 */
public final class NotaFiscalRegras {

    private static final int NUMERO_WIDTH = 9;

    /** Justificativa de cancelamento/inutilização: mínimo exigido pelo layout. */
    private static final int JUSTIFICATIVA_MIN = 15;
    private static final int JUSTIFICATIVA_MAX = 255;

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
     * Bloqueia nova emissão apenas quando já existe nota <b>autorizada</b> para a
     * venda.
     *
     * <p>Antes, qualquer nota anterior bloqueava. Isso confundia dois casos
     * distintos: uma nota autorizada (que de fato não pode ser duplicada — seria
     * dupla tributação sobre a mesma venda) e uma nota rejeitada ou em erro, que
     * precisa justamente poder ser reemitida. Nota cancelada também libera
     * reemissão: a venda existiu e continua exigindo documento.
     */
    public static void validarPodeEmitirNova(Optional<StatusNotaFiscal> statusExistente) {
        if (statusExistente.isPresent() && statusExistente.get().autorizada()) {
            throw new IllegalArgumentException(
                    "Já existe nota fiscal emitida para esta venda");
        }
    }

    public static void validarPodeReimprimir(StatusNotaFiscal status) {
        if (!status.autorizada()) {
            throw new IllegalArgumentException(
                    "Reimpressão permitida apenas para nota emitida (status atual: " + status + ")");
        }
    }

    /**
     * Só nota autorizada pode ser cancelada — não se cancela o que a SEFAZ nunca
     * autorizou. Numeração consumida sem autorização se resolve por inutilização.
     */
    public static void validarPodeCancelar(StatusNotaFiscal status) {
        if (!status.autorizada()) {
            throw new IllegalArgumentException(
                    "Só é possível cancelar uma nota autorizada (status atual: " + status.rotulo() + ")");
        }
    }

    /**
     * A justificativa vai no evento enviado à SEFAZ, que impõe o tamanho mínimo.
     * Barrar aqui evita descobrir o problema só na rejeição do evento.
     */
    public static void validarJustificativa(String justificativa) {
        String texto = justificativa == null ? "" : justificativa.trim();
        if (texto.length() < JUSTIFICATIVA_MIN) {
            throw new IllegalArgumentException(
                    "A justificativa deve ter pelo menos " + JUSTIFICATIVA_MIN + " caracteres");
        }
        if (texto.length() > JUSTIFICATIVA_MAX) {
            throw new IllegalArgumentException(
                    "A justificativa deve ter no máximo " + JUSTIFICATIVA_MAX + " caracteres");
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
