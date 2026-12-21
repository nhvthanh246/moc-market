# BÁO CÁO TỔNG QUAN VÀ PHÂN TÍCH HỆ THỐNG MỘC MARKET

## 1. Mô tả ứng dụng

### 1.1. Tổng quan

Mộc Market là ứng dụng thương mại điện tử trên nền tảng Android, được xây dựng theo mô hình sàn nhiều người bán (multi-vendor marketplace). Hệ thống cho phép nhiều cửa hàng cùng đăng bán sản phẩm trên một nền tảng; khách hàng có thể tìm kiếm, lựa chọn và mua sản phẩm từ nhiều cửa hàng trong cùng một lần đặt hàng. Quản trị viên chịu trách nhiệm quản lý và giám sát hoạt động chung của sàn.

Hệ thống gồm ba thành phần chính: ứng dụng Android dành cho người dùng, REST API xử lý nghiệp vụ phía máy chủ và cơ sở dữ liệu PostgreSQL lưu trữ dữ liệu tập trung. Ứng dụng Android được phát triển bằng Kotlin và Jetpack Compose; backend sử dụng Node.js và Express; cơ sở dữ liệu sử dụng PostgreSQL.

### 1.2. Mục tiêu và phạm vi

Mục tiêu của Mộc Market là cung cấp một nền tảng thống nhất để:

- Khách hàng tìm kiếm sản phẩm, quản lý giỏ hàng, đặt hàng, thanh toán mô phỏng, theo dõi đơn và đánh giá sản phẩm.
- Người bán quản lý gian hàng, sản phẩm, biến thể, tồn kho, đơn hàng, voucher và thống kê kinh doanh.
- Quản trị viên quản lý tài khoản, xét duyệt gian hàng, quản lý danh mục, voucher toàn sàn, đơn vị vận chuyển và báo cáo hoạt động.
- Dữ liệu giao dịch được lưu trữ nhất quán; các quy tắc quan trọng được kiểm soát tại backend và cơ sở dữ liệu, không phụ thuộc hoàn toàn vào kiểm tra từ ứng dụng.

Phạm vi hiện tại tập trung vào các quy trình cốt lõi của một sàn thương mại điện tử. Thanh toán đang ở chế độ mô phỏng, phí vận chuyển được tính cố định 30.000 VND cho mỗi đơn và hệ thống chưa tích hợp quy trình tải ảnh sản phẩm trực tiếp từ thiết bị.

### 1.3. Đối tượng sử dụng

| Tác nhân | Vai trò và trách nhiệm |
|---|---|
| Khách hàng (Customer) | Đăng ký, đăng nhập, tìm kiếm sản phẩm, quản lý địa chỉ và giỏ hàng, đặt hàng, theo dõi đơn, hủy đơn khi đủ điều kiện và đánh giá sản phẩm. |
| Người bán (Seller) | Mở và quản lý gian hàng, quản lý sản phẩm/biến thể/tồn kho, xử lý đơn hàng, tạo voucher của shop và theo dõi hiệu quả kinh doanh. |
| Quản trị viên (Admin) | Quản lý tài khoản, duyệt và kiểm soát gian hàng, quản lý danh mục và tỷ lệ hoa hồng, voucher toàn sàn, đơn vị vận chuyển và báo cáo. |

Một tài khoản khách hàng có thể đăng ký mở tối đa một gian hàng. Khi trở thành người bán, tài khoản vẫn có thể sử dụng các chức năng mua hàng như một khách hàng thông thường.

### 1.4. Các nhóm chức năng chính

- **Tài khoản và hồ sơ:** đăng ký, đăng nhập, đăng xuất, cập nhật thông tin cá nhân và đổi mật khẩu.
- **Khám phá sản phẩm:** xem danh mục, tìm kiếm, lọc sản phẩm, xem chi tiết sản phẩm và gian hàng.
- **Mua hàng:** quản lý địa chỉ, giỏ hàng, voucher, đặt hàng, chọn phương thức thanh toán cho từng đơn và theo dõi trạng thái giao hàng.
- **Quản lý bán hàng:** quản lý gian hàng, sản phẩm, biến thể, tồn kho, đơn hàng, voucher và thống kê.
- **Quản trị sàn:** quản lý người dùng, gian hàng, danh mục, hoa hồng, voucher toàn sàn, đơn vị vận chuyển và báo cáo.

## 2. Tổng quan quy tắc nghiệp vụ (Business Rules)

Các quy tắc nghiệp vụ định nghĩa điều kiện hợp lệ và cách hệ thống phản hồi trong quá trình mua bán. Những quy tắc ảnh hưởng trực tiếp đến tính toàn vẹn dữ liệu và giao dịch được kiểm soát ở backend và/hoặc PostgreSQL thông qua constraint, index, trigger và hàm xử lý. Ứng dụng Android chủ yếu hiển thị dữ liệu, tiếp nhận thao tác và trình bày kết quả.

### 2.1. Tài khoản và gian hàng

- Username, email và số điện thoại phải duy nhất; email và username không phân biệt chữ hoa, chữ thường.
- Một tài khoản sở hữu tối đa một gian hàng. Gian hàng mới ở trạng thái chờ duyệt; chỉ gian hàng đang hoạt động mới được hiển thị cho khách và được phép nhận đơn.
- Tài khoản bị khóa không thể tiếp tục sử dụng các chức năng yêu cầu xác thực và không thể đặt hàng. Backend kiểm tra trạng thái tài khoản trên từng request.
- Mỗi khách hàng có thể lưu nhiều địa chỉ nhưng hệ thống duy trì đúng một địa chỉ mặc định.

### 2.2. Danh mục, sản phẩm và tồn kho

- Danh mục được tổ chức theo cấu trúc cây nhiều cấp; không cho phép tạo quan hệ vòng lặp hoặc trùng tên trong cùng một cấp cha.
- Mỗi sản phẩm thuộc một gian hàng và một danh mục, đồng thời phải có ít nhất một biến thể.
- Giá bán và số lượng tồn kho được quản lý theo từng biến thể. SKU phải duy nhất, giá lớn hơn 0 và tồn kho không âm.
- Sản phẩm hoặc biến thể đã ẩn, ngừng bán hay bị vô hiệu hóa không được phép đặt mua.
- Người bán chỉ được quản lý dữ liệu thuộc gian hàng của mình.

### 2.3. Giỏ hàng và đặt hàng

- Mỗi tài khoản có một giỏ hàng. Một biến thể chỉ xuất hiện một lần trong giỏ và số lượng phải lớn hơn 0.
- Giỏ hàng có thể chứa sản phẩm từ nhiều gian hàng. Khi khách đặt hàng, hệ thống tách giỏ thành các đơn riêng biệt, mỗi đơn tương ứng với một gian hàng.
- Mỗi đơn chỉ thuộc về một khách hàng và một gian hàng; các sản phẩm trong đơn phải thuộc đúng gian hàng đó.
- Thông tin quan trọng tại thời điểm đặt hàng như tên sản phẩm, nhãn biến thể, đơn giá, tỷ lệ hoa hồng và địa chỉ giao hàng được lưu dưới dạng bản chụp (snapshot). Nhờ đó, thay đổi thông tin sản phẩm hoặc địa chỉ về sau không làm thay đổi dữ liệu của đơn cũ.
- Hệ thống không cho phép bán vượt tồn kho. Khi đặt hàng, các biến thể liên quan được khóa để kiểm tra và cập nhật tồn kho an toàn trong trường hợp có nhiều giao dịch đồng thời.
- Toàn bộ quy trình checkout được thực hiện trong một transaction. Nếu một bước thất bại, giao dịch được rollback để không tạo ra trạng thái đơn hàng dở dang hoặc trừ tồn kho không nhất quán.
- Phí vận chuyển hiện được tính cố định 30.000 VND cho mỗi đơn. Tổng tiền được xác định theo công thức: tiền hàng + phí vận chuyển − số tiền giảm giá.

### 2.4. Voucher và thanh toán

- Voucher có thể thuộc một gian hàng hoặc áp dụng toàn sàn. Voucher của gian hàng chỉ được dùng cho đơn của chính gian hàng đó.
- Voucher có thời gian hiệu lực, giá trị đơn hàng tối thiểu, giới hạn lượt sử dụng và trạng thái bật/tắt.
- Hình thức giảm giá gồm giảm số tiền cố định hoặc giảm theo tỷ lệ phần trăm; có thể giới hạn mức giảm tối đa. Mỗi đơn áp dụng tối đa một voucher.
- Khi sử dụng voucher, số lượt đã dùng được cập nhật. Khi đơn bị hủy, lượt sử dụng được hoàn lại nếu cấu hình voucher cho phép.
- Một đơn có thể lưu nhiều lần thử thanh toán, bao gồm cả các lần thất bại, nhưng tối đa chỉ có một lần thanh toán thành công. Số tiền thanh toán thành công phải bằng tổng tiền đơn hàng.
- Các phương thức được hỗ trợ gồm COD, chuyển khoản, ví điện tử và thẻ. Thanh toán hiện chỉ mô phỏng, chưa kết nối cổng thanh toán thực tế.

### 2.5. Trạng thái đơn hàng, vận chuyển và đánh giá

Trạng thái đơn hàng được chuyển theo quy trình xác định:

```mermaid
stateDiagram-v2
    [*] --> pending: Khách đặt hàng
    pending --> confirmed: Người bán xác nhận
    pending --> cancelled: Khách hủy / người bán từ chối
    confirmed --> shipping: Bàn giao vận chuyển
    confirmed --> cancelled: Khách hủy / người bán từ chối
    shipping --> delivered: Người bán cập nhật đã giao
    delivered --> completed: Khách xác nhận đã nhận
    completed --> [*]
    cancelled --> [*]
```

- Đơn mới ở trạng thái `pending` (chờ xác nhận). Khách hàng hoặc người bán có thể hủy/từ chối trước khi đơn chuyển sang trạng thái đang giao.
- Chuyển đơn sang `shipping` bắt buộc phải có thông tin vận đơn.
- Khi đơn bị hủy, hệ thống hoàn lại tồn kho, hoàn lượt voucher nếu được cấu hình và cập nhật trạng thái các khoản thanh toán đang chờ.
- Mỗi đơn có tối đa một vận đơn; mã vận đơn là duy nhất.
- Chỉ chủ đơn mới được đánh giá sản phẩm thuộc đơn đã hoàn thành. Mỗi sản phẩm trong đơn chỉ được chấm sao một lần (từ 1 đến 5), nhưng khách hàng có thể viết nhiều bình luận.

### 2.6. Doanh thu và hoa hồng

- Doanh thu báo cáo được tính trên các đơn đã hoàn thành.
- Theo thiết kế hiện tại, doanh thu dùng cho báo cáo là giá trị tiền hàng; không bao gồm phí vận chuyển và không trừ voucher.
- Hoa hồng sàn được tính dựa trên tiền hàng nhân với tỷ lệ hoa hồng đã được lưu tại thời điểm đặt hàng.
- Các chỉ số như điểm đánh giá trung bình, doanh thu theo tháng, sản phẩm bán chạy và tỷ lệ hủy đơn được tổng hợp từ dữ liệu giao dịch, không lưu lặp lại dưới dạng dữ liệu gốc.

## 3. Kiến trúc ứng dụng

### 3.1. Kiến trúc tổng thể

Mộc Market được tổ chức theo mô hình ứng dụng nhiều tầng (multi-tier architecture), gồm ứng dụng Android, tầng dịch vụ backend và tầng lưu trữ dữ liệu. Các thành phần giao tiếp qua API; ứng dụng Android không truy cập trực tiếp PostgreSQL.

```mermaid
flowchart TB
    subgraph Client[Thiết bị người dùng - Android]
        UI[Jetpack Compose UI]
        VM[ViewModel / ActionViewModel]
        Repo[Repository]
        UI <--> VM
        VM <--> Repo
    end

    subgraph Server[Backend - Vercel]
        API[REST API - Node.js / Express]
        AUTH[Authentication & Authorization Middleware]
        ROUTE[Route handlers / Input validation]
        API --> AUTH
        AUTH --> ROUTE
    end

    subgraph Data[Supabase]
        PG[(PostgreSQL 15)]
        RULES[Constraints / Indexes / Triggers / Functions / Views]
        PG --- RULES
    end

    Repo <-->|HTTPS + JSON| API
    ROUTE <-->|SQL / Transaction| PG
```

**Vai trò của từng tầng:**

1. **Presentation layer (Android UI):** hiển thị màn hình và trạng thái giao diện; tiếp nhận thao tác của người dùng.
2. **Application / state layer (ViewModel):** xử lý sự kiện giao diện, quản lý trạng thái màn hình và gọi các thao tác thông qua Repository.
3. **Data access layer (Repository):** cung cấp giao diện truy cập dữ liệu thống nhất, tách biệt phần giao diện khỏi nguồn dữ liệu cụ thể.
4. **Backend service layer (REST API):** xác thực, phân quyền, kiểm tra dữ liệu đầu vào, điều phối nghiệp vụ và giao tiếp với cơ sở dữ liệu.
5. **Persistence layer (PostgreSQL):** lưu trữ dữ liệu và thực thi các ràng buộc nghiệp vụ quan trọng nhằm bảo đảm tính toàn vẹn.

### 3.2. Kiến trúc ứng dụng Android

Ứng dụng Android sử dụng mô hình **MVVM (Model–View–ViewModel)** kết hợp Repository Pattern. Cách tổ chức này tách phần giao diện khỏi logic điều khiển và chi tiết truy cập dữ liệu, giúp dễ kiểm thử và thay đổi nguồn dữ liệu.

```mermaid
flowchart TB
    subgraph Presentation[Presentation - ui/]
        SCREEN[Composable Screens\nCatalog / Cart / Orders / Seller / Admin]
        VIEWMODEL[ViewModel\nUiState bằng StateFlow]
        ACTION[ActionViewModel\nĐiều phối thao tác bất đồng bộ]
        SCREEN -->|User actions| VIEWMODEL
        VIEWMODEL -->|UiState| SCREEN
        VIEWMODEL --> ACTION
    end

    subgraph DataLayer[Data - data/]
        INTERFACE[Repository interfaces\nProduct / Cart / Voucher / Order / Account / Management]
        MOCK[Mock repositories\nMockStore - dữ liệu trong bộ nhớ]
        REMOTE[API repositories\nRetrofit API + DTO + Mapper]
        INTERFACE --> MOCK
        INTERFACE --> REMOTE
    end

    MODEL[Core models\nProduct / Variant / Order / Voucher / Address / Review]
    CONTAINER[AppContainer\nChọn implementation]

    ACTION --> INTERFACE
    MOCK --> MODEL
    REMOTE --> MODEL
    CONTAINER --> MOCK
    CONTAINER --> REMOTE
```

**Các thành phần chính:**

- **Screen (Composable):** đảm nhiệm hiển thị giao diện và gửi sự kiện người dùng đến ViewModel. Các màn hình không phụ thuộc trực tiếp vào Retrofit hay PostgreSQL.
- **ViewModel:** quản lý trạng thái giao diện dưới dạng `StateFlow`, tiếp nhận sự kiện và gọi các thao tác dữ liệu phù hợp.
- **ActionViewModel:** tập trung điều phối các hành động có trạng thái xử lý như đặt hàng, hủy đơn hoặc lưu sản phẩm. Thành phần này quản lý trạng thái đang xử lý, hiển thị lỗi khi thao tác thất bại và chỉ cho phép chuyển tiếp giao diện khi thao tác thành công.
- **Repository interface:** định nghĩa hợp đồng truy cập dữ liệu cho các miền chức năng như sản phẩm, giỏ hàng, voucher, đơn hàng, tài khoản và quản trị.
- **Mock Repository:** cung cấp dữ liệu giả được lưu trong bộ nhớ, phục vụ phát triển và kiểm thử mà không cần backend.
- **API Repository:** triển khai các Repository interface bằng cách gọi REST API thông qua Retrofit. DTO nhận từ API được chuyển đổi sang các model dùng trong ứng dụng.
- **Core Model:** chứa các đối tượng nghiệp vụ dùng chung trong ứng dụng, ví dụ Product, Variant, Order, Voucher, Address và Review.
- **AppContainer:** lựa chọn implementation của Repository dựa trên cấu hình. Nếu `api.baseUrl` được khai báo trong `local.properties`, ứng dụng sử dụng API Repository; nếu không, ứng dụng sử dụng Mock Repository.

**Ý nghĩa của việc tách Repository:** ViewModel và màn hình chỉ làm việc với interface, không cần biết dữ liệu đến từ mock hay server. Vì vậy, có thể chuyển giữa chế độ chạy giả lập và backend thật mà không phải thay đổi logic giao diện.

### 3.3. Giao tiếp giữa Android và Backend

Ứng dụng gọi backend thông qua HTTPS và trao đổi dữ liệu theo định dạng JSON. Retrofit đảm nhiệm việc khai báo và gửi request; OkHttp xử lý tầng HTTP; `kotlinx.serialization` hỗ trợ tuần tự hóa và giải tuần tự hóa dữ liệu.

`ApiClient` chịu trách nhiệm bổ sung JWT vào các request cần xác thực và chuyển lỗi HTTP thành thông báo phù hợp để hiển thị trên ứng dụng. Khi token hết hạn, ứng dụng tự đăng xuất người dùng.

Luồng giao tiếp khái quát:

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant UI as Android UI
    participant VM as ViewModel
    participant Repo as API Repository
    participant API as REST API
    participant DB as PostgreSQL

    User->>UI: Thực hiện thao tác
    UI->>VM: Gửi sự kiện
    VM->>Repo: Gọi hàm nghiệp vụ
    Repo->>API: HTTPS request + JWT + JSON
    API->>API: Xác thực, phân quyền, validate
    API->>DB: Truy vấn / cập nhật dữ liệu
    DB-->>API: Kết quả hoặc lỗi nghiệp vụ
    API-->>Repo: HTTP response + JSON
    Repo-->>VM: Model / kết quả
    VM-->>UI: Cập nhật UiState
    UI-->>User: Hiển thị kết quả
```

### 3.4. Kiến trúc Backend REST API

Backend được xây dựng bằng Node.js 22 và Express 5, triển khai trên Vercel. Backend đóng vai trò lớp trung gian giữa ứng dụng Android và PostgreSQL, cung cấp các endpoint theo từng nhóm chức năng.

Cấu trúc chính của backend:

```text
backend/src/
├── app.js                 # Khởi tạo Express và đăng ký route
├── middleware/
│   └── auth.js            # JWT, requireAuth, requireSeller, requireAdmin
├── routes/
│   ├── auth, catalog, addresses, cart, vouchers, orders
│   ├── seller/            # Shop, sản phẩm, voucher, đơn, thống kê
│   └── admin/             # Tài khoản, shop, danh mục, vận chuyển, báo cáo
├── validate.js            # Kiểm tra dữ liệu đầu vào
└── errors.js              # Ánh xạ lỗi PostgreSQL thành lỗi API
```

Backend được chia thành các nhóm trách nhiệm:

- **Routing:** tiếp nhận request và định tuyến đến chức năng tương ứng.
- **Authentication:** đọc và xác minh JWT để xác định tài khoản gửi request.
- **Authorization:** kiểm tra vai trò và phạm vi dữ liệu mà tài khoản được phép thao tác.
- **Validation:** kiểm tra cấu trúc và giá trị dữ liệu đầu vào trước khi xử lý.
- **Database access:** thực hiện truy vấn, gọi hàm nghiệp vụ và quản lý transaction khi cần.
- **Error handling:** chuẩn hóa lỗi, bao gồm lỗi quy tắc nghiệp vụ phát sinh từ PostgreSQL, thành phản hồi API có mã lỗi và thông báo dễ hiểu.

**Xác thực và phân quyền:** JWT chỉ chứa định danh tài khoản. Với mỗi request, backend đọc lại thông tin tài khoản từ cơ sở dữ liệu để kiểm tra trạng thái và quyền hiện tại. Cách làm này giúp việc khóa tài khoản có hiệu lực ngay cả khi người dùng vẫn còn token cũ. Các API dành cho người bán chỉ cho phép thao tác trên dữ liệu thuộc gian hàng của chính người bán; tài nguyên thuộc shop khác không được tiết lộ.

**Xử lý lỗi:** backend chuẩn hóa phản hồi lỗi theo cấu trúc thống nhất, gồm mã lỗi và thông điệp. Ví dụ, lỗi thiếu tồn kho do trigger hoặc hàm trong PostgreSQL có thể được chuyển thành thông báo nghiệp vụ để ứng dụng hiển thị cho người dùng.

### 3.5. Kiến trúc cơ sở dữ liệu và vai trò trong hệ thống

PostgreSQL 15 được sử dụng làm kho dữ liệu trung tâm. Cơ sở dữ liệu không chỉ lưu trữ thông tin mà còn thực thi nhiều quy tắc nhằm bảo vệ tính nhất quán khi dữ liệu được cập nhật từ các luồng khác nhau.

Các nhóm dữ liệu chính:

| Nhóm dữ liệu | Bảng tiêu biểu | Mục đích |
|---|---|---|
| Người dùng và gian hàng | `accounts`, `addresses`, `shops` | Lưu tài khoản, địa chỉ giao hàng và thông tin gian hàng. |
| Danh mục và sản phẩm | `categories`, `products`, `product_variants` | Quản lý cây danh mục, sản phẩm và các biến thể có SKU, giá, tồn kho. |
| Giỏ hàng và giao dịch | `carts`, `cart_items`, `vouchers`, `orders`, `order_items`, `payments` | Quản lý lựa chọn mua hàng, ưu đãi, đơn hàng và các lần thanh toán. |
| Giao nhận và đánh giá | `shipping_carriers`, `shipments`, `reviews` | Quản lý đơn vị vận chuyển, vận đơn và bình luận sau mua. |

Các cơ chế dữ liệu quan trọng:

- **Primary key và foreign key:** duy trì định danh và quan hệ giữa các thực thể.
- **Unique index và CHECK constraint:** ngăn dữ liệu trùng lặp hoặc không hợp lệ, ví dụ SKU trùng, giá không dương hay tồn kho âm.
- **Trigger:** kiểm soát các quy tắc liên bảng và các chuyển đổi trạng thái, ví dụ kiểm tra sản phẩm thuộc đúng shop của đơn, hoàn tồn kho khi hủy đơn hoặc duy trì địa chỉ mặc định.
- **Database function:** đóng gói quy trình nghiệp vụ có nhiều bước, tiêu biểu là hàm `checkout()`.
- **View:** tổng hợp các chỉ số dẫn xuất như điểm đánh giá, doanh thu theo tháng, sản phẩm bán chạy và tỷ lệ hủy đơn.

Một điểm đáng chú ý là dữ liệu đơn hàng lưu snapshot của thông tin sản phẩm, giá, tỷ lệ hoa hồng và địa chỉ giao hàng tại thời điểm mua. Thiết kế này bảo đảm lịch sử giao dịch không bị thay đổi khi dữ liệu danh mục hoặc sản phẩm hiện tại được chỉnh sửa.

### 3.6. Luồng xử lý đặt hàng và bảo đảm tính nhất quán

Đặt hàng là luồng nghiệp vụ quan trọng nhất vì có liên quan đồng thời đến giỏ hàng, tồn kho, voucher, đơn hàng và thanh toán. Quy trình được xử lý trong một transaction tại PostgreSQL thông qua hàm `checkout()`.

```mermaid
sequenceDiagram
    actor C as Khách hàng
    participant App as Android App
    participant API as REST API
    participant DB as PostgreSQL

    C->>App: Xác nhận đặt hàng
    App->>API: POST /orders/checkout + JWT
    API->>API: Xác thực và kiểm tra request
    API->>DB: BEGIN
    API->>DB: Gọi checkout(customer, address, vouchers, shipping fee)
    Note over DB: Khóa các biến thể cần mua (FOR UPDATE)
    Note over DB: Kiểm tra tài khoản, shop, sản phẩm và tồn kho
    Note over DB: Tách giỏ theo shop và tạo từng đơn
    Note over DB: Lưu snapshot, tính tiền, áp voucher
    Note over DB: Trừ tồn kho và cập nhật lượt dùng voucher
    Note over DB: Xóa các mặt hàng đã đặt khỏi giỏ
    DB-->>API: Trả về danh sách đơn được tạo
    API->>DB: Tạo payment pending
    API->>DB: COMMIT
    API-->>App: Danh sách đơn hàng
    App-->>C: Hiển thị kết quả đặt hàng
```

Các nguyên tắc bảo đảm tính nhất quán:

1. **Khóa tồn kho:** các biến thể được khóa bằng `SELECT ... FOR UPDATE` theo thứ tự cố định trước khi kiểm tra và trừ số lượng. Điều này hạn chế xung đột khi nhiều khách cùng mua một biến thể.
2. **Tách đơn theo gian hàng:** các sản phẩm trong giỏ được nhóm theo shop; mỗi shop tạo một đơn độc lập.
3. **Lưu snapshot:** giá và thông tin liên quan được ghi nhận tại thời điểm đặt hàng, tránh phụ thuộc vào dữ liệu sản phẩm có thể thay đổi sau đó.
4. **Transaction nguyên tử:** nếu bất kỳ bước kiểm tra hoặc ghi dữ liệu nào thất bại, transaction rollback; hệ thống không để lại một phần đơn hàng hoặc thay đổi tồn kho chưa hoàn chỉnh.
5. **Ghi nhận thanh toán:** sau khi tạo đơn, backend ghi nhận khoản thanh toán ở trạng thái chờ xử lý theo phương thức đã chọn.

### 3.7. Triển khai và công nghệ

| Thành phần | Công nghệ / nền tảng |
|---|---|
| Ứng dụng Android | Kotlin, Jetpack Compose, Material 3 |
| Giao tiếp API trên Android | Retrofit 3, OkHttp 5, kotlinx.serialization |
| Backend | Node.js 22, Express 5, thư viện `pg` |
| Cơ sở dữ liệu | PostgreSQL 15 trên Supabase |
| Backend hosting | Vercel |
| Kiểm thử Android | JUnit và unit test |

## 4. Use Cases và các luồng sử dụng

### 4.1. Tác nhân và sơ đồ use case tổng quát

Hệ thống có ba tác nhân chính: Khách hàng, Người bán và Quản trị viên. Các chức năng được phân nhóm theo vai trò. Người bán cũng có thể sử dụng các chức năng dành cho khách hàng; quản trị viên có nhóm chức năng quản trị riêng.

```mermaid
flowchart LR
    C([Khách hàng])
    S([Người bán])
    A([Quản trị viên])

    subgraph Common[Chức năng chung]
        U1[Đăng ký / đăng nhập]
        U2[Quản lý hồ sơ]
    end
    subgraph Buyer[Chức năng mua hàng]
        U3[Tìm kiếm và xem sản phẩm]
        U4[Quản lý địa chỉ và giỏ hàng]
        U5[Đặt hàng và thanh toán]
        U6[Theo dõi / hủy đơn]
        U7[Nhận hàng và đánh giá]
    end
    subgraph Seller[Chức năng người bán]
        U8[Mở / quản lý gian hàng]
        U9[Quản lý sản phẩm và tồn kho]
        U10[Xử lý đơn hàng]
        U11[Quản lý voucher shop]
        U12[Xem thống kê shop]
    end
    subgraph Admin[Chức năng quản trị]
        U13[Quản lý tài khoản]
        U14[Duyệt và quản lý gian hàng]
        U15[Quản lý danh mục và hoa hồng]
        U16[Quản lý voucher toàn sàn]
        U17[Quản lý đơn vị vận chuyển]
        U18[Xem báo cáo toàn sàn]
    end

    C --- Common
    C --- Buyer
    S --- Common
    S --- Buyer
    S --- Seller
    A --- Common
    A --- Admin
```

> **Ghi chú về hình ảnh:** Các ảnh chụp giao diện ở mục 4.2–4.4 lấy nguyên đường dẫn từ báo cáo gốc. Để hiển thị ảnh, cần đặt thư mục `screenshots/` chứa các ảnh PNG gốc cùng cấp với file báo cáo Markdown.

### 4.2. Use case của khách hàng

**Mục tiêu:** giúp khách hàng tìm và mua sản phẩm, quản lý đơn hàng và thực hiện các hoạt động sau mua.

| Use case | Mô tả ngắn |
|---|---|
| UC01 – Đăng ký / đăng nhập | Tạo tài khoản bằng thông tin cá nhân; đăng nhập bằng email và mật khẩu để nhận JWT. |
| UC02 – Quản lý hồ sơ và địa chỉ | Cập nhật hồ sơ, đổi mật khẩu, thêm/sửa/xóa địa chỉ và chọn địa chỉ mặc định. |
| UC03 – Tìm kiếm và xem sản phẩm | Duyệt danh mục, tìm theo tên, lọc theo danh mục, khoảng giá và điểm đánh giá; xem chi tiết và chọn biến thể. |
| UC04 – Quản lý giỏ hàng | Thêm sản phẩm, thay đổi số lượng hoặc xóa sản phẩm; giỏ hàng hiển thị sản phẩm theo từng shop. |
| UC05 – Đặt hàng | Chọn địa chỉ, voucher và phương thức thanh toán cho từng shop; hệ thống tạo một đơn cho mỗi shop. |
| UC06 – Theo dõi và hủy đơn | Xem trạng thái, thông tin giao hàng và thanh toán; hủy đơn khi đơn chưa chuyển sang trạng thái đang giao. |
| UC07 – Xác nhận nhận hàng và đánh giá | Xác nhận đơn đã giao, chấm sao một lần cho từng sản phẩm và gửi bình luận. |

#### Giao diện minh họa

**Hình 4.1. Đăng ký và đăng nhập (UC01).**

| Đăng ký | Đăng nhập |
| :---: | :---: |
| <img src="screenshots/01-register.png" width="240" alt="Màn hình đăng ký"> | <img src="screenshots/02-login.png" width="240" alt="Màn hình đăng nhập"> |

**Hình 4.2. Quản lý hồ sơ (UC02).**

| Tài khoản | Hồ sơ | Đổi mật khẩu |
| :---: | :---: | :---: |
| <img src="screenshots/17-account.png" width="230" alt="Tab tài khoản"> | <img src="screenshots/18-profile.png" width="230" alt="Hồ sơ"> | <img src="screenshots/19-change-password.png" width="230" alt="Đổi mật khẩu"> |

**Hình 4.3. Tìm kiếm và lọc sản phẩm (UC03).**

| Trang chủ | Danh sách gợi ý | Lọc theo danh mục và giá |
| :---: | :---: | :---: |
| <img src="screenshots/03-home.png" width="230" alt="Trang chủ"> | <img src="screenshots/04-home-products.png" width="230" alt="Danh sách sản phẩm"> | <img src="screenshots/05-category-filter.png" width="230" alt="Lọc danh mục và giá"> |

**Hình 4.4. Xem chi tiết sản phẩm và gian hàng (UC03).**

| Chi tiết, chọn phiên bản | Đánh giá từ người mua | Trang gian hàng |
| :---: | :---: | :---: |
| <img src="screenshots/06-product-detail.png" width="230" alt="Chi tiết sản phẩm"> | <img src="screenshots/07-product-reviews.png" width="230" alt="Đánh giá sản phẩm"> | <img src="screenshots/08-shop-page.png" width="230" alt="Trang gian hàng"> |

**Hình 4.5. Quản lý địa chỉ giao hàng (UC02).**

| Sổ địa chỉ | Thêm địa chỉ |
| :---: | :---: |
| <img src="screenshots/12-address-book.png" width="240" alt="Sổ địa chỉ"> | <img src="screenshots/13-address-form.png" width="240" alt="Form thêm địa chỉ"> |

**Hình 4.6. Giỏ hàng và đặt hàng (UC04, UC05).**

| Giỏ hàng, địa chỉ | Voucher và thanh toán theo shop | Áp dụng voucher MOC10 |
| :---: | :---: | :---: |
| <img src="screenshots/09-cart.png" width="230" alt="Giỏ hàng"> | <img src="screenshots/10-cart-payment.png" width="230" alt="Chọn phương thức thanh toán"> | <img src="screenshots/11-cart-voucher.png" width="230" alt="Áp dụng voucher"> |

**Hình 4.7. Theo dõi đơn, hủy đơn và đánh giá (UC06, UC07).**

| Danh sách đơn | Đơn chờ xác nhận (hủy được) | Đơn hoàn thành (đã chấm sao) |
| :---: | :---: | :---: |
| <img src="screenshots/14-orders.png" width="230" alt="Danh sách đơn hàng"> | <img src="screenshots/15-order-detail-pending.png" width="230" alt="Chi tiết đơn chờ xác nhận"> | <img src="screenshots/16-order-detail-completed.png" width="230" alt="Chi tiết đơn hoàn thành"> |

**Luồng mua hàng điển hình:**

```mermaid
flowchart TD
    A([Bắt đầu]) --> B[Đăng nhập / đăng ký]
    B --> C[Duyệt hoặc tìm kiếm sản phẩm]
    C --> D[Xem chi tiết và chọn biến thể]
    D --> E[Thêm sản phẩm vào giỏ]
    E --> F{Tiếp tục mua hàng?}
    F -->|Có| C
    F -->|Không| G[Chọn địa chỉ giao hàng]
    G --> H[Chọn voucher và phương thức thanh toán theo shop]
    H --> I[Xác nhận đặt hàng]
    I --> J{Checkout thành công?}
    J -->|Không| K[Hiển thị lỗi, giữ dữ liệu giao dịch nhất quán]
    K --> H
    J -->|Có| L[Nhận danh sách đơn được tạo]
    L --> M[Theo dõi trạng thái đơn]
    M --> N{Đơn đã giao?}
    N -->|Chưa| M
    N -->|Rồi| O[Xác nhận nhận hàng]
    O --> P[Đánh giá sản phẩm]
    P --> Q([Kết thúc])
```

**Điểm nghiệp vụ cần lưu ý:** nếu giỏ hàng có sản phẩm từ nhiều shop, hệ thống tạo nhiều đơn độc lập. Voucher và phương thức thanh toán được lựa chọn theo từng shop/đơn. Nếu một bước trong checkout không hợp lệ, transaction không tạo ra các đơn dở dang và không trừ tồn kho một phần.

### 4.3. Use case của người bán

**Mục tiêu:** cung cấp công cụ để người bán vận hành gian hàng và xử lý các đơn phát sinh.

| Use case | Mô tả ngắn |
|---|---|
| UC08 – Mở và quản lý gian hàng | Gửi yêu cầu mở shop; shop ở trạng thái chờ duyệt cho đến khi quản trị viên phê duyệt. Người bán có thể cập nhật thông tin shop khi được hoạt động. |
| UC09 – Quản lý sản phẩm và tồn kho | Tạo/sửa sản phẩm, danh mục, biến thể, SKU, giá và số lượng tồn kho; ẩn hoặc ngừng bán sản phẩm. |
| UC10 – Xử lý đơn hàng | Xác nhận hoặc từ chối đơn chờ; bàn giao đơn đã xác nhận cho đơn vị vận chuyển và nhập mã vận đơn; cập nhật trạng thái đã giao. |
| UC11 – Quản lý voucher shop | Tạo, sửa, bật/tắt voucher áp dụng cho đơn thuộc shop với các điều kiện giảm giá và thời hạn. |
| UC12 – Theo dõi thống kê | Xem doanh thu, tỷ lệ hủy, hoa hồng, số tiền thực nhận, sản phẩm bán chạy và cảnh báo tồn kho thấp. |

#### Giao diện minh họa

**Hình 4.8. Tổng quan gian hàng (UC08).**

| Tổng quan gian hàng |
| :---: |
| <img src="screenshots/20-seller-dashboard.png" width="240" alt="Tổng quan gian hàng"> |

**Hình 4.9. Quản lý sản phẩm, biến thể và tồn kho (UC09).**

| Danh sách sản phẩm | Sửa tồn kho nhanh | Form sản phẩm và biến thể |
| :---: | :---: | :---: |
| <img src="screenshots/21-seller-products.png" width="230" alt="Danh sách sản phẩm của shop"> | <img src="screenshots/22-seller-stock.png" width="230" alt="Sửa tồn kho"> | <img src="screenshots/23-seller-product-form.png" width="230" alt="Form sản phẩm"> |

**Hình 4.10. Xử lý đơn, voucher và thống kê (UC10–UC12).**

| Xử lý đơn | Voucher của shop | Thống kê |
| :---: | :---: | :---: |
| <img src="screenshots/24-seller-orders.png" width="230" alt="Đơn hàng của shop"> | <img src="screenshots/25-seller-vouchers.png" width="230" alt="Voucher của shop"> | <img src="screenshots/26-seller-stats.png" width="230" alt="Thống kê shop"> |

**Luồng xử lý đơn của người bán:**

```mermaid
flowchart TD
    A([Có đơn hàng mới]) --> B[Người bán xem đơn chờ xác nhận]
    B --> C{Chấp nhận đơn?}
    C -->|Không| D[Từ chối / hủy đơn]
    D --> Z([Kết thúc])
    C -->|Có| E[Xác nhận đơn]
    E --> F[Chọn đơn vị vận chuyển và nhập mã vận đơn]
    F --> G[Bàn giao vận chuyển]
    G --> H[Cập nhật trạng thái đang giao]
    H --> I[Báo đã giao]
    I --> J[Khách xác nhận đã nhận]
    J --> K[Đơn hoàn thành]
    K --> Z
```

### 4.4. Use case của quản trị viên

**Mục tiêu:** kiểm soát hoạt động của toàn sàn, bảo đảm các tài khoản và gian hàng tuân thủ quy tắc vận hành.

| Use case | Mô tả ngắn |
|---|---|
| UC13 – Quản lý tài khoản | Tìm kiếm tài khoản, khóa hoặc mở khóa. Tài khoản admin không thể bị khóa thông qua chức năng này. |
| UC14 – Quản lý gian hàng | Duyệt shop mới, tạm ngưng, mở lại hoặc đóng shop. Shop không hoạt động không hiển thị cho khách và không nhận đơn mới. |
| UC15 – Quản lý danh mục và hoa hồng | Quản lý danh mục nhiều cấp và thiết lập tỷ lệ hoa hồng theo danh mục. |
| UC16 – Quản lý voucher toàn sàn | Tạo và quản lý voucher không gắn với một shop cụ thể. |
| UC17 – Quản lý đơn vị vận chuyển | Thêm, đổi tên và bật/tắt đơn vị vận chuyển; người bán chỉ chọn đơn vị đang hoạt động. |
| UC18 – Báo cáo toàn sàn | Theo dõi doanh thu, hoa hồng, tỷ lệ hủy, doanh thu theo thời gian/shop/danh mục và các sản phẩm bán chạy. |

#### Giao diện minh họa

**Hình 4.11. Tổng quan, quản lý tài khoản và gian hàng (UC13, UC14).**

| Tổng quan toàn sàn | Tài khoản | Gian hàng |
| :---: | :---: | :---: |
| <img src="screenshots/27-admin-dashboard.png" width="230" alt="Tổng quan admin"> | <img src="screenshots/28-admin-users.png" width="230" alt="Quản lý tài khoản"> | <img src="screenshots/29-admin-shops.png" width="230" alt="Quản lý gian hàng"> |

**Hình 4.12. Quản lý danh mục, voucher, vận chuyển và báo cáo (UC15–UC18).**

| Danh mục và hoa hồng | Voucher toàn sàn | Đơn vị vận chuyển | Báo cáo |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/30-admin-categories.png" width="190" alt="Danh mục"> | <img src="screenshots/31-admin-vouchers.png" width="190" alt="Voucher toàn sàn"> | <img src="screenshots/32-admin-carriers.png" width="190" alt="Đơn vị vận chuyển"> | <img src="screenshots/33-admin-reports.png" width="190" alt="Báo cáo"> |

### 4.5. Tóm tắt các luồng nghiệp vụ trọng yếu

| Luồng | Tác nhân khởi tạo | Kết quả chính | Kiểm soát quan trọng |
|---|---|---|---|
| Mở gian hàng | Khách hàng | Tạo shop ở trạng thái chờ duyệt | Chỉ shop được duyệt và đang hoạt động mới được bán hàng. |
| Đăng bán sản phẩm | Người bán | Sản phẩm và các biến thể được lưu | Sản phẩm phải có biến thể; SKU duy nhất; giá dương; tồn kho không âm. |
| Đặt hàng nhiều shop | Khách hàng | Tạo một đơn cho mỗi shop trong giỏ | Kiểm tra shop/sản phẩm/voucher/tồn kho; xử lý trong transaction. |
| Xử lý giao hàng | Người bán | Đơn được bàn giao và cập nhật trạng thái | Phải có vận đơn trước khi chuyển sang đang giao. |
| Hủy đơn | Khách hàng hoặc người bán | Đơn chuyển sang trạng thái đã hủy | Hoàn tồn kho và lượt voucher theo quy tắc; không cho hủy khi đã đang giao. |
| Hoàn tất và đánh giá | Khách hàng | Đơn hoàn thành và có đánh giá | Chỉ chủ đơn đã hoàn thành mới được đánh giá; chấm sao một lần cho mỗi món. |
| Báo cáo | Người bán / quản trị viên | Hiển thị chỉ số kinh doanh | Doanh thu tính trên đơn hoàn thành theo định nghĩa của hệ thống. |

## Kết luận

Mộc Market được xây dựng theo kiến trúc nhiều tầng, trong đó ứng dụng Android sử dụng MVVM và Repository Pattern để tách biệt giao diện với nguồn dữ liệu; backend REST API đảm nhiệm xác thực, phân quyền và điều phối nghiệp vụ; PostgreSQL lưu trữ dữ liệu và thực thi các ràng buộc quan trọng.

Điểm kỹ thuật nổi bật của hệ thống nằm ở việc đặt các quy tắc bảo vệ dữ liệu tại tầng cơ sở dữ liệu, kết hợp transaction cho quy trình checkout nhiều gian hàng. Thiết kế này giúp giảm phụ thuộc vào kiểm tra phía client, hạn chế sai lệch tồn kho và bảo đảm tính nhất quán của dữ liệu đơn hàng. Các use case được tổ chức theo ba nhóm tác nhân chính, phản ánh đầy đủ chu trình từ quản lý gian hàng, mua bán, giao nhận đến quản trị và báo cáo.
