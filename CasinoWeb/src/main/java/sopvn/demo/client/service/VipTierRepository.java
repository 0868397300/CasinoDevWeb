package sopvn.demo.client.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.client.viewmodel.VipTierVm;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Repository
public class VipTierRepository {

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    @Transactional(readOnly = true)
    public List<VipTierVm> listVipTiers() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = coreEm.createNativeQuery(
                "SELECT id, code, name, min_points, benefits_json FROM promo.vip_tiers ORDER BY min_points ASC, id ASC"
        ).getResultList();

        List<VipTierVm> out = new ArrayList<>();
        for (Object[] row : rows) {
            VipTierVm vm = new VipTierVm();
            vm.id = ((Number) row[0]).longValue();
            vm.code = row[1] == null ? null : String.valueOf(row[1]);
            vm.name = row[2] == null ? null : String.valueOf(row[2]);
            vm.minPoints = row[3] == null ? 0L : ((Number) row[3]).longValue();
            vm.benefitsJson = row[4] == null ? null : String.valueOf(row[4]);

            vm.displayCode = toDisplayCode(vm.code);
            vm.minDeposit = parseLongJson(vm.benefitsJson, "minDeposit");
            vm.minBet = parseLongJson(vm.benefitsJson, "minBet");

            out.add(vm);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public long sumSuccessfulDeposits(long userId) {
        Object value = coreEm.createNativeQuery(
                "SELECT ISNULL(SUM(CAST(amount AS bigint)), 0) " +
                "FROM payment.deposit_orders " +
                "WHERE user_id = ? AND status = N'SUCCESS'"
        ).setParameter(1, userId).getSingleResult();

        return value == null ? 0L : ((Number) value).longValue();
    }

    @Transactional(readOnly = true)
    public long sumTotalBets(long userId) {
        Object value = historyEm.createNativeQuery(
                "SELECT ISNULL(SUM(total_stake), 0) " +
                "FROM game.bets " +
                "WHERE user_id = ? AND status IN (N'PLACED', N'SETTLED')"
        ).setParameter(1, userId).getSingleResult();

        return value == null ? 0L : ((Number) value).longValue();
    }

    private long parseLongJson(String json, String key) {
        if (json == null || json.isBlank()) {
            return 0L;
        }

        Pattern pattern = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*([0-9]+)", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(json);

        if (matcher.find()) {
            try {
                return Long.parseLong(matcher.group(1));
            } catch (Exception ignored) {
                return 0L;
            }
        }

        return 0L;
    }

    private String toDisplayCode(String code) {
        if (code == null || code.isBlank()) {
            return "VIP0";
        }

        String normalized = code.trim().toUpperCase();
        if (normalized.matches("VIP\\d+")) {
            return normalized;
        }

        return code.trim();
    }
}