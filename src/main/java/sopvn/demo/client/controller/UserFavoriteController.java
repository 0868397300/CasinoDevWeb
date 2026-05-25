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
                            "message", "Vui lòng đăng nhập để xem game yêu thích."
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
                            "message", "Vui lòng đăng nhập để xem game yêu thích."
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
                            "message", "Bạn cần đăng nhập để yêu thích game."
                    ));
        }

        if (gameId == null || gameId <= 0) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "ok", false,
                            "message", "Game không hợp lệ."
                    ));
        }

        try {
            UserFavoriteGameService.ToggleResult result = toggleWithRetry(userId, gameId);

            Map<String, Object> body = new HashMap<>();
            body.put("ok", true);
            body.put("gameId", gameId);
            body.put("favorited", result.favorited());
            body.put("total", result.total());
            body.put("message", result.favorited() ? "Đã thêm vào game yêu thích." : "Đã bỏ khỏi game yêu thích.");

            return ResponseEntity.ok(body);
        } catch (Exception ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "ok", false,
                            "message", "Không thể cập nhật yêu thích. Vui lòng thử lại."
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

        throw last == null ? new IllegalStateException("Không thể cập nhật yêu thích.") : last;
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