package sopvn.demo.client.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.client.viewmodel.BetHistoryRowVm;
import sopvn.demo.client.viewmodel.CategoryVm;
import sopvn.demo.client.viewmodel.ProviderVm;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Repository
public class BetHistoryRepository {

    // Core DB for catalog (games/providers)
    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    // History DB for bets/rounds
    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    @Transactional(readOnly = true)
    public List<ProviderVm> listProvidersForBets() {
        List<Object[]> rows = coreEm.createNativeQuery(
                        "SELECT id, name FROM game.game_providers ORDER BY name")
                .getResultList();
        List<ProviderVm> out = new ArrayList<>();
        for (Object[] r : rows) {
            ProviderVm p = new ProviderVm();
            p.id = ((Number) r[0]).longValue();
            p.name = String.valueOf(r[1]);
            out.add(p);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<CategoryVm> listActiveCategories() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = coreEm.createNativeQuery(
                        "SELECT id, code, name FROM game.game_categories WHERE is_active = 1 ORDER BY display_order ASC, id ASC")
                .getResultList();
        List<CategoryVm> out = new ArrayList<>();
        for (Object[] r : rows) {
            CategoryVm c = new CategoryVm();
            c.id = ((Number) r[0]).longValue();
            c.code = String.valueOf(r[1]);
            c.name = String.valueOf(r[2]);
            out.add(c);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<BetHistoryRowVm> findBetHistory(long userId,
                                                LocalDateTime from,
                                                LocalDateTime to,
                                                String categoryCode,
                                                Long providerId,
                                                String q,
                                                int limit) {

        // IMPORTANT: bets/rounds are in History DB; games/providers are in Core DB.
        // So we query History first, then enrich with Core metadata.

        // History query returns game_id only (no join to core tables).
        String sql = "\n" +
                "SELECT TOP (" + limit + ")\n" +
                "  b.id AS bet_id,\n" +
                "  r.round_no,\n" +
                "  b.status,\n" +
                "  b.placed_at,\n" +
                "  b.total_stake,\n" +
                "  ISNULL(SUM(i.payout), 0) AS payout,\n" +
                "  r.game_id\n" +
                "FROM game.bets b\n" +
                "JOIN game.game_rounds r ON r.id = b.round_id\n" +
                "LEFT JOIN game.bet_items i ON i.bet_id = b.id\n" +
                "WHERE b.user_id = :uid\n" +
                "  AND b.placed_at >= :fromAt\n" +
                "  AND b.placed_at < :toAt\n" +
                "GROUP BY b.id, r.round_no, b.status, b.placed_at, b.total_stake, r.game_id\n" +
                "ORDER BY b.placed_at DESC";

        var query = historyEm.createNativeQuery(sql);
        query.setParameter("uid", userId);
        query.setParameter("fromAt", Timestamp.valueOf(from));
        query.setParameter("toAt", Timestamp.valueOf(to));

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();

        // Collect game ids
        List<Long> gameIds = new ArrayList<>();
        for (Object[] r : rows) {
            Long gid = ((Number) r[6]).longValue();
            if (!gameIds.contains(gid)) gameIds.add(gid);
        }

        // Load game metadata from Core
        // Optional filters (providerId, q) can only be applied on Core side.
        // We'll filter after enrichment to keep queries simple.
        var gameMap = new java.util.HashMap<Long, Object[]>();
        if (!gameIds.isEmpty()) {
            String metaSql = """
                SELECT g.id,
                       g.name,
                       g.code,
                       ISNULL(p.id,0) AS provider_id,
                       ISNULL(p.name,N'') AS provider_name,
                       ISNULL(c.code,N'') AS category_code,
                       ISNULL(c.name,N'') AS category_name
                FROM game.games g
                LEFT JOIN game.game_providers p ON p.id = g.provider_id
                LEFT JOIN game.game_categories c ON c.id = g.category_id
                WHERE g.id IN (:ids)
            """;
            @SuppressWarnings("unchecked")
            List<Object[]> metas = coreEm.createNativeQuery(metaSql)
                    .setParameter("ids", gameIds)
                    .getResultList();
            for (Object[] m : metas) {
                gameMap.put(((Number) m[0]).longValue(), m);
            }
        }

        List<BetHistoryRowVm> out = new ArrayList<>();
        for (Object[] r : rows) {
            BetHistoryRowVm vm = new BetHistoryRowVm();
            vm.betId = ((Number) r[0]).longValue();
            vm.roundNo = ((Number) r[1]).longValue();
            vm.betStatus = String.valueOf(r[2]);
            // Native query might return java.sql.Timestamp depending on driver
            Object placed = r[3];
            if (placed instanceof Timestamp ts) {
                vm.placedAt = ts.toLocalDateTime();
            } else if (placed instanceof LocalDateTime ldt) {
                vm.placedAt = ldt;
            } else {
                vm.placedAt = null;
            }
            vm.totalStake = ((Number) r[4]).longValue();
            vm.payout = ((Number) r[5]).longValue();
            long gid = ((Number) r[6]).longValue();
            Object[] meta = gameMap.get(gid);
            vm.gameName = meta != null ? String.valueOf(meta[1]) : "";
            vm.gameCode = meta != null ? String.valueOf(meta[2]) : "";
            long pid = meta != null ? ((Number) meta[3]).longValue() : 0L;
            vm.providerName = meta != null ? String.valueOf(meta[4]) : "";
            String catCode = meta != null ? String.valueOf(meta[5]) : "";

            // Apply category filter (by category_code)
            if (categoryCode != null && !categoryCode.isBlank()) {
                if (!categoryCode.equalsIgnoreCase(catCode)) continue;
            }

            // Apply provider/q filters after enrichment
            if (providerId != null && pid != providerId) continue;
            if (q != null && !q.isBlank()) {
                String qq = q.trim().toLowerCase();
                if (!(vm.gameName.toLowerCase().contains(qq) || vm.gameCode.toLowerCase().contains(qq))) continue;
            }

            vm.profit = vm.payout - vm.totalStake;
            vm.validStake = vm.totalStake; // simplified
            out.add(vm);
        }
        return out;
    }
}
