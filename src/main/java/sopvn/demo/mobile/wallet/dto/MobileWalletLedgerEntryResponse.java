package sopvn.demo.mobile.wallet.dto;

import java.time.LocalDateTime;

public record MobileWalletLedgerEntryResponse(
        long id, String type, String typeLabel, String direction, String directionLabel,
        long amount, String refType, String refTypeLabel, long refId, LocalDateTime createdAt,
        long balanceBefore, long balanceAfter, String referenceSummary
) {}
