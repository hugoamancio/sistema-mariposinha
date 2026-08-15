package br.sistema.application.port.fiscal;

public interface FiscalEmissorPort {

    /**
     * Emits fiscal document (NFC-e). Business/SEFAZ failures return {@code sucesso=false};
     * unchecked exceptions indicate programmer errors only.
     */
    ResultadoEmissaoFiscal emit(DadosEmissaoFiscal dados);

    /**
     * Descreve o estado da integração fiscal para a interface. Um adaptador que
     * não fala com a SEFAZ (stub/homologação) deve reportar
     * {@code integracaoReal=false} para que a tela de Notas fiscais explique isso
     * ao operador em vez de dar a impressão de que a nota tem valor fiscal.
     */
    default StatusIntegracaoFiscal status() {
        return StatusIntegracaoFiscal.REAL;
    }

    /** Estado da configuração fiscal exposto à camada de apresentação. */
    record StatusIntegracaoFiscal(boolean integracaoReal, String descricao) {

        public static final StatusIntegracaoFiscal REAL =
                new StatusIntegracaoFiscal(true, "Emissão fiscal configurada.");
    }
}
