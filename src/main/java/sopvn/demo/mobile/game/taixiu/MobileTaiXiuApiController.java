package sopvn.demo.mobile.game.taixiu;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.game.service.TaiXiuService;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;

import java.util.Map;

@RestController
@RequestMapping("/api/mobile/games/taixiu")
public class MobileTaiXiuApiController {

    private final TaiXiuService taiXiuService;
    private final MobileAuthService mobileAuthService;

    public MobileTaiXiuApiController(
            TaiXiuService taiXiuService,
            MobileAuthService mobileAuthService
    ) {
        this.taiXiuService = taiXiuService;
        this.mobileAuthService = mobileAuthService;
    }

    @GetMapping("/rooms")
    public ResponseEntity<?> rooms() {
        return ResponseEntity.ok(Map.of(
                "rooms", taiXiuService.listRoomsSnapshot()
        ));
    }

    @GetMapping("/rooms/{roomCode}/state")
    public ResponseEntity<?> state(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        return ResponseEntity.ok(taiXiuService.getRoomStateSnapshot(roomCode, claims.userId()));
    }

    @PostMapping("/rooms/{roomCode}/bets")
    public ResponseEntity<?> placeBet(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody TaiXiuService.PlaceBetRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);

        try {
            return ResponseEntity.ok(
                    taiXiuService.placeBet(roomCode, claims.userId(), request)
            );
        } catch (IllegalArgumentException ex) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(Map.of(
                            "status", 400,
                            "message", ex.getMessage()
                    ));
        } catch (IllegalStateException ex) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(Map.of(
                            "status", 409,
                            "message", ex.getMessage()
                    ));
        }
    }

    private MobileAuthService.AccessClaims validateAccessToken(String authorization) {
        try {
            return mobileAuthService.validateAccessToken(authorization);
        } catch (MobileAuthException ex) {
            throw ex;
        }
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuthException(MobileAuthException ex) {
        return ResponseEntity
                .status(HttpStatus.valueOf(ex.getStatusCode()))
                .body(Map.of(
                        "status", ex.getStatusCode(),
                        "message", ex.getMessage()
                ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        ex.printStackTrace();

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "status", 500,
                        "message", "Unable to process the mobile Tai Xiu request."
                ));
    }
}