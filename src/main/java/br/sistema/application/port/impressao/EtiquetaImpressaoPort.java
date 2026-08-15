package br.sistema.application.port.impressao;

/**
 * Physical label print hook (JavaFX thermal in Phase 10).
 */
public interface EtiquetaImpressaoPort {

    void imprimir(DadosEtiquetaImpressao dados);
}
