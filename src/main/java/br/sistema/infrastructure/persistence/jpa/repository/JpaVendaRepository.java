package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.VendaRepository;
import br.sistema.domain.model.venda.StatusVenda;
import br.sistema.domain.model.venda.Venda;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.ProdutoEntity;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import br.sistema.infrastructure.persistence.jpa.entity.VendaEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.VendaMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class JpaVendaRepository extends JpaRepositorySupport implements VendaRepository {

    private static final Logger log = LoggerFactory.getLogger(JpaVendaRepository.class);

    private final JpaUnitOfWork unitOfWork;

    public JpaVendaRepository(EntityManagerFactoryProvider emfProvider, JpaUnitOfWork unitOfWork) {
        super(emfProvider);
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Optional<Venda> findById(Long id) {
        return withEntityManager(em -> {
            VendaEntity entity = em.find(VendaEntity.class, id);
            if (entity == null) {
                return Optional.empty();
            }
            entity.getItens().size();
            entity.getPagamentos().size();
            return Optional.of(VendaMapper.toDomain(entity));
        });
    }

    @Override
    public Venda save(Venda venda) {
        return unitOfWork.executeInTransaction(em -> {
            UsuarioEntity usuario = em.getReference(UsuarioEntity.class, venda.usuarioId());
            Map<Long, ProdutoEntity> produtos = new HashMap<>();
            for (var item : venda.itens()) {
                produtos.put(item.produtoId(), em.getReference(ProdutoEntity.class, item.produtoId()));
            }
            VendaEntity entity = VendaMapper.toEntity(venda, usuario, produtos);
            if (entity.getId() == null) {
                em.persist(entity);
            } else {
                entity = em.merge(entity);
            }
            em.flush();
            return VendaMapper.toDomain(entity);
        });
    }

    @Override
    public Optional<Venda> findByNumero(long numero) {
        return withEntityManager(em -> {
            List<VendaEntity> found = em.createQuery(
                            "SELECT v FROM VendaEntity v WHERE v.numero = :numero",
                            VendaEntity.class)
                    .setParameter("numero", numero)
                    .setMaxResults(1)
                    .getResultList();
            if (found.isEmpty()) {
                return Optional.empty();
            }
            VendaEntity entity = found.getFirst();
            entity.getItens().size();
            entity.getPagamentos().size();
            return Optional.of(VendaMapper.toDomain(entity));
        });
    }

    @Override
    public long proximoNumero() {
        return withEntityManager(em -> {
            Long max = em.createQuery("SELECT COALESCE(MAX(v.numero), 0) FROM VendaEntity v", Long.class)
                    .getSingleResult();
            return max + 1;
        });
    }

    @Override
    public Optional<Venda> findAbertaPorUsuario(long usuarioId) {
        return withEntityManager(em -> {
            List<VendaEntity> found = em.createQuery(
                            "SELECT v FROM VendaEntity v WHERE v.status = :status AND v.usuario.id = :uid "
                                    + "ORDER BY v.criadoEm DESC",
                            VendaEntity.class)
                    .setParameter("status", StatusVenda.ABERTA)
                    .setParameter("uid", usuarioId)
                    .setMaxResults(2)
                    .getResultList();
            if (found.isEmpty()) {
                return Optional.empty();
            }
            if (found.size() > 1) {
                log.warn("Multiple ABERTA sales for usuario {} — using newest", usuarioId);
            }
            VendaEntity entity = found.getFirst();
            entity.getItens().size();
            entity.getPagamentos().size();
            return Optional.of(VendaMapper.toDomain(entity));
        });
    }

    @Override
    public void cancelarAberta(long vendaId) {
        unitOfWork.executeInTransaction(em -> {
            VendaEntity entity = em.find(VendaEntity.class, vendaId);
            if (entity == null) {
                throw new IllegalArgumentException("Venda não encontrada: " + vendaId);
            }
            entity.setStatus(StatusVenda.CANCELADA);
            entity.setConcluidaEm(null);
            em.merge(entity);
            return null;
        });
    }
}
