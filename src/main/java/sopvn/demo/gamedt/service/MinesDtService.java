package sopvn.demo.gamedt.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.gamedt.dto.mines.MinesOpenRequest;
import sopvn.demo.gamedt.dto.mines.MinesStartRequest;
import sopvn.demo.gamedt.dto.mines.MinesStateResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MinesDtService {

    private static final int SIZE = 25;

    private final WalletService walletService;
    private final Map<Long, MinesSession> sessions = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public MinesDtService(WalletService walletService) {
        this.walletService = walletService;
    }

    public MinesStateResponse state(long userId) {
        return toResponse(userId, sessions.get(userId), "Sẵn sàng.");
    }

    @Transactional
    public MinesStateResponse start(long userId, MinesStartRequest req) {
        long bet = req.getBet();
        int mines = req.getMines();

        if (bet < 10) throw new IllegalArgumentException("Tiền cược tối thiểu là 10.");
        if (mines < 1 || mines > 24) throw new IllegalArgumentException("Số bom phải từ 1 đến 24.");

        long walletId = walletService.ensureWallet(userId);
        long balance = walletService.getAvailableBalance(walletId);

        if (balance < bet) throw new IllegalArgumentException("Không đủ chip.");

        walletService.debit(walletId, "BET", bet, "MINES", System.nanoTime(), "MINES_BET_" + userId + "_" + System.nanoTime());

        MinesSession s = new MinesSession();
        s.walletId = walletId;
        s.bet = bet;
        s.mines = mines;
        s.safeTotal = SIZE - mines;
        s.active = true;

        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) indexes.add(i);
        Collections.shuffle(indexes, random);

        for (int i = 0; i < mines; i++) {
            s.bombs.add(indexes.get(i));
        }

        sessions.put(userId, s);
        return toResponse(userId, s, "Đã bắt đầu ván mới.");
    }

    @Transactional
    public MinesStateResponse open(long userId, MinesOpenRequest req) {
        MinesSession s = sessions.get(userId);

        if (s == null || !s.active) throw new IllegalArgumentException("Chưa có ván đang chơi.");

        int index = req.getIndex();

        if (index < 0 || index >= SIZE) throw new IllegalArgumentException("Ô không hợp lệ.");
        if (s.opened.contains(index)) throw new IllegalArgumentException("Ô này đã mở rồi.");

        if (s.bombs.contains(index)) {
            s.opened.add(index);
            s.active = false;
            s.ended = true;
            s.lost = true;
            s.currentWin = 0;
            s.revealedBombs.addAll(s.bombs);
            return toResponse(userId, s, "Trúng bom! Bạn đã thua.");
        }

        s.opened.add(index);
        s.found++;

        BigDecimal multi = multiplier(s.mines, s.found);
        s.multiplier = multi;
        s.currentWin = BigDecimal.valueOf(s.bet).multiply(multi).setScale(0, RoundingMode.DOWN).longValue();

        if (s.found >= s.safeTotal) {
            walletService.credit(s.walletId, "WIN", s.currentWin, "MINES", System.nanoTime(), "MINES_WIN_" + userId + "_" + System.nanoTime());
            s.active = false;
            s.ended = true;
            s.lost = false;
            s.revealedBombs.addAll(s.bombs);
            return toResponse(userId, s, "Mở hết ô tiền! Tự động nhận thưởng.");
        }

        return toResponse(userId, s, "Mở trúng tiền. Có thể dừng để nhận thưởng.");
    }

    @Transactional
    public MinesStateResponse cashout(long userId) {
        MinesSession s = sessions.get(userId);

        if (s == null || !s.active) throw new IllegalArgumentException("Không có ván để dừng.");
        if (s.found <= 0) throw new IllegalArgumentException("Bạn cần mở ít nhất 1 ô tiền mới được dừng.");

        walletService.credit(s.walletId, "WIN", s.currentWin, "MINES", System.nanoTime(), "MINES_CASHOUT_" + userId + "_" + System.nanoTime());

        s.active = false;
        s.ended = true;
        s.lost = false;
        s.revealedBombs.addAll(s.bombs);

        return toResponse(userId, s, "Đã dừng và nhận thưởng.");
    }

    private MinesStateResponse toResponse(long userId, MinesSession s, String msg) {
        MinesStateResponse r = new MinesStateResponse();

        long walletId = walletService.ensureWallet(userId);
        r.setChipBalance(walletService.getAvailableBalance(walletId));
        r.setMessage(msg);

        if (s == null) {
            r.setActive(false);
            r.setEnded(false);
            r.setLost(false);
            r.setBet(100);
            r.setMines(5);
            r.setSafeTotal(20);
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

        BigDecimal nextMulti = multiplier(s.mines, s.found + 1);
        return BigDecimal.valueOf(s.bet).multiply(nextMulti).setScale(0, RoundingMode.DOWN).longValue();
    }

    private BigDecimal multiplier(int mines, int foundSafe) {
        if (foundSafe <= 0) return BigDecimal.ZERO;

        BigDecimal result = new BigDecimal("0.97");

        for (int i = 0; i < foundSafe; i++) {
            BigDecimal top = BigDecimal.valueOf(SIZE - i);
            BigDecimal bottom = BigDecimal.valueOf(SIZE - mines - i);
            result = result.multiply(top.divide(bottom, 12, RoundingMode.HALF_UP));
        }

        return result.setScale(2, RoundingMode.DOWN);
    }

    private static class MinesSession {
        long walletId;
        long bet;
        int mines;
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