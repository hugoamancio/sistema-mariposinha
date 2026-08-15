package br.sistema.infrastructure.persistence.jpa.repository;

import br.sistema.infrastructure.persistence.jpa.EntityManagerFactoryProvider;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import java.util.function.Function;

public abstract class JpaRepositorySupport {

    protected final EntityManagerFactoryProvider emfProvider;

    protected JpaRepositorySupport(EntityManagerFactoryProvider emfProvider) {
        this.emfProvider = emfProvider;
    }

    protected <T> T withEntityManager(Function<EntityManager, T> work) {
        EntityManagerFactory emf = emfProvider.getEntityManagerFactory();
        EntityManager em = emf.createEntityManager();
        try {
            return work.apply(em);
        } finally {
            em.close();
        }
    }
}
