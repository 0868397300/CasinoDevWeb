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
import sopvn.demo.gamedt.service.MiniGameRuleConfigService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class SlotsMahjongService {

    private static final String FS_REMAIN = "SLOTS_MJ_FS_REMAIN";
    private static final String FS_BET = "SLOTS_MJ_FS_BET";
    private static final int BUY_SCATTER_FS = 10;

    // 1 chip = 1.000 VND -> bet range is scaled down compared to the old 1:1 setup
    private static final long MIN_BET = 1L;
    private static final long MAX_BET = 40_000L;

    private final GameCatalogService gameCatalogService;
    private final GameJdbcRepository repo;
    private final WalletService walletService;
    private final LeaderBoardService leaderBoardService;
    private final MiniGameRuleConfigService ruleConfigService;

    private final SlotsMahjongEngine engine = new SlotsMahjongEngine();
    private final ObjectMapper mapper = new ObjectMapper();
    private final ConcurrentHashMap<String, AtomicBoolean> spinGuards = new ConcurrentHashMap<>();

    public SlotsMahjongService(GameCatalogService gameCatalogService,
                               GameJdbcRepository repo,
                               WalletService walletService,
                               LeaderBoardService leaderBoardService,
                               MiniGameRuleConfigService ruleConfigService) {
        this.gameCatalogService = gameCatalogService;
        this.repo = repo;
        this.walletService = walletService;
        this.leaderBoardService = leaderBoardService;
        this.ruleConfigService = ruleConfigService;
    }

    @Transactional
    public SlotsSpinResponse spin(String gameCode, long bet, boolean buyScatter, HttpSession session) {
        AtomicBoolean guard = spinGuards.computeIfAbsent(session.getId(), key -> new AtomicBoolean(false));
        if (!guard.compareAndSet(false, true)) {
            throw new IllegalStateException("SPIN_IN_PROGRESS");
        }
        try {
            return spinInternal(gameCode, bet, buyScatter, session);
        } finally {
            guard.set(false);
        }
    }

    private SlotsSpinResponse spinInternal(String gameCode, long bet, boolean buyScatter, HttpSession session) {
        if (bet <= 0) throw new IllegalArgumentException("Bet must be > 0");

        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new IllegalStateException("UNAUTHENTICATED");
        }

        GameInfo game = gameCatalogService.findByCode(gameCode);
        if (game == null) throw new IllegalArgumentException("Game not found: " + gameCode);

        MiniGameRuleConfigService.MiniRuleConfig dynamicCfg = ruleConfigService.loadForNewRound(gameCode);

        // Enforce per-request bounds from DB config, fallback to legacy constants.
        long minBet = dynamicCfg.longRule("minBet", MIN_BET);
        long maxBet = dynamicCfg.longRule("maxBet", MAX_BET);
        if (bet < minBet || bet > maxBet) {
            throw new IllegalArgumentException("Bet must be in [" + minBet + ", " + maxBet + "]");
        }

        long walletId = walletService.ensureWallet(userId);

        int fsRemain = session.getAttribute(FS_REMAIN) instanceof Integer v ? v : 0;
        final int freeSpinsBefore = Math.max(0, fsRemain);
        final boolean wasInFreeSpins = freeSpinsBefore > 0;
        Long lockedBet = session.getAttribute(FS_BET) instanceof Number n ? n.longValue() : null;

        // Buying Scatter is only allowed when NOT already in Free Spins
        if (buyScatter && fsRemain > 0) {
            throw new IllegalStateException("IN_FREE_SPIN");
        }

        boolean inFreeSpin = wasInFreeSpins;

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
            long cost = safeMul(bet, dynamicCfg.longRule("buyFeatureCostX", 75L));
            if (available < cost) {
                throw new InsufficientChipsException(cost, available);
            }
        } else if (!inFreeSpin) {
            if (available < bet) {
                throw new InsufficientChipsException(bet, available);
            }
        }

        // Create round + bet
        long roundId = repo.createRound(game.id(), dynamicCfg.source());
        long betId = repo.createBet(roundId, userId, bet);

        // 1) Buy Scatter cost (only for purchase spin)
        if (isPurchaseSpin) {
            long cost = safeMul(bet, dynamicCfg.longRule("buyFeatureCostX", 75L));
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

        OddsBias bias = resolveBias(repo.findPrimaryRoleId(userId));

        // Run engine with a small role-based bias:
        // - role_id = 1  => harder (pick the weaker of 2 candidates)
        // - role_id = 4  => easier (pick the stronger of 2 candidates)
        SlotsMahjongEngine.SpinResult r = spinWithBias(bet, inFreeSpin, isPurchaseSpin, bias, dynamicCfg);

        // Authoritative Free Spins transition (same idea as Quyết Chiến):
        // - A base/purchase spin can TRIGGER a new session.
        // - A spin that started inside Free Spins can only RETRIGGER by adding turns
        //   to the current counter; it must never start a second overlapping session.
        int freeAwarded = 0;
        boolean freeSpinsTriggered = false;
        boolean freeSpinsRetriggered = false;
        int engineAward = Math.max(0, r.freeSpinsAwarded());

        if (isPurchaseSpin) {
            freeAwarded = BUY_SCATTER_FS + engineAward;
            fsRemain = freeAwarded;
            freeSpinsTriggered = freeAwarded > 0;
            session.setAttribute(FS_BET, bet);
        } else if (!wasInFreeSpins) {
            freeAwarded = engineAward;
            if (freeAwarded > 0) {
                fsRemain = freeAwarded;
                freeSpinsTriggered = true;
                session.setAttribute(FS_BET, bet);
            } else {
                fsRemain = 0;
            }
        } else {
            // Consume exactly one existing turn, then append the retrigger award.
            freeAwarded = engineAward;
            fsRemain = Math.max(0, freeSpinsBefore - 1) + freeAwarded;
            freeSpinsRetriggered = freeAwarded > 0;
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
        if (!inFreeSpin && !isPurchaseSpin && allowJackpot(r.jackpotHit(), bias)) {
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

        if (totalWin > 0) {
            leaderBoardService.rebuildDailyLeaderboardByPayout(gameCode);
        }
        long balance = walletService.getAvailableBalance(walletId);
        return new SlotsSpinResponse(
                gameCode,
                bet,
                totalWin,
                balance,
                jackpotPool,
                jackpotHit,
                jackpotWin,
                freeSpinsBefore,
                wasInFreeSpins,
                freeAwarded,
                fsRemain,
                freeSpinsTriggered,
                freeSpinsRetriggered,
                r.steps(),
                dynamicCfg.payload()
        );
    }

    public Map<String, Object> state(String gameCode, HttpSession session) {
        int fsRemain = session.getAttribute(FS_REMAIN) instanceof Integer v ? v : 0;
        Long lockedBet = session.getAttribute(FS_BET) instanceof Number n ? n.longValue() : null;
        MiniGameRuleConfigService.MiniRuleConfig dynamicCfg = ruleConfigService.load(gameCode);
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        out.put("gameCode", gameCode);
        out.put("freeSpinsRemaining", fsRemain);
        out.put("lockedBet", lockedBet);
        out.put("inFreeSpins", fsRemain > 0);
        out.put("ruleConfig", dynamicCfg.payload());
        return out;
    }

    private enum OddsBias { HARD, NORMAL, EASY }

    private OddsBias resolveBias(Long roleId) {
        if (roleId == null) return OddsBias.NORMAL;
        if (roleId == 1L) return OddsBias.HARD;
        if (roleId == 4L) return OddsBias.EASY;
        return OddsBias.NORMAL;
    }

    private SlotsMahjongEngine.SpinResult spinWithBias(long bet, boolean inFreeSpin, boolean isPurchaseSpin, OddsBias bias, MiniGameRuleConfigService.MiniRuleConfig dynamicCfg) {
        SlotsMahjongEngine.SpinResult first = engine.spin(bet, inFreeSpin, isPurchaseSpin, dynamicCfg.rule(), dynamicCfg.odds());
        if (bias == OddsBias.NORMAL) return first;

        SlotsMahjongEngine.SpinResult second = engine.spin(bet, inFreeSpin, isPurchaseSpin, dynamicCfg.rule(), dynamicCfg.odds());
        long s1 = score(first, bet);
        long s2 = score(second, bet);

        return switch (bias) {
            case HARD -> (s1 <= s2) ? first : second;
            case EASY -> (s1 >= s2) ? first : second;
            default -> first;
        };
    }

    private long score(SlotsMahjongEngine.SpinResult r, long bet) {
        long score = Math.max(0L, r.totalWin());
        score += Math.max(0L, r.freeSpinsAwarded()) * Math.max(1L, bet) * 4L;
        if (r.jackpotHit()) score += Math.max(1L, bet) * 500L;
        return score;
    }

    private boolean allowJackpot(boolean engineJackpotHit, OddsBias bias) {
        if (!engineJackpotHit) return false;
        double gate = switch (bias) {
            case HARD -> 0.55d;
            case EASY -> 1.00d;
            default -> 0.85d;
        };
        return Math.random() < gate;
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