package sopvn.demo.mobile.wallet.dto;

import java.time.LocalDateTime;
import java.util.List;

public record MobileWalletResponse(
        long walletId,
        long userId,
        String currencyCode,
        long availableBalance,
        long heldBalance,
        long totalBalance,
        String status,
        LocalDateTime updatedAt,
        List<MobileWalletHoldResponse> holds
) {
}
