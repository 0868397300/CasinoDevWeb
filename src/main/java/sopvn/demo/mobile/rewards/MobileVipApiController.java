package sopvn.demo.mobile.rewards;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.client.service.VipCenterService;
import sopvn.demo.client.viewmodel.VipCenterVm;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/mobile/me/vip")
public class MobileVipApiController {

    private final MobileAuthService mobileAuthService;
    private final VipCenterService vipCenterService;

    public MobileVipApiController(MobileAuthService mobileAuthService,
                                   VipCenterService vipCenterService) {
        this.mobileAuthService = mobileAuthService;
        this.vipCenterService = vipCenterService;
    }

    @GetMapping
    public Map<String, Object> getVipStatus(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        VipCenterVm vipData = vipCenterService.build(claims.userId());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("vip", vipData);
        return result;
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
                        "Unable to retrieve VIP information. Please try again."
                ));
    }
}