package sopvn.demo.mobile.wallet.dto;

import java.time.LocalDateTime;

public record MobileWalletResponse(
        long walletId,
        long userId,
        String currencyCode,
        long availableBalance,
        long heldBalance,
        long totalBalance,
        String status,
        LocalDateTime updatedAt
) {
}
