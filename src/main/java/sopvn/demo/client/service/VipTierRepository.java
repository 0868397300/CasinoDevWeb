package sopvn.demo.client.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.client.viewmodel.VipTierVm;

import java.util.ArrayList;
import java.util.List;

@Repository
public class VipTierRepository {

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    @Transactional(readOnly = true)
    public List<VipTierVm> listVipTiers() {
        List<Object[]> rows = coreEm.createNativeQuery(
                        "SELECT id, code, name, min_points, benefits_json FROM promo.vip_tiers ORDER BY min_points ASC")
                .getResultList();
        List<VipTierVm> out = new ArrayList<>();
        for (Object[] r : rows) {
            VipTierVm t = new VipTierVm();
            t.id = ((Number) r[0]).longValue();
            t.code = String.valueOf(r[1]);
            t.name = String.valueOf(r[2]);
            t.minPoints = ((Number) r[3]).longValue();
            t.benefitsJson = String.valueOf(r[4]);
            out.add(t);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public long sumSuccessfulDeposits(long userId) {
        Object v = coreEm.createNativeQuery(
                        "SELECT ISNULL(SUM(CAST(amount AS bigint)),0) FROM payment.deposit_orders WHERE user_id = ? AND status = N'SUCCESS'")
                .setParameter(1, userId)
                .getSingleResult();
        return v == null ? 0 : ((Number) v).longValue();
    }

    @Transactional(readOnly = true)
    public long sumTotalBets(long userId) {
        Object v = historyEm.createNativeQuery(
                        "SELECT ISNULL(SUM(total_stake),0) FROM game.bets WHERE user_id = ? AND status IN (N'PLACED', N'SETTLED')")
                .setParameter(1, userId)
                .getSingleResult();
        return v == null ? 0 : ((Number) v).longValue();
    }
}
