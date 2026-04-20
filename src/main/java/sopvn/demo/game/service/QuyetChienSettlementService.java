package sopvn.demo.game.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.dto.GameInfo;
import sopvn.demo.game.dto.qc.QcSettleRequest;
import sopvn.demo.game.repository.GameJdbcRepository;
import sopvn.demo.wallet.exception.InsufficientChipsException;

import java.util.Objects;
import java.util.UUID;

/**
 * Settlement (ledger + audit) for Quyết chiến (QC_01).
 *
 * This keeps the client visual/engine intact but guarantees:
 * - wallet.wallet is updated in SQL (via stored procedures)
 * - game_rounds / game_bets are recorded consistently
 */
@Service
public class QuyetChienSettlementService {

    private static final String GAME_CODE = "QC_01";
    private static final int BUY_COST_X = 50;
    private static final long MIN_BET = 1L;
    private static final long MAX_BET = 40_000L;

    private final GameCatalogService gameCatalogService;
    private final GameJdbcRepository repo;
    private final WalletService walletService;
    private final LeaderBoardService leaderBoardService;

    public QuyetChienSettlementService(GameCatalogService gameCatalogService,
                                      GameJdbcRepository repo,
                                      WalletService walletService,
                                      LeaderBoardService leaderBoardService) {
        this.gameCatalogService = gameCatalogService;
        this.repo = repo;
        this.walletService = walletService;
        this.leaderBoardService = leaderBoardService;
    }

    public record Result(
            long roundId,
            long betId,
            long bet,
            long debit,
            long credit,
            long balanceAfter
    ) {}

    @Transactional
    public Result settle(QcSettleRequest req, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) throw new IllegalStateException("UNAUTHENTICATED");

        if (req == null) throw new IllegalArgumentException("Request is required");
        if (req.bet() <= 0) throw new IllegalArgumentException("Bet must be > 0");
        if (req.totalWin() < 0) throw new IllegalArgumentException("totalWin must be >= 0");

        GameInfo game = gameCatalogService.findByCode(GAME_CODE);
        if (game == null) throw new IllegalArgumentException("Game not found: " + GAME_CODE);

        long betUsed = Math.max(MIN_BET, Math.min(MAX_BET, req.bet()));
        if (betUsed < MIN_BET || betUsed > MAX_BET) {
            throw new IllegalArgumentException("Bet must be in [" + MIN_BET + ", " + MAX_BET + "]");
        }

        String spinId = (req.clientSpinId() == null || req.clientSpinId().isBlank())
                ? UUID.randomUUID().toString()
                : req.clientSpinId().trim();

        long walletId = walletService.ensureWallet(userId);
        long available = walletService.getAvailableBalance(walletId);

        long debit;
        if (req.buyFeature() && !req.inFreeSpins()) {
            debit = safeMul(betUsed, BUY_COST_X);
        } else if (req.inFreeSpins()) {
            debit = 0;
        } else {
            debit = betUsed;
        }

        if (available < debit) throw new InsufficientChipsException(debit, available);

        long roundId = repo.createRound(game.id());
        long betId = repo.createBet(roundId, userId, betUsed);

        if (debit > 0) {
            String type = (req.buyFeature() && !req.inFreeSpins()) ? "BUY_FS" : "BET";
            walletService.debit(walletId, type, debit, "BET", betId, "QC_STL_D_" + spinId);
        }

        long credit = req.totalWin();
        if (credit > 0) {
            walletService.credit(walletId, "WIN", credit, "ROUND", roundId, "QC_STL_C_" + spinId);
        }

        repo.createBetItem(betId, betUsed, credit, credit > 0 ? "WIN" : "LOSE");
        repo.settleBetAndRound(betId, roundId,
                "{\"game\":\"QC_01\",\"clientSpinId\":\"" + escapeJson(spinId) + "\"}");

        if (credit > 0) {
            leaderBoardService.rebuildDailyLeaderboardByPayout(GAME_CODE);
        }
        long balanceAfter = walletService.getAvailableBalance(walletId);
        return new Result(roundId, betId, betUsed, debit, credit, balanceAfter);
    }

    private static long safeMul(long a, long b) {
        if (a == 0 || b == 0) return 0L;
        if (a > Long.MAX_VALUE / b) return Long.MAX_VALUE;
        return a * b;
    }

    private static String escapeJson(String s) {
        // minimal escaping for audit payload
        return Objects.toString(s, "").replace("\\", "\\\\").replace("\"", "\\\"");
    }
}