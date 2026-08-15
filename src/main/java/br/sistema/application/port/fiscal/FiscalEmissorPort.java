package br.sistema.application.port.fiscal;

public interface FiscalEmissorPort {

    /**
     * Emits fiscal document (NFC-e). Business/SEFAZ failures return {@code sucesso=false};
     * unchecked exceptions indicate programmer errors only.
     */
    ResultadoEmissaoFiscal emit(DadosEmissaoFiscal dados);
}
