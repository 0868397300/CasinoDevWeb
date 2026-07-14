package sopvn.demo.mobile.wallet;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.wallet.dto.MobileWalletResponse;

import java.util.Map;

@RestController
@RequestMapping("/api/mobile/me/wallet")
public class MobileWalletApiController {

    private final MobileAuthService mobileAuthService;
    private final WalletService walletService;

    public MobileWalletApiController(
            MobileAuthService mobileAuthService,
            WalletService walletService
    ) {
        this.mobileAuthService = mobileAuthService;
        this.walletService = walletService;
    }

    /**
     * Trả về số dư ví CHIP của chính tài khoản đang đăng nhập.
     *
     * API này đọc trực tiếp wallet.wallets — cùng nguồn dữ liệu mà Website và
     * các game service đang dùng — nên available_balance/held_balance không bị
     * tách thành số dư riêng của mobile.
     */
    @GetMapping
    public MobileWalletResponse getMyWallet(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        long walletId = walletService.ensureWallet(claims.userId());
        WalletService.WalletDetails wallet = walletService.getWalletDetails(walletId);

        return new MobileWalletResponse(
                wallet.walletId(),
                wallet.userId(),
                wallet.currencyCode(),
                wallet.availableBalance(),
                wallet.heldBalance(),
                wallet.totalBalance(),
                "ACTIVE",
                wallet.updatedAt()
        );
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
                        "message", "Không thể tải số dư ví. Vui lòng thử lại."
                ));
    }
}
