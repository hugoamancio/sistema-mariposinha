package br.sistema.infrastructure.backup;

public final class BackupExternoException extends RuntimeException {

    public BackupExternoException(String message) {
        super(message);
    }

    public BackupExternoException(String message, Throwable cause) {
        super(message, cause);
    }
}
