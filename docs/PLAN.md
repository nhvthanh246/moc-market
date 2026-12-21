# Kế hoạch hoàn thiện dự án Mộc Market

Cập nhật: 13/12/2026 — đã xong Giai đoạn 0, 1, 2, 3 (nhánh `feature/complete-plan`); còn Giai đoạn 4.

Tài liệu này liệt kê phần việc còn lại để app đáp ứng đủ bản đề xuất (`docs/topic proposal_vi.docx`), chia theo giai đoạn. Mỗi đầu việc có tiêu chí "xong khi" để cả nhóm kiểm tra cùng một chuẩn.

## 1. Hiện trạng

**Đã có:**
- App Android (Kotlin, Jetpack Compose, MVVM). Luồng Customer gần đủ: xem và tìm sản phẩm, chọn biến thể, giỏ hàng, đặt hàng tách theo shop, hủy đơn, sửa hồ sơ.
- Dữ liệu là dữ liệu giả trong bộ nhớ (`data/mock/`), mất khi tắt app.
- Seller và Admin mới là màn hình demo: xác nhận đơn, khóa một tài khoản, duyệt một shop.
- Ảnh sản phẩm thật và logo app (chưa commit).
- Schema PostgreSQL đầy đủ đã chạy test: `docs/database/schema.sql`, `docs/database/test_schema.sql` (chưa commit).
- 8 unit test cho phần dữ liệu giả; build debug thành công.

**Chưa có:** backend/API, đăng nhập thật, voucher, thanh toán, vận đơn, đánh giá, quản lý sản phẩm cho Seller, quản lý danh mục/voucher/vận chuyển và báo cáo cho Admin.

## 2. Việc cần quyết định trước khi làm

| # | Quyết định | Gợi ý |
| --- | --- | --- |
| D1 | Công nghệ backend | Spring Boot (Kotlin/Java) hoặc Node.js (Express/NestJS). Chọn thứ cả nhóm đã quen. |
| D2 | Nơi chạy PostgreSQL khi demo | Máy cá nhân, Docker, hoặc dịch vụ miễn phí (Neon, Supabase). |
| D3 | Cách đăng nhập | Email + mật khẩu, server trả JWT; app lưu token bằng DataStore. |
| D4 | Mức độ thanh toán | Chỉ mô phỏng (ghi nhận COD/ví/thẻ, không cổng thanh toán thật). |
| D5 | Hạn nộp và phân công | Điền vào mục 8. |

## 3. Giai đoạn 0 — Dọn dẹp (khoảng 1 ngày)

- [x] Commit các thay đổi đang có: ảnh sản phẩm, logo, schema SQL, tài liệu.
- [x] Sửa `SellerScreen` hiện số sản phẩm và số đơn của toàn sàn (`products.size`, `orders.size`) thay vì của riêng shop.
- [x] Đổi icon `Icons.Filled.ReceiptLong` (đã lỗi thời) sang `Icons.AutoMirrored.Filled.ReceiptLong`.
- [x] Sửa `docs/STRUCTURE.md`: bỏ nhắc tới `docs/refactor-backup/` và `Reference materials/` vì không có trong repo.
- [x] Thống nhất trạng thái đơn trong app theo schema: Chờ xác nhận → Đã xác nhận → Đang giao → Đã giao → Hoàn thành, cộng Đã hủy. App hiện mới có Chờ xác nhận, Đã xác nhận, Hoàn thành, Đã hủy.

**Xong khi:** build sạch không cảnh báo; mọi màn hình dùng đủ 6 trạng thái đơn.

## 4. Giai đoạn 1 — Hoàn thiện giao diện với dữ liệu giả (khoảng 1–2 tuần)

Làm trước trên dữ liệu giả để demo được sớm và không phải chờ backend. Mỗi tính năng thêm hàm vào Repository interface, cài đặt trong lớp `Mock...`, và viết unit test tương ứng.

### 4.1. Customer
- [x] Nhiều địa chỉ nhận hàng, chọn một địa chỉ mặc định; chọn địa chỉ khi đặt hàng.
- [x] Nhập voucher khi đặt hàng: kiểm tra hạn dùng, giá trị đơn tối thiểu, đúng shop, còn lượt.
- [x] Chọn phương thức thanh toán cho từng đơn: COD, chuyển khoản, ví điện tử, thẻ.
- [x] Hiện phí ship, số tiền giảm và tổng tiền trên giỏ hàng và chi tiết đơn.
- [x] Theo dõi đơn: hiện mã vận đơn và đơn vị vận chuyển khi đơn đang giao.
- [x] Đánh giá đơn đã hoàn thành: chấm 1–5 sao một lần cho mỗi món, bình luận nhiều lần.
- [x] Hiện điểm sao trung bình tính từ đánh giá thật, thay cho "4.8" đang ghi cứng.
- [x] Lọc sản phẩm theo điểm đánh giá; xem trang gian hàng.
- [x] Đổi mật khẩu (giao diện).

**Xong khi:** chạy trọn kịch bản B1–B7 trong đề xuất trên app.

### 4.2. Seller
- [x] Bỏ shop cố định "Mộc Studio"; Seller thấy shop của chính tài khoản mình.
- [x] Đăng ký mở gian hàng (chờ Admin duyệt), sửa thông tin shop.
- [x] Thêm, sửa, ẩn, ngừng bán sản phẩm; quản lý biến thể (màu, size, SKU, giá, tồn kho).
- [x] Xử lý đơn: xác nhận, từ chối, bàn giao vận chuyển (nhập mã vận đơn), cập nhật trạng thái.
- [x] Tạo và quản lý voucher của shop.
- [x] Thống kê: doanh thu theo ngày/tháng, sản phẩm bán chạy, cảnh báo sắp hết hàng.

**Xong khi:** chạy được bước B5 (người bán xử lý đơn) và quản lý sản phẩm từ đầu đến cuối.

### 4.3. Admin
- [x] Danh sách tài khoản thật; khóa và mở khóa từng tài khoản.
- [x] Duyệt, tạm ngưng, đóng gian hàng.
- [x] Quản lý cây danh mục nhiều cấp và tỉ lệ hoa hồng từng danh mục.
- [x] Tạo voucher toàn sàn; quản lý đơn vị vận chuyển.
- [x] Báo cáo: doanh thu theo shop, danh mục, thời gian; hoa hồng; tỉ lệ hủy; top shop và top sản phẩm.

**Xong khi:** chạy được bước B8 (báo cáo cuối tháng).

### 4.4. Model dữ liệu cần thêm trong `core/model/`
`Address`, `Voucher`, `Payment`, `Shipment`, `ShippingCarrier`, `Review`, `OrderStatus` (enum). Bổ sung `sku` cho `Variant`; `parentId`, `commissionRate` cho `Category`; `shippingFee`, `discount`, `total`, `createdAt` cho `Order`. Đặt tên trường theo `docs/database/schema.sql` để sau này nối API dễ.

## 5. Giai đoạn 2 — Backend và API (khoảng 2–3 tuần, làm song song với giai đoạn 1 được)

> Đã có bản đầu trong `backend/` (Node.js + Express + PostgreSQL, D1 chọn Node.js). Cách chạy, tài khoản demo và danh sách API: `backend/README.md`; tài liệu API: `backend/openapi.yaml`.

- [x] Dựng project backend riêng (theo D1), nối PostgreSQL và chạy `schema.sql`.
- [x] Viết dữ liệu mẫu (seed) giống `MockData` để demo.
- [x] Viết tài liệu API (khuyên dùng OpenAPI/Swagger), gồm:
  - Auth: đăng ký, đăng nhập, đổi mật khẩu.
  - Sản phẩm, danh mục, gian hàng (có phân trang và lọc).
  - Giỏ hàng; đặt hàng (gọi hàm `checkout` trong schema); hủy đơn.
  - Thanh toán, vận đơn, đánh giá.
  - Seller: sản phẩm, biến thể, voucher, xử lý đơn, thống kê.
  - Admin: tài khoản, gian hàng, danh mục, voucher sàn, đơn vị vận chuyển, báo cáo (đọc từ các view trong schema).
- [x] Phân quyền ở server dựa trên token: Customer, Seller (người có shop), Admin.
- [x] Thống nhất định dạng lỗi trả về (mã lỗi + thông báo tiếng Việt).

**Xong khi:** gọi được mọi API bằng Postman/Swagger theo kịch bản B1–B8.

## 6. Giai đoạn 3 — Nối app với backend (khoảng 1–2 tuần)

Làm theo mục "How to add the backend later" trong `docs/STRUCTURE.md`:
- [x] Thêm Retrofit + kotlinx.serialization; tạo `data/remote/` (api, dto, mapper, repository).
- [x] Viết các lớp `Api...Repository` cài đặt cùng interface với `Mock...Repository`.
- [x] Đổi `AppContainer` sang dùng API; giữ bản Mock để chạy khi không có mạng hoặc khi test.
- [x] Đăng nhập thật: lưu token, tự đăng xuất khi token hết hạn; bỏ nút chuyển vai trò demo.
- [x] Ảnh sản phẩm lấy từ URL (thêm thư viện Coil) thay cho ảnh đóng gói trong app.
- [x] Hiển thị trạng thái đang tải, lỗi mạng và nút thử lại. (Thanh tiến trình; hộp thoại lỗi tiếng Việt có nút "Thử lại" khi lỗi do mạng; banner "Không kết nối được máy chủ" kèm nút "Thử lại" tải lại toàn bộ dữ liệu.)

**Kết quả 13/12/2026:** đã chạy trên Samsung Galaxy Tab A7 (Android 16) với backend thật: đăng nhập → thêm giỏ → voucher MOC10 → đặt hàng ví điện tử → người bán xác nhận, bàn giao GHN, đã giao → khách xác nhận nhận hàng, chấm 5 sao → admin xem doanh thu tháng.

**Còn tồn tại:**
- Số sao và "Đã bán" trên thẻ sản phẩm đang tính từ đơn của người đang đăng nhập, nên khi chưa đăng nhập luôn là "Chưa có đánh giá • Đã bán 0". Nên lấy từ thống kê của backend (`GET /products` đã có điểm trung bình).
- Bình luận trên trang sản phẩm chỉ có 200 bình luận mới nhất + bình luận của sản phẩm trong đơn của mình.

**Xong khi:** chạy B1–B8 trên app với dữ liệu thật; dữ liệu còn nguyên sau khi tắt app.

## 7. Giai đoạn 4 — Kiểm thử và chuẩn bị nộp (khoảng 1 tuần)

- [ ] Unit test cho ViewModel và mapper; test API cho backend.
- [ ] Vài UI test Compose cho luồng chính: đặt hàng, hủy đơn, đánh giá.
- [ ] Chạy checklist thủ công trong `docs/STRUCTURE.md`, cập nhật theo tính năng mới.
- [ ] Cập nhật README: cách chạy backend, app, database; tài khoản demo cho từng vai trò.
- [ ] Chuẩn bị báo cáo và slide: ERD, schema, ảnh chụp màn hình, video demo.
- [ ] Build APK release để nộp.

## 8. Lịch và phân công

Điền khi nhóm thống nhất hạn nộp (D5).

| Giai đoạn | Người phụ trách | Bắt đầu | Hạn |
| --- | --- | --- | --- |
| 0. Dọn dẹp | | | |
| 1.1 Customer | | | |
| 1.2 Seller | | | |
| 1.3 Admin | | | |
| 2. Backend | | | |
| 3. Nối API | | | |
| 4. Kiểm thử, nộp | | | |

## 9. Rủi ro

| Rủi ro | Cách giảm |
| --- | --- |
| Backend chậm làm cả app bị chặn | Làm giai đoạn 1 trên dữ liệu giả trước; app luôn demo được |
| App và API hiểu dữ liệu khác nhau | Chốt tài liệu API trước khi code; đặt tên theo `schema.sql` |
| Thiếu thời gian | Ưu tiên luồng Customer và Seller; phần báo cáo Admin làm sau cùng |
| Emulator không kết nối được backend trên máy | Dùng địa chỉ `10.0.2.2` thay cho `localhost` trong app |
