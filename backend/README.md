# Mộc Market — Backend (REST API)

API cho app Android Mộc Market, viết bằng **Node.js 22 + Express 5 + PostgreSQL** (thư viện `pg`, không dùng ORM).
Quy tắc nghiệp vụ chính (tồn kho, trạng thái đơn, voucher, đánh giá...) nằm trong trigger và hàm của
`docs/database/schema.sql`; backend gọi lại các quy tắc đó và trả lỗi tiếng Việt.

Tài liệu API đầy đủ: [`openapi.yaml`](openapi.yaml) (mở bằng https://editor.swagger.io hoặc extension OpenAPI của VS Code).

## 1. Cài đặt

Cần có:
- Node.js 22 trở lên (`node -v`)
- PostgreSQL 15 trở lên (máy cá nhân, Docker, hoặc Neon/Supabase)

```bash
cd backend
npm install
```

## 2. Cấu hình

Sao chép file mẫu rồi sửa cho đúng máy của bạn:

```bash
cp .env.example .env
```

| Biến | Ý nghĩa | Ví dụ |
| --- | --- | --- |
| `DATABASE_URL` | Chuỗi kết nối PostgreSQL | `postgres://postgres:matkhau@localhost:5432/moc_market` |
| `JWT_SECRET` | Khóa bí mật để ký token đăng nhập | một chuỗi ngẫu nhiên dài |
| `PORT` | Cổng chạy server | `3000` |
| `JWT_EXPIRES_IN` | (tùy chọn) Thời hạn token | `7d` |
| `TEST_DATABASE_URL` | (tùy chọn) Server dùng khi chạy test, xem mục 5 | |

File `.env` được đọc tự động (dùng `process.loadEnvFile` có sẵn trong Node 22) và **không** được commit.

## 3. Tạo database, chạy schema + dữ liệu mẫu

```bash
npm run db:setup
```

Lệnh này:
1. Tạo database trong `DATABASE_URL` nếu chưa có (tài khoản PostgreSQL cần quyền `CREATEDB`; nếu không, tự tạo database trước bằng `createdb moc_market`).
2. Chạy `../docs/database/schema.sql` (schema `ecommerce`).
3. Chạy các file trong `db/migrations/` theo thứ tự tên.
4. Chạy `db/seed.sql` (dữ liệu mẫu).

Muốn xóa sạch và làm lại từ đầu (**mất hết dữ liệu**): `npm run db:reset`.
Chỉ tạo bảng, không có dữ liệu mẫu: `node scripts/setup-db.js --reset --no-seed`.

Nếu thích dùng `psql`, làm tay cũng được:

```bash
createdb moc_market
psql -d moc_market -f ../docs/database/schema.sql
psql -d moc_market -f db/migrations/001_product_image_url.sql
psql -d moc_market -f db/seed.sql
```

(Trên Windows, đặt `PGCLIENTENCODING=UTF8` trước khi chạy `psql` để không lỗi tiếng Việt.)

### Dữ liệu mẫu

Giống `MockData` của app: 5 gian hàng, 4 danh mục gốc (Thời trang, Điện tử, Nhà cửa, Làm đẹp) và 3 danh mục con
(Túi xách, Giày dép, Âm thanh), 8 sản phẩm × 2 biến thể "Tiêu chuẩn" (tồn 20) / "Cao cấp" (+100.000đ, tồn 8),
3 đơn vị vận chuyển (GHN, GHTK, Viettel Post), voucher `MOC10` (shop Mộc Studio, giảm 10% tối đa 50.000đ cho đơn từ 150.000đ)
và `MOCMARKET20K` (toàn sàn, giảm 20.000đ cho đơn từ 200.000đ). Có sẵn 2 đơn đã hoàn thành của minhanh
(túi tote + tai nghe) để màn hình báo cáo có số liệu.

Tài khoản demo — **mật khẩu đều là `123456`**:

| Email | Vai trò |
| --- | --- |
| `minhanh@example.com` | Khách hàng, đồng thời là chủ shop **Mộc Studio** |
| `sound@example.com` | Chủ shop Sound House |
| `urban@example.com` | Chủ shop Urban Store |
| `nhaxinh@example.com` | Chủ shop Nhà Xinh |
| `beauty@example.com` | Chủ shop Pure Beauty |
| `lan@example.com` | Khách hàng (không có shop) |
| `admin@example.com` | Quản trị viên |

Tên biến thể "Tiêu chuẩn"/"Cao cấp" được lưu ở cột `size` (cột `color` để trống); `variant_label` của đơn sẽ là "Tiêu chuẩn" hoặc "Cao cấp".

### Ảnh sản phẩm

Migration `db/migrations/001_product_image_url.sql` thêm cột `products.image_url` (không sửa `schema.sql`).
Ảnh mẫu (chép từ `app/src/main/res/drawable-nodpi/`) nằm ở `public/images/` và được server phục vụ tại
`GET /images/<tên file>`. API trả `imageUrl` dạng đường dẫn tương đối, vd `/images/product_headphones.jpg`;
app ghép với địa chỉ server: `http://10.0.2.2:3000/images/product_headphones.jpg`. Người bán có thể đặt `imageUrl` là một URL đầy đủ.

## 4. Chạy server

```bash
npm start          # chạy bình thường
npm run dev        # tự khởi động lại khi sửa code
```

Mở http://localhost:3000 sẽ thấy `{"name":"Mộc Market API","status":"ok"}`.

**Gọi từ Android emulator:** emulator không hiểu `localhost` là máy tính của bạn — dùng **`http://10.0.2.2:<PORT>`**
(vd `http://10.0.2.2:3000`). Điện thoại thật thì dùng IP LAN của máy tính (vd `http://192.168.1.10:3000`) và cùng mạng Wi-Fi.
Vì dùng HTTP (không phải HTTPS), app cần cho phép cleartext cho địa chỉ này (`android:usesCleartextTraffic="true"`
hoặc network security config).

Thử nhanh bằng curl:

```bash
curl http://localhost:3000/products
curl -X POST http://localhost:3000/auth/login -H "Content-Type: application/json" \
     -d '{"email":"minhanh@example.com","password":"123456"}'
# lấy "token" trong kết quả rồi:
curl http://localhost:3000/me -H "Authorization: Bearer <token>"
```

## 5. Chạy test

```bash
npm test
```

- Test dùng `node:test` + `supertest`, nằm trong thư mục `test/`.
- **Mỗi file test tự tạo một database riêng** tên `moc_test_<pid>_<thời gian>`, chạy schema + migrations + seed,
  chạy test rồi **xóa database đó** (`DROP DATABASE ... WITH (FORCE)`). Vì vậy chạy lại bao nhiêu lần cũng được
  và không đụng vào dữ liệu của database `moc_market`.
- Server PostgreSQL dùng cho test lấy từ `TEST_DATABASE_URL`, nếu không có thì từ `DATABASE_URL`
  (chỉ dùng host/port/user/mật khẩu, tên database được thay). Tài khoản cần quyền `CREATEDB`.

  ```bash
  # ví dụ dùng một server riêng cho test
  TEST_DATABASE_URL=postgres://postgres:matkhau@localhost:5433/postgres npm test
  ```

Các test hiện có:
- `auth.test.js` — đăng nhập, đăng ký, đổi mật khẩu, phân quyền customer/seller/admin, khóa tài khoản chặn đăng nhập.
- `checkout.test.js` — đặt hàng tách đơn theo shop + voucher + phí ship, thanh toán, chặn bán vượt kho (không tạo đơn dở dang), hủy đơn hoàn kho và hoàn lượt voucher.
- `order-flow.test.js` — người bán xác nhận → giao vận chuyển → đã giao, khách xác nhận hoàn thành, chấm sao một lần, bình luận nhiều lần, từ chối đơn, thống kê shop.
- `admin-seller.test.js` — báo cáo admin, mở shop → duyệt → bán hàng, quản lý sản phẩm/biến thể/voucher, danh mục, voucher sàn, đơn vị vận chuyển.

## 6. Danh sách API (tóm tắt)

Chi tiết body/response xem `openapi.yaml`. 🔒 = cần token.

| Nhóm | API |
| --- | --- |
| Auth | `POST /auth/register`, `POST /auth/login`, 🔒 `POST /auth/change-password`, 🔒 `GET /me`, 🔒 `PUT /me` |
| Danh mục, shop, sản phẩm | `GET /categories` (cây), `GET /carriers`, `GET /shops` (shop đang hoạt động), `GET /shops/:id`, `GET /products?q=&categoryId=&minPrice=&maxPrice=&minRating=&shopId=&sort=&page=&size=`, `GET /products/:id`, `GET /products/:id/reviews`, `GET /reviews?productIds=1,2` (bình luận kèm orderId/variantId) |
| Địa chỉ 🔒 | `GET/POST /addresses`, `PUT/DELETE /addresses/:id`, `POST /addresses/:id/default` |
| Giỏ hàng 🔒 | `GET /cart` (mỗi món có thêm color, size, categoryId, categoryName), `PUT /cart/items/:variantId` `{quantity}`, `DELETE /cart/items/:variantId`, `DELETE /cart` |
| Voucher | `GET /vouchers?shopId=`, 🔒 `POST /vouchers/validate` |
| Đơn hàng 🔒 | `POST /orders/checkout`, `GET /orders?status=` (mỗi đơn có customerEmail), `GET /orders/:id`, `POST /orders/:id/cancel`, `POST /orders/:id/complete`, `POST /orders/:id/pay`, `POST /orders/:id/items/:variantId/rating`, `POST /orders/:id/items/:variantId/reviews` |
| Người bán 🔒 | `GET/POST/PUT /seller/shop`; `GET/POST /seller/products`, `GET/PUT/DELETE /seller/products/:id`, `POST /seller/products/:id/hide\|show\|discontinue`, `POST /seller/products/:id/variants`, `PUT/DELETE /seller/variants/:variantId`; `GET/POST /seller/vouchers`, `PUT/DELETE /seller/vouchers/:id`; `GET /seller/orders?status=`, `GET /seller/orders/:id`, `POST /seller/orders/:id/confirm\|reject\|ship\|deliver`; `GET /seller/stats` |
| Admin 🔒 | `GET /admin/users`, `POST /admin/users/:id/lock\|unlock` (không khóa được admin); `GET /admin/orders?status=&shopId=&page=&size=`; `GET /admin/shops?status=`, `POST /admin/shops/:id/approve\|suspend\|close\|reopen`; `POST /admin/categories`, `PUT/DELETE /admin/categories/:id`; `GET/POST /admin/vouchers`, `PUT/DELETE /admin/vouchers/:id` (trường `isActive` để bật/tắt); `GET/POST /admin/carriers`, `PUT/DELETE /admin/carriers/:id`; `GET /admin/reports?from=YYYY-MM&to=YYYY-MM` |

### Phân quyền

- Token JWT chỉ chứa id tài khoản. Mỗi request server đọc lại tài khoản từ database, nên **khóa tài khoản có hiệu lực ngay**
  (token cũ bị từ chối với 403).
- **customer**: mọi tài khoản đã đăng nhập.
- **seller**: tài khoản có gian hàng (`shops.owner_id`). Chỉ thao tác được trên sản phẩm/voucher/đơn của shop mình
  (truy cập đồ của shop khác trả 404). Shop bị đóng (`closed`) mất quyền seller.
  Shop `pending`/`suspended` vẫn quản lý được sản phẩm nhưng khách không nhìn thấy.
- **admin**: `accounts.role = 'admin'`.

### Định dạng lỗi

```json
{ "error": { "code": "BUSINESS_RULE", "message": "SKU P01-CC chỉ còn 5 sản phẩm" } }
```

| HTTP | code | Khi nào |
| --- | --- | --- |
| 400 | `BAD_REQUEST`, `BUSINESS_RULE`, `INVALID_DATA` | Dữ liệu sai; lỗi `RAISE EXCEPTION` từ trigger/hàm `checkout`; vi phạm CHECK |
| 401 | `UNAUTHORIZED` | Chưa đăng nhập, token sai/hết hạn, sai mật khẩu |
| 403 | `FORBIDDEN` | Không đủ quyền, tài khoản bị khóa |
| 404 | `NOT_FOUND` | Không tìm thấy (hoặc không thuộc về bạn) |
| 409 | `DUPLICATE`, `IN_USE`, `CONFLICT` | Trùng dữ liệu (UNIQUE); xóa dữ liệu đang được dùng |
| 500 | `INTERNAL_ERROR` | Lỗi khác (xem log server) |

Bảng đổi lỗi PostgreSQL → thông báo tiếng Việt nằm trong `src/errors.js`.

### Một số quy ước nghiệp vụ

- Đặt hàng gọi hàm SQL `checkout()` trong một transaction: tách mỗi shop một đơn, phí ship cố định **30.000đ/đơn**,
  mỗi đơn dùng tối đa một voucher (`voucherCodes: { "<shopId>": "MÃ" }`, voucher toàn sàn dùng được cho bất kỳ shop nào),
  rồi tạo một dòng `payments` trạng thái `pending` theo `paymentMethods` (mặc định `cod`). Lỗi bất kỳ → rollback toàn bộ.
- Thanh toán là mô phỏng: `POST /orders/:id/pay` đánh dấu khoản chờ là thành công; đơn COD được đánh dấu đã thu tiền khi khách xác nhận hoàn thành.
- Hủy đơn (khách hủy hoặc người bán từ chối) chỉ khi đơn còn "Chờ xác nhận"/"Đã xác nhận"; trigger tự hoàn kho, hoàn lượt voucher.
- Chấm sao 1 lần cho mỗi món trong đơn đã hoàn thành; bình luận được nhiều lần.
- Doanh thu/báo cáo chỉ tính đơn đã hoàn thành, đọc từ các view `shop_monthly_revenue`, `category_monthly_revenue`,
  `product_sales`, `shop_cancellation_rate`, `low_stock_variants`.

## 7. Cấu trúc thư mục

```
backend/
├── db/
│   ├── migrations/001_product_image_url.sql   # thêm cột image_url
│   └── seed.sql                               # dữ liệu mẫu
├── public/images/                             # ảnh sản phẩm mẫu
├── scripts/setup-db.js                        # npm run db:setup / db:reset
├── src/
│   ├── server.js        # khởi chạy server
│   ├── app.js           # tạo Express app, gắn route
│   ├── config.js        # đọc .env
│   ├── db.js            # kết nối PostgreSQL, query, transaction
│   ├── db-setup.js      # tạo database, chạy file SQL
│   ├── errors.js        # định dạng lỗi + đổi lỗi PostgreSQL sang tiếng Việt
│   ├── validate.js      # kiểm tra dữ liệu đầu vào
│   ├── middleware/auth.js   # JWT, requireAuth / requireSeller / requireAdmin
│   └── routes/          # mỗi file một nhóm API (seller/, admin/ là thư mục con)
├── test/                # test node:test + supertest
├── openapi.yaml
└── .env.example
```
