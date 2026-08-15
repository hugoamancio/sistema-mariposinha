package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.dto.AuditoriaFiltro;
import br.sistema.application.dto.AuditoriaLinha;
import br.sistema.application.port.persistence.AuditoriaRepository;
import br.sistema.domain.model.auditoria.LogAuditoria;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.LogAuditoriaEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.LogAuditoriaMapper;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JpaAuditoriaRepository extends JpaRepositorySupport implements AuditoriaRepository {

    private final JpaUnitOfWork unitOfWork;

    public JpaAuditoriaRepository(EntityManagerFactoryProvider emfProvider, JpaUnitOfWork unitOfWork) {
        super(emfProvider);
        this.unitOfWork = unitOfWork;
    }

    @Override
    public void registrar(LogAuditoria entrada) {
        unitOfWork.executeInTransaction(em -> {
            UsuarioEntity usuario = null;
            if (entrada.usuarioId().isPresent()) {
                usuario = em.getReference(UsuarioEntity.class, entrada.usuarioId().orElseThrow());
            }
            LogAuditoriaEntity entity = LogAuditoriaMapper.toEntity(entrada, usuario);
            em.persist(entity);
            return null;
        });
    }

    @Override
    public List<AuditoriaLinha> listar(AuditoriaFiltro filtro, int limite) {
        return withEntityManager(em -> {
            StringBuilder jpql = new StringBuilder(
                    "SELECT la FROM LogAuditoriaEntity la LEFT JOIN la.usuario u WHERE 1=1");
            var params = new ArrayList<Object[]>();

            filtro.inicio().ifPresent(inicio -> {
                Instant desde = inicio.atStartOfDay(ZoneId.systemDefault()).toInstant();
                jpql.append(" AND la.criadoEm >= :desde");
                params.add(new Object[]{"desde", desde});
            });
            filtro.fim().ifPresent(fim -> {
                Instant ate = fim.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();
                jpql.append(" AND la.criadoEm < :ate");
                params.add(new Object[]{"ate", ate});
            });
            filtro.acao().filter(a -> !a.isBlank()).ifPresent(acao -> {
                jpql.append(" AND la.acao = :acao");
                params.add(new Object[]{"acao", acao.trim()});
            });
            filtro.usuarioId().ifPresent(uid -> {
                jpql.append(" AND u.id = :usuarioId");
                params.add(new Object[]{"usuarioId", uid});
            });
            jpql.append(" ORDER BY la.criadoEm DESC");

            var query = em.createQuery(jpql.toString(), LogAuditoriaEntity.class);
            for (Object[] pair : params) {
                query.setParameter((String) pair[0], pair[1]);
            }
            query.setMaxResults(limite);

            return query.getResultList().stream()
                    .map(this::toLinha)
                    .toList();
        });
    }

    private AuditoriaLinha toLinha(LogAuditoriaEntity entity) {
        Optional<String> login = entity.getUsuario() == null
                ? Optional.empty()
                : Optional.ofNullable(entity.getUsuario().getLogin());
        return new AuditoriaLinha(
                entity.getId(),
                login,
                entity.getAcao(),
                Optional.ofNullable(entity.getEntidade()),
                Optional.ofNullable(entity.getEntidadeId()),
                entity.getResultado(),
                Optional.ofNullable(entity.getMaquina()),
                Optional.ofNullable(entity.getDetalhes()),
                entity.getCriadoEm()
        );
    }
}
