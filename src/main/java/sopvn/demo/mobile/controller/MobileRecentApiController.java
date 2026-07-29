package sopvn.demo.mobile.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.client.repository.UserRecentGameRepository;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.auth.MobileAuthException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/me/recent")
public class MobileRecentApiController {

    private final MobileAuthService mobileAuthService;
    private final UserRecentGameRepository userRecentGameRepository;
    private final JdbcTemplate jdbcTemplate;

    public MobileRecentApiController(MobileAuthService mobileAuthService,
                                     UserRecentGameRepository userRecentGameRepository,
                                     JdbcTemplate jdbcTemplate) {
        this.mobileAuthService = mobileAuthService;
        this.userRecentGameRepository = userRecentGameRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public ResponseEntity<?> getRecentGames(@RequestHeader("Authorization") String authorization) {
        try {
            MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
            long userId = claims.userId();
            return ResponseEntity.ok(Map.of(
                    "ok", true,
                    "games", userRecentGameRepository.findLatest(userId, 10)
            ));
        } catch (MobileAuthException ex) {
            return ResponseEntity.status(ex.getStatusCode()).body(Map.of("ok", false, "message", ex.getMessage()));
        }
    }

    @PostMapping
    public ResponseEntity<?> recordRecentGame(@RequestHeader("Authorization") String authorization,
                                              @RequestBody Map<String, Object> body) {
        try {
            MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
            long userId = claims.userId();

            Object gameIdObj = body.get("gameId");
            if (gameIdObj == null) {
                return ResponseEntity.badRequest().body(Map.of(
                        "ok", false,
                        "message", "The gameId is missing from the request."
                ));
            }

            long gameId = ((Number) gameIdObj).longValue();
            String gameCode = null;
            try {
                gameCode = jdbcTemplate.queryForObject(
                        "SELECT code FROM game.games WHERE id = ? AND status = N'ACTIVE'",
                        String.class,
                        gameId
                );
            } catch (Exception ex) {
                // The game does not exist or is hidden.
                return ResponseEntity.badRequest().body(Map.of(
                        "ok", false,
                        "message", "The game does not exist or is currently unavailable."
                ));
            }

            userRecentGameRepository.touchByCode(userId, gameCode);
            return ResponseEntity.ok(Map.of(
                    "ok", true,
                    "message", "The game history has been recorded."
            ));
        } catch (MobileAuthException ex) {
            return ResponseEntity.status(ex.getStatusCode()).body(Map.of("ok", false, "message", ex.getMessage()));
        }
    }
}