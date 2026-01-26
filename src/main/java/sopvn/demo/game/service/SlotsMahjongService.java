package sopvn.demo.game.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.wallet.exception.InsufficientChipsException;
import tools.jackson.databind.ObjectMapper;
import sopvn.demo.game.dto.GameInfo;
import sopvn.demo.game.dto.SlotsSpinResponse;
import sopvn.demo.game.repository.GameJdbcRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Service
public class SlotsMahjongService {

    private static final String FS_REMAIN = "SLOTS_MJ_FS_REMAIN";
    private static final String FS_BET = "SLOTS_MJ_FS_BET";
    private static final int BUY_SCATTER_FS = 10;

    // Requested bet limits for this capstone simulation
    private static final long MIN_BET = 400L;
    private static final long MAX_BET = 40_000_000L;

    private final GameCatalogService gameCatalogService;
    private final GameJdbcRepository repo;
    private final WalletService walletService;

    private final SlotsMahjongEngine engine = new SlotsMahjongEngine();
    private final ObjectMapper mapper = new ObjectMapper();

    public SlotsMahjongService(GameCatalogService gameCatalogService, GameJdbcRepository repo, WalletService walletService) {
        this.gameCatalogService = gameCatalogService;
        this.repo = repo;
        this.walletService = walletService;
    }


    @Transactional
    public SlotsSpinResponse spin(String gameCode, long bet, boolean buyScatter, HttpSession session) {
        if (bet <= 0) throw new IllegalArgumentException("Bet must be > 0");

        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new IllegalStateException("UNAUTHENTICATED");
        }

        GameInfo game = gameCatalogService.findByCode(gameCode);
        if (game == null) throw new IllegalArgumentException("Game not found: " + gameCode);

        // Enforce per-request bounds (requested by user)
        long minBet = MIN_BET;
        long maxBet = MAX_BET;
        if (bet < minBet || bet > maxBet) {
            throw new IllegalArgumentException("Bet must be in [" + minBet + ", " + maxBet + "]");
        }

        long walletId = walletService.ensureWallet(userId);

        int fsRemain = session.getAttribute(FS_REMAIN) instanceof Integer v ? v : 0;
        Long lockedBet = session.getAttribute(FS_BET) instanceof Number n ? n.longValue() : null;

        // Buying Scatter is only allowed when NOT already in Free Spins
        if (buyScatter && fsRemain > 0) {
            throw new IllegalStateException("IN_FREE_SPIN");
        }

        boolean inFreeSpin = fsRemain > 0;

        // IMPORTANT: During Free Spins / Scatter session, bet is locked to the bet that triggered the session.
        // Even if the client changes the UI value, we must keep the bet consistent server-side.
        if (inFreeSpin) {
            if (lockedBet == null || lockedBet <= 0) {
                // fallback: lock to current request once to avoid breaking an ongoing session
                lockedBet = bet;
                session.setAttribute(FS_BET, lockedBet);
            }
            bet = lockedBet;
            buyScatter = false; // can't buy while already in FS
        }
        boolean isPurchaseSpin = buyScatter && !inFreeSpin; // "entry spin" after paying buy cost

        long available = walletService.getAvailableBalance(walletId);

        // Balance checks
        if (isPurchaseSpin) {
            long cost = safeMul(bet, 75);
            if (available < cost) {
                throw new InsufficientChipsException(cost, available);
            }
        } else if (!inFreeSpin) {
            if (available < bet) {
                throw new InsufficientChipsException(bet, available);
            }
        }

        // Create round + bet
        long roundId = repo.createRound(game.id());
        long betId = repo.createBet(roundId, userId, bet);

        // 1) Buy Scatter cost (only for purchase spin)
        if (isPurchaseSpin) {
            long cost = safeMul(bet, 75);
            if (cost > 0) {
                walletService.debit(walletId, "BUY_SCATTER", cost, "BET", betId, "BS_" + betId);
            }
        }

        // 2) Stake debit:
        // - Free spins: no stake
        // - Purchase spin: no stake (the player already paid buy cost)
        // - Base spin: debit bet
        long stakeForLedger = (inFreeSpin || isPurchaseSpin) ? 0 : bet;
        if (stakeForLedger > 0) {
            walletService.debit(walletId, "BET", stakeForLedger, "BET", betId, "BET_" + betId);
        }

        // 3) Jackpot contribution: only from base spins with stake
        if (stakeForLedger > 0) {
            double rate = repo.getJackpotRate(game.id());
            long contrib = BigDecimal.valueOf(stakeForLedger)
                    .multiply(BigDecimal.valueOf(rate))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValue();
            if (contrib > 0) repo.addJackpotContribution(game.id(), contrib);
        }

        // Run engine
        SlotsMahjongEngine.SpinResult r = engine.spin(bet, inFreeSpin, isPurchaseSpin);

        // Handle Free Spins
        int freeAwarded = 0;

        if (isPurchaseSpin) {
            // The purchase spin is a normal-looking spin (x1 ladder) but the player has already paid.
            // After that spin, enter Scatter/FreeSpins regardless, and add any awarded/retriggered FS.
            freeAwarded = BUY_SCATTER_FS + Math.max(0, r.freeSpinsAwarded());
            fsRemain = freeAwarded;
            session.setAttribute(FS_BET, bet);
        } else if (!inFreeSpin) {
            // Base spin can trigger Free Spins via Scatter
            freeAwarded = r.freeSpinsAwarded();
            if (freeAwarded > 0) {
                fsRemain = freeAwarded;
                session.setAttribute(FS_BET, bet);
            }
        } else {
            // In Free Spins: consume 1 spin, then add any retriggered free spins
            fsRemain = Math.max(0, fsRemain - 1);
            fsRemain += Math.max(0, r.freeSpinsAwarded());
        }

        session.setAttribute(FS_REMAIN, fsRemain);

        // Leaving Free Spins -> unlock bet
        if (fsRemain <= 0) {
            session.removeAttribute(FS_BET);
        }

        long jackpotPool = repo.getJackpotPool(game.id());
        boolean jackpotHit = false;
        long jackpotWin = 0;

        // Jackpot win rule: very rare probability from the engine (base spins only)
        if (!inFreeSpin && !isPurchaseSpin && r.jackpotHit()) {
            long carry = Math.max(0, (long) Math.floor(jackpotPool * 0.10));
            jackpotWin = Math.max(0, jackpotPool - carry);
            if (jackpotWin > 0) {
                jackpotHit = true;
                repo.jackpotWinAndCarryOver(game.id(), roundId, userId, jackpotWin, carry);
                jackpotPool = carry;
            }
        }

        long totalWin = r.totalWin() + jackpotWin;

        // Credit win
        if (r.totalWin() > 0) {
            walletService.credit(walletId, "WIN", r.totalWin(), "ROUND", roundId, "WIN_" + roundId);
        }
        if (jackpotWin > 0) {
            walletService.credit(walletId, "JACKPOT", jackpotWin, "ROUND", roundId, "JP_" + roundId);
        }

        // Bet item + settle
        repo.createBetItem(betId, bet, totalWin, totalWin > 0 ? "WIN" : "LOSE");
        String outcomeJson = safeJson(r.publicOutcome());
        repo.settleBetAndRound(betId, roundId, outcomeJson);

        long balance = walletService.getAvailableBalance(walletId);
        return new SlotsSpinResponse(
                gameCode,
                bet,
                totalWin,
                balance,
                jackpotPool,
                jackpotHit,
                jackpotWin,
                freeAwarded,
                fsRemain,
                r.steps()
        );
    }


    private String safeJson(Map<String, Object> data) {
        try {
            return mapper.writeValueAsString(data);
        } catch (Exception e) {
            return "{}";
        }
    }

    private long safeMul(long a, long b) {
        // Prevent overflow for very large bets
        if (a == 0 || b == 0) return 0L;
        if (a > Long.MAX_VALUE / b) return Long.MAX_VALUE;
        return a * b;
    }
}
