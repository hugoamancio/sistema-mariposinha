package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.NotaFiscalRepository;
import br.sistema.domain.model.fiscal.NotaFiscal;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.NotaFiscalEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.NotaFiscalMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

public final class JpaNotaFiscalRepository extends JpaRepositorySupport implements NotaFiscalRepository {

    private static final Logger log = LoggerFactory.getLogger(JpaNotaFiscalRepository.class);

    private final JpaUnitOfWork unitOfWork;

    public JpaNotaFiscalRepository(EntityManagerFactoryProvider emfProvider, JpaUnitOfWork unitOfWork) {
        super(emfProvider);
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Optional<NotaFiscal> findByVendaId(Long vendaId) {
        return withEntityManager(em -> {
            List<NotaFiscalEntity> found = em.createQuery(
                            "SELECT n FROM NotaFiscalEntity n WHERE n.venda.id = :vendaId",
                            NotaFiscalEntity.class)
                    .setParameter("vendaId", vendaId)
                    .setMaxResults(1)
                    .getResultList();
            return found.isEmpty() ? Optional.empty() : Optional.of(NotaFiscalMapper.toDomain(found.getFirst()));
        });
    }

    @Override
    public Optional<NotaFiscal> findById(Long id) {
        return withEntityManager(em -> {
            NotaFiscalEntity entity = em.find(NotaFiscalEntity.class, id);
            if (entity == null) {
                return Optional.empty();
            }
            return Optional.of(NotaFiscalMapper.toDomain(entity));
        });
    }

    @Override
    public NotaFiscal save(NotaFiscal nota) {
        return unitOfWork.executeInTransaction(em -> {
            VendaEntity venda = em.getReference(VendaEntity.class, nota.vendaId());
            NotaFiscalEntity entity = NotaFiscalMapper.toEntity(nota, venda);
            if (entity.getId() == null) {
                em.persist(entity);
            } else {
                entity = em.merge(entity);
            }
            em.flush();
            log.debug("Nota fiscal saved id={} vendaId={} status={}", entity.getId(), nota.vendaId(), nota.status());
            return NotaFiscalMapper.toDomain(entity);
        });
    }

    @Override
    public long proximoNumero() {
        return withEntityManager(em -> {
            Object raw = em.createNativeQuery(
                            "SELECT COALESCE(MAX(CAST(numero AS BIGINT)), 0) + 1 FROM nota_fiscal")
                    .getSingleResult();
            if (raw instanceof Number number) {
                return number.longValue();
            }
            return 1L;
        });
    }

    @Override
    public List<NotaFiscal> listarRecentes(int limite) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT n FROM NotaFiscalEntity n ORDER BY n.criadoEm DESC",
                        NotaFiscalEntity.class)
                .setMaxResults(Math.max(1, limite))
                .getResultList()
                .stream()
                .map(NotaFiscalMapper::toDomain)
                .toList());
    }
}
