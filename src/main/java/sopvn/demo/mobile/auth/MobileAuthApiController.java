package sopvn.demo.mobile.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.mobile.auth.dto.MobileApiMessage;
import sopvn.demo.mobile.auth.dto.MobileAuthResponse;
import sopvn.demo.mobile.auth.dto.MobileLoginRequest;
import sopvn.demo.mobile.auth.dto.MobileRefreshRequest;
import sopvn.demo.mobile.auth.dto.MobileRegisterRequest;
import sopvn.demo.mobile.auth.dto.MobileUserProfile;

import java.util.Map;

@RestController
@RequestMapping("/api/mobile/auth")
public class MobileAuthApiController {

    private final MobileAuthService mobileAuthService;

    public MobileAuthApiController(MobileAuthService mobileAuthService) {
        this.mobileAuthService = mobileAuthService;
    }

    @PostMapping("/login")
    public MobileAuthResponse login(@RequestBody MobileLoginRequest request,
                                    HttpServletRequest httpRequest) {
        return mobileAuthService.login(request, httpRequest);
    }

    @PostMapping("/register")
    public MobileAuthResponse register(@RequestBody MobileRegisterRequest request,
                                       HttpServletRequest httpRequest) {
        return mobileAuthService.register(request, httpRequest);
    }

    @PostMapping("/refresh")
    public MobileAuthResponse refresh(@RequestBody MobileRefreshRequest request,
                                      HttpServletRequest httpRequest) {
        return mobileAuthService.refresh(request, httpRequest);
    }

    @PostMapping("/logout")
    public MobileApiMessage logout(
            @RequestBody(required = false) MobileRefreshRequest request,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            HttpServletRequest httpRequest) {
        mobileAuthService.logout(request, authorization, httpRequest);
        return new MobileApiMessage(true, "Logged out from the current device.");
    }

    @GetMapping("/me")
    public MobileUserProfile me(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return mobileAuthService.me(authorization);
    }

    @ExceptionHandler(MobileAuthException.class)
    public ResponseEntity<Map<String, Object>> handleMobileAuthException(MobileAuthException ex) {
        return ResponseEntity
                .status(HttpStatus.valueOf(ex.getStatusCode()))
                .body(Map.of(
                        "status", ex.getStatusCode(),
                        "message", ex.getMessage()
                ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "status", 500,
                        "message", "Unable to process the mobile authentication request. Please try again."
                ));
    }
}