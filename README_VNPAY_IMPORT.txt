HUONG DAN IMPORT BAN VNPAY SANDBOX
=================================

1) File zip nay da loai bo thu muc target de tranh chay nham code build cu.
2) Sau khi import vao STS/Eclipse:
   - Right click project -> Maven -> Update Project
   - Project -> Clean
   - Chay lai app
3) Chay them file SQL:
   - db/VNPay_Patch.sql
4) Mo trang:
   - /me/deposit
5) Neu IPN khong ve localhost thi van co fallback o return de test local.

Moc nhan biet da vao dung code moi:
- Trang /me/deposit phai hien dong: NAP TIEN - VNPAY SANDBOX
- Co o chon QR / BANKING / THE QT / TU CHON
- Co form submit toi /me/deposit/vnpay/create
