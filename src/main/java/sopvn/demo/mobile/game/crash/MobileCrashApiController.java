package sopvn.demo.mobile.game.crash;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.game.crash.service.CrashService;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.wallet.exception.InsufficientChipsException;

import java.util.Map;

@RestController
@RequestMapping("/api/mobile/games/crash")
public class MobileCrashApiController {

    private final CrashService crashService;
    private final MobileAuthService mobileAuthService;

    public MobileCrashApiController(CrashService crashService,
                                    MobileAuthService mobileAuthService) {
        this.crashService = crashService;
        this.mobileAuthService = mobileAuthService;
    }

    @GetMapping("/state")
    public ResponseEntity<?> state(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        return ResponseEntity.ok(crashService.getRoomSnapshot(claims.userId()));
    }

    @GetMapping("/history")
    public ResponseEntity<?> history(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        mobileAuthService.validateAccessToken(authorization);
        return ResponseEntity.ok(Map.of("history", crashService.getRecentHistory()));
    }

    @PostMapping("/bets")
    public ResponseEntity<?> placeBet(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody CrashService.PlaceBetRequest request
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        return ResponseEntity.ok(crashService.placeBet(claims.userId(), request));
    }

    @PostMapping("/rounds/{roundId}/cashout")
    public ResponseEntity<?> cashout(
            @PathVariable Long roundId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody CrashService.CashoutRequest request
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        return ResponseEntity.ok(crashService.cashout(claims.userId(), roundId, request));
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuthException(MobileAuthException ex) {
        return ResponseEntity.status(HttpStatus.valueOf(ex.getStatusCode()))
                .body(Map.of("status", ex.getStatusCode(), "message", ex.getMessage()));
    }

    @ExceptionHandler(InsufficientChipsException.class)
    public ResponseEntity<Map<String, Object>> handleInsufficientChips(InsufficientChipsException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of(
                        "status", 409,
                        "message", "Insufficient chips. Required: " + ex.getRequired()
                                + " chips, available: " + ex.getAvailable() + " chips."
                ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest()
                .body(Map.of("status", 400, "message", ex.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("status", 409, "message", ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        ex.printStackTrace();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("status", 500, "message", "Unable to process the mobile Crash game request."));
    }
}