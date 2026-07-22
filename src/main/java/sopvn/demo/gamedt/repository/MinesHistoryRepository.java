package sopvn.demo.gamedt.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.game.dto.GameRuleOddsConfig;

import java.math.BigDecimal;
import java.util.UUID;

@Repository
public class MinesHistoryRepository {

    private static final String CORE_DB = "CasinoSimPlatform_Core";
    private static final String HISTORY_DB = "CasinoSimPlatform_History";
    private final JdbcTemplate jdbcTemplate;

    public MinesHistoryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Long startBet(long userId,
                         long stake,
                         int mines,
                         int gridSize,
                         GameRuleOddsConfig config) {
        try {
            Long gameId = jdbcTemplate.query(
                    "SELECT TOP 1 id FROM [" + CORE_DB + "].[game].[games] WHERE code = N'MINES_DT_01'",
                    rs -> rs.next() ? rs.getLong(1) : null
            );
            if (gameId == null) return null;

            Long roundId = jdbcTemplate.queryForObject("""
                INSERT INTO [CasinoSimPlatform_History].[game].[game_rounds]
                (game_id, room_id, round_no, status, opened_at, outcome_json,
                 binding_id, ruleset_id, odds_profile_id,
                 rule_snapshot_json, odds_snapshot_json, config_applied_at)
                OUTPUT INSERTED.id
                VALUES (?, NULL,
                        ISNULL((SELECT MAX(round_no) + 1 FROM [CasinoSimPlatform_History].[game].[game_rounds] WHERE game_id = ? AND room_id IS NULL), 1),
                        N'OPEN', SYSUTCDATETIME(), ?, ?, ?, ?, ?, ?, SYSUTCDATETIME())
            """, Long.class,
                    gameId,
                    gameId,
                    "{\"game\":\"MINES\",\"mines\":" + mines + ",\"gridSize\":" + gridSize + "}",
                    config == null ? null : config.bindingId(),
                    config == null ? null : config.ruleSetId(),
                    config == null ? null : config.oddsProfileId(),
                    config == null ? null : config.ruleConfigJson(),
                    config == null ? null : config.oddsParamsJson());

            if (roundId == null) return null;

            return jdbcTemplate.queryForObject("""
                INSERT INTO [CasinoSimPlatform_History].[game].[bets]
                (round_id, user_id, total_stake, status, placed_at, client_request_id)
                OUTPUT INSERTED.id
                VALUES (?, ?, ?, N'PLACED', SYSUTCDATETIME(), ?)
            """, Long.class, roundId, userId, stake, "MINES_" + userId + "_" + UUID.randomUUID());
        } catch (Exception ex) {
            ex.printStackTrace();
            return null;
        }
    }

    @Transactional
    public void settleBet(Long betId, long stake, long payout, String selectionCode, BigDecimal odds, boolean win) {
        if (betId == null || betId <= 0L) return;
        try {
            jdbcTemplate.update("""
                INSERT INTO [CasinoSimPlatform_History].[game].[bet_items]
                (bet_id, bet_type_code, selection_code, stake, odds, payout, result_status)
                VALUES (?, N'MINES', ?, ?, ?, ?, ?)
            """, betId, selectionCode, stake, odds == null ? BigDecimal.ONE : odds, payout, win ? "WIN" : "LOSE");

            jdbcTemplate.update("""
                UPDATE [CasinoSimPlatform_History].[game].[bets]
                SET status = N'SETTLED', settled_at = SYSUTCDATETIME()
                WHERE id = ?
            """, betId);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }
}
