package sopvn.demo.payment.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Nguồn sự thật duy nhất cho quy đổi tiền nạp sang CHIP.
 *
 * 1 CHIP = 1.000 VND. Mọi đơn thanh toán thành công nhận thêm 0,1%
 * trên CHIP gốc. Vì ví lưu BIGINT, phần lẻ được làm tròn xuống.
 */
public final class DepositChipCalculator {

    public static final long VND_PER_CHIP = 1_000L;
    public static final long AUTO_BONUS_DIVISOR = 1_000L; // 0,1% = 1 / 1.000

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

    public static long automaticBonusChip(long baseChip) {
        return Math.max(0L, baseChip) / AUTO_BONUS_DIVISOR;
    }

    public static long automaticBonusChip(BigDecimal amountVnd) {
        return automaticBonusChip(baseChip(amountVnd));
    }
}
