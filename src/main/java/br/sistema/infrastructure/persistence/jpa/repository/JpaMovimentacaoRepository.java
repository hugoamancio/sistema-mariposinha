package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.MovimentacaoRepository;
import br.sistema.domain.model.estoque.Movimentacao;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.MovimentacaoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.MovimentacaoMapper;
import jakarta.persistence.EntityManager;

import java.util.List;

public final class JpaMovimentacaoRepository extends JpaRepositorySupport implements MovimentacaoRepository {

    private final JpaUnitOfWork unitOfWork;

    public JpaMovimentacaoRepository(EntityManagerFactoryProvider emfProvider, JpaUnitOfWork unitOfWork) {
        super(emfProvider);
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Movimentacao save(Movimentacao movimentacao) {
        return unitOfWork.executeInTransaction(em -> saveInTransaction(em, movimentacao));
    }

    Movimentacao saveInTransaction(EntityManager em, Movimentacao movimentacao) {
        ProdutoEntity produto = em.find(ProdutoEntity.class, movimentacao.produtoId());
        if (produto == null) {
            throw new IllegalArgumentException("Produto não encontrado: " + movimentacao.produtoId());
        }
        UsuarioEntity usuario = em.find(UsuarioEntity.class, movimentacao.usuarioId());
        if (usuario == null) {
            throw new IllegalArgumentException("Usuário não encontrado: " + movimentacao.usuarioId());
        }
        VendaEntity venda = movimentacao.vendaId()
                .map(id -> em.find(VendaEntity.class, id))
                .orElse(null);
        MovimentacaoEntity entity = MovimentacaoMapper.toEntity(movimentacao, produto, usuario, venda);
        if (entity.getId() == null) {
            em.persist(entity);
        } else {
            entity = em.merge(entity);
        }
        em.flush();
        return MovimentacaoMapper.toDomain(entity);
    }

    @Override
    public List<Movimentacao> listarPorProduto(long produtoId, int limite) {
        return withEntityManager(em -> em.createQuery(
                        """
                                SELECT m FROM MovimentacaoEntity m
                                WHERE m.produto.id = :produtoId
                                ORDER BY m.criadoEm DESC
                                """,
                        MovimentacaoEntity.class)
                .setParameter("produtoId", produtoId)
                .setMaxResults(limite)
                .getResultList()
                .stream()
                .map(MovimentacaoMapper::toDomain)
                .toList());
    }

    @Override
    public List<Movimentacao> listarRecentes(int limite) {
        return withEntityManager(em -> em.createQuery(
                        """
                                SELECT m FROM MovimentacaoEntity m
                                ORDER BY m.criadoEm DESC
                                """,
                        MovimentacaoEntity.class)
                .setMaxResults(limite)
                .getResultList()
                .stream()
                .map(MovimentacaoMapper::toDomain)
                .toList());
    }
}
