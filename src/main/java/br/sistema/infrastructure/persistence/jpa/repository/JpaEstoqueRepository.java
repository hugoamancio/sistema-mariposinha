package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.EstoqueRepository;
import br.sistema.application.port.persistence.EstoqueResumo;
import br.sistema.domain.model.estoque.Estoque;
import br.sistema.domain.model.estoque.Movimentacao;
import br.sistema.domain.model.produto.Produto;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.EstoqueEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.EstoqueMapper;
import br.sistema.infrastructure.persistence.jpa.mapper.ProdutoMapper;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

public final class JpaEstoqueRepository extends JpaRepositorySupport implements EstoqueRepository {

    private final JpaUnitOfWork unitOfWork;
    private final JpaMovimentacaoRepository movimentacaoRepository;

    public JpaEstoqueRepository(
            EntityManagerFactoryProvider emfProvider,
            JpaUnitOfWork unitOfWork,
            JpaMovimentacaoRepository movimentacaoRepository
    ) {
        super(emfProvider);
        this.unitOfWork = unitOfWork;
        this.movimentacaoRepository = movimentacaoRepository;
    }

    @Override
    public Optional<Estoque> findByProdutoId(long produtoId) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT e FROM EstoqueEntity e WHERE e.produto.id = :produtoId", EstoqueEntity.class)
                .setParameter("produtoId", produtoId)
                .getResultStream()
                .findFirst()
                .map(EstoqueMapper::toDomain));
    }

    @Override
    public Estoque save(Estoque estoque) {
        return unitOfWork.executeInTransaction(em -> saveInTransaction(em, estoque));
    }

    @Override
    public Estoque persistirAlteracaoCompleta(Estoque estoque, Movimentacao movimentacao, Produto produtoSync) {
        return unitOfWork.executeInTransaction(em -> {
            Estoque savedEstoque = saveInTransaction(em, estoque);
            movimentacaoRepository.saveInTransaction(em, movimentacao);
            ProdutoEntity produtoEntity = ProdutoMapper.toEntity(produtoSync);
            em.merge(produtoEntity);
            em.flush();
            return savedEstoque;
        });
    }

    Estoque saveInTransaction(EntityManager em, Estoque estoque) {
        ProdutoEntity produto = em.find(ProdutoEntity.class, estoque.produtoId());
        if (produto == null) {
            throw new IllegalArgumentException("Produto não encontrado: " + estoque.produtoId());
        }
        EstoqueEntity entity = EstoqueMapper.toEntity(estoque, produto);
        if (entity.getId() == null) {
            em.persist(entity);
        } else {
            entity = em.merge(entity);
        }
        em.flush();
        return EstoqueMapper.toDomain(entity);
    }

    @Override
    public List<EstoqueResumo> listarTodosOrdenadosPorProdutoNome() {
        return withEntityManager(em -> em.createQuery(
                        """
                                SELECT e FROM EstoqueEntity e
                                JOIN FETCH e.produto p
                                ORDER BY p.nome ASC
                                """,
                        EstoqueEntity.class)
                .getResultList()
                .stream()
                .map(this::toResumo)
                .toList());
    }

    @Override
    public List<EstoqueResumo> listarEstoqueBaixo() {
        return withEntityManager(em -> em.createQuery(
                        """
                                SELECT e FROM EstoqueEntity e
                                JOIN FETCH e.produto p
                                WHERE e.quantidade > 0 AND e.quantidade <= e.quantidadeMinima
                                ORDER BY p.nome ASC
                                """,
                        EstoqueEntity.class)
                .getResultList()
                .stream()
                .map(this::toResumo)
                .toList());
    }

    @Override
    public List<EstoqueResumo> listarSemEstoque() {
        return withEntityManager(em -> em.createQuery(
                        """
                                SELECT e FROM EstoqueEntity e
                                JOIN FETCH e.produto p
                                WHERE e.quantidade = 0
                                ORDER BY p.nome ASC
                                """,
                        EstoqueEntity.class)
                .getResultList()
                .stream()
                .map(this::toResumo)
                .toList());
    }

    @Override
    public boolean existsByProdutoId(long produtoId) {
        return withEntityManager(em -> {
            Long count = em.createQuery(
                            "SELECT COUNT(e) FROM EstoqueEntity e WHERE e.produto.id = :produtoId",
                            Long.class)
                    .setParameter("produtoId", produtoId)
                    .getSingleResult();
            return count != null && count > 0;
        });
    }

    @Override
    public List<EstoqueResumo> pesquisar(String termo) {
        if (termo == null || termo.isBlank()) {
            return listarTodosOrdenadosPorProdutoNome();
        }
        String pattern = "%" + termo.trim().toLowerCase() + "%";
        return withEntityManager(em -> em.createQuery(
                        """
                                SELECT e FROM EstoqueEntity e
                                JOIN FETCH e.produto p
                                WHERE lower(p.nome) LIKE :termo
                                   OR lower(p.codigo) LIKE :termo
                                ORDER BY p.nome ASC
                                """,
                        EstoqueEntity.class)
                .setParameter("termo", pattern)
                .getResultList()
                .stream()
                .map(this::toResumo)
                .toList());
    }

    private EstoqueResumo toResumo(EstoqueEntity entity) {
        ProdutoEntity produto = entity.getProduto();
        return new EstoqueResumo(
                entity.getId(),
                produto.getId(),
                produto.getCodigo(),
                produto.getNome(),
                produto.getCategoria() != null ? produto.getCategoria() : "",
                entity.getQuantidade(),
                entity.getQuantidadeMinima(),
                entity.getAtualizadoEm()
        );
    }
}
