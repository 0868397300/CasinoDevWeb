package sopvn.demo.game.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.game.dto.DemoContext;
import sopvn.demo.game.dto.GameInfo;
import sopvn.demo.game.dto.SlotsSpinResponse;
import sopvn.demo.game.repository.GameJdbcRepository;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SlotsMahjongService {

    private static final String FS_REMAIN = "SLOTS_MJ_FS_REMAIN";

    private final DemoIdentityService demoIdentityService;
    private final GameCatalogService gameCatalogService;
    private final GameJdbcRepository repo;
    private final SlotsMahjongEngine engine = new SlotsMahjongEngine();
    private final ObjectMapper mapper = new ObjectMapper();

    public SlotsMahjongService(DemoIdentityService demoIdentityService, GameCatalogService gameCatalogService, GameJdbcRepository repo) {
        this.demoIdentityService = demoIdentityService;
        this.gameCatalogService = gameCatalogService;
        this.repo = repo;
    }

    @Transactional
    public SlotsSpinResponse spin(String gameCode, long bet, HttpSession session) {
        if (bet <= 0) throw new IllegalArgumentException("Bet must be > 0");

        DemoContext demo = demoIdentityService.ensureDemoContext(session);
        GameInfo game = gameCatalogService.findByCode(gameCode);
        if (game == null) throw new IllegalArgumentException("Game not found: " + gameCode);

        if (bet < game.minBet() || bet > game.maxBet()) {
            throw new IllegalArgumentException("Bet must be in [" + game.minBet() + ", " + game.maxBet() + "]");
        }

        int fsRemain = session.getAttribute(FS_REMAIN) instanceof Integer v ? v : 0;
        boolean inFreeSpin = fsRemain > 0;

        // Create round + bet
        long roundId = repo.createRound(game.id());
        long betId = repo.createBet(roundId, demo.userId(), bet);

        // Debit stake
        repo.applyLedger(demo.walletId(), "BET", "DEBIT", bet, "BET", betId, "BET_" + betId);

        // Jackpot contribution
        double rate = repo.getJackpotRate(game.id());
        long contrib = BigDecimal.valueOf(bet)
                .multiply(BigDecimal.valueOf(rate))
                .setScale(0, RoundingMode.HALF_UP)
                .longValue();
        if (contrib > 0) repo.addJackpotContribution(game.id(), contrib);

        // Run engine
        SlotsMahjongEngine.SpinResult r = engine.spin(bet, inFreeSpin);

        // Handle free spin awards (only from base spin)
        int freeAwarded = (!inFreeSpin) ? r.freeSpinsAwarded() : 0;
        if (!inFreeSpin && freeAwarded > 0) {
            fsRemain = freeAwarded;
        }
        if (inFreeSpin) {
            fsRemain = Math.max(0, fsRemain - 1);
            // If you won extra spins during free spins, add them
            fsRemain += r.freeSpinsAwarded();
        }
        session.setAttribute(FS_REMAIN, fsRemain);

        long jackpotPool = repo.getJackpotPool(game.id());
        boolean jackpotHit = false;
        long jackpotWin = 0;

        // Jackpot win rule: very rare probability from the engine
        if (r.jackpotHit()) {
            long carry = Math.max(0, (long) Math.floor(jackpotPool * 0.10));
            jackpotWin = Math.max(0, jackpotPool - carry);
            if (jackpotWin > 0) {
                jackpotHit = true;
                repo.jackpotWinAndCarryOver(game.id(), roundId, demo.userId(), jackpotWin, carry);
                // Credit jackpot
                repo.applyLedger(demo.walletId(), "JACKPOT", "CREDIT", jackpotWin, "ROUND", roundId, "JP_" + roundId);
                jackpotPool = carry;
            }
        }

        long totalWin = r.totalWin() + jackpotWin;

        // Credit win
        if (r.totalWin() > 0) {
            repo.applyLedger(demo.walletId(), "WIN", "CREDIT", r.totalWin(), "ROUND", roundId, "WIN_" + roundId);
        }

        // Bet item + settle
        repo.createBetItem(betId, bet, totalWin, totalWin > 0 ? "WIN" : "LOSE");
        String outcomeJson = safeJson(r.publicOutcome());
        repo.settleBetAndRound(betId, roundId, outcomeJson);

        long balance = repo.getChipBalance(demo.walletId());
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
}
