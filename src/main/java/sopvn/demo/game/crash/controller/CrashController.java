package sopvn.demo.game.crash.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.crash.service.CrashService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/games/CRASH_01")
public class CrashController {

    private final CrashService crashService;
    private final WalletService walletService;

    public CrashController(CrashService crashService, WalletService walletService) {
        this.crashService = crashService;
        this.walletService = walletService;
    }

    @GetMapping("/balance")
    public ResponseEntity<?> balance(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Vui lòng đăng nhập"));
        }

        long walletId = walletService.ensureWallet(userId);
        WalletService.WalletBalanceBreakdown balance = walletService.getBalanceBreakdown(walletId);

        return ResponseEntity.ok(Map.of(
                "userId", userId,
                "walletId", walletId,
                "balance", balance.availableBalance(),
                "availableBalance", balance.availableBalance(),
                "heldBalance", balance.heldBalance(),
                "totalBalance", balance.totalBalance()
        ));
    }

    @PostMapping("/bets")
    public ResponseEntity<?> placeBet(@RequestBody CrashService.PlaceBetRequest request,
                                      HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để đặt cược.");
        }

        return ResponseEntity.ok(crashService.placeBet(userId, request));
    }

    @PostMapping("/rounds/{roundId}/cashout")
    public ResponseEntity<?> cashout(@PathVariable Long roundId,
                                     @RequestBody CrashService.CashoutRequest request,
                                     HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để cashout.");
        }

        return ResponseEntity.ok(crashService.cashout(userId, roundId, request));
    }

    @GetMapping("/state")
    public ResponseEntity<?> state(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        return ResponseEntity.ok(crashService.getRoomSnapshot(userId));
    }

    @GetMapping("/history")
    public ResponseEntity<List<Map<String, Object>>> history() {
        return ResponseEntity.ok(crashService.getRecentHistory());
    }
}