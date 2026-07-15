package sopvn.demo.mobile.payment.dto;

public record MobileDepositCreateRequest(
        Long packageId,
        String bankCode
) {
}
