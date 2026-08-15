package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.EtiquetaRepository;
import br.sistema.domain.model.etiqueta.Etiqueta;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.EtiquetaEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.EtiquetaMapper;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

public final class JpaEtiquetaRepository extends JpaRepositorySupport implements EtiquetaRepository {

    private final JpaUnitOfWork unitOfWork;

    public JpaEtiquetaRepository(EntityManagerFactoryProvider emfProvider, JpaUnitOfWork unitOfWork) {
        super(emfProvider);
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Optional<Etiqueta> findById(Long id) {
        return withEntityManager(em -> Optional.ofNullable(em.find(EtiquetaEntity.class, id))
                .map(EtiquetaMapper::toDomain));
    }

    @Override
    public Optional<Etiqueta> findByCodigo(String codigo) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT e FROM EtiquetaEntity e WHERE e.codigo = :codigo", EtiquetaEntity.class)
                .setParameter("codigo", codigo)
                .getResultStream()
                .findFirst()
                .map(EtiquetaMapper::toDomain));
    }

    @Override
    public boolean existsByCodigo(String codigo) {
        return withEntityManager(em -> {
            Long count = em.createQuery(
                            "SELECT COUNT(e) FROM EtiquetaEntity e WHERE e.codigo = :codigo", Long.class)
                    .setParameter("codigo", codigo)
                    .getSingleResult();
            return count != null && count > 0;
        });
    }

    @Override
    public Etiqueta save(Etiqueta etiqueta) {
        return unitOfWork.executeInTransaction(em -> persist(em, etiqueta));
    }

    @Override
    public List<Etiqueta> listarPorProduto(Long produtoId, int limite) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT e FROM EtiquetaEntity e WHERE e.produto.id = :produtoId ORDER BY e.geradaEm DESC",
                        EtiquetaEntity.class)
                .setParameter("produtoId", produtoId)
                .setMaxResults(Math.max(1, limite))
                .getResultList()
                .stream()
                .map(EtiquetaMapper::toDomain)
                .toList());
    }

    @Override
    public List<Etiqueta> listarRecentes(int limite) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT e FROM EtiquetaEntity e ORDER BY e.geradaEm DESC", EtiquetaEntity.class)
                .setMaxResults(Math.max(1, limite))
                .getResultList()
                .stream()
                .map(EtiquetaMapper::toDomain)
                .toList());
    }

    private static Etiqueta persist(EntityManager em, Etiqueta etiqueta) {
        ProdutoEntity produto = null;
        if (etiqueta.produtoId().isPresent()) {
            produto = em.getReference(ProdutoEntity.class, etiqueta.produtoId().get());
        }
        EtiquetaEntity entity = EtiquetaMapper.toEntity(etiqueta, produto);
        if (entity.getId() == null) {
            em.persist(entity);
        } else {
            entity = em.merge(entity);
        }
        em.flush();
        return EtiquetaMapper.toDomain(entity);
    }
}
