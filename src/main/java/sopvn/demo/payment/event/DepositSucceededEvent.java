package sopvn.demo.payment.event;

/**
 * Phát sau khi lệnh nạp VNPAY đã được xác nhận SUCCESS.
 * Phần thưởng khuyến mãi được tách khỏi transaction cộng CHIP gốc để lỗi
 * cấu hình khuyến mãi không thể làm rollback giao dịch thanh toán thật.
 */
public record DepositSucceededEvent(String orderCode) {
}
