package sopvn.demo.mobile.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.client.service.UserFavoriteGameService;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.auth.MobileAuthException;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/me/favorites")
public class MobileFavoriteApiController {

    private final MobileAuthService mobileAuthService;
    private final UserFavoriteGameService userFavoriteGameService;

    public MobileFavoriteApiController(MobileAuthService mobileAuthService,
                                       UserFavoriteGameService userFavoriteGameService) {
        this.mobileAuthService = mobileAuthService;
        this.userFavoriteGameService = userFavoriteGameService;
    }

    @GetMapping("/ids")
    public ResponseEntity<?> getFavoriteIds(@RequestHeader("Authorization") String authorization) {
        try {
            MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
            long userId = claims.userId();
            return ResponseEntity.ok(Map.of(
                    "ok", true,
                    "ids", userFavoriteGameService.findFavoriteIds(userId)
            ));
        } catch (MobileAuthException ex) {
            return ResponseEntity.status(ex.getStatusCode()).body(Map.of("ok", false, "message", ex.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> getFavorites(@RequestHeader("Authorization") String authorization) {
        try {
            MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
            long userId = claims.userId();
            return ResponseEntity.ok(Map.of(
                    "ok", true,
                    "games", userFavoriteGameService.findFavorites(userId, 80)
            ));
        } catch (MobileAuthException ex) {
            return ResponseEntity.status(ex.getStatusCode()).body(Map.of("ok", false, "message", ex.getMessage()));
        }
    }

    @PostMapping("/{gameId}/toggle")
    public ResponseEntity<?> toggleFavorite(@RequestHeader("Authorization") String authorization,
                                            @PathVariable("gameId") Long gameId) {
        try {
            MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
            long userId = claims.userId();
            UserFavoriteGameService.ToggleResult result = userFavoriteGameService.toggle(userId, gameId);
            return ResponseEntity.ok(Map.of(
                    "ok", true,
                    "gameId", gameId,
                    "favorited", result.favorited(),
                    "total", result.total(),
                    "message", result.favorited()
                            ? "Added to favorites."
                            : "Removed from favorites."
            ));
        } catch (MobileAuthException ex) {
            return ResponseEntity.status(ex.getStatusCode()).body(Map.of("ok", false, "message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "message", ex.getMessage()));
        }
    }
}