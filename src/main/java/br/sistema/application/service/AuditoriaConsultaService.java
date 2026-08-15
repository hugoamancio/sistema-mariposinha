package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.dto.AuditoriaFiltro;
import br.sistema.application.dto.AuditoriaLinha;
import br.sistema.application.port.persistence.AuditoriaRepository;
import br.sistema.domain.model.auditoria.AuditoriaRegras;

import java.util.List;

public final class AuditoriaConsultaService {

    private final AuditoriaRepository auditoriaRepository;
    private final AuthorizationService authorizationService;

    public AuditoriaConsultaService(
            AuditoriaRepository auditoriaRepository,
            AuthorizationService authorizationService
    ) {
        this.auditoriaRepository = auditoriaRepository;
        this.authorizationService = authorizationService;
    }

    public List<AuditoriaLinha> listar(AuditoriaFiltro filtro, int limite) {
        authorizationService.require(Permissao.CONFIGURAR_SISTEMA);
        AuditoriaRegras.validarLimite(limite);
        if (filtro.inicio().isPresent() && filtro.fim().isPresent()) {
            AuditoriaRegras.validarPeriodo(filtro.inicio().get(), filtro.fim().get());
        }
        return auditoriaRepository.listar(filtro, limite);
    }
}
