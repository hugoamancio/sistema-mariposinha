package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.application.port.persistence.UsuarioRepository;
import br.sistema.domain.model.usuario.Usuario;
import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import br.sistema.infrastructure.persistence.jpa.JpaUnitOfWork;
import br.sistema.infrastructure.persistence.jpa.entity.UsuarioEntity;
import br.sistema.infrastructure.persistence.jpa.mapper.UsuarioMapper;

import java.util.List;
import java.util.Optional;

public final class JpaUsuarioRepository extends JpaRepositorySupport implements UsuarioRepository {

    private final JpaUnitOfWork unitOfWork;

    public JpaUsuarioRepository(EntityManagerFactoryProvider emfProvider, JpaUnitOfWork unitOfWork) {
        super(emfProvider);
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Optional<Usuario> findByLogin(String login) {
        return findByLoginForAuth(login);
    }

    @Override
    public Optional<Usuario> findById(long id) {
        return withEntityManager(em -> Optional.ofNullable(em.find(UsuarioEntity.class, id))
                .map(UsuarioMapper::toDomain));
    }

    @Override
    public Optional<Usuario> findByLoginForAuth(String login) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT u FROM UsuarioEntity u WHERE u.login = :login", UsuarioEntity.class)
                .setParameter("login", login)
                .getResultStream()
                .findFirst()
                .map(UsuarioMapper::toDomain));
    }

    @Override
    public Optional<String> findPasswordHashByLogin(String login) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT u.senhaHash FROM UsuarioEntity u WHERE u.login = :login", String.class)
                .setParameter("login", login)
                .getResultStream()
                .findFirst());
    }

    @Override
    public Usuario save(Usuario usuario, String senhaHash) {
        return unitOfWork.executeInTransaction(em -> {
            UsuarioEntity entity = UsuarioMapper.toEntity(usuario, senhaHash);
            if (entity.getId() == null) {
                em.persist(entity);
            } else {
                entity = em.merge(entity);
            }
            em.flush();
            return UsuarioMapper.toDomain(entity);
        });
    }

    @Override
    public void updateAuthState(Usuario usuario, String senhaHash) {
        unitOfWork.executeInTransaction(em -> {
            UsuarioEntity entity = em.find(UsuarioEntity.class, usuario.id());
            if (entity == null) {
                throw new IllegalArgumentException("Usuario not found: " + usuario.id());
            }
            entity.setTentativasFalha(usuario.tentativasFalha());
            entity.setBloqueadoAte(usuario.bloqueadoAte().orElse(null));
            entity.setAtivo(usuario.ativo());
            entity.setAtualizadoEm(usuario.atualizadoEm());
            entity.setSenhaHash(senhaHash);
            em.merge(entity);
            return null;
        });
    }

    @Override
    public List<Usuario> findAllAtivos() {
        return withEntityManager(em -> em.createQuery(
                        "SELECT u FROM UsuarioEntity u WHERE u.ativo = true ORDER BY u.nome",
                        UsuarioEntity.class)
                .getResultList()
                .stream()
                .map(UsuarioMapper::toDomain)
                .toList());
    }

    @Override
    public boolean existsByLogin(String login) {
        return withEntityManager(em -> em.createQuery(
                        "SELECT COUNT(u) FROM UsuarioEntity u WHERE u.login = :login", Long.class)
                .setParameter("login", login)
                .getSingleResult() > 0);
    }
}
