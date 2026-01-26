package sopvn.demo.game.slots;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import sopvn.demo.core.dto.GameDetailDto;
import sopvn.demo.core.repository.GameRepository;
import sopvn.demo.core.service.JackpotService;
import sopvn.demo.core.service.PlayerSessionService;
import sopvn.demo.core.service.WalletService;

import java.sql.PreparedStatement;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class SlotsMahjongGameService {

    @PersistenceContext
    private EntityManager em;
    private final GameRepository gameRepo;
    private final PlayerSessionService playerSession;
    private final WalletService walletService;
    private final JackpotService jackpotService;
    private final MahjongSlotsEngine engine = new MahjongSlotsEngine();

    public SlotsMahjongGameService(
            GameRepository gameRepo,
            PlayerSessionService playerSession,
            WalletService walletService,
            JackpotService jackpotService
    ) {
        this.gameRepo = gameRepo;
        this.playerSession = playerSession;
        this.walletService = walletService;
        this.jackpotService = jackpotService;
    }

    public MahjongSlotsEngine getEngine() {
        return engine;
    }

    @Transactional
    public SpinResult spin(String gameCode, long totalBet, Integer lines, HttpSession session) {
        GameDetailDto game = gameRepo.findActiveGameByCode(gameCode);
        if (game == null) throw new IllegalArgumentException("Game not found/active: " + gameCode);

        if (totalBet < game.getMinBet() || totalBet > game.getMaxBet()) {
            throw new IllegalArgumentException("Bet must be between " + game.getMinBet() + " and " + game.getMaxBet());
        }

        long userId = playerSession.getOrCreateDemoUserId(session);
        long walletId = walletService.ensureWallet(userId);

        // 1) create round
        long roundNo = gameRepo.nextRoundNoForGameNoRoom(game.getId());
        long roundId = insertRound(game.getId(), roundNo);

        // 2) create bet + bet_item
        String clientReqId = UUID.randomUUID().toString();
        long betId = insertBet(roundId, userId, totalBet, clientReqId);
        insertBetItem(betId, totalBet);

        // 3) debit wallet (stake)
        walletService.debit(walletId, "BET", totalBet, "BET", betId, "bet-" + betId);

        // 4) jackpot contribution (increase pool)
        JackpotService.JackpotState jp = jackpotService.contribute(game.getId(), totalBet);

        // 5) spin engine
        MahjongSlotsEngine.SpinOutcome outcome = engine.spin(totalBet, lines);

        // 6) settle jackpot if triggered
        long jackpotPayout = 0L;
        long poolAfter = jp.poolBalance();
        if (outcome.jackpotTriggered()) {
            JackpotService.JackpotWinResult win = jackpotService.settleJackpotWin(game.getId(), roundId, userId);
            jackpotPayout = win.payout();
            poolAfter = win.carryOverPool();
        }

        long payout = outcome.winAmount() + jackpotPayout;

        // 7) update bet status + item payout
        updateBetSettled(betId);
        updateBetItemResult(betId, payout);

        // 8) update round outcome_json
        String outcomeJson = buildOutcomeJson(outcome, totalBet, payout, jackpotPayout, poolAfter, jp.contributionAmount());
        updateRoundSettled(roundId, outcomeJson);

        // 9) credit wallet (win)
        if (payout > 0) {
            walletService.credit(walletId, "WIN", payout, "ROUND", roundId, "win-" + roundId);
        }

        long balance = walletService.getAvailableBalance(walletId);
        return new SpinResult(roundId, betId, balance, payout, outcome.winAmount(), jackpotPayout, poolAfter, outcome.grid(), outcome.winningLines(), outcome.jackpotTriggered());
    }

    private long insertRound(long gameId, long roundNo) {
        Object idObj = em.createNativeQuery(
                        "INSERT INTO game.game_rounds(game_id, room_id, round_no, status) OUTPUT INSERTED.id VALUES (?, NULL, ?, N'OPEN')")
                .setParameter(1, gameId)
                .setParameter(2, roundNo)
                .getSingleResult();
        return ((Number) idObj).longValue();
    }

    private long insertBet(long roundId, long userId, long stake, String clientReqId) {
        Object idObj = em.createNativeQuery(
                        "INSERT INTO game.bets(round_id, user_id, total_stake, status, client_request_id) OUTPUT INSERTED.id VALUES (?,?,?,N'PLACED',?)")
                .setParameter(1, roundId)
                .setParameter(2, userId)
                .setParameter(3, stake)
                .setParameter(4, clientReqId)
                .getSingleResult();
        return ((Number) idObj).longValue();
    }

    private void insertBetItem(long betId, long stake) {
        em.createNativeQuery(
                        "INSERT INTO game.bet_items(bet_id, bet_type_code, selection_code, stake, odds, payout, result_status) VALUES (?,?,?,?,?,?,?)")
                .setParameter(1, betId)
                .setParameter(2, "SPIN")
                .setParameter(3, "BASE")
                .setParameter(4, stake)
                .setParameter(5, 1.0)
                .setParameter(6, 0L)
                .setParameter(7, "LOSE")
                .executeUpdate();
    }

    private void updateBetSettled(long betId) {
        em.createNativeQuery(
                        "UPDATE game.bets SET status=N'SETTLED', settled_at=SYSUTCDATETIME() WHERE id=?")
                .setParameter(1, betId)
                .executeUpdate();
    }

    private void updateBetItemResult(long betId, long payout) {
        em.createNativeQuery(
                        "UPDATE game.bet_items SET payout=?, result_status=? WHERE bet_id=?")
                .setParameter(1, payout)
                .setParameter(2, payout > 0 ? "WIN" : "LOSE")
                .setParameter(3, betId)
                .executeUpdate();
    }

    private void updateRoundSettled(long roundId, String outcomeJson) {
        em.createNativeQuery(
                        "UPDATE game.game_rounds SET status=N'SETTLED', settled_at=SYSUTCDATETIME(), outcome_json=? WHERE id=?")
                .setParameter(1, outcomeJson)
                .setParameter(2, roundId)
                .executeUpdate();
    }

    private String buildOutcomeJson(MahjongSlotsEngine.SpinOutcome o, long stake, long payout, long jackpotPayout, long poolAfter, long jpContribution) {
        // JSON thủ công để tránh phụ thuộc thư viện; đảm bảo hợp lệ ISJSON.
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        sb.append("\"engine\":\"SLOTS_MAHJONG\"");
        sb.append(",\"stake\":").append(stake);
        sb.append(",\"payout\":").append(payout);
        sb.append(",\"win\":").append(o.winAmount());
        sb.append(",\"jackpotTriggered\":").append(o.jackpotTriggered());
        sb.append(",\"jackpotPayout\":").append(jackpotPayout);
        sb.append(",\"jackpotContribution\":").append(jpContribution);
        sb.append(",\"jackpotPoolAfter\":").append(poolAfter);

        // grid
        sb.append(",\"grid\":[");
        for (int r = 0; r < o.grid().length; r++) {
            if (r > 0) sb.append(',');
            sb.append('[');
            for (int c = 0; c < o.grid()[r].length; c++) {
                if (c > 0) sb.append(',');
                sb.append('"').append(escape(o.grid()[r][c])).append('"');
            }
            sb.append(']');
        }
        sb.append(']');

        // winning lines
        sb.append(",\"winningLines\":[");
        for (int i = 0; i < o.winningLines().size(); i++) {
            var w = o.winningLines().get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
              .append("\"lineIndex\":").append(w.lineIndex())
              .append(",\"symbol\":\"").append(escape(w.symbol())).append("\"")
              .append(",\"count\":").append(w.count())
              .append(",\"payout\":").append(w.payout())
              .append('}');
        }
        sb.append(']');

        sb.append(",\"ts\":\"").append(OffsetDateTime.now().toString()).append("\"");
        sb.append('}');
        return sb.toString();
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public record SpinResult(
            long roundId,
            long betId,
            long balance,
            long payout,
            long normalWin,
            long jackpotWin,
            long jackpotPool,
            String[][] grid,
            List<MahjongSlotsEngine.WinningLine> winningLines,
            boolean jackpotTriggered
    ) {}
}
