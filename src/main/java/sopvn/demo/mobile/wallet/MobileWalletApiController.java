package sopvn.demo.mobile.wallet;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.mobile.auth.MobileAuthException;
import sopvn.demo.mobile.auth.MobileAuthService;
import sopvn.demo.mobile.wallet.dto.MobileWalletResponse;
import sopvn.demo.mobile.wallet.dto.MobileWalletHoldResponse;
import sopvn.demo.mobile.wallet.dto.MobileWalletLedgerEntryResponse;
import sopvn.demo.mobile.wallet.dto.MobileWalletLedgerPageResponse;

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


    @GetMapping("/ledger")
    public MobileWalletLedgerPageResponse getMyWalletLedger(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String direction,
            @RequestParam(defaultValue = "") String source,
            @RequestParam(defaultValue = "") String dateFrom,
            @RequestParam(defaultValue = "") String dateTo
    ) {
        MobileAuthService.AccessClaims claims = mobileAuthService.validateAccessToken(authorization);
        long walletId = walletService.ensureWallet(claims.userId());
        WalletService.WalletLedgerPage result = walletService.getWalletLedger(walletId, page, size, keyword, direction, source, dateFrom, dateTo);
        List<MobileWalletLedgerEntryResponse> entries = result.entries().stream()
                .map(e -> new MobileWalletLedgerEntryResponse(
                        e.id(), e.type(), typeLabel(e.type()), e.direction(), directionLabel(e.direction()),
                        e.amount(), e.refType(), refTypeLabel(e.refType()), e.refId(), e.createdAt(),
                        e.balanceBefore(), e.balanceAfter(), referenceSummary(e.refType(), e.refId())))
                .toList();
        return new MobileWalletLedgerPageResponse(entries, result.page(), result.size(),
                result.totalElements(), result.totalPages(), result.last());
    }

    private String directionLabel(String value) {
        return "CREDIT".equalsIgnoreCase(value) ? "Tăng" :
                "DEBIT".equalsIgnoreCase(value) ? "Giảm" : "Biến động";
    }

    private String typeLabel(String value) {
        if (value == null) return "Giao dịch ví";
        return switch (value.trim().toUpperCase()) {
            case "DEPOSIT", "DEPOSIT_SUCCESS" -> "Nạp chip";
            case "WITHDRAW", "WITHDRAWAL", "WITHDRAW_HOLD" -> "Giữ chip chờ rút";
            case "WITHDRAW_REFUND", "HOLD_RELEASE_MANUAL", "RELEASE_HOLD" -> "Hoàn chip lệnh rút";
            case "BET", "WAGER" -> "Đặt cược";
            case "WIN", "PAYOUT" -> "Thắng cược";
            case "REFUND" -> "Hoàn chip";
            case "BONUS", "PROMOTION" -> "Thưởng khuyến mãi";
            case "ADMIN_ADJUST", "ADJUSTMENT" -> "Điều chỉnh số dư";
            case "HOLD" -> "Xử lý chip tạm giữ";
            default -> "Giao dịch ví";
        };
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

    private String referenceSummary(String refType, long refId) {
        String type = refType == null ? "" : refType.trim().toUpperCase();
        String suffix = refId > 0 ? " (mã tham chiếu " + refId + ")" : "";
        return switch (type) {
            case "DEPOSIT_ORDER" -> "Giao dịch phát sinh từ đơn nạp chip" + suffix + ".";
            case "WITHDRAW_REQUEST", "WITHDRAW_ORDER" -> "Giao dịch phát sinh từ lệnh rút tiền" + suffix + ".";
            case "BET", "BET_ORDER" -> "Chip được sử dụng cho một lệnh đặt cược" + suffix + ".";
            case "GAME_ROUND", "ROUND" -> "Giao dịch phát sinh từ kết quả ván game" + suffix + ".";
            case "PROMOTION", "PROMO_REWARD", "USER_PROMOTION" -> "Giao dịch phát sinh từ chương trình khuyến mãi" + suffix + ".";
            case "WALLET_HOLD" -> "Giao dịch liên quan đến khoản chip đang được tạm giữ" + suffix + ".";
            default -> "Giao dịch được ghi nhận bởi hệ thống ví" + suffix + ".";
        };
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "status", 500,
                        "message", "Không thể tải dữ liệu ví hoặc lịch sử giao dịch. Vui lòng thử lại."
                ));
    }
}
