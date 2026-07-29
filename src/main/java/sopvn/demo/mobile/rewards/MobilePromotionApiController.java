package sopvn.demo.mobile.rewards;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.promo.service.PromotionPageService;
import sopvn.demo.promo.viewmodel.PromotionCardVm;
import sopvn.demo.promo.viewmodel.PromotionDetailVm;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/promotions")
public class MobilePromotionApiController {

    private final MobileAuthService mobileAuthService;
    private final PromotionPageService promotionPageService;

    public MobilePromotionApiController(MobileAuthService mobileAuthService,
                                       PromotionPageService promotionPageService) {
        this.mobileAuthService = mobileAuthService;
        this.promotionPageService = promotionPageService;
    }

    @GetMapping
    public Map<String, Object> getPromotions(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Long userId = tryExtractUserId(authorization);
        List<PromotionCardVm> cards = userId != null
                ? promotionPageService.getDepositPromotionCards(userId)
                : promotionPageService.getActivePromotionCards();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("promotions", cards);
        return result;
    }

    @GetMapping("/{code}")
    public Map<String, Object> getPromotionDetail(
            @PathVariable String code,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Long userId = tryExtractUserId(authorization);
        PromotionDetailVm detail = promotionPageService.getPromotionDetail(code, userId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("promotion", detail);
        return result;
    }

    @GetMapping("/me/claims")
    public Map<String, Object> getUserClaims(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        PromotionPageService.PromotionClaimProgressPageVm progress =
                promotionPageService.getClaimProgress(claims.userId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("claims", progress);
        return result;
    }

    private Long tryExtractUserId(String authorization) {
        if (authorization == null || authorization.isBlank()) {
            return null;
        }
        try {
            MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
            return claims != null ? claims.userId() : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleAuth(MobileAuthException ex) {
        return ResponseEntity.status(ex.getStatusCode())
                .body(Map.of("ok", false, "message", ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest()
                .body(Map.of("ok", false, "message", ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "ok",
                        false,
                        "message",
                        "Unable to process the promotion information. Please try again."
                ));
    }
}