package br.sistema.application.port.fiscal;

import java.util.Optional;

public record ResultadoEmissaoFiscal(
        boolean sucesso,
        Optional<String> chaveAcesso,
        Optional<String> xmlPath,
        Optional<String> mensagemErro
) {
}
