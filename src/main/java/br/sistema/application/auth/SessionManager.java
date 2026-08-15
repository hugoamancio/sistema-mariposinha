package br.sistema.application.auth;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class SessionManager {

    private final AtomicReference<SessionContext> current = new AtomicReference<>();

    public Optional<SessionContext> current() {
        return Optional.ofNullable(current.get());
    }

    public SessionContext open(SessionContext session) {
        Objects.requireNonNull(session, "session");
        if (!current.compareAndSet(null, session)) {
            throw new SessionAlreadyActiveException();
        }
        return session;
    }

    public void close() {
        current.set(null);
    }

    public SessionContext requireCurrent() {
        return current().orElseThrow(NotAuthenticatedException::new);
    }
}
