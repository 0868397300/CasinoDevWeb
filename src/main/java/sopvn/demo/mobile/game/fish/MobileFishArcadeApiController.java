package sopvn.demo.mobile.game.fish;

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
import sopvn.demo.game.service.FishArcadeService;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Native API for the Fish Shooting game on Flutter.
 *
 * The client only sends actions such as firing, changing the cannon, enabling
 * auto-fire, and using skills. Fish deaths, payouts, jackpots, and chip
 * deductions or credits are all handled by FishArcadeService on the server,
 * exactly like on the website.
 */
@RestController
@RequestMapping("/api/mobile/games/fish")
public class MobileFishArcadeApiController {

    private final FishArcadeService fishArcadeService;
    private final MobileAuthService mobileAuthService;

    public MobileFishArcadeApiController(
            FishArcadeService fishArcadeService,
            MobileAuthService mobileAuthService
    ) {
        this.fishArcadeService = fishArcadeService;
        this.mobileAuthService = mobileAuthService;
    }

    @GetMapping("/rooms")
    public ResponseEntity<?> rooms(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        validateAccessToken(authorization);
        return ResponseEntity.ok(Map.of("rooms", fishArcadeService.listRoomsSnapshot()));
    }

    @PostMapping("/rooms/{roomCode}/join")
    public ResponseEntity<?> join(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        fishArcadeService.prepareRoom(roomCode, claims.userId());
        return ResponseEntity.ok(fishArcadeService.getMobileRoomStateSnapshot(roomCode, claims.userId()));
    }

    @GetMapping("/rooms/{roomCode}/state")
    public ResponseEntity<?> state(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        return ResponseEntity.ok(fishArcadeService.getMobileRoomStateSnapshot(roomCode, claims.userId()));
    }

    @PostMapping("/rooms/{roomCode}/fire")
    public ResponseEntity<?> fire(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) FishArcadeService.FishFireRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        FishArcadeService.FishFireResponse result = fishArcadeService.fire(roomCode, claims.userId(), request);
        return ResponseEntity.ok(actionPayload(
                roomCode,
                claims.userId(),
                result.killed() ? "Fish defeated" : "Fire",
                result.announcement(),
                result.payout() + result.jackpotWin() - result.bulletCost(),
                result
        ));
    }

    @PostMapping("/rooms/{roomCode}/cannon")
    public ResponseEntity<?> cannon(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) FishArcadeService.CannonRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        return ResponseEntity.ok(fishArcadeService.updateCannonLevel(roomCode, claims.userId(), request));
    }

    @PostMapping("/rooms/{roomCode}/auto")
    public ResponseEntity<?> auto(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) FishArcadeService.ToggleRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        return ResponseEntity.ok(fishArcadeService.toggleAuto(roomCode, claims.userId(), request));
    }

    @PostMapping("/rooms/{roomCode}/lock")
    public ResponseEntity<?> lock(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody(required = false) FishArcadeService.ToggleRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        return ResponseEntity.ok(fishArcadeService.toggleLock(roomCode, claims.userId(), request));
    }

    @PostMapping("/rooms/{roomCode}/target")
    public ResponseEntity<?> target(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody FishArcadeService.LockTargetRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        return ResponseEntity.ok(fishArcadeService.lockTarget(roomCode, claims.userId(), request));
    }

    @PostMapping("/rooms/{roomCode}/skill")
    public ResponseEntity<?> skill(
            @PathVariable String roomCode,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody FishArcadeService.FishSkillRequest request
    ) {
        MobileAuthService.AccessClaims claims = validateAccessToken(authorization);
        FishArcadeService.FishSkillResponse result = fishArcadeService.useSkill(roomCode, claims.userId(), request);
        return ResponseEntity.ok(actionPayload(
                roomCode,
                claims.userId(),
                result.skillName(),
                result.announcement(),
                result.payout(),
                result
        ));
    }

    private Map<String, Object> actionPayload(
            String roomCode,
            long userId,
            String title,
            String message,
            long delta,
            Object result
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ok", true);
        payload.put("title", title);
        payload.put("message", message);
        payload.put("delta", delta);
        Map<String, Object> playerState = null;
        if (result instanceof FishArcadeService.FishFireResponse fireResult) {
            playerState = fireResult.playerState();
        } else if (result instanceof FishArcadeService.FishSkillResponse skillResult) {
            playerState = skillResult.playerState();
        }
        payload.put("state", fishArcadeService.getMobileActionStateSnapshot(roomCode, playerState));
        payload.put("result", result);
        return payload;
    }

    private MobileAuthService.AccessClaims validateAccessToken(String authorization) {
        return mobileAuthService.validateAccessToken(authorization);
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuthException(MobileAuthException ex) {
        return ResponseEntity
                .status(HttpStatus.valueOf(ex.getStatusCode()))
                .body(Map.of("status", ex.getStatusCode(), "message", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Map.of("status", 400, "message", ex.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(IllegalStateException ex) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(Map.of("status", 409, "message", ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        ex.printStackTrace();
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "status",
                        500,
                        "message",
                        "Unable to process the mobile Fish Shooting game request."
                ));
    }
}