package br.sistema.infrastructure.persistence.jpa;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Function;

/**
 * Explicit transaction boundaries for ACID operations (pool uses autoCommit=false).
 */
public final class JpaUnitOfWork {

    private static final Logger log = LoggerFactory.getLogger(JpaUnitOfWork.class);

    private final EntityManagerFactoryProvider emfProvider;

    public JpaUnitOfWork(EntityManagerFactoryProvider emfProvider) {
        this.emfProvider = emfProvider;
    }

    public <T> T executeInTransaction(Function<EntityManager, T> work) {
        EntityManagerFactory emf = emfProvider.getEntityManagerFactory();
        EntityManager em = emf.createEntityManager();
        var transaction = em.getTransaction();
        try {
            transaction.begin();
            T result = work.apply(em);
            transaction.commit();
            return result;
        } catch (RuntimeException e) {
            if (transaction.isActive()) {
                transaction.rollback();
                log.warn("Transaction rolled back: {}", e.getMessage());
            }
            throw e;
        } finally {
            em.close();
        }
    }
}
