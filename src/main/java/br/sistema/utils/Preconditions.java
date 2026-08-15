package br.sistema.utils;

import br.sistema.domain.exception.ValidationException;

public final class Preconditions {

    private Preconditions() {
    }

    public static <T> T checkNotNull(T value, String field) {
        if (value == null) {
            throw new ValidationException(field, field + " must not be null");
        }
        return value;
    }

    public static void checkArgument(boolean expression, String field, String message) {
        if (!expression) {
            throw new ValidationException(field, message);
        }
    }
}
