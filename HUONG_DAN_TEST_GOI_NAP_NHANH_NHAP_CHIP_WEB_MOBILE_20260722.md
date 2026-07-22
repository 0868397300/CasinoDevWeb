# Hướng dẫn test gói nạp nhanh và nhập CHIP – Web + Mobile

## Logic chung

- Giao diện nhập theo đơn vị **CHIP**.
- Backend/VNPAY vẫn nhận số tiền VND để không sai số tiền thanh toán.
- Quy đổi: `Số tiền VND = Số CHIP × 1.000`.
- Nếu số CHIP nhập tay trùng với một gói đang hoạt động, hệ thống tự nhận diện gói đó và giữ `bonus_chip` của gói.
- Tổng nhận dự kiến:

```text
CHIP gốc
+ thưởng gói
+ thưởng thanh toán 0,1%
+ thưởng khuyến mãi
```

- Ví hiện lưu CHIP nguyên (`BIGINT`), vì vậy thưởng 0,1% được làm tròn xuống CHIP nguyên. Ví dụ:
  - 1.000 CHIP → thưởng thanh toán 1 CHIP.
  - 10.000 CHIP → thưởng thanh toán 10 CHIP.

## Test website

1. Chạy Spring Boot và đăng nhập.
2. Vào **Trung tâm cá nhân → Nạp tiền**.
3. Kiểm tra các gói nhanh hiển thị số CHIP, không hiển thị VND làm số chính.
4. Bấm gói 100 CHIP:
   - Ô nhập phải thành `100`.
   - Phía dưới hiển thị `≈100.000đ`.
   - Tóm tắt hiển thị CHIP gốc 100 và số tiền 100.000đ.
5. Nhập `300`:
   - Nếu không có gói 300 CHIP, mục Gói nạp hiển thị **Tự nhập**.
   - Số tiền gửi sang VNPAY là 300.000đ.
6. Nhập số CHIP trùng một gói, ví dụ `200`:
   - Gói 200 CHIP tự sáng viền.
   - `packageId` được giữ và thưởng gói được cộng.
7. Chọn một khuyến mãi đủ điều kiện và kiểm tra tổng nhận cập nhật.
8. Bấm nạp, kiểm tra VNPAY nhận đúng số tiền VND.

## Test mobile

1. Chạy Spring Boot.
2. Kết nối điện thoại:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8080 tcp:8080
```

3. Chạy Flutter:

```powershell
cd D:\Casino\CasinoApp
flutter clean
flutter pub get
flutter run --dart-define-from-file=env/dev-phone-hoang.json
```

4. Vào **Nạp tiền**.
5. Kiểm tra gói nhanh dạng ô nhỏ: phía trên là số CHIP, thanh vàng phía dưới là tổng CHIP tặng thêm của gói.
6. Bấm một gói:
   - Số CHIP tự đổ vào ô nhập.
   - Dòng `≈...đ` đổi đúng theo tỷ giá.
7. Nhập CHIP tùy ý:
   - Ví dụ `300` → `≈300.000đ`.
   - Tổng nhận dự kiến cập nhật ngay.
8. Nhập đúng CHIP của một gói:
   - Gói tự được chọn.
   - Thưởng gói vẫn được cộng.
9. Chọn khuyến mãi, kiểm tra tổng nhận.
10. Thanh toán VNPAY và kiểm tra app được mở lại như luồng đã làm trước đó.

## SQL

Không cần chạy SQL mới cho thay đổi giao diện và quy đổi nhập CHIP này. Bảng và cột hiện tại đã đủ.
