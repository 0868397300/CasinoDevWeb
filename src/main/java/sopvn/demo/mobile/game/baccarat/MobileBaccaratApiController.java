package sopvn.demo.mobile.game.baccarat;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.game.service.BaccaratAiService;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;

import java.util.Map;

@RestController
@RequestMapping("/api/mobile/games/baccarat")
public class MobileBaccaratApiController {

    private final BaccaratAiService baccaratAiService;
    private final MobileAuthService mobileAuthService;

    public MobileBaccaratApiController(
            BaccaratAiService baccaratAiService,
            MobileAuthService mobileAuthService
    ) {
        this.baccaratAiService = baccaratAiService;
        this.mobileAuthService = mobileAuthService;
    }

    @GetMapping("/tables")
    public ResponseEntity<?> tables(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        validateAccessToken(authorization);
        return ResponseEntity.ok(Map.of(
                "tables", baccaratAiService.listTablesSnapshot()
        ));
    }

    @GetMapping("/tables/{roomCode}/state")
    public ResponseEntity<?> state(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        return ResponseEntity.ok(
                baccaratAiService.getRoomStateSnapshot(roomCode, claims.userId())
        );
    }

    @PostMapping("/tables/{roomCode}/bets")
    public ResponseEntity<?> placeBet(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody BaccaratAiService.PlaceBetRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        try {
            return ResponseEntity.ok(
                    baccaratAiService.placeBet(roomCode, claims.userId(), request)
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
        return mobileAuthService.validateAccessToken(authorization);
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
                        "message", "Unable to process the mobile Baccarat request."
                ));
    }
}