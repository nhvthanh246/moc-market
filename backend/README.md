# Mộc Market — Backend (REST API)

API cho app Android Mộc Market, viết bằng **Node.js 22 + Express 5 + PostgreSQL** (thư viện `pg`, không dùng ORM).
Database dùng bản **"Chỉnh sửa v1"** trong `docs/database/` (14 bảng, 6 view, 9 function, 11 trigger —
mô tả trong `docs/database/DESIGN.md`, các file `.sql` là chuẩn). Quy tắc nghiệp vụ chính (tồn kho, trạng thái đơn,
voucher, thanh toán, đánh giá...) nằm trong trigger và function của database; backend gọi các function
(`fn_search_products`, `fn_add_to_cart`, `fn_place_order`, `fn_review_item`, các hàm báo cáo) và trả lỗi tiếng Việt.

Tài liệu API đầy đủ: [`openapi.yaml`](openapi.yaml) (mở bằng https://editor.swagger.io hoặc extension OpenAPI của VS Code).

## 1. Cài đặt

Cần có:
- Node.js 22 trở lên (`node -v`)
- PostgreSQL 15 trở lên (máy cá nhân, Docker, hoặc Neon/Supabase; đã chạy thử với PostgreSQL 18)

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
1. Tạo database trong `DATABASE_URL` nếu chưa có (tài khoản PostgreSQL cần quyền `CREATEDB`; nếu không, tự tạo database trước bằng `createdb moc_market` hoặc thêm cờ `--no-create-db`).
2. Tạo schema `ecommerce`, `SET search_path TO ecommerce`.
3. Chạy lần lượt 5 file của database (không sửa các file này):
   `../docs/database/01_schema.sql` → `02_views.sql` → `03_functions.sql` → `04_triggers.sql` → `05_indexes.sql`.
4. Chạy `db/seed.sql` (dữ liệu mẫu).

Muốn xóa sạch và làm lại từ đầu (**mất hết dữ liệu**): `npm run db:reset`.
Chỉ tạo bảng, không có dữ liệu mẫu: `node scripts/setup-db.js --reset --no-seed`.
Database đã có sẵn (vd trên cloud, không có quyền `CREATEDB`): `node scripts/setup-db.js --reset --no-create-db`.

Nếu thích dùng `psql`, làm tay cũng được (các file SQL không ghi tên schema, nên đặt `search_path` qua `PGOPTIONS`):

```bash
createdb moc_market
psql -d moc_market -c "CREATE SCHEMA ecommerce"
export PGOPTIONS="-c search_path=ecommerce"
for f in 01_schema 02_views 03_functions 04_triggers 05_indexes; do
  psql -d moc_market -v ON_ERROR_STOP=1 -f ../docs/database/$f.sql
done
psql -d moc_market -v ON_ERROR_STOP=1 -f db/seed.sql
```

(Trên Windows, đặt `PGCLIENTENCODING=UTF8` trước khi chạy `psql` để không lỗi tiếng Việt.)

Backend kết nối với `search_path=ecommerce` và `TimeZone=UTC` (các cột `TIMESTAMP` được lưu/đọc theo giờ UTC).
Trên cloud, nếu connection pooler không nhận tham số này, đặt `PG_SEARCH_PATH_FROM_ROLE=1` và chạy
`db/cloud-role.sql` (tạo tài khoản `moc_api`, đặt sẵn `search_path` và `TimeZone` cho tài khoản).

### Dữ liệu mẫu

5 gian hàng đang hoạt động (Sound House, Mộc Studio của minhanh, Urban Store, Nhà Xinh, Pure Beauty),
4 danh mục gốc (Thời trang 5%, Điện tử 3%, Nhà cửa 4%, Làm đẹp 6% hoa hồng) và 3 danh mục con
(Túi xách 5%, Giày dép 4%, Âm thanh 3%), 8 sản phẩm × 2 biến thể (`type`) "Tiêu chuẩn" (tồn 20, SKU `P01-TC`…) /
"Cao cấp" (+100.000đ, tồn 8, SKU `P01-CC`…), 3 đơn vị vận chuyển (GHN, GHTK, Viettel Post),
voucher `MOC10` (shop Mộc Studio, giảm **10.000đ** cho đơn từ 150.000đ) và `MOCMARKET20K` (toàn sàn, giảm 20.000đ
cho đơn từ 200.000đ) — voucher chỉ giảm số tiền cố định. minhanh có 2 địa chỉ (`227 Nguyễn Văn Cừ, Quận 5, TP.HCM`
là mặc định, `12 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM`). Có sẵn 2 đơn COD đã hoàn thành của minhanh
(túi tote + tai nghe, đã chấm 5 sao + bình luận) để báo cáo có số liệu. Đơn mẫu được tạo đúng quy trình qua
`fn_add_to_cart` + `fn_place_order` rồi UPDATE chuyển trạng thái (trigger chặn nếu chèn thẳng).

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

Nhãn biến thể "Tiêu chuẩn"/"Cao cấp" lưu ở cột `variants.type` (trả về là `label` của biến thể và `variantLabel` của món trong đơn);
`color`/`size` để trống.

### Ảnh sản phẩm

Ảnh lưu theo biến thể (`variants.image_url`); ảnh đại diện của sản phẩm (`imageUrl`) = `MIN(image_url)` các biến thể
(view `v_product_listing`). Ảnh mẫu (chép từ `app/src/main/res/drawable-nodpi/`, gồm cả ảnh `_premium` cho biến thể
"Cao cấp") nằm ở `public/images/` và được server phục vụ tại `GET /images/<tên file>`. API trả `imageUrl` dạng đường dẫn
tương đối, vd `/images/product_headphones.jpg`; app ghép với địa chỉ server. Người bán có thể đặt `imageUrl` là URL đầy đủ;
sửa `imageUrl` của sản phẩm = cập nhật ảnh mọi biến thể của nó.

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
- **Mỗi file test tự tạo một database riêng** tên `moc_test_<pid>_<thời gian>`, chạy 5 file SQL của database + seed,
  chạy test rồi **xóa database đó** (`DROP DATABASE ... WITH (FORCE)`). Vì vậy chạy lại bao nhiêu lần cũng được
  và không đụng vào dữ liệu của database `moc_market`.
- Server PostgreSQL dùng cho test lấy từ `TEST_DATABASE_URL`, nếu không có thì từ `DATABASE_URL`
  (chỉ dùng host/port/user/mật khẩu, tên database được thay). Tài khoản cần quyền `CREATEDB`.

  ```bash
  # ví dụ dùng một server riêng cho test
  TEST_DATABASE_URL=postgres://postgres:matkhau@localhost:5433/postgres npm test
  ```

Các test hiện có:
- `auth.test.js` — đăng nhập, đăng ký (giỏ hàng tự tạo), sửa thông tin, đổi mật khẩu, phân quyền customer/seller/admin, khóa tài khoản chặn đăng nhập.
- `addresses.test.js` — sổ địa chỉ (id = chuỗi địa chỉ, URL-encode), địa chỉ đầu tiên tự mặc định, đổi mặc định, xóa địa chỉ mặc định, đặt hàng với địa chỉ mặc định.
- `catalog.test.js` — danh mục, shop, tìm kiếm `fn_search_products` (từ khóa, cây danh mục, giá, sao, shop, sắp xếp, phân trang), sản phẩm/biến thể/SKU/ảnh của người bán, xóa biến thể.
- `checkout.test.js` — giỏ hàng `fn_add_to_cart`, voucher giảm cố định, đặt hàng tách đơn theo shop (`fn_place_order`) + phí ship, thanh toán, chặn bán vượt kho / voucher sai (rollback toàn bộ), hủy đơn hoàn kho và hoàn lượt voucher.
- `order-flow.test.js` — xác nhận → giao vận chuyển (bắt buộc mã vận đơn, duy nhất) → đã giao → hoàn thành (COD thu tiền trước), giao thất bại hoàn kho, chấm sao một lần, bình luận nhiều lần, hoa hồng chụp lúc đặt, từ chối đơn, thống kê shop.
- `admin-seller.test.js` — báo cáo admin có hoa hồng, mở shop → duyệt → bán hàng, voucher shop/sàn, danh mục (chặn chu trình nhiều cấp), đơn vị vận chuyển.
- `app-sync.test.js` — các API app Android dùng để tải dữ liệu (`/admin/orders`, `/reviews`, customerEmail), không khóa được admin.

## 6. Danh sách API (tóm tắt)

Chi tiết body/response xem `openapi.yaml`. 🔒 = cần token.

| Nhóm | API |
| --- | --- |
| Auth | `POST /auth/register`, `POST /auth/login`, 🔒 `POST /auth/change-password`, 🔒 `GET /me`, 🔒 `PUT /me` |
| Danh mục, shop, sản phẩm | `GET /categories` (cây), `GET /carriers`, `GET /shops` (shop đang hoạt động), `GET /shops/:id`, `GET /products?q=&categoryId=&minPrice=&maxPrice=&minRating=&shopId=&sort=&page=&size=` (`fn_search_products`), `GET /products/:id`, `GET /products/:id/reviews`, `GET /reviews?productIds=1,2` (bình luận kèm orderId/variantId) |
| Địa chỉ 🔒 | `GET/POST /addresses` `{addressLine, isDefault?}`, `PUT/DELETE /addresses/:id`, `POST /addresses/:id/default` — `:id` là chuỗi địa chỉ đã URL-encode |
| Giỏ hàng 🔒 | `GET /cart`, `PUT /cart/items/:variantId` `{quantity}` (số lượng tuyệt đối; tăng qua `fn_add_to_cart`), `DELETE /cart/items/:variantId`, `DELETE /cart` |
| Voucher | `GET /vouchers?shopId=`, 🔒 `POST /vouchers/validate` `{code, shopId, subtotal}` |
| Đơn hàng 🔒 | `POST /orders/checkout` `{addressId?: string, voucherCodes, paymentMethods}`, `GET /orders?status=`, `GET /orders/:id`, `POST /orders/:id/cancel`, `POST /orders/:id/complete`, `POST /orders/:id/pay`, `POST /orders/:id/items/:variantId/rating` `{rating}`, `POST /orders/:id/items/:variantId/reviews` `{comment}` |
| Người bán 🔒 | `GET/POST/PUT /seller/shop` `{name}`; `GET/POST /seller/products`, `GET/PUT /seller/products/:id`, `POST /seller/products/:id/hide\|show\|discontinue`, `POST /seller/products/:id/variants`, `PUT/DELETE /seller/variants/:variantId`; `GET/POST /seller/vouchers`, `PUT/DELETE /seller/vouchers/:id`; `GET /seller/orders?status=`, `GET /seller/orders/:id`, `POST /seller/orders/:id/confirm\|reject\|ship\|deliver\|fail`; `GET /seller/stats` |
| Admin 🔒 | `GET /admin/users`, `POST /admin/users/:id/lock\|unlock` (không khóa được admin); `GET /admin/orders?status=&shopId=&page=&size=`; `GET /admin/shops?status=`, `POST /admin/shops/:id/approve\|suspend\|close\|reopen`; `POST /admin/categories`, `PUT/DELETE /admin/categories/:id`; `GET/POST /admin/vouchers`, `PUT/DELETE /admin/vouchers/:id`; `GET/POST /admin/carriers`, `PUT/DELETE /admin/carriers/:id`; `GET /admin/reports?from=YYYY-MM&to=YYYY-MM` |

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
{ "error": { "code": "BUSINESS_RULE", "message": "Biến thể 2 không đủ hàng (còn 5, cần 8)" } }
```

| HTTP | code | Khi nào |
| --- | --- | --- |
| 400 | `BAD_REQUEST`, `BUSINESS_RULE`, `INVALID_DATA` | Dữ liệu sai; lỗi `RAISE EXCEPTION` từ trigger/function (giữ nguyên văn, tên trạng thái đơn dịch sang tiếng Việt, vd "Không thể chuyển đơn 5 từ "Đang giao" sang "Đã hủy""); vi phạm CHECK |
| 401 | `UNAUTHORIZED` | Chưa đăng nhập, token sai/hết hạn, sai mật khẩu |
| 403 | `FORBIDDEN` | Không đủ quyền, tài khoản bị khóa |
| 404 | `NOT_FOUND` | Không tìm thấy (hoặc không thuộc về bạn) |
| 409 | `DUPLICATE`, `IN_USE`, `CONFLICT` | Trùng dữ liệu (UNIQUE); xóa dữ liệu đang được dùng |
| 500 | `INTERNAL_ERROR` | Lỗi khác (xem log server) |

Bảng đổi lỗi PostgreSQL → thông báo tiếng Việt nằm trong `src/errors.js`.

### Một số quy ước nghiệp vụ

- Mã trạng thái trong API giữ dạng cũ, backend tự đổi với giá trị DB (`src/status.js`):
  `pending`↔`Pending confirmation`, `confirmed`↔`Confirmed`, `shipping`↔`In Transit`, `delivered`↔`Delivered`,
  `completed`↔`Completed`, `cancelled`↔`Canceled`, **`failed`↔`Failed`** (giao hàng thất bại).
  Thanh toán: `cod`↔`COD`, `e_wallet`↔`e-wallet`; trạng thái `succeeded`↔`success`.
- Đặt hàng trong **một transaction**: lấy các shop có trong giỏ (theo `shop_id` tăng dần), gọi `fn_place_order` cho từng shop
  (tạo đơn, chép món + chụp giá và tỉ lệ hoa hồng, trừ kho, áp voucher, tạo thanh toán `pending` theo `paymentMethods` — mặc định `cod`,
  xóa món khỏi giỏ). Phí ship cố định **30.000đ/đơn**, mỗi đơn tối đa một voucher (`voucherCodes: { "<shopId>": "MÃ" }`,
  voucher toàn sàn dùng được cho mọi shop). `addressId` là chuỗi địa chỉ, bỏ trống = địa chỉ mặc định. Lỗi bất kỳ → rollback toàn bộ.
- **Voucher chỉ giảm số tiền cố định**: tiền giảm = min(`discountValue`, tiền hàng); kiểm tra thời hạn, shop, lượt dùng, giá trị tối thiểu.
- Người bán: xác nhận → bàn giao vận chuyển (`ship` bắt buộc `carrierId` + `trackingCode` duy nhất) → `deliver` (đã giao)
  hoặc `fail` (giao thất bại, trigger hoàn kho). Từ chối (`reject`) chỉ khi chưa bàn giao.
- Hủy đơn (khách hủy hoặc người bán từ chối) chỉ khi đơn còn "Chờ xác nhận"/"Đã xác nhận"; trigger tự hoàn kho, hoàn lượt voucher.
  Đơn bị hủy / giao thất bại: khoản thanh toán còn `pending` được backend đánh dấu `failed`.
- Thanh toán là mô phỏng: `POST /orders/:id/pay` đánh dấu khoản chờ là thành công. Đơn chỉ **hoàn thành** khi đã có thanh toán thành công:
  khi khách xác nhận đã nhận hàng, đơn COD còn chờ được ghi nhận đã thu tiền trước (cùng transaction); đơn thanh toán online chưa trả thì bị chặn.
- Chấm sao (`fn_review_item`) 1 lần cho mỗi món trong đơn đã hoàn thành; bình luận được nhiều lần.
- Sản phẩm luôn có ít nhất 1 biến thể (tạo cùng transaction; không xóa được biến thể cuối cùng) ⇒ không có API xóa sản phẩm,
  dùng ẩn / ngừng kinh doanh. Biến thể đã có trong đơn không xóa được (409 `IN_USE`).
- Danh mục nhiều cấp: backend chặn chọn danh mục con/cháu làm danh mục cha (chu trình).
- Doanh thu/báo cáo = tiền hàng của đơn hoàn thành (không gồm ship, không trừ voucher), tính bằng các function
  `fn_revenue_by_shop`, `fn_revenue_by_category`, `fn_revenue_by_time`, `fn_top_products`, `fn_cancel_rate`;
  hoa hồng sàn = cột `total_commission` (theo tỉ lệ hoa hồng chụp lúc đặt hàng).
- Đã lược bỏ khỏi API vì database không có (không nằm trong đề bài): người nhận/SĐT/nhãn của địa chỉ, lý do hủy đơn,
  mô tả shop, voucher giảm %/mức giảm tối đa/bật-tắt, bật/tắt biến thể và đơn vị vận chuyển, xóa sản phẩm, trạng thái thanh toán `refunded`.

## 7. Cấu trúc thư mục

```
backend/
├── db/
│   ├── seed.sql                               # dữ liệu mẫu (chạy sau docs/database/01..05_*.sql)
│   └── cloud-role.sql                         # tài khoản database riêng cho backend trên cloud
├── public/images/                             # ảnh sản phẩm mẫu
├── scripts/setup-db.js                        # npm run db:setup / db:reset
├── src/
│   ├── server.js        # khởi chạy server
│   ├── app.js           # tạo Express app, gắn route
│   ├── config.js        # đọc .env
│   ├── db.js            # kết nối PostgreSQL, query, transaction
│   ├── db-setup.js      # tạo database + schema ecommerce, chạy 5 file SQL + seed
│   ├── status.js        # đổi mã trạng thái API ↔ giá trị database, tiền → số nguyên
│   ├── errors.js        # định dạng lỗi + đổi lỗi PostgreSQL sang tiếng Việt
│   ├── validate.js      # kiểm tra dữ liệu đầu vào
│   ├── middleware/auth.js   # JWT, requireAuth / requireSeller / requireAdmin
│   └── routes/          # mỗi file một nhóm API (seller/, admin/ là thư mục con)
├── test/                # test node:test + supertest
├── openapi.yaml
└── .env.example
```
