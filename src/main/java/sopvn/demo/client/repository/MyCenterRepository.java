package sopvn.demo.client.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Repository
public class MyCenterRepository {

    @PersistenceContext
    private EntityManager em;

    @Transactional(readOnly = true)
    public LocalDateTime getCreatedAt(long userId) {
        try {
            Object v = em.createNativeQuery("SELECT created_at FROM core.users WHERE id = ?")
                    .setParameter(1, userId)
                    .getSingleResult();
            return (LocalDateTime) v;
        } catch (NoResultException e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public LocalDateTime getLastLoginAt(long userId) {
        try {
            Object v = em.createNativeQuery("SELECT last_login_at FROM core.users WHERE id = ?")
                    .setParameter(1, userId)
                    .getSingleResult();
            return (LocalDateTime) v;
        } catch (NoResultException e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public String getLastLoginIp(long userId) {
        try {
            Object v = em.createNativeQuery(
                            "SELECT TOP 1 ip FROM core.security_events WHERE user_id = ? AND ip IS NOT NULL ORDER BY created_at DESC")
                    .setParameter(1, userId)
                    .getSingleResult();
            return v == null ? null : String.valueOf(v);
        } catch (NoResultException e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public long countPendingDeposits(long userId) {
        Object v = em.createNativeQuery(
                        "SELECT COUNT(1) FROM payment.deposit_orders WHERE user_id = ? AND status = N'PENDING'")
                .setParameter(1, userId)
                .getSingleResult();
        return v == null ? 0 : ((Number) v).longValue();
    }

    @Transactional(readOnly = true)
    public long countPendingWithdraws(long userId) {
        Object v = em.createNativeQuery(
                        "SELECT COUNT(1) FROM payment.withdraw_requests WHERE user_id = ? AND status = N'PENDING_REVIEW'")
                .setParameter(1, userId)
                .getSingleResult();
        return v == null ? 0 : ((Number) v).longValue();
    }
}