# Deposit 6623 layout + promotion fix

## Đã sửa giao diện `/me/deposit`
- Bố cục nạp tiền gọn theo mẫu 6623: phương thức thanh toán, gói nạp nhanh, ô nhập tiền, khuyến mãi và tóm tắt đơn.
- Mặc định chọn gói 100.000đ và VNPAY QR.
- Tự tính CHIP gốc, thưởng gói, thưởng khuyến mãi và tổng CHIP dự kiến.
- Tương thích desktop, tablet và mobile.

## Đã sửa logic CHIP của gói nạp
- `chip_amount` là CHIP quy đổi gốc.
- `bonus_chip` là CHIP thưởng thêm của gói.
- Tổng nhận từ gói = `chip_amount + bonus_chip`.

## Đã sửa khuyến mãi
- Không chọn khuyến mãi thì hệ thống không còn tự cộng promo ngầm.
- Khuyến mãi được kiểm tra điều kiện trước khi tạo đơn VNPAY.
- Khuyến mãi không đủ điều kiện được khóa trên giao diện.
- Hỗ trợ thưởng cố định (`bonusChip`) và thưởng phần trăm (`bonusPercent`, `maxBonusChip`).
- Yêu cầu cược được tính trên CHIP thưởng khuyến mãi, không tính trên toàn bộ tiền nạp.

## File SQL chạy lại từ đầu
`db/CasinoSimPlatform_Core_FullDATA_room_members_presence_quick_deposit_promo_fixed.sql`

Các promo chính:
- Nạp đầu 100K tặng 59K: +59 CHIP.
- Nạp lại 200K tặng 20K: +20 CHIP, đơn nạp lại đầu tiên trong ngày.
- Nạp cuối tuần thưởng 5%: tối đa 500 CHIP mỗi đơn.
