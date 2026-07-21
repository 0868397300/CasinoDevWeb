package sopvn.demo.mobile.payment.dto;

public record MobileDepositPromotionResponse(
        Long id,
        String code,
        String name,
        String description,
        long minAmount,
        long bonusChip,
        long bonusPercent,
        long maxBonusChip,
        boolean available,
        String availabilityText
) {
}
