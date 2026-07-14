package sopvn.demo.mobile.wallet.dto;

import java.time.LocalDateTime;

public record MobileWalletHoldResponse(
        long id,
        String holdType,
        long amount,
        String status,
        String refType,
        String refTypeLabel,
        String reasonLabel,
        String statusLabel,
        long refId,
        LocalDateTime createdAt,
        LocalDateTime releasedAt
) {
}
