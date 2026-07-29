package sopvn.demo.client.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.client.service.UserFavoriteGameService;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/me/favorites")
public class UserFavoriteController {

    private final UserFavoriteGameService userFavoriteGameService;

    public UserFavoriteController(UserFavoriteGameService userFavoriteGameService) {
        this.userFavoriteGameService = userFavoriteGameService;
    }

    @GetMapping("/ids")
    public ResponseEntity<?> ids(HttpSession session) {
        Long userId = AuthSession.getUserId(session);

        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "ok", false,
                            "loginRequired", true,
                            "message", "Please log in to view your favorite games."
                    ));
        }

        return ResponseEntity.ok(Map.of(
                "ok", true,
                "ids", userFavoriteGameService.findFavoriteIds(userId)
        ));
    }

    @GetMapping
    public ResponseEntity<?> list(HttpSession session) {
        Long userId = AuthSession.getUserId(session);

        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "ok", false,
                            "loginRequired", true,
                            "message", "Please log in to view your favorite games."
                    ));
        }

        return ResponseEntity.ok(Map.of(
                "ok", true,
                "games", userFavoriteGameService.findFavorites(userId, 80)
        ));
    }

    @PostMapping("/{gameId}/toggle")
    public ResponseEntity<?> toggle(HttpSession session,
                                    @PathVariable("gameId") Long gameId) {
        Long userId = AuthSession.getUserId(session);

        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "ok", false,
                            "loginRequired", true,
                            "message", "You need to log in to add games to your favorites."
                    ));
        }

        if (gameId == null || gameId <= 0) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "ok", false,
                            "message", "Invalid game."
                    ));
        }

        try {
            UserFavoriteGameService.ToggleResult result = toggleWithRetry(userId, gameId);

            Map<String, Object> body = new HashMap<>();
            body.put("ok", true);
            body.put("gameId", gameId);
            body.put("favorited", result.favorited());
            body.put("total", result.total());
            body.put("message", result.favorited() ? "Added to favorite games." : "Removed from favorite games.");

            return ResponseEntity.ok(body);
        } catch (Exception ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "ok", false,
                            "message", "Unable to update favorites. Please try again."
                    ));
        }
    }
    private UserFavoriteGameService.ToggleResult toggleWithRetry(Long userId, Long gameId) {
        RuntimeException last = null;

        for (int i = 0; i < 3; i++) {
            try {
                return userFavoriteGameService.toggle(userId, gameId);
            } catch (RuntimeException ex) {
                last = ex;

                if (!isSqlDeadlock(ex)) {
                    throw ex;
                }

                try {
                    Thread.sleep(90L + (i * 120L));
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                    throw ex;
                }
            }
        }

        throw last == null ? new IllegalStateException("Unable to update favorites.") : last;
    }

    private boolean isSqlDeadlock(Throwable ex) {
        Throwable current = ex;

        while (current != null) {
            String message = current.getMessage();

            if (message != null) {
                String lower = message.toLowerCase();
                if (lower.contains("deadlock") || lower.contains("transaction (process id")) {
                    return true;
                }
            }

            current = current.getCause();
        }

        return false;
    }

}