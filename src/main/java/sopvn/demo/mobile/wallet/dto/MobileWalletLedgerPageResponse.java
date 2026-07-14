package sopvn.demo.mobile.wallet.dto;

import java.util.List;

public record MobileWalletLedgerPageResponse(
        List<MobileWalletLedgerEntryResponse> entries, int page, int size,
        long totalElements, int totalPages, boolean last
) {}
