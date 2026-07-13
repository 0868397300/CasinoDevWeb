# Rút tiền gọn + bắt buộc liên kết ngân hàng

## Đã thay đổi

- Làm lại trang `/me/withdraw` theo bố cục gọn:
  - Số dư khả dụng ở đầu trang.
  - Tài khoản ngân hàng nhận tiền dạng một dòng.
  - Ô nhập CHIP, nút chọn nhanh và nút `Tất cả`.
  - Quy đổi CHIP sang VNĐ trực tiếp.
  - Mật khẩu rút 6 số và OTP cho lệnh rút lớn.
  - Khối tóm tắt điều kiện rút ở bên phải, tự xuống dưới trên màn hình nhỏ.
- Bỏ hoàn toàn bảng lịch sử rút khỏi trang rút tiền.
- Không còn form sửa ngân hàng nằm trong trang rút; việc sửa ngân hàng được đưa về `/me/bank`.
- Tài khoản chưa liên kết ngân hàng:
  - Truy cập `/me/deposit` sẽ chuyển sang `/me/bank`.
  - Truy cập `/me/withdraw` sẽ chuyển sang `/me/bank`.
  - Gửi trực tiếp request tạo thanh toán VNPAY hoặc tạo lệnh rút cũng bị chặn và chuyển sang `/me/bank`.
- Không cần chạy thêm SQL.

## File đã sửa

- `src/main/java/sopvn/demo/client/controller/MyCenterController.java`
- `src/main/java/sopvn/demo/payment/controller/VnPayController.java`
- `src/main/java/sopvn/demo/payment/service/WithdrawClientService.java`
- `src/main/java/sopvn/demo/payment/viewmodel/WithdrawCenterVm.java`
- `src/main/resources/templates/client/pages/me-center.html`
- `src/main/resources/static/client/css/site.css`

## Cách test

### 1. Test tài khoản chưa liên kết ngân hàng

Dùng tài khoản mới hoặc xóa thông tin ngân hàng của tài khoản test trong SQL:

```sql
UPDATE core.users
SET bank_account_name = NULL,
    bank_code = NULL,
    bank_name = NULL,
    bank_account_no = NULL,
    bank_linked_at = NULL,
    bank_account_name_locked_at = NULL
WHERE id = ID_TAI_KHOAN_TEST;
```

> Hãy kiểm tra đúng schema/tên bảng người dùng trong database đang chạy trước khi dùng câu SQL trên.

- Mở `/me/deposit`: phải tự chuyển sang `/me/bank` và hiện thông báo cần liên kết ngân hàng.
- Mở `/me/withdraw`: phải tự chuyển sang `/me/bank` và hiện thông báo cần liên kết ngân hàng.

### 2. Test liên kết ngân hàng

- Vào `/me/bank`.
- Nhập tên chủ tài khoản, chọn ngân hàng và nhập số tài khoản.
- Nhấn `Liên kết ngân hàng`.
- Mở lại `/me/deposit` và `/me/withdraw`: phải vào được bình thường.

### 3. Test giao diện rút tiền

- Vào `/me/withdraw`.
- Kiểm tra không còn bảng `Lịch sử lệnh rút gần đây`.
- Kiểm tra tài khoản nhận tiền chỉ hiển thị dạng tóm tắt; bấm `Thay đổi` phải sang `/me/bank`.
- Nhập số CHIP hoặc bấm các mức 100 / 500 / 1.000 / 5.000.
- Bấm `Tất cả`: ô số tiền phải lấy toàn bộ số dư khả dụng.
- Phần quy đổi và khối tóm tắt phải cập nhật ngay.
- Nếu chưa đủ cược, đang có lệnh chờ hoặc vượt số dư, nút xác nhận phải bị khóa.

### 4. Test mật khẩu rút

- Tài khoản chưa có mật khẩu rút sẽ chỉ thấy form cài mật khẩu 6 số.
- Sau khi cài thành công, trang rút sẽ hiển thị form tạo lệnh.
- Có thể mở mục `Đổi mật khẩu rút` ở cuối trang để đổi mật khẩu.

### 5. Test OTP rút lớn

- Nhập số CHIP nhỏ hơn ngưỡng: nút `Gửi OTP` bị khóa và không bắt buộc OTP.
- Nhập số CHIP bằng hoặc lớn hơn ngưỡng: nút `Gửi OTP` được bật khi các điều kiện rút hợp lệ.
- Gửi OTP, nhập OTP Email và mật khẩu rút rồi xác nhận.

## Chạy project

1. Import project vào STS.
2. Chọn `Maven -> Update Project`.
3. Tắt ứng dụng cũ nếu đang chạy.
4. Chạy lại bằng `Run As -> Spring Boot App`.
5. Nhấn `Ctrl + F5` trên trình duyệt để tải lại CSS mới.
