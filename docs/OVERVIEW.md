# Mộc Market — Tài liệu tổng quan

Ứng dụng Android cho sàn thương mại điện tử nhiều người bán, kèm REST API và cơ sở dữ liệu PostgreSQL.

| | |
| --- | --- |
| **Môn học** | Lập trình di động + Cơ sở dữ liệu |
| **Mã nguồn** | App Android: `app/` · Backend: `backend/` · Schema: `docs/database/schema.sql` |
| **Tài liệu liên quan** | [Đề xuất đề tài](topic%20proposal_vi.docx) · [Cấu trúc mã nguồn](STRUCTURE.md) · [Kế hoạch](PLAN.md) · [Backend README](../backend/README.md) · [OpenAPI](../backend/openapi.yaml) |
| **Ảnh chụp màn hình** | Chụp từ app thật trên emulator Android, nối backend trên cloud, ngày 16/12/2026, bảng màu Muted Clay |

## Mục lục

1. [Mô tả bài toán](#1-mô-tả-bài-toán)
2. [Kiến trúc hệ thống](#2-kiến-trúc-hệ-thống)
3. [Thiết kế cơ sở dữ liệu (ERD)](#3-thiết-kế-cơ-sở-dữ-liệu-erd)
4. [Quy tắc nghiệp vụ](#4-quy-tắc-nghiệp-vụ)
5. [Use case và màn hình](#5-use-case-và-màn-hình)
6. [Cách chạy và tài khoản demo](#6-cách-chạy-và-tài-khoản-demo)
7. [Hạn chế hiện tại](#7-hạn-chế-hiện-tại)

---

## 1. Mô tả bài toán

### 1.1. Bối cảnh

Trên một sàn thương mại điện tử (mô hình giống Shopee, Lazada, Tiki), nhiều người bán cùng mở gian hàng và bán cho nhiều khách hàng. Mỗi ngày phát sinh rất nhiều sản phẩm, đơn hàng, thanh toán và vận đơn. Nếu dữ liệu không được tổ chức chặt chẽ, sàn sẽ gặp các lỗi:

- bán vượt số hàng còn trong kho;
- giá trên đơn cũ bị đổi khi người bán đổi giá sản phẩm;
- áp dụng sai mã giảm giá (sai shop, hết hạn, hết lượt, chưa đủ giá trị tối thiểu);
- thống kê sai doanh thu và hoa hồng theo từng gian hàng.

Dự án tập trung vào phần cốt lõi: **sản phẩm, đơn hàng, thanh toán, giao hàng và đánh giá**.

### 1.2. Mục tiêu

1. Thiết kế cơ sở dữ liệu quan hệ đạt chuẩn, lưu đầy đủ và nhất quán dữ liệu bán hàng của sàn.
2. Đảm bảo quy tắc nghiệp vụ ngay ở tầng dữ liệu (ràng buộc, trigger, hàm), không phụ thuộc vào việc app có kiểm tra hay không.
3. Xây dựng app Android cho ba vai trò: khách mua hàng, người bán quản lý gian hàng, quản trị viên giám sát toàn sàn.
4. Cung cấp báo cáo: doanh thu theo gian hàng, danh mục, thời gian; sản phẩm bán chạy; hoa hồng; tỉ lệ hủy đơn.

### 1.3. Đối tượng sử dụng

| Vai trò | Mô tả | Cách xác định |
| --- | --- | --- |
| **Khách hàng** (Customer) | Tìm kiếm sản phẩm, đặt hàng, thanh toán, theo dõi đơn, đánh giá | Mọi tài khoản đã đăng nhập |
| **Người bán** (Seller) | Đăng sản phẩm, quản lý tồn kho, xử lý đơn, tạo voucher của shop, xem thống kê | Tài khoản sở hữu một gian hàng |
| **Quản trị viên** (Admin) | Khóa tài khoản, duyệt gian hàng, quản lý danh mục, voucher toàn sàn, đơn vị vận chuyển, xem báo cáo | `accounts.role = 'admin'` |

Một tài khoản khách hàng có thể đăng ký mở gian hàng để thành người bán, và vẫn mua hàng bình thường.

### 1.4. Kịch bản sử dụng chính

Kịch bản trong bản đề xuất mô tả một lần mua hàng từ nhiều gian hàng. Mỗi bước tương ứng với các use case ở [mục 5](#5-use-case-và-màn-hình):

| Bước | Nội dung | Use case |
| --- | --- | --- |
| B1 | Tạo tài khoản, lưu hai địa chỉ, đặt một địa chỉ mặc định | UC01, UC07 |
| B2 | Duyệt danh mục, chọn phiên bản sản phẩm của hai shop, thêm vào giỏ | UC04–UC06, UC08 |
| B3 | Đặt hàng: hệ thống tách mỗi shop một đơn, áp voucher, kiểm tra và trừ tồn kho | UC09 |
| B4 | Chọn phương thức thanh toán riêng cho từng đơn | UC09 |
| B5 | Người bán xác nhận đơn, bàn giao vận chuyển, nhập mã vận đơn | UC14 |
| B6 | Khách theo dõi trạng thái đơn; hủy được khi đơn chưa giao | UC10 |
| B7 | Đơn hoàn thành: khách chấm sao và viết nhận xét | UC11 |
| B8 | Cuối tháng, quản trị viên xem doanh thu theo shop, danh mục và hoa hồng | UC23 |

---

## 2. Kiến trúc hệ thống

### 2.1. Tổng quan

Hệ thống gồm ba phần, triển khai hoàn toàn trên cloud nên không cần bật máy tính cá nhân khi demo:

```mermaid
flowchart LR
    subgraph Device["Điện thoại / emulator Android"]
        App["App Mộc Market<br/>Kotlin · Jetpack Compose"]
    end
    subgraph Vercel["Vercel (serverless, Singapore)"]
        API["REST API<br/>Node.js 22 · Express 5"]
    end
    subgraph Supabase["Supabase (Singapore)"]
        DB[("PostgreSQL 15+<br/>schema ecommerce")]
    end
    App -- "HTTPS + JSON<br/>JWT Bearer token" --> API
    API -- "SQL (thư viện pg)<br/>qua connection pooler" --> DB
```

- **App** chỉ gọi API, không bao giờ kết nối thẳng tới database.
- **API** xác thực người dùng, phân quyền, kiểm tra dữ liệu đầu vào rồi gọi SQL.
- **Database** giữ toàn bộ quy tắc nghiệp vụ quan trọng (tồn kho, trạng thái đơn, voucher, đánh giá) bằng ràng buộc, trigger và hàm `checkout()`. Vì vậy mọi client, kể cả gọi API bằng Postman, đều phải tuân theo cùng một bộ quy tắc.

### 2.2. Công nghệ

| Phần | Công nghệ |
| --- | --- |
| App Android | Kotlin 2.2, Jetpack Compose, Material 3, Navigation Compose, MVVM, StateFlow, coroutines; minSdk 24 |
| Gọi API | Retrofit 3, kotlinx.serialization, OkHttp 5; JWT lưu trong SharedPreferences |
| Ảnh | Coil 3; ảnh mẫu đóng gói sẵn trong `res/drawable-nodpi` |
| Backend | Node.js 22, Express 5, `pg` (không dùng ORM), `jsonwebtoken`, `bcryptjs` |
| Database | PostgreSQL 15+ (dùng `UNIQUE NULLS NOT DISTINCT`), enum, trigger PL/pgSQL, view báo cáo |
| Kiểm thử | JUnit cho app (chạy trên dữ liệu giả); `node:test` + `supertest` cho API (mỗi file test tự tạo database riêng) |
| Triển khai | API trên Vercel, database trên Supabase |

### 2.3. Kiến trúc app Android

App theo mô hình **MVVM** với tầng Repository. Màn hình chỉ biết interface, không biết dữ liệu lấy từ đâu:

```mermaid
flowchart TB
    subgraph UI["ui/ — Giao diện"]
        Screen["Screen (Composable)<br/>CatalogScreen, CartScreen, OrdersScreen,<br/>SellerScreen, AdminScreen…"]
        VM["ViewModel<br/>giữ UiState dạng StateFlow,<br/>chạy action qua ActionViewModel"]
    end
    subgraph Data["data/ — Dữ liệu"]
        Repo["Repository interface<br/>Product · Cart · Voucher · Order · Account · Management"]
        Mock["data/mock/<br/>Mock…Repository + MockStore<br/>(dữ liệu trong bộ nhớ)"]
        Remote["data/remote/<br/>Api…Repository + Retrofit API<br/>+ DTO + mapper"]
    end
    Model["core/model/<br/>Product, Variant, Order, Voucher,<br/>Address, Review…"]
    Container["AppContainer"]

    Screen -- "sự kiện người dùng" --> VM
    VM -- "UiState" --> Screen
    VM --> Repo
    Repo -.-> Mock
    Repo -.-> Remote
    Container -- "chọn cài đặt" --> Repo
    Mock --> Model
    Remote --> Model
```

- `AppContainer` quyết định dùng cài đặt nào: khi `api.baseUrl` trong `local.properties` có giá trị thì dùng `Api…Repository`; khi để trống (và trong unit test) thì dùng `Mock…Repository`. Màn hình và ViewModel không phải sửa gì khi đổi qua lại.
- `ApiClient` thêm JWT vào mỗi request và đổi lỗi HTTP thành thông báo tiếng Việt do backend trả về. Token hết hạn thì app tự đăng xuất.
- Các thao tác (đặt hàng, hủy đơn, lưu sản phẩm…) chạy qua `ActionViewModel`: hiện thanh tiến trình khi đang chạy, hộp thoại lỗi khi thất bại, và chỉ chuyển màn hình khi thành công.

Cấu trúc thư mục chi tiết: [STRUCTURE.md](STRUCTURE.md).

### 2.4. Kiến trúc backend

```text
backend/src/
├── app.js               # tạo Express app, gắn các route
├── middleware/auth.js   # đọc JWT; requireAuth / requireSeller / requireAdmin
├── routes/              # auth, catalog, addresses, cart, vouchers, orders,
│   ├── seller/          #   seller: shop, sản phẩm, voucher, đơn, thống kê
│   └── admin/           #   admin: tài khoản, shop, danh mục, voucher, vận chuyển, báo cáo
├── validate.js          # kiểm tra dữ liệu đầu vào
└── errors.js            # đổi lỗi PostgreSQL sang thông báo tiếng Việt
```

- **Phân quyền:** token chỉ chứa id tài khoản; mỗi request server đọc lại tài khoản từ database. Vì vậy khóa tài khoản có hiệu lực ngay, token cũ bị từ chối. Người bán chỉ thao tác được trên dữ liệu của shop mình (shop khác trả 404).
- **Định dạng lỗi thống nhất:** `{"error": {"code": "BUSINESS_RULE", "message": "SKU P01-CC chỉ còn 5 sản phẩm"}}`. Lỗi từ trigger trong database được chuyển thẳng thành thông báo tiếng Việt hiện trên app.
- Danh sách API đầy đủ: [backend/README.md](../backend/README.md#6-danh-sách-api-tóm-tắt) và [openapi.yaml](../backend/openapi.yaml).

### 2.5. Luồng đặt hàng

Luồng phức tạp nhất. Toàn bộ chạy trong **một transaction**: lỗi ở bất kỳ bước nào thì không đơn nào được tạo và tồn kho giữ nguyên.

```mermaid
sequenceDiagram
    actor K as Khách hàng
    participant A as App Android
    participant S as REST API
    participant D as PostgreSQL

    K->>A: Bấm "Đặt hàng" (địa chỉ, voucher, phương thức thanh toán từng shop)
    A->>S: POST /orders/checkout + JWT
    S->>D: BEGIN, gọi checkout(khách, địa chỉ, voucher, phí ship)
    Note over D: Khóa các biến thể (FOR UPDATE)<br/>Tách giỏ thành mỗi shop một đơn<br/>Kiểm tra shop hoạt động, sản phẩm còn bán, đủ tồn kho<br/>Chụp lại giá, tên, hoa hồng, địa chỉ<br/>Trừ tồn kho, áp voucher, tăng lượt dùng<br/>Xóa giỏ hàng
    D-->>S: Danh sách mã đơn mới
    S->>D: Ghi payments trạng thái pending, rồi COMMIT
    S-->>A: Các đơn vừa tạo
    A-->>K: Chuyển sang màn Đơn hàng
```

---

## 3. Thiết kế cơ sở dữ liệu (ERD)

Schema đầy đủ: [docs/database/schema.sql](database/schema.sql), có kịch bản kiểm thử [test_schema.sql](database/test_schema.sql). Tiền tệ lưu bằng `bigint` theo đơn vị VND, không dùng số thực.

### 3.1. Sơ đồ ERD

```mermaid
erDiagram
    ACCOUNTS ||--o{ ADDRESSES : "có"
    ACCOUNTS ||--o| SHOPS : "sở hữu"
    ACCOUNTS ||--o| CARTS : "có"
    ACCOUNTS ||--o{ ORDERS : "đặt"
    SHOPS ||--o{ PRODUCTS : "bán"
    SHOPS ||--o{ ORDERS : "nhận"
    SHOPS |o--o{ VOUCHERS : "phát hành"
    CATEGORIES |o--o{ CATEGORIES : "là cha của"
    CATEGORIES ||--o{ PRODUCTS : "phân loại"
    PRODUCTS ||--|{ PRODUCT_VARIANTS : "có"
    CARTS ||--o{ CART_ITEMS : "chứa"
    PRODUCT_VARIANTS ||--o{ CART_ITEMS : "được thêm vào"
    PRODUCT_VARIANTS ||--o{ ORDER_ITEMS : "được mua trong"
    VOUCHERS |o--o{ ORDERS : "áp dụng cho"
    ORDERS ||--|{ ORDER_ITEMS : "gồm"
    ORDER_ITEMS ||--o{ REVIEWS : "được bình luận"
    ORDERS ||--o{ PAYMENTS : "có các lần thanh toán"
    ORDERS ||--o| SHIPMENTS : "có vận đơn"
    SHIPPING_CARRIERS ||--o{ SHIPMENTS : "vận chuyển"

    ACCOUNTS {
        bigint account_id PK
        varchar username UK
        varchar email UK
        varchar phone UK
        text password_hash
        varchar full_name
        enum role "customer | admin"
        enum status "active | locked"
    }
    ADDRESSES {
        bigint address_id PK
        bigint account_id FK
        varchar label
        varchar recipient_name
        varchar recipient_phone
        text address_line
        boolean is_default
    }
    SHOPS {
        bigint shop_id PK
        bigint owner_id FK, UK
        varchar name UK
        text description
        enum status "pending | active | suspended | closed"
    }
    CATEGORIES {
        bigint category_id PK
        bigint parent_id FK
        varchar name
        numeric commission_rate "0..1"
    }
    PRODUCTS {
        bigint product_id PK
        bigint shop_id FK
        bigint category_id FK
        varchar name
        text description
        enum status "active | hidden | discontinued"
        text image_url
    }
    PRODUCT_VARIANTS {
        bigint variant_id PK
        bigint product_id FK
        varchar sku UK
        varchar color
        varchar size
        bigint price "> 0"
        int stock_quantity ">= 0"
        boolean is_active
    }
    CARTS {
        bigint cart_id PK
        bigint account_id FK, UK
    }
    CART_ITEMS {
        bigint cart_id PK, FK
        bigint variant_id PK, FK
        int quantity "> 0"
    }
    VOUCHERS {
        bigint voucher_id PK
        varchar code UK
        bigint shop_id FK "NULL = toàn sàn"
        enum discount_type "fixed | percent"
        bigint discount_value
        bigint max_discount
        bigint min_order_value
        timestamptz start_at
        timestamptz end_at
        int usage_limit
        int used_count
        boolean refund_usage_on_cancel
        boolean is_active
    }
    SHIPPING_CARRIERS {
        bigint carrier_id PK
        varchar name UK
        boolean is_active
    }
    ORDERS {
        bigint order_id PK
        bigint customer_id FK
        bigint shop_id FK
        bigint voucher_id FK
        varchar recipient_name "bản chụp"
        varchar recipient_phone "bản chụp"
        text shipping_address "bản chụp"
        bigint subtotal "tự tính"
        bigint shipping_fee
        bigint discount_amount
        bigint total_amount "cột sinh tự động"
        enum status
        timestamptz created_at
    }
    ORDER_ITEMS {
        bigint order_id PK, FK
        bigint variant_id PK, FK
        varchar product_name "bản chụp"
        varchar variant_label "bản chụp"
        bigint unit_price "bản chụp"
        int quantity
        bigint line_total "cột sinh tự động"
        numeric commission_rate "bản chụp"
        smallint rating "1..5, chấm một lần"
    }
    REVIEWS {
        bigint review_id PK
        bigint order_id FK
        bigint variant_id FK
        text comment
        timestamptz created_at
    }
    PAYMENTS {
        bigint payment_id PK
        bigint order_id FK
        enum method "cod | bank_transfer | e_wallet | card"
        enum status "pending | succeeded | failed | refunded"
        bigint amount
        timestamptz paid_at
    }
    SHIPMENTS {
        bigint shipment_id PK
        bigint order_id FK, UK
        bigint carrier_id FK
        varchar tracking_code UK
        timestamptz delivered_at
    }
```

### 3.2. Các bảng

| Nhóm | Bảng | Vai trò |
| --- | --- | --- |
| Người dùng | `accounts`, `addresses`, `shops` | Tài khoản, sổ địa chỉ, gian hàng (mỗi tài khoản tối đa một shop) |
| Sản phẩm | `categories`, `products`, `product_variants` | Cây danh mục kèm tỉ lệ hoa hồng; sản phẩm; biến thể giữ SKU, giá và tồn kho |
| Giao dịch | `carts`, `cart_items`, `vouchers`, `orders`, `order_items`, `payments` | Giỏ hàng, mã giảm giá, đơn hàng (mỗi shop một đơn), chi tiết đơn, các lần thanh toán |
| Sau bán | `shipping_carriers`, `shipments`, `reviews` | Đơn vị vận chuyển, vận đơn, bình luận |

Giá trị dẫn xuất không lưu cứng mà tính bằng **view**:

| View | Nội dung |
| --- | --- |
| `product_rating_stats`, `shop_rating_stats` | Điểm sao trung bình và số lượt chấm của sản phẩm và gian hàng |
| `low_stock_variants` | Biến thể sắp hết hàng (cảnh báo cho người bán) |
| `shop_monthly_revenue`, `category_monthly_revenue` | Doanh thu và hoa hồng theo tháng, theo shop và theo danh mục |
| `product_sales` | Số lượng bán và doanh thu từng sản phẩm (top bán chạy) |
| `shop_cancellation_rate` | Tỉ lệ hủy đơn của từng shop |

### 3.3. Những điểm đã sửa so với ERD trong bản đề xuất

| # | ERD ban đầu | Thiết kế hiện tại | Lý do |
| --- | --- | --- | --- |
| 1 | `order_items` khóa theo `product_id` | Khóa theo `variant_id`, kèm bản chụp tên, nhãn biến thể, đơn giá, tỉ lệ hoa hồng | Giá và tồn kho nằm ở biến thể; đơn cũ không đổi khi người bán sửa sản phẩm |
| 2 | Đơn có đúng một lần thanh toán | Một đơn nhiều dòng `payments`, tối đa một dòng thành công | Ghi nhận được cả các lần thanh toán thất bại |
| 3 | Trạng thái: Chờ xác nhận, Đã xác nhận, Thành công, Thất bại | 5 bước + hủy: `pending → confirmed → shipping → delivered → completed`, `cancelled` | Khớp quy tắc nghiệp vụ mục 5.2.5 của đề xuất |
| 4 | Thiếu nhiều thuộc tính | Thêm SKU, giá trị và loại giảm của voucher, phí ship, tổng tiền, ngày đặt, mã vận đơn, địa chỉ mặc định, hoa hồng danh mục, vai trò và mật khẩu | Cần để tính tiền, báo cáo và đăng nhập |
| 5 | Đánh giá gộp một bảng | Số sao lưu ở `order_items` (chấm một lần); bình luận ở `reviews` (viết nhiều lần) | Đúng quy tắc "chấm sao một lần, bình luận nhiều lần" |
| 6 | `accounts` có cột `shops` | Bỏ; dùng `shops.owner_id` (UNIQUE) | Tránh dư thừa dữ liệu hai chiều |
| 7 | "Shipment" vừa là đơn vị vận chuyển vừa là vận đơn | Tách `shipping_carriers` và `shipments` | Một đơn vị vận chuyển phục vụ nhiều vận đơn; mã vận đơn duy nhất |
| 8 | Một tài khoản nhiều giỏ hàng | Mỗi tài khoản một giỏ (`carts.account_id` UNIQUE) | Đơn giản, đúng cách app sử dụng |

---

## 4. Quy tắc nghiệp vụ

Cột **"Đảm bảo bởi"** cho biết quy tắc được kiểm tra ở đâu. Phần lớn nằm trong database, nên không client nào vượt qua được.

### 4.1. Tài khoản và gian hàng

| Quy tắc | Đảm bảo bởi |
| --- | --- |
| Email, số điện thoại, username là duy nhất (email và username không phân biệt hoa thường) | Unique index trên `lower(email)`, `lower(username)`, `phone` |
| Email và số điện thoại đúng định dạng | `CHECK` bằng biểu thức chính quy |
| Mỗi tài khoản sở hữu tối đa một gian hàng; mỗi gian hàng thuộc đúng một tài khoản | `shops.owner_id NOT NULL UNIQUE` |
| Mỗi khách có nhiều địa chỉ, **đúng một** địa chỉ mặc định: địa chỉ đầu tiên tự thành mặc định; đặt mặc định mới thì bỏ mặc định cũ; xóa địa chỉ mặc định thì chuyển sang địa chỉ khác | Partial unique index + trigger `addresses_keep_one_default`, `addresses_reassign_default` |
| Tài khoản bị khóa không đăng nhập và không đặt hàng được; khóa có hiệu lực ngay | Backend kiểm tra mỗi request; hàm `checkout()` kiểm tra `status = 'active'` |
| Không khóa được tài khoản admin | Backend (`/admin/users/:id/lock`) |
| Shop mới ở trạng thái **chờ duyệt**; chỉ shop **đang hoạt động** mới hiện cho khách và nhận đơn; shop bị đóng mất quyền người bán | Enum `shop_status`; backend lọc theo trạng thái; `checkout()` chặn shop không hoạt động |

### 4.2. Danh mục và sản phẩm

| Quy tắc | Đảm bảo bởi |
| --- | --- |
| Danh mục dạng cây nhiều cấp, không có vòng lặp, không tự làm cha của chính mình; tên không trùng trong cùng một cha | `CHECK`, `UNIQUE NULLS NOT DISTINCT (parent_id, name)`, trigger `categories_no_cycle` |
| Tỉ lệ hoa hồng mỗi danh mục trong khoảng 0–100% | `CHECK (commission_rate BETWEEN 0 AND 1)` |
| Mỗi sản phẩm thuộc đúng một shop và một danh mục | Khóa ngoại `NOT NULL` |
| Mỗi sản phẩm có **ít nhất một biến thể**; giá và tồn kho quản lý theo biến thể | Constraint trigger kiểm tra lúc COMMIT (`DEFERRABLE INITIALLY DEFERRED`) |
| SKU duy nhất; giá > 0; tồn kho ≥ 0; không trùng tổ hợp màu/size trong một sản phẩm | `UNIQUE`, `CHECK` |
| Sản phẩm có thể ẩn hoặc ngừng bán; không mua được sản phẩm ẩn, ngừng bán hoặc biến thể đã tắt | Enum `product_status`; `checkout()` kiểm tra |

### 4.3. Giỏ hàng và đơn hàng

| Quy tắc | Đảm bảo bởi |
| --- | --- |
| Trong giỏ, mỗi biến thể chỉ xuất hiện một lần, số lượng > 0 | Khóa chính `(cart_id, variant_id)`, `CHECK (quantity > 0)` |
| Giỏ hàng chứa sản phẩm từ nhiều shop; khi đặt hàng **tách mỗi shop một đơn** | Hàm `checkout()` |
| Mỗi đơn thuộc đúng một khách và một shop; mọi biến thể trong đơn phải thuộc shop của đơn | Khóa ngoại + trigger `order_items_check` |
| Đơn lưu **bản chụp** đơn giá, tên sản phẩm, nhãn biến thể, tỉ lệ hoa hồng và địa chỉ giao tại thời điểm đặt | Cột snapshot trong `orders`, `order_items` |
| Không bán vượt tồn kho; tồn kho bị trừ khi đặt thành công; hai người đặt cùng lúc không làm âm kho | `checkout()` khóa biến thể bằng `SELECT … FOR UPDATE` theo thứ tự cố định, kiểm tra rồi trừ kho; `CHECK (stock_quantity >= 0)` |
| Chi tiết đơn chỉ được sửa khi đơn còn "Chờ xác nhận" | Trigger `order_items_check` |
| `subtotal` luôn bằng tổng `đơn giá × số lượng` | Cột sinh `line_total` + trigger `order_items_sync_subtotal` |
| **Tổng tiền = tiền hàng + phí vận chuyển − giảm giá**, luôn không âm | Cột sinh `total_amount`; `CHECK (discount_amount <= subtotal + shipping_fee)` |
| Phí vận chuyển cố định 30.000 ₫ mỗi đơn | Backend truyền vào `checkout()` |

### 4.4. Voucher

| Quy tắc | Đảm bảo bởi |
| --- | --- |
| Mã voucher duy nhất (không phân biệt hoa thường) | Unique index trên `upper(code)` |
| Voucher có thời gian hiệu lực, giá trị đơn tối thiểu, giới hạn lượt dùng; có thể tắt tạm thời | Các cột và `CHECK` của `vouchers`; `checkout()` kiểm tra từng điều kiện và báo lỗi cụ thể |
| Voucher của shop chỉ dùng cho đơn của shop đó; voucher không gắn shop dùng được toàn sàn | `checkout()` + trigger `orders_check_voucher_shop` |
| Mỗi đơn dùng tối đa một voucher | Cột `orders.voucher_id` đơn trị |
| Giảm theo số tiền cố định hoặc theo %, có trần giảm tối đa; không giảm quá tổng tiền | `checkout()` tính `least(...)` |
| Dùng voucher thì tăng lượt đã dùng; hủy đơn thì hoàn lượt nếu voucher cho phép | `checkout()` tăng `used_count`; trigger `orders_on_cancel` giảm lại khi `refund_usage_on_cancel` |

### 4.5. Trạng thái đơn, thanh toán và vận đơn

Trạng thái đơn chỉ được chuyển theo đúng sơ đồ sau (trigger `orders_check_status` chặn mọi bước nhảy khác):

```mermaid
stateDiagram-v2
    [*] --> pending : Khách đặt hàng
    pending --> confirmed : Người bán xác nhận
    pending --> cancelled : Khách hủy / người bán từ chối
    confirmed --> shipping : Bàn giao vận chuyển (bắt buộc có vận đơn)
    confirmed --> cancelled : Khách hủy / người bán từ chối
    shipping --> delivered : Người bán báo đã giao
    delivered --> completed : Khách xác nhận đã nhận
    completed --> [*]
    cancelled --> [*]

    pending : Chờ xác nhận
    confirmed : Đã xác nhận
    shipping : Đang giao
    delivered : Đã giao
    completed : Hoàn thành
    cancelled : Đã hủy
```

| Quy tắc | Đảm bảo bởi |
| --- | --- |
| Đơn mới luôn ở "Chờ xác nhận"; chỉ hủy được khi chưa chuyển sang "Đang giao" | Trigger `orders_check_status` |
| Chuyển sang "Đang giao" phải có vận đơn | Trigger `orders_check_status` |
| Hủy đơn tự **hoàn tồn kho**, hoàn lượt voucher, đánh dấu khoản thanh toán đang chờ là thất bại; chỉ chạy một lần | Trigger `orders_on_cancel` (hủy là trạng thái cuối) |
| Một đơn nhiều lần thanh toán (kể cả thất bại), **tối đa một lần thành công**; số tiền thành công phải đúng bằng tổng tiền đơn | Partial unique index; trigger `payments_check_amount` |
| Phương thức: COD, chuyển khoản, ví điện tử, thẻ. Thanh toán là mô phỏng; đơn COD được ghi nhận đã thu khi khách xác nhận hoàn thành | Enum `payment_method`; backend |
| Mỗi đơn tối đa một vận đơn; mã vận đơn duy nhất | `shipments.order_id UNIQUE`, `tracking_code UNIQUE` |

### 4.6. Đánh giá và báo cáo

| Quy tắc | Đảm bảo bởi |
| --- | --- |
| Chỉ đánh giá sản phẩm trong đơn **của chính mình** đã **hoàn thành** | Backend kiểm tra chủ đơn; trigger `order_items_check_rating`, `reviews_check_order` |
| Mỗi món chỉ **chấm sao một lần**, từ 1 đến 5; bình luận viết được nhiều lần | `CHECK (rating BETWEEN 1 AND 5)`; trigger chặn chấm lại; bảng `reviews` riêng |
| Điểm trung bình của sản phẩm và shop **tính từ dữ liệu**, không lưu cứng | View `product_rating_stats`, `shop_rating_stats` |
| Doanh thu chỉ tính đơn **Hoàn thành**: tiền hàng, không gồm phí ship, không trừ voucher | View `shop_monthly_revenue`, `category_monthly_revenue`, `product_sales` |
| Hoa hồng sàn = tiền hàng × tỉ lệ hoa hồng **đã chụp lúc đặt** | `order_items.commission_rate` |

---

## 5. Use case và màn hình

### 5.1. Danh sách use case

```mermaid
flowchart LR
    KH(["👤 Khách hàng"])
    NB(["🏪 Người bán"])
    AD(["🛡️ Quản trị viên"])

    subgraph Chung["Chung"]
        UC01["UC01 Đăng ký"]
        UC02["UC02 Đăng nhập / đăng xuất"]
        UC03["UC03 Hồ sơ, đổi mật khẩu"]
    end
    subgraph Mua["Mua hàng"]
        UC04["UC04 Tìm kiếm, lọc sản phẩm"]
        UC05["UC05 Xem sản phẩm, chọn phiên bản"]
        UC06["UC06 Xem gian hàng"]
        UC07["UC07 Quản lý sổ địa chỉ"]
        UC08["UC08 Quản lý giỏ hàng"]
        UC09["UC09 Đặt hàng: voucher, thanh toán"]
        UC10["UC10 Theo dõi, hủy đơn"]
        UC11["UC11 Nhận hàng, đánh giá"]
    end
    subgraph Ban["Bán hàng"]
        UC12["UC12 Mở và quản lý gian hàng"]
        UC13["UC13 Sản phẩm, biến thể, tồn kho"]
        UC14["UC14 Xử lý đơn"]
        UC15["UC15 Voucher của shop"]
        UC16["UC16 Thống kê shop"]
    end
    subgraph QuanTri["Quản trị"]
        UC17["UC17 Tổng quan toàn sàn"]
        UC18["UC18 Khóa / mở tài khoản"]
        UC19["UC19 Duyệt, tạm ngưng, đóng shop"]
        UC20["UC20 Danh mục, hoa hồng"]
        UC21["UC21 Voucher toàn sàn"]
        UC22["UC22 Đơn vị vận chuyển"]
        UC23["UC23 Báo cáo"]
    end

    KH --- Chung
    KH --- Mua
    NB --- Ban
    AD --- QuanTri
```

Người bán và quản trị viên cũng dùng được các use case **Chung** và **Mua hàng**: người bán vẫn là một khách hàng.

### 5.2. Use case chung

#### UC01 — Đăng ký tài khoản · UC02 — Đăng nhập

- **Tác nhân:** khách chưa đăng nhập.
- **Luồng chính:** nhập họ tên, email, số điện thoại, mật khẩu → hệ thống kiểm tra định dạng và trùng lặp → tạo tài khoản. Đăng nhập bằng email + mật khẩu, server trả JWT, app lưu lại để dùng cho các lần mở sau.
- **Ngoại lệ:** email hoặc số điện thoại đã dùng; sai mật khẩu; tài khoản bị khóa.

| Đăng ký | Đăng nhập |
| :---: | :---: |
| <img src="screenshots/01-register.png" width="240" alt="Màn hình đăng ký"> | <img src="screenshots/02-login.png" width="240" alt="Màn hình đăng nhập"> |

#### UC03 — Hồ sơ và đổi mật khẩu

- **Luồng chính:** mở tab Tài khoản → sửa họ tên, số điện thoại; hoặc đổi mật khẩu (phải nhập đúng mật khẩu cũ). Tài khoản có shop thấy thêm mục "Quản lý gian hàng"; admin thấy thêm "Quản lý toàn sàn".

| Tài khoản | Hồ sơ | Đổi mật khẩu |
| :---: | :---: | :---: |
| <img src="screenshots/17-account.png" width="230" alt="Tab tài khoản"> | <img src="screenshots/18-profile.png" width="230" alt="Hồ sơ"> | <img src="screenshots/19-change-password.png" width="230" alt="Đổi mật khẩu"> |

### 5.3. Khách hàng

#### UC04 — Tìm kiếm và lọc sản phẩm

- **Luồng chính:** trang chủ hiện banner và danh sách gợi ý. Khách tìm theo tên, lọc theo danh mục (gồm danh mục con), khoảng giá và điểm đánh giá; các bộ lọc kết hợp với nhau.
- **Ví dụ trong ảnh:** lọc "Điện tử" + "300k – 700k" còn 1 sản phẩm; danh mục con "Âm thanh" hiện ra khi chọn danh mục cha.

| Trang chủ | Danh sách gợi ý | Lọc theo danh mục và giá |
| :---: | :---: | :---: |
| <img src="screenshots/03-home.png" width="230" alt="Trang chủ"> | <img src="screenshots/04-home-products.png" width="230" alt="Danh sách sản phẩm"> | <img src="screenshots/05-category-filter.png" width="230" alt="Lọc danh mục và giá"> |

#### UC05 — Xem chi tiết sản phẩm, chọn phiên bản · UC06 — Xem gian hàng

- **Luồng chính:** mở sản phẩm → chọn phiên bản. Giá, ảnh và số lượng còn lại đổi theo phiên bản ("Tiêu chuẩn" còn 15, "Cao cấp" còn 8) → "Thêm vào giỏ hàng". Kéo xuống xem điểm sao trung bình và bình luận của người mua. Bấm tên shop để xem trang gian hàng cùng các sản phẩm đang bán.
- **Quy tắc:** không thêm vượt số lượng tồn kho; điểm sao và "Đã bán" tính từ dữ liệu đơn hàng.

| Chi tiết, chọn phiên bản | Đánh giá từ người mua | Trang gian hàng |
| :---: | :---: | :---: |
| <img src="screenshots/06-product-detail.png" width="230" alt="Chi tiết sản phẩm"> | <img src="screenshots/07-product-reviews.png" width="230" alt="Đánh giá sản phẩm"> | <img src="screenshots/08-shop-page.png" width="230" alt="Trang gian hàng"> |

#### UC07 — Quản lý sổ địa chỉ

- **Luồng chính:** Tài khoản → Sổ địa chỉ → thêm, sửa, xóa, đặt mặc định.
- **Quy tắc:** luôn có đúng một địa chỉ mặc định (địa chỉ đầu tiên tự thành mặc định; xóa địa chỉ mặc định thì địa chỉ khác được chọn thay).

| Sổ địa chỉ | Thêm địa chỉ |
| :---: | :---: |
| <img src="screenshots/12-address-book.png" width="240" alt="Sổ địa chỉ"> | <img src="screenshots/13-address-form.png" width="240" alt="Form thêm địa chỉ"> |

#### UC08 — Quản lý giỏ hàng · UC09 — Đặt hàng

- **Luồng chính:**
  1. Mở Giỏ hàng: sản phẩm được nhóm theo shop; tăng giảm số lượng hoặc xóa.
  2. Chọn địa chỉ nhận hàng (mặc định được chọn sẵn).
  3. Với **từng shop**: nhập voucher và chọn phương thức thanh toán (COD, chuyển khoản, ví điện tử, thẻ). Mỗi shop hiện tiền hàng, phí vận chuyển, giảm giá và thành tiền.
  4. Bấm "Đặt hàng" → hệ thống tạo mỗi shop một đơn (xem [luồng đặt hàng](#25-luồng-đặt-hàng)).
- **Ví dụ trong ảnh:** giỏ có 2 sản phẩm từ Sound House và Mộc Studio nên sẽ tạo 2 đơn. Voucher `MOC10` của Mộc Studio giảm 10% (29.900 ₫) cho đơn Mộc Studio; tổng thanh toán giảm từ 1.149.000 ₫ xuống 1.119.100 ₫.
- **Ngoại lệ:** giỏ trống; chưa có địa chỉ; hết hàng ("SKU … chỉ còn n sản phẩm"); voucher sai shop, hết hạn, hết lượt hoặc đơn chưa đạt giá trị tối thiểu; shop ngừng hoạt động. Mọi lỗi đều không tạo đơn nào.

| Giỏ hàng, địa chỉ | Voucher và thanh toán theo shop | Áp dụng voucher MOC10 |
| :---: | :---: | :---: |
| <img src="screenshots/09-cart.png" width="230" alt="Giỏ hàng"> | <img src="screenshots/10-cart-payment.png" width="230" alt="Chọn phương thức thanh toán"> | <img src="screenshots/11-cart-voucher.png" width="230" alt="Áp dụng voucher"> |

#### UC10 — Theo dõi và hủy đơn · UC11 — Nhận hàng và đánh giá

- **Luồng chính:** tab Đơn hàng liệt kê đơn kèm ảnh, trạng thái đơn và trạng thái thanh toán; lọc theo trạng thái. Chi tiết đơn hiện địa chỉ đã chụp, đơn vị vận chuyển và mã vận đơn, thanh toán, tiền hàng, phí ship, giảm giá, tổng tiền.
  - Đơn "Chờ xác nhận" hoặc "Đã xác nhận": có nút **Hủy đơn hàng** (tồn kho và lượt voucher được hoàn lại).
  - Đơn "Đã giao": khách bấm xác nhận đã nhận → "Hoàn thành".
  - Đơn "Hoàn thành": chấm sao một lần cho mỗi món và viết bình luận (nhiều lần).

| Danh sách đơn | Đơn chờ xác nhận (hủy được) | Đơn hoàn thành (đã chấm sao) |
| :---: | :---: | :---: |
| <img src="screenshots/14-orders.png" width="230" alt="Danh sách đơn hàng"> | <img src="screenshots/15-order-detail-pending.png" width="230" alt="Chi tiết đơn chờ xác nhận"> | <img src="screenshots/16-order-detail-completed.png" width="230" alt="Chi tiết đơn hoàn thành"> |

### 5.4. Người bán

#### UC12 — Mở và quản lý gian hàng

- **Luồng chính:** khách hàng đăng ký mở gian hàng (tên, mô tả) → shop ở trạng thái **chờ duyệt** cho tới khi admin duyệt. Khi đã hoạt động, trang tổng quan hiện số sản phẩm đang bán, đơn chờ xác nhận, chờ giao, sắp hết hàng, voucher đang chạy và doanh thu; người bán sửa được thông tin shop.

| Tổng quan gian hàng |
| :---: |
| <img src="screenshots/20-seller-dashboard.png" width="240" alt="Tổng quan gian hàng"> |

#### UC13 — Quản lý sản phẩm, biến thể và tồn kho

- **Luồng chính:** danh sách sản phẩm của shop kèm từng biến thể (SKU, giá, tồn kho). Người bán thêm hoặc sửa sản phẩm (tên, mô tả, danh mục, các biến thể màu/size/SKU/giá/tồn kho), sửa nhanh tồn kho, **ẩn** hoặc **ngừng bán** sản phẩm.
- **Quy tắc:** sản phẩm phải có ít nhất một biến thể; SKU không trùng (để trống thì hệ thống tự tạo); giá > 0; tồn kho ≥ 0.

| Danh sách sản phẩm | Sửa tồn kho nhanh | Form sản phẩm và biến thể |
| :---: | :---: | :---: |
| <img src="screenshots/21-seller-products.png" width="230" alt="Danh sách sản phẩm của shop"> | <img src="screenshots/22-seller-stock.png" width="230" alt="Sửa tồn kho"> | <img src="screenshots/23-seller-product-form.png" width="230" alt="Form sản phẩm"> |

#### UC14 — Xử lý đơn · UC15 — Voucher của shop · UC16 — Thống kê

- **Xử lý đơn:** đơn chia theo trạng thái. Người bán **xác nhận** hoặc **từ chối** đơn chờ; **bàn giao vận chuyển** (chọn đơn vị vận chuyển, nhập mã vận đơn) cho đơn đã xác nhận; **báo đã giao** cho đơn đang giao.
- **Voucher của shop:** tạo, sửa, bật/tắt voucher giảm cố định hoặc theo % (có trần), đơn tối thiểu, thời gian hiệu lực, số lượt.
- **Thống kê:** doanh thu (chỉ đơn hoàn thành), tỉ lệ hủy, hoa hồng sàn, số tiền thực nhận, doanh thu theo ngày và tháng, sản phẩm bán chạy, cảnh báo biến thể còn ≤ 5 sản phẩm.

| Xử lý đơn | Voucher của shop | Thống kê |
| :---: | :---: | :---: |
| <img src="screenshots/24-seller-orders.png" width="230" alt="Đơn hàng của shop"> | <img src="screenshots/25-seller-vouchers.png" width="230" alt="Voucher của shop"> | <img src="screenshots/26-seller-stats.png" width="230" alt="Thống kê shop"> |

### 5.5. Quản trị viên

#### UC17 — Tổng quan · UC18 — Quản lý tài khoản · UC19 — Quản lý gian hàng

- **Tổng quan:** số tài khoản, sản phẩm, đơn hàng, doanh thu tháng, tình trạng các gian hàng và danh sách shop cần duyệt.
- **Tài khoản:** tìm theo tên, email, số điện thoại; **khóa** hoặc **mở khóa** (không khóa được admin). Khóa có hiệu lực ngay: mọi request tiếp theo của tài khoản đó bị từ chối (HTTP 403) và không đăng nhập lại được.
- **Gian hàng:** lọc theo trạng thái; **duyệt** shop chờ, **tạm ngưng**, **mở lại**, **đóng**. Shop không hoạt động bị ẩn khỏi khách và không nhận đơn mới.

| Tổng quan toàn sàn | Tài khoản | Gian hàng |
| :---: | :---: | :---: |
| <img src="screenshots/27-admin-dashboard.png" width="230" alt="Tổng quan admin"> | <img src="screenshots/28-admin-users.png" width="230" alt="Quản lý tài khoản"> | <img src="screenshots/29-admin-shops.png" width="230" alt="Quản lý gian hàng"> |

#### UC20 — Danh mục · UC21 — Voucher toàn sàn · UC22 — Đơn vị vận chuyển · UC23 — Báo cáo

- **Danh mục:** cây nhiều cấp; thêm, sửa, xóa; đặt tỉ lệ hoa hồng cho từng danh mục. Không xóa được danh mục đang có sản phẩm hoặc danh mục con.
- **Voucher toàn sàn:** voucher không gắn shop, dùng được cho đơn của mọi shop; bật/tắt nhanh.
- **Đơn vị vận chuyển:** thêm, đổi tên, bật/tắt (GHN, GHTK, Viettel Post…). Người bán chỉ chọn được đơn vị đang hoạt động.
- **Báo cáo:** tổng doanh thu, hoa hồng sàn thu được, tỉ lệ hủy toàn sàn, doanh thu theo tháng, theo shop, theo danh mục, top shop và top sản phẩm bán chạy.

| Danh mục và hoa hồng | Voucher toàn sàn | Đơn vị vận chuyển | Báo cáo |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/30-admin-categories.png" width="190" alt="Danh mục"> | <img src="screenshots/31-admin-vouchers.png" width="190" alt="Voucher toàn sàn"> | <img src="screenshots/32-admin-carriers.png" width="190" alt="Đơn vị vận chuyển"> | <img src="screenshots/33-admin-reports.png" width="190" alt="Báo cáo"> |

---

## 6. Cách chạy và tài khoản demo

### 6.1. Tài khoản demo

Mật khẩu đều là `123456`.

| Email | Vai trò |
| --- | --- |
| `minhanh@example.com` | Khách hàng, đồng thời là chủ shop **Mộc Studio** |
| `sound@example.com`, `urban@example.com`, `nhaxinh@example.com`, `beauty@example.com` | Chủ các shop Sound House, Urban Store, Nhà Xinh, Pure Beauty |
| `lan@example.com` | Khách hàng không có shop |
| `admin@example.com` | Quản trị viên |

Voucher mẫu: `MOC10` (Mộc Studio, giảm 10% tối đa 50.000 ₫, đơn từ 150.000 ₫) và `MOCMARKET20K` (toàn sàn, giảm 20.000 ₫, đơn từ 200.000 ₫).

### 6.2. Chạy app

1. Mở thư mục gốc bằng Android Studio, chờ Gradle sync.
2. Chọn nguồn dữ liệu trong `local.properties` (file này không commit):
   - `api.baseUrl=<địa chỉ backend>`: dùng backend thật (bản trên Vercel, hoặc `http://10.0.2.2:3000/` khi chạy backend trên máy và dùng emulator);
   - bỏ trống hoặc không khai báo: dùng dữ liệu giả trong bộ nhớ, chạy được khi không có mạng.
3. Chạy trên emulator hoặc điện thoại Android 7.0 (API 24) trở lên.

Kiểm thử app (dùng dữ liệu giả, không cần mạng):

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

### 6.3. Chạy backend trên máy

Xem chi tiết ở [backend/README.md](../backend/README.md). Tóm tắt:

```bash
cd backend
npm install
cp .env.example .env      # điền DATABASE_URL, JWT_SECRET
npm run db:setup          # tạo database, chạy schema.sql, migrations, dữ liệu mẫu
npm start                 # http://localhost:3000
npm test                  # mỗi file test tự tạo rồi xóa một database riêng
```

---

## 7. Hạn chế hiện tại

- **Thanh toán là mô phỏng:** hệ thống ghi nhận phương thức và trạng thái thanh toán, không nối cổng thanh toán thật.
- **Phí vận chuyển cố định** 30.000 ₫ mỗi đơn, chưa tính theo khoảng cách hay cân nặng.
- **Chưa có nút "Thử lại"** khi lỗi mạng: app hiện hộp thoại lỗi, người dùng mở lại màn hình để tải lại.
- **Ảnh sản phẩm** của dữ liệu mẫu được đóng gói trong app; người bán chỉ nhập được đường dẫn ảnh, chưa tải ảnh từ máy lên.
- Backend chạy serverless trên gói miễn phí, nên **lần gọi đầu tiên sau một thời gian không dùng có thể chậm** vài giây.
