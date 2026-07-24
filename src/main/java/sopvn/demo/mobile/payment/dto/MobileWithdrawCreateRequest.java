package sopvn.demo.mobile.payment.dto;

public record MobileWithdrawCreateRequest(
        Long amountChip,
        String withdrawPassword,
        String note
) {
}
