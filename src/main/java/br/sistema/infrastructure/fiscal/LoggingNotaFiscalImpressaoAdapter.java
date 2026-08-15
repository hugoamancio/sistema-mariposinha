package br.sistema.infrastructure.fiscal;

import br.sistema.application.port.fiscal.NotaFiscalImpressaoPort;
import br.sistema.domain.model.fiscal.NotaFiscal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

public final class LoggingNotaFiscalImpressaoAdapter implements NotaFiscalImpressaoPort {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotaFiscalImpressaoAdapter.class);

    @Override
    public void imprimir(NotaFiscal nota, Optional<String> xmlPath) {
        log.info(
                "Impressão fiscal (stub): nota={} vendaId={} xmlPath={}",
                nota.numero(),
                nota.vendaId(),
                xmlPath.orElse("-"));
    }
}
