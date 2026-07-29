package sopvn.demo.client.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.core.service.PlayerSessionService;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.slots.SlotsMahjongGameService;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class GameApiController {

    private final PlayerSessionService playerSession;
    private final WalletService walletService;
    private final SlotsMahjongGameService slotsMahjong;

    public GameApiController(PlayerSessionService playerSession,
                             WalletService walletService,
                             SlotsMahjongGameService slotsMahjong) {
        this.playerSession = playerSession;
        this.walletService = walletService;
        this.slotsMahjong = slotsMahjong;
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpSession session) {
        // Login required
        long userId = playerSession.requireUserId(session);
        long walletId = walletService.ensureWallet(userId);
        WalletService.WalletBalanceBreakdown balance = walletService.getBalanceBreakdown(walletId);

        Map<String, Object> res = new HashMap<>();
        res.put("userId", userId);
        res.put("balance", balance.availableBalance()); // keep the existing key for games currently using it
        res.put("availableBalance", balance.availableBalance());
        res.put("heldBalance", balance.heldBalance());
        res.put("totalBalance", balance.totalBalance());
        return res;
    }

    public record SpinRequest(long bet, Integer lines) {}

    @PostMapping("/games/{code}/spin")
    public Map<String, Object> spin(@PathVariable("code") String code,
                                    @RequestBody SpinRequest req,
                                    HttpSession session) {
        if (req == null || req.bet() <= 0) {
            throw new BadRequest("Bet must be > 0");
        }

        // currently only the "Mahjong Ways" demo is supported
        if (!"SLOTS_MJ_01".equalsIgnoreCase(code)) {
            throw new BadRequest("Game is not supported: " + code);
        }

        var r = slotsMahjong.spin(code, req.bet(), req.lines(), session);

        Map<String, Object> res = new HashMap<>();
        res.put("roundId", r.roundId());
        res.put("betId", r.betId());
        res.put("balance", r.balance());
        res.put("payout", r.payout());
        res.put("normalWin", r.normalWin());
        res.put("jackpotWin", r.jackpotWin());
        res.put("jackpotPool", r.jackpotPool());
        res.put("grid", r.grid());
        res.put("winningLines", r.winningLines());
        res.put("jackpotTriggered", r.jackpotTriggered());
        return res;
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    static class BadRequest extends RuntimeException {
        public BadRequest(String message) { super(message); }
    }
}