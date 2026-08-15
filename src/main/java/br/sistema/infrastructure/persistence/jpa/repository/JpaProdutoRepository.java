package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.ProdutoRepository;
import br.sistema.domain.model.produto.Produto;
import br.sistema.domain.model.produto.StatusProduto;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.ProdutoMapper;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

public final class JpaProdutoRepository extends JpaRepositorySupport implements ProdutoRepository {

    private final JpaUnitOfWork unitOfWork;

    public JpaProdutoRepository(EntityManagerFactoryProvider emfProvider, JpaUnitOfWork unitOfWork) {
        super(emfProvider);
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Optional<Produto> findById(Long id) {
        return withEntityManager(em -> Optional.ofNullable(em.find(ProdutoEntity.class, id))
                .map(ProdutoMapper::toDomain));
    }

    @Override
    public Optional<Produto> findByCodigo(String codigo) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT p FROM ProdutoEntity p WHERE p.codigo = :codigo", ProdutoEntity.class)
                .setParameter("codigo", codigo)
                .getResultStream()
                .findFirst()
                .map(ProdutoMapper::toDomain));
    }

    @Override
    public Optional<Produto> findByCodigoBarras(String codigoBarras) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT p FROM ProdutoEntity p WHERE p.codigoBarras = :codigoBarras", ProdutoEntity.class)
                .setParameter("codigoBarras", codigoBarras)
                .getResultStream()
                .findFirst()
                .map(ProdutoMapper::toDomain));
    }

    @Override
    public Produto save(Produto produto) {
        return unitOfWork.executeInTransaction(em -> {
            ProdutoEntity entity = ProdutoMapper.toEntity(produto);
            if (entity.getId() == null) {
                em.persist(entity);
            } else {
                entity = em.merge(entity);
            }
            em.flush();
            return ProdutoMapper.toDomain(entity);
        });
    }

    @Override
    public List<Produto> findAllAtivos() {
        return withEntityManager(em -> em.createQuery(
                        "SELECT p FROM ProdutoEntity p WHERE p.status = :status", ProdutoEntity.class)
                .setParameter("status", StatusProduto.ATIVO)
                .getResultList()
                .stream()
                .map(ProdutoMapper::toDomain)
                .toList());
    }

    @Override
    public List<Produto> findAllOrdenadosPorNome() {
        return withEntityManager(em -> em.createQuery(
                        "SELECT p FROM ProdutoEntity p ORDER BY p.nome ASC", ProdutoEntity.class)
                .getResultList()
                .stream()
                .map(ProdutoMapper::toDomain)
                .toList());
    }

    @Override
    public List<Produto> pesquisar(String termo) {
        if (termo == null || termo.isBlank()) {
            return findAllOrdenadosPorNome();
        }
        String pattern = "%" + termo.trim().toLowerCase() + "%";
        return withEntityManager(em -> em.createQuery(
                        """
                                SELECT p FROM ProdutoEntity p
                                WHERE lower(p.nome) LIKE :termo
                                   OR lower(p.codigo) LIKE :termo
                                   OR lower(p.codigoBarras) LIKE :termo
                                ORDER BY p.nome ASC
                                """,
                        ProdutoEntity.class)
                .setParameter("termo", pattern)
                .getResultList()
                .stream()
                .map(ProdutoMapper::toDomain)
                .toList());
    }

    @Override
    public boolean existsByCodigo(String codigo, Long excluirId) {
        return withEntityManager(em -> {
            Long count = em.createQuery(
                            """
                                    SELECT COUNT(p) FROM ProdutoEntity p
                                    WHERE p.codigo = :codigo
                                      AND (:excluirId IS NULL OR p.id <> :excluirId)
                                    """,
                            Long.class)
                    .setParameter("codigo", codigo)
                    .setParameter("excluirId", excluirId)
                    .getSingleResult();
            return count != null && count > 0;
        });
    }

    @Override
    public boolean existsByCodigoBarras(String codigoBarras, Long excluirId) {
        if (codigoBarras == null || codigoBarras.isBlank()) {
            return false;
        }
        return withEntityManager(em -> {
            Long count = em.createQuery(
                            """
                                    SELECT COUNT(p) FROM ProdutoEntity p
                                    WHERE p.codigoBarras = :codigoBarras
                                      AND (:excluirId IS NULL OR p.id <> :excluirId)
                                    """,
                            Long.class)
                    .setParameter("codigoBarras", codigoBarras)
                    .setParameter("excluirId", excluirId)
                    .getSingleResult();
            return count != null && count > 0;
        });
    }
}
