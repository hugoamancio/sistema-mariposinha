package br.sistema.domain.model.fiscal;

import java.util.Optional;

/**
 * Consumidor identificado na nota — o "CPF na nota?" do balcão.
 *
 * <p>Na NFC-e a identificação é <b>opcional</b>, e o caso mais comum é
 * {@link #naoIdentificado()}. Ela deixa de ser opcional acima do limite de valor
 * definido por cada UF, e é por isso que o documento é validado no momento em
 * que é digitado, não no momento da transmissão.
 */
public record DestinatarioNota(
        Optional<String> documento,
        Optional<String> nome
) {

    private static final DestinatarioNota NAO_IDENTIFICADO =
            new DestinatarioNota(Optional.empty(), Optional.empty());

    public DestinatarioNota {
        documento = normalizarDocumento(documento);
        nome = normalizarNome(nome);
    }

    /** Consumidor que não informou documento — o caso padrão no varejo. */
    public static DestinatarioNota naoIdentificado() {
        return NAO_IDENTIFICADO;
    }

    /**
     * @throws IllegalArgumentException se o documento não for CPF/CNPJ válido
     */
    public static DestinatarioNota de(String documento, String nome) {
        FiscalRegras.validarDocumentoConsumidor(documento);
        return new DestinatarioNota(
                Optional.ofNullable(documento),
                Optional.ofNullable(nome));
    }

    public boolean identificado() {
        return documento.isPresent();
    }

    /** {@code true} se o documento informado é CPF (11 dígitos). */
    public boolean documentoEhCpf() {
        return documento.map(d -> d.length() == 11).orElse(false);
    }

    private static Optional<String> normalizarDocumento(Optional<String> valor) {
        if (valor == null || valor.isEmpty()) {
            return Optional.empty();
        }
        String digitos = FiscalRegras.apenasDigitos(valor.get());
        return digitos.isEmpty() ? Optional.empty() : Optional.of(digitos);
    }

    private static Optional<String> normalizarNome(Optional<String> valor) {
        if (valor == null || valor.isEmpty()) {
            return Optional.empty();
        }
        String limpo = valor.get().trim();
        return limpo.isEmpty() ? Optional.empty() : Optional.of(limpo);
    }
}
