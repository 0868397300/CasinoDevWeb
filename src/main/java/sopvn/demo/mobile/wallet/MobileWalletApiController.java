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
     * Returns the CHIP wallet balance of the currently logged-in account.
     *
     * This API reads directly from wallet.wallets, the same data source used by
     * the website and game services, so available_balance and held_balance are
     * not separated into a mobile-specific balance.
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
        return "CREDIT".equalsIgnoreCase(value) ? "Increase" :
                "DEBIT".equalsIgnoreCase(value) ? "Decrease" : "Balance change";
    }

    private String typeLabel(String value) {
        if (value == null) return "Wallet transaction";
        return switch (value.trim().toUpperCase()) {
            case "DEPOSIT", "DEPOSIT_SUCCESS" -> "Chip deposit";
            case "WITHDRAW", "WITHDRAWAL", "WITHDRAW_HOLD" -> "Chips held for withdrawal";
            case "WITHDRAW_REFUND", "HOLD_RELEASE_MANUAL", "RELEASE_HOLD" -> "Withdrawal chip refund";
            case "BET", "WAGER" -> "Bet";
            case "WIN", "PAYOUT" -> "Bet win";
            case "REFUND" -> "Chip refund";
            case "BONUS", "PROMOTION" -> "Promotion reward";
            case "ADMIN_ADJUST", "ADJUSTMENT" -> "Balance adjustment";
            case "HOLD" -> "Held chip processing";
            default -> "Wallet transaction";
        };
    }

    private String refTypeLabel(String value) {
        if (value == null) return "Reference";
        return switch (value.trim().toUpperCase()) {
            case "WITHDRAW_REQUEST", "WITHDRAW_ORDER" -> "Withdrawal request";
            case "DEPOSIT_ORDER" -> "Deposit order";
            case "BET", "BET_ORDER" -> "Bet order";
            case "GAME_ROUND", "ROUND" -> "Game round";
            case "PROMOTION", "PROMO_REWARD", "USER_PROMOTION" -> "Promotion";
            case "WALLET_HOLD" -> "Held chip amount";
            default -> "Reference";
        };
    }

    private String reasonLabel(String value) {
        if (value == null) return "Temporarily held chips";
        return switch (value.trim().toUpperCase()) {
            case "BET" -> "Held for a bet";
            case "WITHDRAW", "WITHDRAWAL", "WITHDRAW_REQUEST", "WITHDRAW_ORDER" -> "Held for a withdrawal request";
            case "PROMOTION", "BONUS" -> "Held under promotion conditions";
            case "ORDER", "PAYMENT" -> "Held for a payment transaction";
            default -> "Temporarily held chips";
        };
    }

    private String statusLabel(String value) {
        if (value == null) return "Unknown";
        return switch (value.trim().toUpperCase()) {
            case "ACTIVE", "HELD" -> "Held";
            case "PENDING" -> "Processing";
            case "RELEASED" -> "Refunded";
            case "CONSUMED" -> "Used for payment";
            case "CANCELLED" -> "Cancelled";
            default -> "Unknown";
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
        String suffix = refId > 0 ? " (reference ID " + refId + ")" : "";
        return switch (type) {
            case "DEPOSIT_ORDER" -> "The transaction originated from a chip deposit order" + suffix + ".";
            case "WITHDRAW_REQUEST", "WITHDRAW_ORDER" -> "The transaction originated from a withdrawal request" + suffix + ".";
            case "BET", "BET_ORDER" -> "The chips were used for a bet" + suffix + ".";
            case "GAME_ROUND", "ROUND" -> "The transaction originated from a game round result" + suffix + ".";
            case "PROMOTION", "PROMO_REWARD", "USER_PROMOTION" -> "The transaction originated from a promotion" + suffix + ".";
            case "WALLET_HOLD" -> "The transaction is related to temporarily held chips" + suffix + ".";
            default -> "The transaction was recorded by the wallet system" + suffix + ".";
        };
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(Exception ex) {
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of(
                        "status", 500,
                        "message", "Unable to load wallet data or transaction history. Please try again."
                ));
    }
}