package br.sistema.application.port.persistence;

import br.sistema.application.dto.AuditoriaFiltro;
import br.sistema.application.dto.AuditoriaLinha;
import br.sistema.domain.model.auditoria.LogAuditoria;

import java.util.List;

public interface AuditoriaRepository {

    void registrar(LogAuditoria entrada);

    List<AuditoriaLinha> listar(AuditoriaFiltro filtro, int limite);
}
