package sopvn.demo.gamedt.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.gamedt.dto.mines.MinesOpenRequest;
import sopvn.demo.gamedt.dto.mines.MinesStartRequest;
import sopvn.demo.gamedt.dto.mines.MinesStateResponse;
import sopvn.demo.gamedt.repository.MinesHistoryRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MinesDtService {

    private static final String GAME_CODE = "MINES_DT_01";
    private static final int SIZE = 25;

    private final WalletService walletService;
    private final MiniGameRuleConfigService ruleConfigService;
    private final MinesHistoryRepository minesHistoryRepository;
    private final Map<Long, MinesSession> sessions = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public MinesDtService(WalletService walletService,
                          MiniGameRuleConfigService ruleConfigService,
                          MinesHistoryRepository minesHistoryRepository) {
        this.walletService = walletService;
        this.ruleConfigService = ruleConfigService;
        this.minesHistoryRepository = minesHistoryRepository;
    }

    public MinesStateResponse state(long userId) {
        return toResponse(userId, sessions.get(userId), "Ready.");
    }

    @Transactional
    public MinesStateResponse start(long userId, MinesStartRequest req) {
        MiniGameRuleConfigService.MiniRuleConfig cfg = ruleConfigService.loadForNewRound(GAME_CODE);
        int gridSize = Math.max(9, cfg.intRule("gridSize", SIZE));
        int minMines = Math.max(1, cfg.intRule("minMines", 1));
        int maxMines = Math.min(gridSize - 1, cfg.intRule("maxMines", gridSize - 1));
        long minBet = Math.max(1, cfg.longRule("minBet", 10));

        long bet = req.getBet();
        int mines = req.getMines();

        if (bet < minBet) throw new IllegalArgumentException("The minimum bet is " + minBet + ".");
        if (mines < minMines || mines > maxMines) throw new IllegalArgumentException("The number of bombs must be from " + minMines + " arrive " + maxMines + ".");

        long walletId = walletService.ensureWallet(userId);
        long balance = walletService.getAvailableBalance(walletId);

        if (balance < bet) throw new IllegalArgumentException("Not enough chips.");

        walletService.debit(walletId, "BET", bet, "MINES", System.nanoTime(), "MINES_BET_" + userId + "_" + System.nanoTime());

        MinesSession s = new MinesSession();
        s.walletId = walletId;
        s.bet = bet;
        s.mines = mines;
        s.gridSize = gridSize;
        s.houseFactor = BigDecimal.valueOf(cfg.doubleOdds("houseFactor", 0.97));
        s.ruleConfig = cfg;
        s.safeTotal = gridSize - mines;
        s.active = true;
        s.betId = minesHistoryRepository.startBet(userId, bet, mines, gridSize, cfg.source());

        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < gridSize; i++) indexes.add(i);
        Collections.shuffle(indexes, random);

        for (int i = 0; i < mines; i++) {
            s.bombs.add(indexes.get(i));
        }

        sessions.put(userId, s);
        return toResponse(userId, s, "A new game has started..");
    }

    @Transactional
    public MinesStateResponse open(long userId, MinesOpenRequest req) {
        MinesSession s = sessions.get(userId);

        if (s == null || !s.active) throw new IllegalArgumentException("There is no game currently in play.");

        int index = req.getIndex();

        if (index < 0 || index >= s.gridSize) throw new IllegalArgumentException("Invalid box.");
        if (s.opened.contains(index)) throw new IllegalArgumentException("This window is already open.");

        if (s.bombs.contains(index)) {
            s.opened.add(index);
            s.active = false;
            s.ended = true;
            s.lost = true;
            s.currentWin = 0;
            s.revealedBombs.addAll(s.bombs);
            minesHistoryRepository.settleBet(s.betId, s.bet, 0L, "BOMB_" + index, s.multiplier, false);
            return toResponse(userId, s, "Hit by a bomb! You've lost.");
        }

        s.opened.add(index);
        s.found++;

        BigDecimal multi = multiplier(s.gridSize, s.mines, s.found, s.houseFactor);
        s.multiplier = multi;
        s.currentWin = BigDecimal.valueOf(s.bet).multiply(multi).setScale(0, RoundingMode.DOWN).longValue();

        if (s.found >= s.safeTotal) {
            walletService.credit(s.walletId, "WIN", s.currentWin, "MINES", System.nanoTime(), "MINES_WIN_" + userId + "_" + System.nanoTime());
            minesHistoryRepository.settleBet(s.betId, s.bet, s.currentWin, "AUTO_FULL_SAFE", s.multiplier, true);
            s.active = false;
            s.ended = true;
            s.lost = false;
            s.revealedBombs.addAll(s.bombs);
            return toResponse(userId, s, "Open all the money boxes! Receive your reward automatically.");
        }

        return toResponse(userId, s, "Open the box and win money. You can pause to claim your prize.");
    }

    @Transactional
    public MinesStateResponse cashout(long userId) {
        MinesSession s = sessions.get(userId);

        if (s == null || !s.active) throw new IllegalArgumentException("There are no boards to stop on.");
        if (s.found <= 0) throw new IllegalArgumentException("You need to open at least one money box before you can stop.");

        walletService.credit(s.walletId, "WIN", s.currentWin, "MINES", System.nanoTime(), "MINES_CASHOUT_" + userId + "_" + System.nanoTime());
        minesHistoryRepository.settleBet(s.betId, s.bet, s.currentWin, "CASHOUT_" + s.found + "_SAFE", s.multiplier, true);

        s.active = false;
        s.ended = true;
        s.lost = false;
        s.revealedBombs.addAll(s.bombs);

        return toResponse(userId, s, "Stopped and received reward.");
    }

    private MinesStateResponse toResponse(long userId, MinesSession s, String msg) {
        MiniGameRuleConfigService.MiniRuleConfig cfg = s != null && s.ruleConfig != null
                ? s.ruleConfig
                : ruleConfigService.load(GAME_CODE);
        MinesStateResponse r = new MinesStateResponse();
        r.setRuleConfig(cfg.payload());

        long walletId = walletService.ensureWallet(userId);
        r.setChipBalance(walletService.getAvailableBalance(walletId));
        r.setMessage(msg);

        if (s == null) {
            r.setActive(false);
            r.setEnded(false);
            r.setLost(false);
            r.setBet(100);
            r.setMines(5);
            int gridSize = Math.max(9, cfg.intRule("gridSize", SIZE));
            r.setSafeTotal(gridSize - r.getMines());
            r.setFound(0);
            r.setCurrentWin(0);
            r.setNextWin(0);
            r.setMultiplier(BigDecimal.ZERO);
            return r;
        }

        r.setActive(s.active);
        r.setEnded(s.ended);
        r.setLost(s.lost);
        r.setBet(s.bet);
        r.setMines(s.mines);
        r.setFound(s.found);
        r.setSafeTotal(s.safeTotal);
        r.setMultiplier(s.multiplier);
        r.setCurrentWin(s.currentWin);
        r.setNextWin(nextWin(s));
        r.setOpened(new ArrayList<>(s.opened));
        r.setRevealedBombs(new ArrayList<>(s.revealedBombs));

        return r;
    }

    private long nextWin(MinesSession s) {
        if (s == null || !s.active || s.found >= s.safeTotal) return 0;

        BigDecimal nextMulti = multiplier(s.gridSize, s.mines, s.found + 1, s.houseFactor);
        return BigDecimal.valueOf(s.bet).multiply(nextMulti).setScale(0, RoundingMode.DOWN).longValue();
    }

    private BigDecimal multiplier(int gridSize, int mines, int foundSafe, BigDecimal houseFactor) {
        if (foundSafe <= 0) return BigDecimal.ZERO;

        BigDecimal result = houseFactor == null ? new BigDecimal("0.97") : houseFactor;

        for (int i = 0; i < foundSafe; i++) {
            BigDecimal top = BigDecimal.valueOf(gridSize - i);
            BigDecimal bottom = BigDecimal.valueOf(gridSize - mines - i);
            result = result.multiply(top.divide(bottom, 12, RoundingMode.HALF_UP));
        }

        return result.setScale(2, RoundingMode.DOWN);
    }

    private static class MinesSession {
        long walletId;
        Long betId;
        long bet;
        int mines;
        int gridSize = SIZE;
        BigDecimal houseFactor = new BigDecimal("0.97");
        MiniGameRuleConfigService.MiniRuleConfig ruleConfig;
        int safeTotal;
        int found;
        boolean active;
        boolean ended;
        boolean lost;
        long currentWin;
        BigDecimal multiplier = BigDecimal.ZERO;
        Set<Integer> bombs = new HashSet<>();
        List<Integer> opened = new ArrayList<>();
        List<Integer> revealedBombs = new ArrayList<>();
    }
}