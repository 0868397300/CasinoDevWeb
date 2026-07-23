# Hướng dẫn test bản ổn định 2026-07-24

Bản này giữ Mission mới, Game Config Center tiếng Việt/workflow mới, layout Control Room, Máy bay mới và phân quyền Dashboard; đồng thời sửa cạn Hikari pool, phiên bị kẹt, Admin redirect vòng lặp và Máy bay đứng sau khi đặt cược.

## 1. Chạy website sạch

1. Dừng Spring Boot.
2. Không chép đè lên thư mục project đang chạy.
3. Giải nén ZIP vào thư mục mới rồi import Existing Maven Project.
4. Xóa `target` nếu IDE tự tạo từ bản cũ, sau đó `Project -> Clean` và `Maven -> Update Project`.
5. Chạy Spring Boot.

Dấu hiệu cấu hình pool mới đã áp dụng: log dùng tên `CasinoCorePool` và `CasinoHistoryPool`, không còn `HikariPool-1 total=10` như bản lỗi.

## 2. Test phiên website và Admin

- Đăng nhập `okzal1`/System Admin: phải vào Dashboard và thấy Game Config Center tiếng Việt.
- Logout rồi đăng nhập lại: không reload vòng lặp.
- Role khác không thấy Dashboard và nhập `/admin/dashboard` cũng bị chặn.
- Chuyển tab, thu nhỏ trình duyệt, mở VNPay rồi quay lại: không logout.
- Đóng hẳn trình duyệt, mở lại: phải nhập lại mật khẩu. Cùng trình duyệt được thay phiên cũ ngay, không báo đăng nhập ở thiết bị khác.

## 3. Test Máy bay website

1. Mở Máy bay nhưng chưa cược, theo dõi ít nhất 3 vòng.
2. Đặt cược thủ công, để thua một vòng.
3. Đặt cược và cashout thủ công.
4. Đặt cược với auto cashout.
5. Giữ game chạy ít nhất 10 vòng.

Chu trình phải liên tục: `COUNTDOWN -> FLYING -> CRASHED -> COUNTDOWN`.
Không được xuất hiện `Connection is not available`, `active=10 idle=0` hoặc đứng mãi ở `WAITING`.

## 4. Kiểm tra DB pool khi test tải

```sql
SELECT DB_NAME(dbid) AS database_name,
       COUNT(*) AS connection_count
FROM sys.sysprocesses
WHERE program_name LIKE N'%Microsoft JDBC Driver%'
GROUP BY dbid;
```

Nếu muốn xem phiên đang giữ:

```sql
SELECT als.*, u.username
FROM core.active_login_sessions als
JOIN core.users u ON u.id=als.user_id
ORDER BY als.last_seen_at DESC;
```

Không cần chạy lại FullDATA SQL. Service tự bổ sung `device_id` và index Máy bay khi thiếu.
