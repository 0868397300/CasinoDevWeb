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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
public class BetHistoryRepository {

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    @Transactional(readOnly = true)
    public List<ProviderVm> listProvidersForBets() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = coreEm.createNativeQuery(
                "SELECT id, name FROM game.game_providers ORDER BY name"
        ).getResultList();

        List<ProviderVm> out = new ArrayList<>();
        for (Object[] row : rows) {
            ProviderVm vm = new ProviderVm();
            vm.id = ((Number) row[0]).longValue();
            vm.name = String.valueOf(row[1]);
            out.add(vm);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<CategoryVm> listActiveCategories() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = coreEm.createNativeQuery(
                "SELECT id, code, name FROM game.game_categories WHERE is_active = 1 ORDER BY display_order ASC, id ASC"
        ).getResultList();

        List<CategoryVm> out = new ArrayList<>();
        for (Object[] row : rows) {
            CategoryVm vm = new CategoryVm();
            vm.id = ((Number) row[0]).longValue();
            vm.code = String.valueOf(row[1]);
            vm.name = String.valueOf(row[2]);
            out.add(vm);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public long countBetHistory(long userId,
                                LocalDateTime from,
                                LocalDateTime toExclusive,
                                String categoryCode,
                                Long providerId,
                                String q) {
        GameFilter filter = buildGameFilter(categoryCode, providerId, q);
        if (filter.forceEmpty) {
            return 0L;
        }

        String sql = """
                SELECT COUNT(1)
                FROM game.bets b
                JOIN game.game_rounds r ON r.id = b.round_id
                WHERE b.user_id = :uid
                  AND b.placed_at >= :fromAt
                  AND b.placed_at < :toAt
                """ + filter.historyClause;

        Object value = historyEm.createNativeQuery(sql)
                .setParameter("uid", userId)
                .setParameter("fromAt", Timestamp.valueOf(from))
                .setParameter("toAt", Timestamp.valueOf(toExclusive))
                .getSingleResult();

        return value == null ? 0L : ((Number) value).longValue();
    }

    @Transactional(readOnly = true)
    public BetHistorySummary summarizeBetHistory(long userId,
                                                 LocalDateTime from,
                                                 LocalDateTime toExclusive,
                                                 String categoryCode,
                                                 Long providerId,
                                                 String q) {
        BetHistorySummary summary = new BetHistorySummary();
        GameFilter filter = buildGameFilter(categoryCode, providerId, q);
        if (filter.forceEmpty) {
            return summary;
        }

        String sql = """
                SELECT
                    ISNULL(SUM(b.total_stake), 0) AS total_stake,
                    ISNULL(SUM(ISNULL(x.payout, 0)), 0) AS total_payout
                FROM game.bets b
                JOIN game.game_rounds r ON r.id = b.round_id
                LEFT JOIN (
                    SELECT bet_id, SUM(ISNULL(payout, 0)) AS payout
                    FROM game.bet_items
                    GROUP BY bet_id
                ) x ON x.bet_id = b.id
                WHERE b.user_id = :uid
                  AND b.placed_at >= :fromAt
                  AND b.placed_at < :toAt
                """ + filter.historyClause;

        Object[] row = (Object[]) historyEm.createNativeQuery(sql)
                .setParameter("uid", userId)
                .setParameter("fromAt", Timestamp.valueOf(from))
                .setParameter("toAt", Timestamp.valueOf(toExclusive))
                .getSingleResult();

        summary.totalStake = row[0] == null ? 0L : ((Number) row[0]).longValue();
        summary.totalPayout = row[1] == null ? 0L : ((Number) row[1]).longValue();
        summary.totalValidStake = summary.totalStake;
        summary.totalProfit = summary.totalPayout - summary.totalStake;
        return summary;
    }

    @Transactional(readOnly = true)
    public List<BetHistoryRowVm> findBetHistory(long userId,
                                                LocalDateTime from,
                                                LocalDateTime toExclusive,
                                                String categoryCode,
                                                Long providerId,
                                                String q,
                                                int offset,
                                                int limit) {
        GameFilter filter = buildGameFilter(categoryCode, providerId, q);
        if (filter.forceEmpty) {
            return List.of();
        }

        int safeOffset = Math.max(offset, 0);
        int safeLimit = Math.max(limit, 1);

        String sql = """
                SELECT
                    b.id,
                    r.round_no,
                    b.status,
                    b.placed_at,
                    b.total_stake,
                    ISNULL(x.payout, 0) AS payout,
                    r.game_id
                FROM game.bets b
                JOIN game.game_rounds r ON r.id = b.round_id
                LEFT JOIN (
                    SELECT bet_id, SUM(ISNULL(payout, 0)) AS payout
                    FROM game.bet_items
                    GROUP BY bet_id
                ) x ON x.bet_id = b.id
                WHERE b.user_id = :uid
                  AND b.placed_at >= :fromAt
                  AND b.placed_at < :toAt
                """
                + filter.historyClause
                + """
                
                ORDER BY b.placed_at DESC, b.id DESC
                OFFSET :offset ROWS FETCH NEXT :limit ROWS ONLY
                """;

        @SuppressWarnings("unchecked")
        List<Object[]> rows = historyEm.createNativeQuery(sql)
                .setParameter("uid", userId)
                .setParameter("fromAt", Timestamp.valueOf(from))
                .setParameter("toAt", Timestamp.valueOf(toExclusive))
                .setParameter("offset", safeOffset)
                .setParameter("limit", safeLimit)
                .getResultList();

        Map<Long, CoreGameMeta> metaMap = loadGameMeta(extractGameIds(rows));

        List<BetHistoryRowVm> out = new ArrayList<>();
        for (Object[] row : rows) {
            BetHistoryRowVm vm = new BetHistoryRowVm();
            vm.betId = row[0] == null ? 0L : ((Number) row[0]).longValue();
            vm.roundNo = row[1] == null ? 0L : ((Number) row[1]).longValue();
            vm.betStatus = row[2] == null ? null : String.valueOf(row[2]);
            vm.placedAt = toLocalDateTime(row[3]);
            vm.totalStake = row[4] == null ? 0L : ((Number) row[4]).longValue();
            vm.payout = row[5] == null ? 0L : ((Number) row[5]).longValue();
            vm.profit = vm.payout - vm.totalStake;
            vm.validStake = vm.totalStake;

            long gameId = row[6] == null ? 0L : ((Number) row[6]).longValue();
            CoreGameMeta meta = metaMap.get(gameId);
            vm.gameId = gameId;
            vm.gameName = meta == null ? "" : meta.gameName;
            vm.gameCode = meta == null ? "" : meta.gameCode;
            vm.providerId = meta == null ? 0L : meta.providerId;
            vm.providerName = meta == null ? "" : meta.providerName;

            out.add(vm);
        }

        return out;
    }

    private GameFilter buildGameFilter(String categoryCode, Long providerId, String q) {
        boolean hasCategory = categoryCode != null && !categoryCode.isBlank();
        boolean hasProvider = providerId != null;
        boolean hasKeyword = q != null && !q.isBlank();

        GameFilter filter = new GameFilter();
        if (!hasCategory && !hasProvider && !hasKeyword) {
            return filter;
        }

        StringBuilder sql = new StringBuilder("SELECT g.id FROM game.games g WHERE 1=1");

        if (hasCategory) {
            sql.append(" AND EXISTS (")
               .append("SELECT 1 FROM game.game_categories c ")
               .append("WHERE c.id = g.category_id ")
               .append("AND UPPER(c.code) = ")
               .append(nvarchar(categoryCode.trim().toUpperCase(Locale.ROOT)))
               .append(")");
        }

        if (hasProvider) {
            sql.append(" AND g.provider_id = ").append(providerId);
        }

        if (hasKeyword) {
            String kw = "%" + q.trim().toUpperCase(Locale.ROOT) + "%";
            sql.append(" AND (")
               .append("UPPER(g.name) LIKE ").append(nvarchar(kw))
               .append(" OR UPPER(g.code) LIKE ").append(nvarchar(kw))
               .append(")");
        }

        @SuppressWarnings("unchecked")
        List<Object> gameRows = coreEm.createNativeQuery(sql.toString()).getResultList();

        if (gameRows == null || gameRows.isEmpty()) {
            filter.forceEmpty = true;
            return filter;
        }

        List<Long> ids = new ArrayList<>();
        for (Object row : gameRows) {
            ids.add(((Number) row).longValue());
        }

        filter.historyClause = " AND r.game_id IN (" +
                ids.stream().map(String::valueOf).collect(Collectors.joining(",")) +
                ")";

        return filter;
    }

    private Map<Long, CoreGameMeta> loadGameMeta(List<Long> gameIds) {
        Map<Long, CoreGameMeta> out = new HashMap<>();
        if (gameIds.isEmpty()) {
            return out;
        }

        String sql = """
                SELECT
                    g.id,
                    ISNULL(g.name, N''),
                    ISNULL(g.code, N''),
                    ISNULL(p.name, N''),
                    ISNULL(p.id, 0)
                FROM game.games g
                LEFT JOIN game.game_providers p ON p.id = g.provider_id
                WHERE g.id IN (
                """ + gameIds.stream().map(String::valueOf).collect(Collectors.joining(",")) + ")";

        @SuppressWarnings("unchecked")
        List<Object[]> rows = coreEm.createNativeQuery(sql).getResultList();

        for (Object[] row : rows) {
            CoreGameMeta meta = new CoreGameMeta();
            meta.gameName = row[1] == null ? "" : String.valueOf(row[1]);
            meta.gameCode = row[2] == null ? "" : String.valueOf(row[2]);
            meta.providerName = row[3] == null ? "" : String.valueOf(row[3]);
            meta.providerId = row[4] == null ? 0L : ((Number) row[4]).longValue();
            out.put(((Number) row[0]).longValue(), meta);
        }

        return out;
    }

    private List<Long> extractGameIds(List<Object[]> rows) {
        List<Long> ids = new ArrayList<>();
        for (Object[] row : rows) {
            if (row[6] == null) {
                continue;
            }
            long id = ((Number) row[6]).longValue();
            if (!ids.contains(id)) {
                ids.add(id);
            }
        }
        return ids;
    }

    @Transactional(readOnly = true)
    public List<MobileGameOption> listGamesForBets() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = coreEm.createNativeQuery("""
                SELECT g.id, ISNULL(g.name, N''), ISNULL(g.code, N''),
                       ISNULL(p.id, 0), ISNULL(p.name, N'')
                FROM game.games g
                LEFT JOIN game.game_providers p ON p.id = g.provider_id
                WHERE ISNULL(g.is_active, 1) = 1
                ORDER BY p.name, g.name
                """).getResultList();
        List<MobileGameOption> out = new ArrayList<>();
        for (Object[] row : rows) {
            out.add(new MobileGameOption(
                    ((Number) row[0]).longValue(),
                    row[1] == null ? "" : String.valueOf(row[1]),
                    row[2] == null ? "" : String.valueOf(row[2]),
                    row[3] == null ? 0L : ((Number) row[3]).longValue(),
                    row[4] == null ? "" : String.valueOf(row[4])
            ));
        }
        return out;
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Timestamp timestamp) {
            return utcToVietnam(timestamp.toLocalDateTime());
        }
        if (value instanceof LocalDateTime dateTime) {
            return utcToVietnam(dateTime);
        }
        return null;
    }

    private LocalDateTime utcToVietnam(LocalDateTime utc) {
        return utc.atZone(java.time.ZoneOffset.UTC)
                .withZoneSameInstant(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))
                .toLocalDateTime();
    }

    private String nvarchar(String text) {
        return "N'" + text.replace("'", "''") + "'";
    }

    private static class GameFilter {
        private boolean forceEmpty = false;
        private String historyClause = "";
    }

    public record MobileGameOption(long id, String name, String code, long providerId, String providerName) {}

    private static class CoreGameMeta {
        private String gameName;
        private String gameCode;
        private long providerId;
        private String providerName;
    }

    public static class BetHistorySummary {
        public long totalStake;
        public long totalPayout;
        public long totalValidStake;
        public long totalProfit;
    }
}