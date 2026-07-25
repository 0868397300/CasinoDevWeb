package sopvn.demo.payment.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Quy tắc tính CHIP cho lệnh nạp.
 *
 * - Gói nạp nhanh: CHIP gốc lấy đúng từ payment.deposit_packages.chip_amount.
 * - Nạp số tiền tùy chọn: quy đổi 1 CHIP = 1.000 VND.
 * - Mọi đơn thành công nhận thêm 0,4% trên CHIP gốc.
 */
public final class DepositChipCalculator {

    public static final long VND_PER_CHIP = 1_000L;
    public static final long AUTO_BONUS_DIVISOR = 250L; // 0,4% = 1 / 250

    private DepositChipCalculator() {
    }

    public static long baseChip(BigDecimal amountVnd) {
        if (amountVnd == null || amountVnd.signum() <= 0) {
            return 0L;
        }
        return amountVnd
                .divide(BigDecimal.valueOf(VND_PER_CHIP), 0, RoundingMode.DOWN)
                .longValue();
    }

    /**
     * Gói nạp có chip_amount cấu hình riêng thì luôn ưu tiên giá trị đó.
     * Chỉ khi không chọn gói mới quy đổi trực tiếp từ số tiền VND.
     */
    public static long resolveBaseChip(BigDecimal amountVnd, Long packageChipAmount) {
        if (packageChipAmount != null) {
            return Math.max(0L, packageChipAmount);
        }
        return baseChip(amountVnd);
    }

    public static long automaticBonusChip(long baseChip) {
        return Math.max(0L, baseChip) / AUTO_BONUS_DIVISOR;
    }

    public static long automaticBonusChip(BigDecimal amountVnd) {
        return automaticBonusChip(baseChip(amountVnd));
    }
}
