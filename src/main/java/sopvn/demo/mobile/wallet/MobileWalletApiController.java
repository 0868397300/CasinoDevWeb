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
import sopvn.demo.mobile.wallet.dto.MobileWalletHoldResponse;

import java.util.List;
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
        List<MobileWalletHoldResponse> holds = walletService.getWalletHolds(walletId).stream()
                .map(hold -> new MobileWalletHoldResponse(
                        hold.id(), hold.holdType(), hold.amount(), hold.status(),
                        hold.refType(), refTypeLabel(hold.refType()), reasonLabel(hold.holdType()),
                        statusLabel(hold.status()), hold.refId(), hold.createdAt(), hold.releasedAt()
                ))
                .toList();

        return new MobileWalletResponse(
                wallet.walletId(),
                wallet.userId(),
                wallet.currencyCode(),
                wallet.availableBalance(),
                wallet.heldBalance(),
                wallet.totalBalance(),
                "ACTIVE",
                wallet.updatedAt(),
                holds
        );
    }

    private String refTypeLabel(String value) {
        if (value == null) return "Tham chiếu";
        return switch (value.trim().toUpperCase()) {
            case "WITHDRAW_REQUEST", "WITHDRAW_ORDER" -> "Lệnh rút tiền";
            case "DEPOSIT_ORDER" -> "Đơn nạp";
            case "BET", "BET_ORDER" -> "Lệnh cược";
            case "GAME_ROUND", "ROUND" -> "Ván game";
            case "PROMOTION", "PROMO_REWARD", "USER_PROMOTION" -> "Khuyến mãi";
            case "WALLET_HOLD" -> "Khoản giữ chip";
            default -> "Tham chiếu";
        };
    }

    private String reasonLabel(String value) {
        if (value == null) return "Khoản chip tạm giữ";
        return switch (value.trim().toUpperCase()) {
            case "BET" -> "Giữ cho lệnh cược";
            case "WITHDRAW", "WITHDRAWAL", "WITHDRAW_REQUEST", "WITHDRAW_ORDER" -> "Giữ cho lệnh rút tiền";
            case "PROMOTION", "BONUS" -> "Giữ theo điều kiện khuyến mãi";
            case "ORDER", "PAYMENT" -> "Giữ cho giao dịch thanh toán";
            default -> "Khoản chip tạm giữ";
        };
    }

    private String statusLabel(String value) {
        if (value == null) return "Không xác định";
        return switch (value.trim().toUpperCase()) {
            case "ACTIVE", "HELD" -> "Đang giữ";
            case "PENDING" -> "Đang xử lý";
            case "RELEASED" -> "Đã hoàn lại";
            case "CONSUMED" -> "Đã dùng để chi trả";
            case "CANCELLED" -> "Đã hủy";
            default -> "Không xác định";
        };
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
