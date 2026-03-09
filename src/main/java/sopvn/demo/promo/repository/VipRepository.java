package sopvn.demo.promo.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class VipRepository {

    @PersistenceContext
    private EntityManager em;

    @Transactional(readOnly = true)
    public String getVipTierName(Long userId) {
        if (userId == null) return null;
        try {
            Object v = em.createNativeQuery(
                            "SELECT TOP 1 vt.name " +
                                    "FROM promo.user_vip uv " +
                                    "JOIN promo.vip_tiers vt ON vt.id = uv.vip_tier_id " +
                                    "WHERE uv.user_id = ?")
                    .setParameter(1, userId)
                    .getSingleResult();
            return v == null ? null : String.valueOf(v);
        } catch (NoResultException e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public Long getVipPoints(Long userId) {
        if (userId == null) return null;
        try {
            Object v = em.createNativeQuery("SELECT vip_points FROM promo.user_vip WHERE user_id = ?")
                    .setParameter(1, userId)
                    .getSingleResult();
            return v == null ? null : ((Number) v).longValue();
        } catch (NoResultException e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public Long getVipTierId(Long userId) {
        if (userId == null) return null;
        try {
            Object v = em.createNativeQuery("SELECT vip_tier_id FROM promo.user_vip WHERE user_id = ?")
                    .setParameter(1, userId)
                    .getSingleResult();
            return v == null ? null : ((Number) v).longValue();
        } catch (NoResultException e) {
            return null;
        }
    }
}