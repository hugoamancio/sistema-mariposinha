package br.sistema.application.support;

import br.sistema.application.dto.AuditoriaFiltro;
import br.sistema.application.dto.AuditoriaLinha;
import br.sistema.application.port.persistence.AuditoriaRepository;
import br.sistema.domain.model.auditoria.LogAuditoria;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class InMemoryAuditoriaRepository implements AuditoriaRepository {

    private final List<LogAuditoria> store = new ArrayList<>();
    private final Consumer<LogAuditoria> onRegistro;

    public InMemoryAuditoriaRepository() {
        this.onRegistro = store::add;
    }

    public InMemoryAuditoriaRepository(Consumer<LogAuditoria> onRegistro) {
        this.onRegistro = onRegistro;
    }

    @Override
    public void registrar(LogAuditoria entrada) {
        onRegistro.accept(entrada);
    }

    @Override
    public List<AuditoriaLinha> listar(AuditoriaFiltro filtro, int limite) {
        return List.of();
    }

    public List<LogAuditoria> store() {
        return List.copyOf(store);
    }
}
