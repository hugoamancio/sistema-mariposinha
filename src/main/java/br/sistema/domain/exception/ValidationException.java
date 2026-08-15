package br.sistema.domain.exception;

/**
 * Validation failure with an associated field name.
 */
public class ValidationException extends DomainException {

    private final String field;

    public ValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
