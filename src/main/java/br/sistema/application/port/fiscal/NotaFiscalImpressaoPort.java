package br.sistema.application.port.fiscal;

import br.sistema.domain.model.fiscal.NotaFiscal;

import java.util.Optional;

/**
 * Print hook for fiscal notes. Phase 9 uses a logging/no-op implementation;
 * Phase 10 replaces with thermal ESC/POS adapter.
 */
public interface NotaFiscalImpressaoPort {

    void imprimir(NotaFiscal nota, Optional<String> xmlPath);
}
