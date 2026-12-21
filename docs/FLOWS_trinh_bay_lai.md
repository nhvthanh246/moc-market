# Mộc Market — Luồng hoạt động theo use case

**Tài liệu kỹ thuật theo use case (UC01–UC23)**

Tài liệu lần theo từng use case: người dùng bấm vào đâu, lời gọi đi qua **class, hàm, file** nào trong app, gọi **API** nào, và backend chạy **SQL / trigger** gì. Số use case (UC01…UC23) khớp với [OVERVIEW.md](OVERVIEW.md#5-use-case-và-màn-hình), nơi có ảnh chụp từng màn hình.

> **Cách đọc:** mỗi liên kết dạng [`app/…/ui/navigation/ShopApp.kt:151`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L151) mở đúng dòng code trên GitHub hoặc trong VS Code. Số dòng theo code ở commit `1fcd0e1` (16/12/2026); sau này code đổi thì tìm theo tên hàm.
>
> **Đường dẫn file:** mọi liên kết đều ghi đường dẫn file kèm số dòng. Riêng code app được viết gọn `app/…/` thay cho `app/src/main/java/com/example/e_commerceapp/`; backend và database ghi đầy đủ. Với liên kết đặt trên tên hàm hoặc class, đường dẫn file nằm ngay sau trong ngoặc, ví dụ: `AccountViewModel.login` (`app/…/ui/feature/profile/AccountViewModel.kt:11`). Bảng [Danh sách class/file và đường dẫn](#danh-sách-classfile-và-đường-dẫn) ghi đường dẫn đầy đủ của từng class.

> Để các liên kết tương đối hoạt động đúng, hãy đặt tài liệu này cùng thư mục với file flow ban đầu trong repo.

## Mục lục

**Kiến trúc và cơ chế vận hành**

- [0. Bức tranh chung](#0-bức-tranh-chung)
- [1. Mở app](#1-mở-app)
- [2. Cơ chế dùng chung cho mọi thao tác](#2-cơ-chế-dùng-chung-cho-mọi-thao-tác)

**Khách hàng — từ tài khoản đến sau mua hàng**

- [3. Tài khoản: UC01–UC03](#3-tài-khoản-uc01uc03)
- [4. Mua sắm: UC04–UC06](#4-mua-sắm-uc04uc06)
- [5. Địa chỉ, giỏ hàng, đặt hàng: UC07–UC09](#5-địa-chỉ-giỏ-hàng-đặt-hàng-uc07uc09)
- [6. Sau khi mua: UC10–UC11](#6-sau-khi-mua-uc10uc11)

**Người bán và quản trị viên**

- [7. Người bán: UC12–UC16](#7-người-bán-uc12uc16)
- [8. Quản trị viên: UC17–UC23](#8-quản-trị-viên-uc17uc23)

**Chế độ dữ liệu giả và tra cứu mã nguồn**

- [9. Chạy với dữ liệu giả (không có backend)](#9-chạy-với-dữ-liệu-giả-không-có-backend)
- [10. Bảng tra nhanh: nút bấm → hàm → API](#10-bảng-tra-nhanh-nút-bấm--hàm--api)
- [Danh sách class/file và đường dẫn](#danh-sách-classfile-và-đường-dẫn)

---

## 0. Bức tranh chung

Mọi thao tác đều đi qua cùng một chuỗi tầng. Hiểu chuỗi này là đọc được mọi use case bên dưới:

```mermaid
flowchart LR
    S["Screen<br/>(Composable)<br/>ui/feature/…"] -- "gọi hàm khi bấm nút" --> V["ViewModel<br/>ui/feature/…/…ViewModel.kt"]
    V -- "runAction { … }" --> R["Repository interface<br/>data/repository/"]
    R -. "cài đặt bằng" .-> AR["Api…Repository<br/>data/remote/…"]
    AR -- "client.call { … }" --> RF["Retrofit interface<br/>AccountApi, CatalogApi,<br/>OrderApi…"]
    RF -- "HTTPS + JWT" --> BE["Route Express<br/>backend/src/routes/"]
    BE -- "SQL" --> DB[("PostgreSQL<br/>trigger, hàm checkout()")]
    AR -- "cập nhật StateFlow" --> V
    V -- "StateFlow" --> S
```

| Tầng | Vai trò | File chính |
| --- | --- | --- |
| **Screen** | Vẽ giao diện, giữ trạng thái nhỏ (ô nhập, bộ lọc, hộp thoại). Không gọi mạng. | `app/…/ui/feature/<tính năng>/…Screen.kt` |
| **Điều hướng** | Nối route với Screen, truyền dữ liệu và callback vào Screen | [`app/…/ui/navigation/ShopApp.kt`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt), [`app/…/ui/navigation/SellerNavigation.kt`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt), [`app/…/ui/navigation/AdminNavigation.kt`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/AdminNavigation.kt) |
| **ViewModel** | Nhận sự kiện, chạy thao tác qua `runAction`, báo đang tải và lỗi | `CatalogViewModel`, `CartViewModel`, `OrdersViewModel`, `AccountViewModel`, `SellerViewModel`, `ManagementViewModel` |
| **Repository** | Interface: dữ liệu dạng `StateFlow` + hàm `suspend` cho thao tác | [`app/…/data/repository/`](../app/src/main/java/com/example/e_commerceapp/data/repository) |
| **Api…Repository** | Cài đặt interface bằng cách gọi REST API, đổi DTO thành model | [`app/…/data/remote/`](../app/src/main/java/com/example/e_commerceapp/data/remote) |
| **ApiClient** | Retrofit + OkHttp, gắn JWT, đổi lỗi HTTP thành thông báo tiếng Việt | [`app/…/data/remote/ApiClient.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/ApiClient.kt) |
| **Backend** | Kiểm tra quyền và dữ liệu, chạy SQL | [`backend/src/routes/`](../backend/src/routes) |
| **Database** | Ràng buộc, trigger, hàm `checkout()` giữ quy tắc nghiệp vụ | [`docs/database/schema.sql`](database/schema.sql) |

### Cách theo dõi một thao tác

1. Xác định người thao tác và màn hình (Screen/route).
2. Theo dõi callback đến ViewModel, sau đó Repository.
3. Nếu thao tác cần server, xem HTTP method + endpoint, route backend, SQL hoặc trigger liên quan.
4. Xem kết quả thành công hoặc nhánh lỗi; các thao tác chỉ thay đổi trạng thái trên máy không nhất thiết gọi API.

### Bản đồ chức năng

| Nhóm người dùng | Các use case | Hành trình |
| --- | --- | --- |
| Khách hàng | UC01–UC03 | Đăng ký → Đăng nhập → Hồ sơ và mật khẩu |
| Khách hàng | UC04–UC06 | Tìm/lọc → Chi tiết sản phẩm → Gian hàng |
| Khách hàng | UC07–UC09 | Sổ địa chỉ → Giỏ hàng → Đặt hàng |
| Khách hàng | UC10–UC11 | Theo dõi/hủy đơn → Nhận hàng và đánh giá |
| Người bán | UC12–UC16 | Đăng ký shop → Sản phẩm và kho → Xử lý đơn → Voucher → Thống kê |
| Quản trị viên | UC17–UC23 | Tổng quan → Tài khoản → Gian hàng → Danh mục → Voucher → Vận chuyển → Báo cáo |

---

## 1. Mở app

Từ lúc bấm icon tới lúc thấy trang chủ:

```mermaid
sequenceDiagram
    participant OS as Android
    participant MA as MainActivity
    participant SA as ShopApp
    participant AVM as AppViewModel
    participant C as AppContainer
    participant R as Api…Repository
    participant API as Backend

    OS->>MA: onCreate()
    MA->>SA: setContent { EcommerceAppTheme { ShopApp() } }
    SA->>AVM: viewModel()  (tạo 1 lần, sống qua xoay màn hình)
    AVM->>C: AppContainer.create(application)
    C->>C: đọc BuildConfig.API_BASE_URL<br/>tạo Session (đọc token trong SharedPreferences) + ApiClient
    C->>R: tạo 6 Api…Repository
    R->>API: mỗi repository nghe Session.token → tự refresh()<br/>GET /categories, /shops, /products, /vouchers, /carriers…<br/>(đã đăng nhập: thêm /me, /addresses, /cart, /orders…)
    SA->>SA: tạo CatalogViewModel, CartViewModel,<br/>OrdersViewModel, AccountViewModel
    SA->>SA: NavHost(startDestination = "home") → CatalogScreen
    R-->>SA: StateFlow đổi → giao diện tự vẽ lại khi dữ liệu về
```

### Các bước khởi động

1. Android gọi `onCreate`, bật vẽ tràn viền, áp theme và hiện `ShopApp`
   - **Mã nguồn:** [`app/…/MainActivity.kt:11-18`](../app/src/main/java/com/example/e_commerceapp/MainActivity.kt#L11-L18)

2. `ShopApp` lấy `AppViewModel`; ViewModel này giữ `AppContainer` để không tạo lại khi xoay màn hình
   - **Mã nguồn:** [`app/…/ui/navigation/ShopApp.kt:33`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L33), [`app/…/app/AppViewModel.kt:13`](../app/src/main/java/com/example/e_commerceapp/app/AppViewModel.kt#L13)

3. `AppContainer.create` đọc `BuildConfig.API_BASE_URL` (sinh từ `api.baseUrl` trong `local.properties` bởi [`app/build.gradle.kts:32`](../app/build.gradle.kts#L32))
   - **Mã nguồn:** [`app/…/app/AppContainer.kt:89`](../app/src/main/java/com/example/e_commerceapp/app/AppContainer.kt#L89)

4. Có URL → tạo `Session` (đọc token đã lưu), `ApiClient` và 6 repository API. Không có URL → dùng repository giả ([mục 9](#9-chạy-với-dữ-liệu-giả-không-có-backend))
   - **Mã nguồn:** [`app/…/app/AppContainer.kt:37-59`](../app/src/main/java/com/example/e_commerceapp/app/AppContainer.kt#L37-L59), [`app/…/data/remote/Session.kt:12-15`](../app/src/main/java/com/example/e_commerceapp/data/remote/Session.kt#L12-L15)

5. Mỗi repository API trong khối `init` **nghe `Session.token`**. Lần đầu (và mỗi khi đăng nhập/đăng xuất) nó tự gọi `refresh()` để tải dữ liệu
   - **Mã nguồn:** ví dụ [`app/…/data/remote/catalog/ApiProductRepository.kt:38-51`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt#L38-L51), [`app/…/data/remote/account/ApiAccountRepository.kt:34-51`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt#L34-L51)

6. `ShopApp` tạo 4 ViewModel bằng factory, truyền repository vào constructor
   - **Mã nguồn:** [`app/…/ui/navigation/ShopApp.kt:36-47`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L36-L47)

7. `CatalogViewModel` gọi `refresh()` ngay khi tạo (hiện vòng tải nếu chậm)
   - **Mã nguồn:** [`app/…/ui/feature/catalog/CatalogViewModel.kt:14-18`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogViewModel.kt#L14-L18)

8. `NavHost` mở route `home` → `CatalogScreen(mode = "home")`; thanh tab dưới cùng hiện cho 5 route tab
   - **Mã nguồn:** [`app/…/ui/navigation/ShopApp.kt:150-153`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L150-L153), [`app/…/ui/navigation/BottomNavigationBar.kt:19`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/BottomNavigationBar.kt#L19), [`app/…/ui/navigation/AppDestination.kt`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/AppDestination.kt)

**Tải sản phẩm** ([`ApiProductRepository.refresh`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt#L53-L76) (`app/…/data/remote/catalog/ApiProductRepository.kt:53-76`)):
- gọi `GET /categories`, `GET /shops`, rồi `GET /products?page=&size=` lần lượt từng trang cho tới hết;
- nếu đã đăng nhập: gọi thêm `GET /me`; có shop thì gọi `GET /seller/shop` và `GET /seller/products`; là admin thì gọi `GET /admin/shops`;
- gộp tất cả theo id rồi ghi vào `StateFlow`.

Backend xử lý các lời gọi này ở [`backend/src/routes/catalog.js`](../backend/src/routes/catalog.js) (`/categories` dòng 11, `/shops` dòng 36, `/products` dòng 64).

---

## 2. Cơ chế dùng chung cho mọi thao tác

Các use case bên dưới đều dùng 4 cơ chế này. Tài liệu mô tả một lần ở đây, các mục sau không nhắc lại.

### 2.1. `runAction`: đang tải, lỗi, thử lại

Mọi ViewModel kế thừa [`ActionViewModel`](../app/src/main/java/com/example/e_commerceapp/ui/common/ActionViewModel.kt) (`app/…/ui/common/ActionViewModel.kt`). Khi người dùng bấm một nút làm thay đổi dữ liệu, ViewModel gọi [`runAction { … }`](../app/src/main/java/com/example/e_commerceapp/ui/common/ActionViewModel.kt#L27) (`app/…/ui/common/ActionViewModel.kt:27`):

1. Đặt `isLoading = true`: `ShopApp` hiện vòng tải ([`app/…/ui/navigation/ShopApp.kt:256`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L256)).
2. Chạy khối lệnh. Thành công thì xóa trạng thái; callback `onSuccess` (ví dụ quay lại màn trước) **chỉ chạy khi thành công**.
3. Lỗi thì đặt `error = thông báo`. `ShopApp` hiện [`ActionErrorDialog`](../app/src/main/java/com/example/e_commerceapp/ui/common/ActionFeedback.kt#L29) (`app/…/ui/common/ActionFeedback.kt:29`) ([`app/…/ui/navigation/ShopApp.kt:105-118`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L105-L118)). Khu vực người bán và admin dùng [`ActionFeedback`](../app/src/main/java/com/example/e_commerceapp/ui/common/ActionFeedback.kt#L52) (`app/…/ui/common/ActionFeedback.kt:52`).
4. Nếu lỗi là `NetworkException` (mất mạng), hộp thoại có nút **"Thử lại"**: nút này gọi [`retry()`](../app/src/main/java/com/example/e_commerceapp/ui/common/ActionViewModel.kt#L50) (`app/…/ui/common/ActionViewModel.kt:50`) để chạy lại đúng thao tác vừa hỏng. Lỗi nghiệp vụ (hết hàng, voucher sai…) không có nút này, vì thử lại vẫn lỗi.

### 2.2. `ApiClient.call`: gắn token và đổi lỗi

- **Gắn token:** interceptor của OkHttp thêm `Authorization: Bearer <token>` vào mọi request nếu đã đăng nhập ([`app/…/data/remote/ApiClient.kt:38-47`](../app/src/main/java/com/example/e_commerceapp/data/remote/ApiClient.kt#L38-L47)).
- **Đổi lỗi** ([`call`](../app/src/main/java/com/example/e_commerceapp/data/remote/ApiClient.kt#L74-L94) (`app/…/data/remote/ApiClient.kt:74-94`)):
  - Server trả lỗi (4xx/5xx): đọc `error.message` tiếng Việt trong body và ném `IllegalStateException(message)`. Mã **401** (token hết hạn) thì gọi `session.clear()`, tức là đăng xuất.
  - Không tới được server (`IOException`): bật cờ `offline` và ném `NetworkException`.

Phía backend, lỗi từ trigger PostgreSQL được [`backend/src/errors.js`](../backend/src/errors.js) đổi thành `{"error": {"code": "BUSINESS_RULE", "message": "…"}}`. Nhờ vậy thông báo như "SKU P01-CC chỉ còn 5 sản phẩm" đi thẳng từ database lên hộp thoại trên app.

### 2.3. Banner mất kết nối

Khi `ApiClient.offline = true`, `ShopApp` hiện [`ConnectionErrorBanner`](../app/src/main/java/com/example/e_commerceapp/ui/common/ActionFeedback.kt#L64) (`app/…/ui/common/ActionFeedback.kt:64`) phía trên mọi màn hình ([`app/…/ui/navigation/ShopApp.kt:147-149`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L147-L149)). Bấm **"Thử lại"** gọi [`AppViewModel.retryConnection`](../app/src/main/java/com/example/e_commerceapp/app/AppViewModel.kt#L19) (`app/…/app/AppViewModel.kt:19`) → [`AppContainer.refreshAll`](../app/src/main/java/com/example/e_commerceapp/app/AppContainer.kt#L67) (`app/…/app/AppContainer.kt:67`), hàm này tải lại lần lượt tài khoản, sản phẩm, voucher, giỏ, đơn và dữ liệu quản trị.

### 2.4. Dữ liệu chảy ngược lên màn hình

Repository giữ dữ liệu trong `StateFlow`. `ShopApp` đọc bằng `collectAsStateWithLifecycle()` ([`app/…/ui/navigation/ShopApp.kt:49-65`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L49-L65)). Sau mỗi thao tác thành công, repository tải lại dữ liệu liên quan, `StateFlow` đổi giá trị và **mọi màn hình đang dùng dữ liệu đó tự vẽ lại**; không có chỗ nào phải gọi "cập nhật giao diện" bằng tay. Nhờ đó số trên icon giỏ hàng, danh sách đơn và trang người bán luôn khớp nhau.

---

## 3. Tài khoản: UC01–UC03

### UC01 — Đăng ký

**Mục tiêu:** Tạo tài khoản mới và đăng nhập tự động.

**Luồng thực hiện:**
- Bấm **"Tạo tài khoản"** ([`app/…/ui/feature/profile/AccountScreen.kt:60`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt#L60)) → route `register` ([`app/…/ui/navigation/ShopApp.kt:224`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L224)) → `AuthScreen(register = true)` hiện thêm ô Họ tên và Số điện thoại.
- Bấm **Đăng ký** → [`AccountViewModel.register`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountViewModel.kt#L18) (`app/…/ui/feature/profile/AccountViewModel.kt:18`) → [`ApiAccountRepository.register`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt#L59) (`app/…/data/remote/account/ApiAccountRepository.kt:59`).
- Repository tự tạo `username` từ phần trước `@` của email. Nếu trùng tên đăng nhập, nó thêm 4 số cuối của số điện thoại rồi gửi lại.
- **`POST /auth/register`** ([`backend/src/routes/auth.js:16`](../backend/src/routes/auth.js#L16)): kiểm tra dữ liệu, băm mật khẩu, `INSERT accounts`. Database chặn trùng email/SĐT bằng unique index; [`backend/src/errors.js`](../backend/src/errors.js) đổi lỗi này thành 409 "Email đã được sử dụng" hoặc "Số điện thoại đã được sử dụng".
- Server trả token ngay, nên app lưu token và đăng nhập luôn (xem UC02 bên dưới, bước 6–9).

### UC02 — Đăng nhập

**Mục tiêu:** Xác thực người dùng, lưu JWT và tải lại dữ liệu theo phiên.

**Màn hình:** tab Tài khoản → nút "Đăng nhập" → `AuthScreen`.

**Luồng thực hiện:**

1. **Bấm tab Tài khoản**
   - [`BottomNavigationBar`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/BottomNavigationBar.kt#L19) (`app/…/ui/navigation/BottomNavigationBar.kt:19`)  
     → `selectTab("account")` ([`app/…/ui/navigation/ShopApp.kt:82`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L82))  
     → [`AccountScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt#L21) (`app/…/ui/feature/profile/AccountScreen.kt:21`) ([`app/…/ui/navigation/ShopApp.kt:208`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L208))

2. **Chưa đăng nhập: bấm Đăng nhập**
   - [`app/…/ui/feature/profile/AccountScreen.kt:57`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt#L57) `go("login")`  
     → route `login` ([`app/…/ui/navigation/ShopApp.kt:211`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L211))  
     → [`AuthScreen(register = false)`](../app/src/main/java/com/example/e_commerceapp/ui/feature/auth/AuthScreen.kt#L25) (`app/…/ui/feature/auth/AuthScreen.kt:25`)

3. **Nhập email, mật khẩu, bấm Đăng nhập**
   - [`app/…/ui/feature/auth/AuthScreen.kt:97`](../app/src/main/java/com/example/e_commerceapp/ui/feature/auth/AuthScreen.kt#L97) gọi `submit`  
     → [`AccountViewModel.login`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountViewModel.kt#L11) (`app/…/ui/feature/profile/AccountViewModel.kt:11`)  
     → `runAction`

4. **Gọi repository và API đăng nhập**
   - [`ApiAccountRepository.login`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt#L53) (`app/…/data/remote/account/ApiAccountRepository.kt:53`)  
     → `AccountApi.login`  
     → **`POST /auth/login`**

5. **Backend xác thực tài khoản**
   - Backend [`backend/src/routes/auth.js:35`](../backend/src/routes/auth.js#L35): tìm tài khoản theo email hoặc username, so mật khẩu bằng `bcrypt.compare`; tài khoản `locked` trả 403; đúng thì ký JWT (`signToken`, [`backend/src/middleware/auth.js:7`](../backend/src/middleware/auth.js#L7))

6. **Lưu phiên đăng nhập**
   - App lưu token: [`Session.save`](../app/src/main/java/com/example/e_commerceapp/data/remote/Session.kt#L17) (`app/…/data/remote/Session.kt:17`) ghi vào SharedPreferences và đổi `token` StateFlow

7. **Tải hồ sơ và sổ địa chỉ**
   - `load(token)` ([`app/…/data/remote/account/ApiAccountRepository.kt:126`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt#L126)): `GET /me` + `GET /addresses`  
     → cập nhật `account`, `addresses`

8. **Đồng bộ các repository**
   - Token vừa đổi nên **các repository khác tự tải lại** (giỏ hàng, đơn hàng, sản phẩm của shop mình, voucher, dữ liệu admin) — xem [mục 1, bước 5](#1-mở-app)

9. **Quay về tab Tài khoản, thấy menu đã đăng nhập**
   - `onSuccess` → `nav.popBackStack("account")` ([`app/…/ui/navigation/ShopApp.kt:215`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L215))

**Lỗi:** sai mật khẩu → backend trả 401 "Email hoặc mật khẩu không đúng" → `ApiClient.call` ném lỗi → hộp thoại lỗi.

### Đăng xuất

**"Đăng xuất"** ([`app/…/ui/feature/profile/AccountScreen.kt:97`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt#L97)) → [`AccountViewModel.logout`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountViewModel.kt#L25) (`app/…/ui/feature/profile/AccountViewModel.kt:25`) → [`ApiAccountRepository.logout`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt#L77) (`app/…/data/remote/account/ApiAccountRepository.kt:77`) → `Session.clear()`. Không gọi API, vì JWT không lưu phiên trên server. Token thành `null` nên các repository tự xóa dữ liệu riêng tư: giỏ hàng, đơn hàng, sổ địa chỉ.

### UC03 — Hồ sơ và đổi mật khẩu

**Mục tiêu:** Xem/sửa thông tin cá nhân hoặc đổi mật khẩu.

#### 1. Tài khoản → Hồ sơ của tôi

- **Xử lý trong app:** [`app/…/ui/feature/profile/AccountScreen.kt:72`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt#L72)  
  → route `profile` ([`app/…/ui/navigation/ShopApp.kt:237`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L237))  
  → [`ProfileScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/ProfileScreen.kt#L18) (`app/…/ui/feature/profile/ProfileScreen.kt:18`)
- **API / Backend / Database:** Không gọi API ở bước này.

#### 2. Sửa tên/SĐT, bấm Lưu thay đổi

- **Xử lý trong app:** [`app/…/ui/feature/profile/ProfileScreen.kt:49`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/ProfileScreen.kt#L49)  
  → [`AccountViewModel.saveProfile`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountViewModel.kt#L29) (`app/…/ui/feature/profile/AccountViewModel.kt:29`)  
  → [`ApiAccountRepository.updateProfile`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt#L83) (`app/…/data/remote/account/ApiAccountRepository.kt:83`)
- **API / Backend / Database:** **`PUT /me`** → [`backend/src/routes/auth.js:74`](../backend/src/routes/auth.js#L74)

#### 3. Tài khoản → Đổi mật khẩu

- **Xử lý trong app:** [`app/…/ui/feature/profile/AccountScreen.kt:76`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt#L76)  
  → route `password` ([`app/…/ui/navigation/ShopApp.kt:248`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L248))  
  → [`ChangePasswordScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/ChangePasswordScreen.kt#L31) (`app/…/ui/feature/profile/ChangePasswordScreen.kt:31`)
- **API / Backend / Database:** Không gọi API ở bước này.

#### 4. Nhập mật khẩu cũ/mới, bấm Đổi mật khẩu

- **Xử lý trong app:** Kiểm tra trên máy bằng [`validateNewPassword`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/ChangePasswordScreen.kt#L22) (`app/…/ui/feature/profile/ChangePasswordScreen.kt:22`) (khớp ô nhập lại…)  
  → [`AccountViewModel.changePassword`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountViewModel.kt#L41) (`app/…/ui/feature/profile/AccountViewModel.kt:41`)  
  → [`ApiAccountRepository.changePassword`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt#L97) (`app/…/data/remote/account/ApiAccountRepository.kt:97`) (mật khẩu mới ≥ 6 ký tự)
- **API / Backend / Database:** **`POST /auth/change-password`** → [`backend/src/routes/auth.js:54`](../backend/src/routes/auth.js#L54): so mật khẩu cũ bằng bcrypt rồi lưu bản băm mới

---

## 4. Mua sắm: UC04–UC06

### UC04 — Tìm kiếm và lọc sản phẩm

**Mục tiêu:** Tìm sản phẩm đang bán theo từ khóa, danh mục, mức giá và đánh giá.

Toàn bộ sản phẩm đã được tải khi mở app ([mục 1](#1-mở-app)), nên **tìm kiếm và lọc chạy ngay trên máy**, không gọi API mỗi lần bấm.

**Luồng thực hiện:**

1. **Mở app / bấm tab Trang chủ**
   - route `home`  
     → [`CatalogScreen(mode = "home")`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogScreen.kt#L23) (`app/…/ui/feature/catalog/CatalogScreen.kt:23`) ([`app/…/ui/navigation/ShopApp.kt:151`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L151))

2. **Chuẩn bị danh sách sản phẩm hiển thị**
   - Trước khi đưa vào màn hình, `ShopApp` chỉ giữ sản phẩm **đang bán của shop đang hoạt động** bằng [`customerVisibleProducts`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogFilter.kt#L21) (`app/…/ui/feature/catalog/CatalogFilter.kt:21`) ([`app/…/ui/navigation/ShopApp.kt:68`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L68)), và tính số sao, số đã bán từ đơn hàng bằng [`buildProductStats`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/ProductStats.kt#L17) (`app/…/ui/feature/catalog/ProductStats.kt:17`) ([`app/…/ui/navigation/ShopApp.kt:70`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L70))

3. **Bấm ô tìm kiếm hoặc "Khám phá ngay"**
   - `nav.navigate("search")` → cùng `CatalogScreen`, `mode = "search"` ([`app/…/ui/navigation/ShopApp.kt:157`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L157))

4. **Bấm tab Danh mục**
   - `CatalogScreen(mode = "category")` ([`app/…/ui/navigation/ShopApp.kt:154`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L154))

5. **Gõ tên, chọn chip danh mục / mức giá / số sao**
   - Các biến `query`, `categoryId`, `priceRange`, `minRating` (`rememberSaveable`) trong [`app/…/ui/feature/catalog/CatalogScreen.kt:32-35`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogScreen.kt#L32-L35)

6. **Danh sách lọc lại ngay**
   - [`filterProducts`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogFilter.kt#L53) (`app/…/ui/feature/catalog/CatalogFilter.kt:53`) ([`app/…/ui/feature/catalog/CatalogScreen.kt:36`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogScreen.kt#L36)). Chọn danh mục cha thì lấy cả danh mục con nhờ [`categoryWithChildren`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogFilter.kt#L32) (`app/…/ui/feature/catalog/CatalogFilter.kt:32`)

### UC05 — Xem chi tiết sản phẩm, chọn phiên bản, thêm vào giỏ

**Mục tiêu:** Xem chi tiết, chọn phiên bản và thêm sản phẩm vào giỏ nếu còn hàng.

```mermaid
sequenceDiagram
    actor U as Khách
    participant PD as ProductDetailScreen
    participant CVM as CartViewModel
    participant CR as ApiCartRepository
    participant API as Backend (cart.js)

    U->>PD: chọn chip "Cao cấp"
    PD->>PD: selected = index (chỉ đổi trạng thái màn hình)
    U->>PD: bấm "Thêm vào giỏ hàng"
    PD->>CVM: add(product, variant, callback)
    CVM->>CVM: runAction, kiểm tra đã đăng nhập
    CVM->>CR: add(product, variant)
    CR->>API: GET /cart (lấy số lượng mới nhất)
    CR->>API: PUT /cart/items/{variantId} {quantity: n+1}
    API->>API: kiểm tra biến thể còn bán, đủ tồn kho → upsert cart_items
    CR->>API: GET /cart
    CR-->>CVM: true / false (hết hàng)
    CVM-->>PD: "Đã thêm vào giỏ hàng" / "Đã đạt số lượng tồn kho"
```

**Các bước xử lý:**

1. **Bấm thẻ sản phẩm**
   - `productGrid`  
     → `open(product.id)` ([`app/…/ui/feature/catalog/CatalogScreen.kt:254`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogScreen.kt#L254))  
     → `openProduct`  
     → `nav.navigate("product/$id")` ([`app/…/ui/navigation/ShopApp.kt:90`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L90))

2. **Mở màn hình chi tiết sản phẩm**
   - Route `product/{id}` ([`app/…/ui/navigation/ShopApp.kt:160-172`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L160-L172)) tìm sản phẩm trong danh sách, lấy số liệu và bình luận, rồi mở [`ProductDetailScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/productdetail/ProductDetailScreen.kt#L26) (`app/…/ui/feature/productdetail/ProductDetailScreen.kt:26`)

3. **Tải dữ liệu bình luận**
   - Bình luận lấy từ `OrdersViewModel.reviews`, được [`ApiOrderRepository.loadReviews`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L53) (`app/…/data/remote/order/ApiOrderRepository.kt:53`) tải bằng **`GET /reviews`** ([`backend/src/routes/orders.js:179`](../backend/src/routes/orders.js#L179))

4. **Bấm chip phiên bản**
   - [`app/…/ui/feature/productdetail/ProductDetailScreen.kt:106`](../app/src/main/java/com/example/e_commerceapp/ui/feature/productdetail/ProductDetailScreen.kt#L106): đổi `selected`; giá, ảnh ([`VariantArtwork`](../app/src/main/java/com/example/e_commerceapp/ui/components/VariantArtwork.kt) (`app/…/ui/components/VariantArtwork.kt`)) và "Còn N sản phẩm" đổi theo

5. **Bấm Thêm vào giỏ hàng**
   - [`app/…/ui/feature/productdetail/ProductDetailScreen.kt:188-195`](../app/src/main/java/com/example/e_commerceapp/ui/feature/productdetail/ProductDetailScreen.kt#L188-L195)  
     → [`CartViewModel.add`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartViewModel.kt#L36) (`app/…/ui/feature/cart/CartViewModel.kt:36`) (chưa đăng nhập thì báo "Vui lòng đăng nhập…")

6. **Kiểm tra số lượng tại repository**
   - [`ApiCartRepository.add`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiCartRepository.kt#L47) (`app/…/data/remote/account/ApiCartRepository.kt:47`): tải lại giỏ, tính số lượng mới, kiểm tra tồn kho

7. **Backend kiểm tra và ghi giỏ hàng**
   - **`PUT /cart/items/{variantId}`**  
     → [`backend/src/routes/cart.js:63`](../backend/src/routes/cart.js#L63): chỉ nhận biến thể đang bán của shop đang hoạt động; vượt tồn kho trả "Chỉ còn N sản phẩm trong kho"; hợp lệ thì `INSERT … ON CONFLICT DO UPDATE` vào `cart_items`

8. **Thấy thông báo, số trên icon giỏ tăng**
   - Callback `added` đặt `message`; badge lấy tổng `quantity` của giỏ ([`app/…/ui/navigation/ShopApp.kt:140`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L140))

### UC06 — Xem gian hàng

**Mục tiêu:** Xem các sản phẩm thuộc một gian hàng từ dữ liệu đã tải.

Bấm tên shop ([`app/…/ui/feature/productdetail/ProductDetailScreen.kt:73`](../app/src/main/java/com/example/e_commerceapp/ui/feature/productdetail/ProductDetailScreen.kt#L73)) → `nav.navigate("shop/$shopId")` → route `shop/{id}` ([`app/…/ui/navigation/ShopApp.kt:173-181`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L173-L181)) → [`ShopScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/shop/ShopScreen.kt#L16) (`app/…/ui/feature/shop/ShopScreen.kt:16`). Sản phẩm của shop được lọc từ danh sách đã có (`product.shopId == shopId`), nên không gọi API thêm.

---

## 5. Địa chỉ, giỏ hàng, đặt hàng: UC07–UC09

### UC07 — Quản lý sổ địa chỉ

**Mục tiêu:** Thêm, sửa, xóa và chọn địa chỉ mặc định.

**Vào màn hình:** Tài khoản → **Sổ địa chỉ** ([`app/…/ui/feature/profile/AccountScreen.kt:74`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt#L74)), hoặc từ giỏ hàng bấm "Quản lý sổ địa chỉ". Cả hai đều mở route `addresses` ([`app/…/ui/navigation/ShopApp.kt:240-247`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L240-L247)) → [`AddressScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/address/AddressScreen.kt#L23) (`app/…/ui/feature/address/AddressScreen.kt:23`).

#### 1. Thêm địa chỉ mới → nhập → Lưu

- **Xử lý trong app:** [`app/…/ui/feature/address/AddressScreen.kt:51`](../app/src/main/java/com/example/e_commerceapp/ui/feature/address/AddressScreen.kt#L51) mở `AddressForm`; **Lưu** ([`app/…/ui/feature/address/AddressScreen.kt:129`](../app/src/main/java/com/example/e_commerceapp/ui/feature/address/AddressScreen.kt#L129)) kiểm tra bằng [`validateAddress`](../app/src/main/java/com/example/e_commerceapp/ui/feature/address/AddressScreen.kt#L164) (`app/…/ui/feature/address/AddressScreen.kt:164`)  
  → [`AccountViewModel.saveAddress`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountViewModel.kt#L48) (`app/…/ui/feature/profile/AccountViewModel.kt:48`)  
  → [`ApiAccountRepository.saveAddress`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt#L102) (`app/…/data/remote/account/ApiAccountRepository.kt:102`)
- **API / Backend / Database:** **`POST /addresses`** ([`backend/src/routes/addresses.js:40`](../backend/src/routes/addresses.js#L40)); trigger `addresses_keep_one_default` cho địa chỉ đầu tiên làm mặc định

#### 2. Sửa → Lưu

- **Xử lý trong app:** Cùng hàm, `address.id` khác rỗng
- **API / Backend / Database:** **`PUT /addresses/{id}`** ([`backend/src/routes/addresses.js:50`](../backend/src/routes/addresses.js#L50))

#### 3. Xóa → xác nhận

- **Xử lý trong app:** [`app/…/ui/feature/address/AddressScreen.kt:99`](../app/src/main/java/com/example/e_commerceapp/ui/feature/address/AddressScreen.kt#L99)  
  → hộp thoại ([`app/…/ui/feature/address/AddressScreen.kt:35`](../app/src/main/java/com/example/e_commerceapp/ui/feature/address/AddressScreen.kt#L35))  
  → [`deleteAddress`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountViewModel.kt#L55) (`app/…/ui/feature/profile/AccountViewModel.kt:55`)  
  → [`app/…/data/remote/account/ApiAccountRepository.kt:114`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt#L114)
- **API / Backend / Database:** **`DELETE /addresses/{id}`** ([`backend/src/routes/addresses.js:71`](../backend/src/routes/addresses.js#L71)); xóa địa chỉ mặc định thì trigger `addresses_reassign_default` chọn địa chỉ khác

#### 4. Đặt mặc định

- **Xử lý trong app:** [`app/…/ui/feature/address/AddressScreen.kt:101`](../app/src/main/java/com/example/e_commerceapp/ui/feature/address/AddressScreen.kt#L101)  
  → [`setDefaultAddress`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountViewModel.kt#L59) (`app/…/ui/feature/profile/AccountViewModel.kt:59`)  
  → [`app/…/data/remote/account/ApiAccountRepository.kt:120`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt#L120)
- **API / Backend / Database:** **`POST /addresses/{id}/default`** ([`backend/src/routes/addresses.js:61`](../backend/src/routes/addresses.js#L61)); trigger bỏ mặc định của địa chỉ cũ

Sau mỗi thao tác, repository gọi `reloadAddresses()` (`GET /addresses`), nên danh sách địa chỉ ở cả sổ địa chỉ lẫn giỏ hàng cùng cập nhật.

### UC08 — Quản lý giỏ hàng

**Mục tiêu:** Điều chỉnh giỏ, địa chỉ, voucher và phương thức thanh toán trước khi đặt hàng.

**Vào màn hình:** bấm tab **Giỏ hàng** → route `cart` ([`app/…/ui/navigation/ShopApp.kt:182-193`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L182-L193)) → [`CartScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt#L33) (`app/…/ui/feature/cart/CartScreen.kt:33`). `ShopApp` gom các hàm của `CartViewModel` vào `CartActions` rồi truyền vào màn hình.

- **Nhóm theo shop và tính tiền:** [`buildShopGroups`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CheckoutSummary.kt#L24) (`app/…/ui/feature/cart/CheckoutSummary.kt:24`) chia món theo `shopId`. Mỗi nhóm có tiền hàng, phí ship [`SHIPPING_FEE = 30.000`](../app/src/main/java/com/example/e_commerceapp/data/repository/OrderRepository.kt) (`app/…/data/repository/OrderRepository.kt`), giảm giá theo voucher đã áp dụng và thành tiền. [`grandTotal`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CheckoutSummary.kt#L46) (`app/…/ui/feature/cart/CheckoutSummary.kt:46`) cộng tất cả các nhóm. Đây chỉ là số **hiển thị**; số chính thức do server tính lúc đặt hàng.

#### 1. Bấm − / +

- **Xử lý trong app:** [`app/…/ui/feature/cart/CartScreen.kt:168`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt#L168), [`app/…/ui/feature/cart/CartScreen.kt:174`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt#L174)  
  → [`CartViewModel.changeQuantity`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartViewModel.kt#L44) (`app/…/ui/feature/cart/CartViewModel.kt:44`)  
  → [`ApiCartRepository.changeQuantity`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiCartRepository.kt#L68) (`app/…/data/remote/account/ApiCartRepository.kt:68`): không vượt tồn kho, giảm về 0 thì xóa
- **API / Backend / Database:** **`PUT /cart/items/{id}`** hoặc **`DELETE /cart/items/{id}`** ([`backend/src/routes/cart.js:63`](../backend/src/routes/cart.js#L63), [`backend/src/routes/cart.js:93`](../backend/src/routes/cart.js#L93))

#### 2. Bấm Xóa

- **Xử lý trong app:** [`app/…/ui/feature/cart/CartScreen.kt:182`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt#L182)  
  → [`CartViewModel.remove`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartViewModel.kt#L48) (`app/…/ui/feature/cart/CartViewModel.kt:48`)  
  → [`ApiCartRepository.remove`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiCartRepository.kt#L82) (`app/…/data/remote/account/ApiCartRepository.kt:82`)
- **API / Backend / Database:** **`DELETE /cart/items/{id}`**

#### 3. Chọn địa chỉ nhận hàng

- **Xử lý trong app:** [`AddressPicker`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt#L194) (`app/…/ui/feature/cart/CartScreen.kt:194`)  
  → [`CartViewModel.selectAddress`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartViewModel.kt#L52) (`app/…/ui/feature/cart/CartViewModel.kt:52`): chỉ lưu vào `choices` trên máy
- **API / Backend / Database:** không gọi

#### 4. Chọn phương thức thanh toán của một shop

- **Xử lý trong app:** [`PaymentMethodPicker`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt#L296) (`app/…/ui/feature/cart/CartScreen.kt:296`)  
  → [`CartViewModel.selectPayment`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartViewModel.kt#L56) (`app/…/ui/feature/cart/CartViewModel.kt:56`): lưu `shopId → phương thức`
- **API / Backend / Database:** không gọi

#### 5. Nhập mã, bấm Áp dụng

- **Xử lý trong app:** [`app/…/ui/feature/cart/CartScreen.kt:274`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt#L274)  
  → [`CartViewModel.applyVoucher`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartViewModel.kt#L65) (`app/…/ui/feature/cart/CartViewModel.kt:65`)  
  → [`ApiVoucherRepository.validate`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiVoucherRepository.kt#L67) (`app/…/data/remote/catalog/ApiVoucherRepository.kt:67`). Hợp lệ thì lưu voucher vào `choices`; sai thì lưu lỗi để hiện **ngay dưới ô nhập** (không mở hộp thoại)
- **API / Backend / Database:** **`POST /vouchers/validate`** → [`backend/src/routes/vouchers.js:58`](../backend/src/routes/vouchers.js#L58), tính giảm giá bằng [`calculateDiscount`](../backend/src/routes/vouchers.js#L30) (`backend/src/routes/vouchers.js:30`)

### UC09 — Đặt hàng

**Mục tiêu:** Tạo đơn theo từng shop, chốt tiền hàng và phí ship, cập nhật kho/voucher và giỏ.

Đây là luồng dài nhất. Nó đi qua các tầng ứng dụng, backend và database và kết thúc bằng hàm `checkout()` trong database.

```mermaid
sequenceDiagram
    actor U as Khách
    participant CS as CartScreen
    participant CVM as CartViewModel
    participant OR as ApiOrderRepository
    participant API as orders.js
    participant DB as PostgreSQL

    U->>CS: bấm "Đặt hàng"
    CS->>CS: confirm = true → ConfirmCheckoutDialog
    U->>CS: bấm "Đặt hàng" trong hộp thoại
    CS->>CVM: checkout { selectTab("orders") }
    CVM->>CVM: tạo CheckoutOptions (địa chỉ, mã voucher, phương thức theo shop)
    CVM->>OR: runAction → checkout(options)
    OR->>API: POST /orders/checkout {addressId, voucherCodes, paymentMethods}
    API->>DB: BEGIN, gọi checkout(khách, địa chỉ, voucher, phí ship)
    Note over DB: khóa biến thể FOR UPDATE, tách mỗi shop một đơn,<br/>kiểm tra tồn kho, chụp giá/địa chỉ, trừ kho,<br/>áp voucher, xóa giỏ
    API->>DB: ghi payments trạng thái pending, rồi COMMIT
    API-->>OR: 201 {orders: [...]}
    OR->>API: POST /orders/{id}/pay (đơn trả online)
    OR->>API: tải lại /orders, /reviews
    CVM->>CVM: cart.refresh() (giỏ đã trống), xóa lựa chọn cũ
    CVM-->>CS: onSuccess → chuyển sang tab Đơn hàng
```

**Các bước xử lý:**

1. Bấm **Đặt hàng** ở cuối giỏ → hộp thoại xác nhận số đơn và tổng tiền
   - **Mã nguồn:** [`app/…/ui/feature/cart/CartScreen.kt:125`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt#L125), [`ConfirmCheckoutDialog`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt#L317) (`app/…/ui/feature/cart/CartScreen.kt:317`)

2. Bấm **Đặt hàng** trong hộp thoại → `actions.checkout`
   - **Mã nguồn:** [`app/…/ui/navigation/ShopApp.kt:190`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L190): `cart.checkout { selectTab(ORDERS) }`

3. Tạo `CheckoutOptions`. Địa chỉ đã chọn vừa bị xóa thì dùng `null`, tức là địa chỉ mặc định
   - **Mã nguồn:** [`CartViewModel.checkout`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartViewModel.kt#L96-L114) (`app/…/ui/feature/cart/CartViewModel.kt:96-114`), [`CheckoutOptions`](../app/src/main/java/com/example/e_commerceapp/data/repository/OrderRepository.kt) (`app/…/data/repository/OrderRepository.kt`)

4. Không có `addressId` thì lấy địa chỉ mặc định (`GET /addresses`); không có địa chỉ nào thì báo "Vui lòng thêm địa chỉ…"
   - **Mã nguồn:** [`ApiOrderRepository.checkout`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L65) (`app/…/data/remote/order/ApiOrderRepository.kt:65`), [`defaultAddressId`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L85) (`app/…/data/remote/order/ApiOrderRepository.kt:85`)

5. **`POST /orders/checkout`**: kiểm tra phương thức thanh toán, đặt phí ship 30.000 ₫ cho mỗi shop có trong giỏ, mở transaction
   - **Mã nguồn:** [`backend/src/routes/orders.js:39-83`](../backend/src/routes/orders.js#L39-L83)

6. Hàm SQL **`checkout()`**: khóa biến thể, tách đơn theo shop, kiểm tra shop và sản phẩm còn bán, đủ tồn kho, chụp giá/tên/hoa hồng/địa chỉ, trừ kho, áp voucher và tăng lượt dùng, xóa giỏ
   - **Mã nguồn:** [`docs/database/schema.sql:557`](database/schema.sql#L557)

7. Mỗi đơn mới có một dòng `payments` trạng thái `pending`, rồi `COMMIT`. Lỗi ở bất kỳ bước nào thì rollback toàn bộ, **không đơn nào được tạo**
   - **Mã nguồn:** [`backend/src/routes/orders.js:73-80`](../backend/src/routes/orders.js#L73-L80)

8. App "thanh toán" ngay cho đơn không phải COD (mô phỏng, chưa có cổng thật): **`POST /orders/{id}/pay`** đổi `payments` sang `succeeded`
   - **Mã nguồn:** [`app/…/data/remote/order/ApiOrderRepository.kt:75-81`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L75-L81), [`backend/src/routes/orders.js:130`](../backend/src/routes/orders.js#L130)

9. Tải lại đơn; tải lại giỏ (đã trống); xóa voucher và phương thức đã chọn; chuyển sang tab **Đơn hàng**
   - **Mã nguồn:** [`app/…/ui/feature/cart/CartViewModel.kt:107-112`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartViewModel.kt#L107-L112)

**Khi lỗi** (hết hàng, voucher hết hạn, shop bị tạm ngưng…): `checkout()` gọi `RAISE EXCEPTION 'SKU … chỉ còn …'` → backend trả 400 `BUSINESS_RULE` → `ApiClient.call` ném `IllegalStateException` → `runAction` lưu lỗi → `ShopApp` hiện hộp thoại. Giỏ hàng vẫn nguyên.

---

## 6. Sau khi mua: UC10–UC11

### UC10 — Theo dõi và hủy đơn

**Mục tiêu:** Xem và lọc đơn của tài khoản hiện tại; hủy khi trạng thái cho phép.

1. **Bấm tab Đơn hàng**
   - Route `orders` ([`app/…/ui/navigation/ShopApp.kt:194`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L194))  
     → [`OrdersScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersScreen.kt#L18) (`app/…/ui/feature/orders/OrdersScreen.kt:18`)

2. **Tải và lọc dữ liệu đơn của khách**
   - Nguồn dữ liệu: [`ApiOrderRepository.loadOrders`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L40) (`app/…/data/remote/order/ApiOrderRepository.kt:40`) gộp `GET /orders` (đơn mình mua), `GET /seller/orders` (nếu có shop), `GET /admin/orders` (nếu là admin). Màn hình khách chỉ giữ đơn của chính mình nhờ [`customerOrders`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersViewModel.kt#L34) (`app/…/ui/feature/orders/OrdersViewModel.kt:34`) ([`app/…/ui/navigation/ShopApp.kt:72-76`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L72-L76))

3. **Bấm chip trạng thái**
   - Lọc trên máy bằng biến `filter` ([`app/…/ui/feature/orders/OrdersScreen.kt:43`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersScreen.kt#L43), [`app/…/ui/feature/orders/OrdersScreen.kt:59`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersScreen.kt#L59))

4. **Bấm một đơn**
   - `nav.navigate("order/$id")`  
     → route `order/{id}` ([`app/…/ui/navigation/ShopApp.kt:197-207`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt#L197-L207))  
     → [`OrderDetailScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrderDetailScreen.kt#L24) (`app/…/ui/feature/orders/OrderDetailScreen.kt:24`)

5. **Đơn "Chờ xác nhận"/"Đã xác nhận": bấm Hủy đơn hàng**
   - Nút chỉ hiện khi `order.status.canCancel` ([`app/…/ui/feature/orders/OrderDetailScreen.kt:116`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrderDetailScreen.kt#L116), [`app/…/core/model/OrderStatus.kt`](../app/src/main/java/com/example/e_commerceapp/core/model/OrderStatus.kt))  
     → hộp thoại "Hủy đơn hàng?" ([`app/…/ui/feature/orders/OrderDetailScreen.kt:33-41`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrderDetailScreen.kt#L33-L41))

6. **Bấm Hủy đơn**
   - [`OrdersViewModel.cancel`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersViewModel.kt#L12) (`app/…/ui/feature/orders/OrdersViewModel.kt:12`)  
     → [`ApiOrderRepository.cancel`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L91) (`app/…/data/remote/order/ApiOrderRepository.kt:91`)  
     → **`POST /orders/{id}/cancel`** ([`backend/src/routes/orders.js:105`](../backend/src/routes/orders.js#L105))

7. **Backend và trigger xử lý hủy đơn**
   - Backend kiểm tra đơn là của mình (`findMyOrder`), rồi `UPDATE orders SET status = 'cancelled'`. Trigger `orders_check_status` chặn nếu đơn đã giao; trigger `orders_on_cancel` **hoàn tồn kho, hoàn lượt voucher, chuyển thanh toán chờ sang thất bại** ([`docs/database/schema.sql:428`](database/schema.sql#L428))

8. **Trạng thái đổi thành "Đã hủy"**
   - Repository `reload()` → `StateFlow` mới → danh sách và chi tiết đơn vẽ lại

### UC11 — Nhận hàng và đánh giá

**Mục tiêu:** Xác nhận đã nhận hàng, chấm sao và gửi nhận xét.

#### 1. Đơn "Đã giao": bấm Đã nhận hàng

- **Xử lý trong app:** [`app/…/ui/feature/orders/OrderDetailScreen.kt:111`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrderDetailScreen.kt#L111)  
  → [`OrdersViewModel.complete`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersViewModel.kt#L17) (`app/…/ui/feature/orders/OrdersViewModel.kt:17`)  
  → [`app/…/data/remote/order/ApiOrderRepository.kt:96`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L96)
- **API / Backend / Database:** **`POST /orders/{id}/complete`** ([`backend/src/routes/orders.js:115`](../backend/src/routes/orders.js#L115)): trong một transaction chuyển đơn sang `completed` và đánh dấu khoản COD là đã thu

#### 2. Đơn "Hoàn thành": chọn sao, bấm Gửi số sao

- **Xử lý trong app:** [`RatingSection`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrderDetailScreen.kt#L159) (`app/…/ui/feature/orders/OrderDetailScreen.kt:159`), nút [`app/…/ui/feature/orders/OrderDetailScreen.kt:169`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrderDetailScreen.kt#L169)  
  → [`OrdersViewModel.rate`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersViewModel.kt#L21) (`app/…/ui/feature/orders/OrdersViewModel.kt:21`)  
  → [`app/…/data/remote/order/ApiOrderRepository.kt:101`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L101)
- **API / Backend / Database:** **`POST /orders/{id}/items/{variantId}/rating`** ([`backend/src/routes/orders.js:157`](../backend/src/routes/orders.js#L157)) → `UPDATE order_items SET rating`; trigger `order_items_check_rating` chặn chấm lần hai hoặc đơn chưa hoàn thành

#### 3. Viết nhận xét, bấm Gửi bình luận

- **Xử lý trong app:** [`CommentSection`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrderDetailScreen.kt#L176) (`app/…/ui/feature/orders/OrderDetailScreen.kt:176`), nút [`app/…/ui/feature/orders/OrderDetailScreen.kt:189`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrderDetailScreen.kt#L189)  
  → [`OrdersViewModel.addReview`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersViewModel.kt#L25) (`app/…/ui/feature/orders/OrdersViewModel.kt:25`)  
  → [`app/…/data/remote/order/ApiOrderRepository.kt:106`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L106)
- **API / Backend / Database:** **`POST /orders/{id}/items/{variantId}/reviews`** ([`backend/src/routes/orders.js:166`](../backend/src/routes/orders.js#L166)) → `INSERT reviews`; trigger `reviews_check_order`

Sau khi chấm sao, `orders` tải lại nên `buildProductStats` tính lại điểm trung bình, và thẻ sản phẩm ở trang chủ hiện số sao mới.

---

## 7. Người bán: UC12–UC16

**Điều kiện truy cập chung:**

Mọi màn hình người bán dùng chung một [`SellerViewModel`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt) (`app/…/ui/feature/seller/SellerViewModel.kt`), được tạo bởi [`sellerViewModel(container)`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt#L200) (`app/…/ui/navigation/SellerNavigation.kt:200`) với 5 repository. Gian hàng của người dùng hiện tại được tìm bằng [`findShopOf(shops, email)`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L13) (`app/…/ui/feature/seller/SellerViewModel.kt:13`). Các màn hình con được bọc trong [`ActiveShopArea`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt#L185) (`app/…/ui/navigation/SellerNavigation.kt:185`): **shop chưa hoạt động thì chặn**, vì admin có thể tạm ngưng shop bất kỳ lúc nào.

Phía backend, mọi route `/seller/*` đi qua [`requireSeller`](../backend/src/middleware/auth.js#L73) (`backend/src/middleware/auth.js:73`). Middleware này chỉ cho tài khoản có gian hàng truy cập, và mọi truy vấn đều lọc theo `shop_id` của chính người đó.

### UC12 — Mở và quản lý gian hàng

**Mục tiêu:** Đăng ký gian hàng, theo dõi trạng thái duyệt và cập nhật thông tin shop đang hoạt động.

1. **Tài khoản → Quản lý gian hàng**
   - [`app/…/ui/feature/profile/AccountScreen.kt:88`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt#L88) `go("seller")`  
     → route `seller` ([`app/…/ui/navigation/SellerNavigation.kt:39-61`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt#L39-L61))  
     → [`SellerScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerScreen.kt#L33) (`app/…/ui/feature/seller/SellerScreen.kt:33`)

2. **Chưa có shop: điền tên, mô tả, bấm Gửi đăng ký**
   - [`RegisterShopForm`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerScreen.kt#L58) (`app/…/ui/feature/seller/SellerScreen.kt:58`), nút [`app/…/ui/feature/seller/SellerScreen.kt:77`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerScreen.kt#L77)  
     → [`SellerViewModel.registerShop`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L46) (`app/…/ui/feature/seller/SellerViewModel.kt:46`)  
     → [`ApiProductRepository.registerShop`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt#L179) (`app/…/data/remote/catalog/ApiProductRepository.kt:179`)  
     → **`POST /seller/shop`** ([`backend/src/routes/seller/shop.js:32`](../backend/src/routes/seller/shop.js#L32))  
     → shop ở trạng thái `pending`

3. **Shop chờ duyệt / bị tạm ngưng**
   - [`ShopNotActiveCard`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerScreen.kt#L84) (`app/…/ui/feature/seller/SellerScreen.kt:84`) báo trạng thái, chưa cho quản lý

4. **Shop đang hoạt động: thấy bảng số liệu và các nút mục**
   - Số liệu tính từ dữ liệu đã có (đơn chờ, chờ giao, [`lowStockItems`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerStats.kt) (`app/…/ui/feature/seller/SellerStats.kt`), voucher, doanh thu). Nút mục ([`app/…/ui/feature/seller/SellerScreen.kt:148`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerScreen.kt#L148))  
     → [`routeOf(section)`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt#L169) (`app/…/ui/navigation/SellerNavigation.kt:169`)

5. **Sửa thông tin shop → Lưu**
   - [`EditShopScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerScreen.kt#L166) (`app/…/ui/feature/seller/SellerScreen.kt:166`)  
     → [`SellerViewModel.updateShop`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L51) (`app/…/ui/feature/seller/SellerViewModel.kt:51`)  
     → **`PUT /seller/shop`** ([`backend/src/routes/seller/shop.js:42`](../backend/src/routes/seller/shop.js#L42))

### UC13 — Sản phẩm, biến thể, tồn kho

**Mục tiêu:** Tạo/sửa sản phẩm và biến thể; điều chỉnh trạng thái bán và tồn kho.

**Vào màn hình:** route `seller/products` ([`app/…/ui/navigation/SellerNavigation.kt:72`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt#L72)) → [`SellerProductsScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductsScreen.kt#L20) (`app/…/ui/feature/seller/SellerProductsScreen.kt:20`).

#### 1. Thêm / Sửa → mở form

- **Xử lý trong app:** [`app/…/ui/feature/seller/SellerProductsScreen.kt:39`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductsScreen.kt#L39), [`app/…/ui/feature/seller/SellerProductsScreen.kt:109`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductsScreen.kt#L109)  
  → route `seller/product/{id}` (`new` khi thêm, [`app/…/ui/navigation/SellerNavigation.kt:88`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt#L88))  
  → [`SellerProductFormScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductFormScreen.kt#L48) (`app/…/ui/feature/seller/SellerProductFormScreen.kt:48`)
- **API / Backend / Database:** Không gọi API ở bước này.

#### 2. Nhập tên, mô tả, danh mục, các biến thể; bấm Lưu sản phẩm

- **Xử lý trong app:** [`app/…/ui/feature/seller/SellerProductFormScreen.kt:108`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductFormScreen.kt#L108)  
  → [`SellerViewModel.saveProduct`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L65) (`app/…/ui/feature/seller/SellerViewModel.kt:65`)  
  → [`ApiProductRepository.saveProduct`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt#L102) (`app/…/data/remote/catalog/ApiProductRepository.kt:102`)
- **API / Backend / Database:** Thêm mới: **`POST /seller/products`** kèm danh sách biến thể ([`backend/src/routes/seller/products.js:75`](../backend/src/routes/seller/products.js#L75)). Sửa: **`PUT /seller/products/{id}`** ([`backend/src/routes/seller/products.js:100`](../backend/src/routes/seller/products.js#L100)), rồi đồng bộ biến thể bằng [`syncVariants`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt#L128) (`app/…/data/remote/catalog/ApiProductRepository.kt:128`): thêm (`POST …/variants`), sửa (`PUT /seller/variants/{id}`), xóa (`DELETE`); biến thể đã có người mua thì tắt thay vì xóa

#### 3. Ẩn / Hiện lại / Ngừng bán

- **Xử lý trong app:** [`app/…/ui/feature/seller/SellerProductsScreen.kt:111-116`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductsScreen.kt#L111-L116)  
  → [`setProductStatus`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L79) (`app/…/ui/feature/seller/SellerViewModel.kt:79`)  
  → [`app/…/data/remote/catalog/ApiProductRepository.kt:162`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt#L162)
- **API / Backend / Database:** **`POST /seller/products/{id}/hide|show|discontinue`** ([`backend/src/routes/seller/products.js:111`](../backend/src/routes/seller/products.js#L111))

#### 4. Sửa kho → nhập số → Lưu

- **Xử lý trong app:** [`app/…/ui/feature/seller/SellerProductsScreen.kt:96`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductsScreen.kt#L96), hộp thoại [`app/…/ui/feature/seller/SellerProductsScreen.kt:137`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductsScreen.kt#L137)  
  → [`setAvailableStock`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L83) (`app/…/ui/feature/seller/SellerViewModel.kt:83`)  
  → [`app/…/data/remote/catalog/ApiProductRepository.kt:167`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt#L167)
- **API / Backend / Database:** **`PUT /seller/variants/{id}`** ([`backend/src/routes/seller/products.js:149`](../backend/src/routes/seller/products.js#L149)); database chặn tồn kho âm, giá ≤ 0, SKU trùng

### UC14 — Xử lý đơn

**Mục tiêu:** Xác nhận hoặc từ chối đơn mới, bàn giao đơn cho vận chuyển và đánh dấu đã giao.

**Vào màn hình:** route `seller/orders` ([`app/…/ui/navigation/SellerNavigation.kt:107-121`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt#L107-L121)) → [`SellerOrdersScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerOrdersScreen.kt#L25) (`app/…/ui/feature/seller/SellerOrdersScreen.kt:25`). Đơn được lọc theo `shopId` và chia tab theo trạng thái. Danh sách đơn vị vận chuyển lấy từ `ManagementRepository.carriers` (`GET /carriers`).

Mỗi trạng thái hiện đúng nút của bước tiếp theo ([`app/…/ui/feature/seller/SellerOrdersScreen.kt:173-181`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerOrdersScreen.kt#L173-L181)):

**Vòng đời đơn hàng (khách hàng và người bán):**

```mermaid
flowchart TD
    A["Chờ xác nhận"] -->|"Người bán xác nhận"| B["Đã xác nhận"]
    B -->|"Bàn giao vận chuyển"| C["Đang giao"]
    C -->|"Người bán báo đã giao"| D["Đã giao"]
    D -->|"Khách xác nhận đã nhận"| E["Hoàn thành"]
    A -->|"Khách hủy hoặc người bán từ chối"| F["Đã hủy"]
    B -->|"Khách hủy"| F
```

Trạng thái quyết định thao tác tiếp theo. Khách hủy đơn tại UC10; hoàn thành và đánh giá tại UC11.

#### 1. Chờ xác nhận — Xác nhận

- **Xử lý trong app:** [`confirmOrder`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L89) (`app/…/ui/feature/seller/SellerViewModel.kt:89`)  
  → [`ApiOrderRepository.confirm`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L111) (`app/…/data/remote/order/ApiOrderRepository.kt:111`)
- **API / Backend / Database:** **`POST /seller/orders/{id}/confirm`** ([`backend/src/routes/seller/orders.js:40`](../backend/src/routes/seller/orders.js#L40))

#### 2. Chờ xác nhận — Từ chối → nhập lý do

- **Xử lý trong app:** Hộp thoại [`app/…/ui/feature/seller/SellerOrdersScreen.kt:199`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerOrdersScreen.kt#L199)  
  → [`rejectOrder`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L93) (`app/…/ui/feature/seller/SellerViewModel.kt:93`)  
  → [`app/…/data/remote/order/ApiOrderRepository.kt:116`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L116)
- **API / Backend / Database:** **`POST …/reject`** ([`backend/src/routes/seller/orders.js:47`](../backend/src/routes/seller/orders.js#L47)) → đơn `cancelled`; trigger hoàn kho, hoàn voucher

#### 3. Đã xác nhận — Bàn giao vận chuyển → chọn đơn vị, nhập mã vận đơn

- **Xử lý trong app:** Hộp thoại [`app/…/ui/feature/seller/SellerOrdersScreen.kt:240`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerOrdersScreen.kt#L240)  
  → [`shipOrder`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L100) (`app/…/ui/feature/seller/SellerViewModel.kt:100`)  
  → [`app/…/data/remote/order/ApiOrderRepository.kt:121`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L121)
- **API / Backend / Database:** **`POST …/ship`** ([`backend/src/routes/seller/orders.js:56`](../backend/src/routes/seller/orders.js#L56)): kiểm tra đơn vị còn hoạt động; transaction `INSERT shipments` + đơn sang `shipping` (trigger bắt buộc phải có vận đơn; mã vận đơn duy nhất)

#### 4. Đang giao — Đã giao

- **Xử lý trong app:** [`markDelivered`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L108) (`app/…/ui/feature/seller/SellerViewModel.kt:108`)  
  → [`app/…/data/remote/order/ApiOrderRepository.kt:127`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L127)
- **API / Backend / Database:** **`POST …/deliver`** ([`backend/src/routes/seller/orders.js:73`](../backend/src/routes/seller/orders.js#L73)): đơn `delivered`, ghi `shipments.delivered_at`

Khi người bán đổi trạng thái, khách thấy trạng thái mới ở tab Đơn hàng sau lần tải tiếp theo (mở lại app, đăng nhập lại, hoặc bấm "Thử lại").

### UC15 — Voucher của shop

**Mục tiêu:** Tạo, sửa, bật hoặc tắt voucher có phạm vi gian hàng.

Route `seller/vouchers` ([`app/…/ui/navigation/SellerNavigation.kt:123`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt#L123)) → [`SellerVouchersScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerVouchersScreen.kt#L25) (`app/…/ui/feature/seller/SellerVouchersScreen.kt:25`).

#### 1. Tạo mới / Sửa → form → Lưu voucher

- **Xử lý trong app:** Route `seller/voucher/{id}`  
  → [`SellerVoucherFormScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerVouchersScreen.kt#L88) (`app/…/ui/feature/seller/SellerVouchersScreen.kt:88`)  
  → [`SellerViewModel.saveVoucher`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L114) (`app/…/ui/feature/seller/SellerViewModel.kt:114`) (gắn `shopId` của mình)  
  → [`ApiVoucherRepository.saveVoucher`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiVoucherRepository.kt#L74) (`app/…/data/remote/catalog/ApiVoucherRepository.kt:74`)
- **API / Backend / Database:** **`POST /seller/vouchers`** / **`PUT /seller/vouchers/{id}`** ([`backend/src/routes/seller/vouchers.js`](../backend/src/routes/seller/vouchers.js))

#### 2. Bật/tắt voucher

- **Xử lý trong app:** [`setVoucherActive`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt#L126) (`app/…/ui/feature/seller/SellerViewModel.kt:126`)  
  → [`app/…/data/remote/catalog/ApiVoucherRepository.kt:89`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiVoucherRepository.kt#L89)
- **API / Backend / Database:** **`PUT /seller/vouchers/{id}`** với `isActive`

### UC16 — Thống kê

**Mục tiêu:** Xem doanh thu và các chỉ số bán hàng từ dữ liệu đơn đã tải.

Route `seller/stats` ([`app/…/ui/navigation/SellerNavigation.kt:152`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt#L152)) → [`SellerStatsScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerStatsScreen.kt) (`app/…/ui/feature/seller/SellerStatsScreen.kt`).

Màn này **không gọi API riêng**: các con số được tính trên máy từ đơn của shop đã tải (`GET /seller/orders`), bằng các hàm thuần trong [`app/…/ui/feature/seller/SellerStats.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerStats.kt): [`revenueByDay`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerStats.kt#L51) (`app/…/ui/feature/seller/SellerStats.kt:51`), [`revenueByMonth`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerStats.kt#L60) (`app/…/ui/feature/seller/SellerStats.kt:60`), [`bestSellers`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerStats.kt#L72) (`app/…/ui/feature/seller/SellerStats.kt:72`)… Doanh thu chỉ tính đơn Hoàn thành, theo cùng định nghĩa với view báo cáo trong database. Vì là hàm thuần, chúng được kiểm thử bằng unit test.

---

## 8. Quản trị viên: UC17–UC23

**Điều kiện truy cập chung:**

Mọi màn hình admin dùng chung [`ManagementViewModel`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/ManagementViewModel.kt) (`app/…/ui/feature/admin/ManagementViewModel.kt`) và được bọc trong [`AdminFrame`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/AdminNavigation.kt#L100) (`app/…/ui/navigation/AdminNavigation.kt:100`) (vòng tải và hộp thoại lỗi). Phía backend, route `/admin/*` đi qua [`requireAdmin`](../backend/src/middleware/auth.js#L67) (`backend/src/middleware/auth.js:67`): người không phải admin nhận lỗi 403.

### UC17 — Tổng quan quản trị

**Mục tiêu:** Vào khu vực quản lý và xem dữ liệu tổng quan.

Mục **"Quản lý toàn sàn"** chỉ hiện khi `state.isAdmin` ([`app/…/ui/feature/profile/AccountScreen.kt:89-91`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt#L89-L91)). Bấm vào mở route `admin` ([`app/…/ui/navigation/AdminNavigation.kt:38`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/AdminNavigation.kt#L38)) → [`AdminScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminScreen.kt#L24) (`app/…/ui/feature/admin/AdminScreen.kt:24`), gồm số liệu tổng quan (UC17) và menu ([`AdminRoutes.menu`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/AdminNavigation.kt#L26) (`app/…/ui/navigation/AdminNavigation.kt:26`)). Bấm một mục → `onOpen(route)` ([`app/…/ui/feature/admin/AdminScreen.kt:73`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminScreen.kt#L73)).

**Dữ liệu tổng quan (UC17):** [`ApiManagementRepository.refresh`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiManagementRepository.kt#L35) (`app/…/data/remote/order/ApiManagementRepository.kt:35`) gọi `GET /admin/users` (người không phải admin nhận 403 nên bỏ qua) và `GET /admin/carriers`. Gian hàng, sản phẩm và đơn lấy từ các repository đã tải ở [mục 1](#1-mở-app).

### UC18 — Khóa và mở khóa tài khoản

**Mục tiêu:** Kiểm soát quyền truy cập của tài khoản trên sàn.

- **Thao tác:** **Khóa** / **Mở khóa** tài khoản → xác nhận
- **Xử lý trong app:** [`AdminUsersScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminUsersScreen.kt#L24) (`app/…/ui/feature/admin/AdminUsersScreen.kt:24`) (nút [`app/…/ui/feature/admin/AdminUsersScreen.kt:96`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminUsersScreen.kt#L96), hộp thoại [`app/…/ui/feature/admin/AdminUsersScreen.kt:62`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminUsersScreen.kt#L62))  
  → [`setUserLocked`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/ManagementViewModel.kt#L26) (`app/…/ui/feature/admin/ManagementViewModel.kt:26`)  
  → [`ApiManagementRepository.setUserLocked`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiManagementRepository.kt#L57) (`app/…/data/remote/order/ApiManagementRepository.kt:57`)
- **API / Backend / Database:** **`POST /admin/users/{id}/lock|unlock`** ([`backend/src/routes/admin/users.js:46-48`](../backend/src/routes/admin/users.js#L46-L48)). Request tiếp theo của người bị khóa bị [`requireAuth`](../backend/src/middleware/auth.js#L41) (`backend/src/middleware/auth.js:41`) chặn với 403 ([`backend/src/middleware/auth.js:55`](../backend/src/middleware/auth.js#L55))

### UC19 — Duyệt và quản lý trạng thái gian hàng

**Mục tiêu:** Duyệt, tạm ngưng, mở lại hoặc đóng gian hàng.

- **Thao tác:** **Duyệt** / **Tạm ngưng** / **Mở lại** / **Đóng** gian hàng
- **Xử lý trong app:** [`AdminShopsScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminShopsScreen.kt#L21) (`app/…/ui/feature/admin/AdminShopsScreen.kt:21`); các nút theo trạng thái lấy từ [`shopActions`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminRules.kt#L152) (`app/…/ui/feature/admin/AdminRules.kt:152`)  
  → [`setShopStatus`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/ManagementViewModel.kt#L30) (`app/…/ui/feature/admin/ManagementViewModel.kt:30`)  
  → [`ApiProductRepository.setShopStatus`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt#L193) (`app/…/data/remote/catalog/ApiProductRepository.kt:193`)
- **API / Backend / Database:** **`POST /admin/shops/{id}/approve|suspend|close|reopen`** ([`backend/src/routes/admin/shops.js:41`](../backend/src/routes/admin/shops.js#L41)). Shop không `active` bị `customerVisibleProducts` ẩn khỏi khách, và `checkout()` từ chối đơn của shop đó

### UC20 — Quản lý danh mục và hoa hồng

**Mục tiêu:** Tạo/sửa cây danh mục và cấu hình tỷ lệ hoa hồng.

- **Thao tác:** **Thêm** / sửa danh mục, chọn danh mục cha, nhập % hoa hồng → **Lưu**
- **Xử lý trong app:** [`AdminCategoriesScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminCategoriesScreen.kt#L27) (`app/…/ui/feature/admin/AdminCategoriesScreen.kt:27`) (Lưu [`app/…/ui/feature/admin/AdminCategoriesScreen.kt:119`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminCategoriesScreen.kt#L119))  
  → [`saveCategory`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/ManagementViewModel.kt#L35) (`app/…/ui/feature/admin/ManagementViewModel.kt:35`) (đọc "5,5" thành 0.055 bằng [`parseCommissionPercent`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminRules.kt#L55) (`app/…/ui/feature/admin/AdminRules.kt:55`))  
  → [`ApiProductRepository.saveCategory`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt#L206) (`app/…/data/remote/catalog/ApiProductRepository.kt:206`)
- **API / Backend / Database:** **`POST /admin/categories`** / **`PUT /admin/categories/{id}`** ([`backend/src/routes/admin/categories.js:21`](../backend/src/routes/admin/categories.js#L21), [`backend/src/routes/admin/categories.js:30`](../backend/src/routes/admin/categories.js#L30)); trigger `categories_no_cycle` chặn vòng lặp cha-con

### UC21 — Quản lý voucher toàn sàn

**Mục tiêu:** Quản lý mã giảm giá áp dụng toàn sàn.

- **Thao tác:** **Thêm** / sửa voucher toàn sàn → **Lưu**; bật/tắt
- **Xử lý trong app:** [`AdminVouchersScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminVouchersScreen.kt#L28) (`app/…/ui/feature/admin/AdminVouchersScreen.kt:28`) (Lưu [`app/…/ui/feature/admin/AdminVouchersScreen.kt:147`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminVouchersScreen.kt#L147))  
  → [`saveVoucher`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/ManagementViewModel.kt#L43) (`app/…/ui/feature/admin/ManagementViewModel.kt:43`) (đọc form bằng [`voucherFromForm`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminRules.kt#L107) (`app/…/ui/feature/admin/AdminRules.kt:107`), `shopId = null`)  
  → [`ApiVoucherRepository.saveVoucher`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiVoucherRepository.kt#L74) (`app/…/data/remote/catalog/ApiVoucherRepository.kt:74`); bật/tắt  
  → [`setVoucherActive`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/ManagementViewModel.kt#L50) (`app/…/ui/feature/admin/ManagementViewModel.kt:50`)
- **API / Backend / Database:** **`POST /admin/vouchers`** / **`PUT /admin/vouchers/{id}`** ([`backend/src/routes/admin/vouchers.js`](../backend/src/routes/admin/vouchers.js))

### UC22 — Quản lý đơn vị vận chuyển

**Mục tiêu:** Cập nhật danh sách và trạng thái đơn vị vận chuyển.

- **Thao tác:** **Thêm** / đổi tên đơn vị vận chuyển → **Lưu**; bật/tắt
- **Xử lý trong app:** [`AdminCarriersScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminCarriersScreen.kt#L26) (`app/…/ui/feature/admin/AdminCarriersScreen.kt:26`) (Lưu [`app/…/ui/feature/admin/AdminCarriersScreen.kt:97`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminCarriersScreen.kt#L97))  
  → [`saveCarrier`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/ManagementViewModel.kt#L55) (`app/…/ui/feature/admin/ManagementViewModel.kt:55`) / [`setCarrierActive`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/ManagementViewModel.kt#L62) (`app/…/ui/feature/admin/ManagementViewModel.kt:62`)  
  → [`ApiManagementRepository`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiManagementRepository.kt#L63) (`app/…/data/remote/order/ApiManagementRepository.kt:63`)
- **API / Backend / Database:** **`POST /admin/carriers`** / **`PUT /admin/carriers/{id}`** ([`backend/src/routes/admin/carriers.js`](../backend/src/routes/admin/carriers.js))

### UC23 — Báo cáo toàn sàn

**Mục tiêu:** Theo dõi doanh thu, hoa hồng và các chỉ số vận hành toàn sàn.

- **Thao tác:** Mở **Báo cáo**
- **Xử lý trong app:** Route `admin/reports` ([`app/…/ui/navigation/AdminNavigation.kt:86`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/AdminNavigation.kt#L86))  
  → [`AdminReportsScreen`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminReportsScreen.kt#L18) (`app/…/ui/feature/admin/AdminReportsScreen.kt:18`). Các số được tính **trên máy** bằng hàm thuần trong [`app/…/ui/feature/admin/AdminReports.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminReports.kt): `totalRevenue`, `totalCommission`, `revenueByMonth`, `revenueByShop`, `revenueByCategory`, `topProducts`, `cancelRateByShop`
- **API / Backend / Database:** Dữ liệu đầu vào là toàn bộ đơn từ **`GET /admin/orders`** ([`backend/src/routes/admin/orders.js:9`](../backend/src/routes/admin/orders.js#L9)), tải trong `ApiOrderRepository.loadOrders`. Backend có sẵn `GET /admin/reports` đọc từ các view báo cáo, nhưng app hiện chưa dùng

---

## 9. Chạy với dữ liệu giả (không có backend)

Khi `api.baseUrl` để trống (và trong mọi unit test), [`AppContainer`](../app/src/main/java/com/example/e_commerceapp/app/AppContainer.kt#L50-L59) (`app/…/app/AppContainer.kt:50-59`) tạo **`Mock…Repository`** thay cho `Api…Repository`. Các repository giả dùng chung một [`MockStore`](../app/src/main/java/com/example/e_commerceapp/data/mock/MockStore.kt) (`app/…/data/mock/MockStore.kt`) chứa dữ liệu mẫu từ [`MockData`](../app/src/main/java/com/example/e_commerceapp/data/mock/MockData.kt) (`app/…/data/mock/MockData.kt`).

**Mọi luồng ở trên giữ nguyên từ tầng Screen tới ViewModel**, chỉ khác ở tầng repository:

| Thao tác | Bản API | Bản giả |
| --- | --- | --- |
| Đặt hàng | [`ApiOrderRepository.checkout`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt#L65) (`app/…/data/remote/order/ApiOrderRepository.kt:65`) → `checkout()` SQL | [`MockOrderRepository`](../app/src/main/java/com/example/e_commerceapp/data/mock/MockOrderRepository.kt) (`app/…/data/mock/MockOrderRepository.kt`) tự tách đơn, trừ kho, áp voucher trong bộ nhớ |
| Thêm vào giỏ | [`ApiCartRepository.add`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiCartRepository.kt#L47) (`app/…/data/remote/account/ApiCartRepository.kt:47`) → `PUT /cart/items` | [`MockCartRepository`](../app/src/main/java/com/example/e_commerceapp/data/mock/MockCartRepository.kt) (`app/…/data/mock/MockCartRepository.kt`) sửa danh sách trong `MockStore` |
| Kiểm tra voucher | `POST /vouchers/validate` | [`MockVoucherRepository`](../app/src/main/java/com/example/e_commerceapp/data/mock/MockVoucherRepository.kt) (`app/…/data/mock/MockVoucherRepository.kt`) kiểm tra cùng các quy tắc |

Đây là lợi ích của việc tách interface Repository: đổi nguồn dữ liệu chỉ cần sửa một chỗ trong `AppContainer`.

---

## 10. Bảng tra nhanh: nút bấm → hàm → API

Dùng bảng này để xác định nhanh hàm xử lý và API; phần use case phía trên có các liên kết trực tiếp đến dòng mã nguồn.

| Màn hình | Nút / thao tác | Hàm ViewModel | API |
| --- | --- | --- | --- |
| Đăng nhập | Đăng nhập | `AccountViewModel.login` | `POST /auth/login` |
| Đăng ký | Đăng ký | `AccountViewModel.register` | `POST /auth/register` |
| Tài khoản | Đăng xuất | `AccountViewModel.logout` | — (xóa token) |
| Hồ sơ | Lưu thay đổi | `AccountViewModel.saveProfile` | `PUT /me` |
| Đổi mật khẩu | Đổi mật khẩu | `AccountViewModel.changePassword` | `POST /auth/change-password` |
| Sổ địa chỉ | Lưu / Xóa / Đặt mặc định | `AccountViewModel.saveAddress` / `deleteAddress` / `setDefaultAddress` | `POST`/`PUT`/`DELETE /addresses…`, `POST /addresses/{id}/default` |
| Trang chủ, Danh mục | Tìm, lọc | — (lọc trên máy: `filterProducts`) | — |
| Chi tiết sản phẩm | Thêm vào giỏ hàng | `CartViewModel.add` | `GET /cart`, `PUT /cart/items/{variantId}` |
| Giỏ hàng | − / + / Xóa | `CartViewModel.changeQuantity` / `remove` | `PUT` / `DELETE /cart/items/{variantId}` |
| Giỏ hàng | Áp dụng voucher | `CartViewModel.applyVoucher` | `POST /vouchers/validate` |
| Giỏ hàng | Đặt hàng | `CartViewModel.checkout` | `POST /orders/checkout` (+ `POST /orders/{id}/pay`) |
| Chi tiết đơn | Hủy đơn hàng | `OrdersViewModel.cancel` | `POST /orders/{id}/cancel` |
| Chi tiết đơn | Đã nhận hàng | `OrdersViewModel.complete` | `POST /orders/{id}/complete` |
| Chi tiết đơn | Gửi số sao / Gửi bình luận | `OrdersViewModel.rate` / `addReview` | `POST /orders/{id}/items/{variantId}/rating` / `…/reviews` |
| Người bán | Gửi đăng ký / Lưu thông tin shop | `SellerViewModel.registerShop` / `updateShop` | `POST` / `PUT /seller/shop` |
| Người bán | Lưu sản phẩm | `SellerViewModel.saveProduct` | `POST`/`PUT /seller/products…`, `…/variants` |
| Người bán | Ẩn / Hiện lại / Ngừng bán | `SellerViewModel.setProductStatus` | `POST /seller/products/{id}/{action}` |
| Người bán | Sửa kho | `SellerViewModel.setAvailableStock` | `PUT /seller/variants/{id}` |
| Người bán | Xác nhận / Từ chối / Bàn giao / Đã giao | `SellerViewModel.confirmOrder` / `rejectOrder` / `shipOrder` / `markDelivered` | `POST /seller/orders/{id}/confirm\|reject\|ship\|deliver` |
| Người bán | Lưu voucher / bật-tắt | `SellerViewModel.saveVoucher` / `setVoucherActive` | `POST`/`PUT /seller/vouchers…` |
| Admin | Khóa / Mở khóa | `ManagementViewModel.setUserLocked` | `POST /admin/users/{id}/lock\|unlock` |
| Admin | Duyệt / Tạm ngưng / Mở lại / Đóng shop | `ManagementViewModel.setShopStatus` | `POST /admin/shops/{id}/{action}` |
| Admin | Lưu danh mục | `ManagementViewModel.saveCategory` | `POST`/`PUT /admin/categories…` |
| Admin | Lưu voucher sàn / bật-tắt | `ManagementViewModel.saveVoucher` / `setVoucherActive` | `POST`/`PUT /admin/vouchers…` |
| Admin | Lưu đơn vị vận chuyển / bật-tắt | `ManagementViewModel.saveCarrier` / `setCarrierActive` | `POST`/`PUT /admin/carriers…` |
| Báo cáo, Thống kê | Mở màn hình | — (tính trên máy: `AdminReports.kt`, `SellerStats.kt`) | dùng đơn đã tải từ `GET /admin/orders`, `GET /seller/orders` |

---

<!-- Phụ lục: giữ tiêu đề để không đổi liên kết trong tài liệu. -->

## Danh sách class/file và đường dẫn

Mọi class và file được nhắc tới trong tài liệu, kèm **đường dẫn đầy đủ tính từ gốc repo** (bấm để mở file). Trong các mục bên dưới, đường dẫn được viết gọn thành `app/…/` thay cho `app/src/main/java/com/example/e_commerceapp/`.

### Khởi động và cấu hình

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `MainActivity` | [`app/src/main/java/com/example/e_commerceapp/MainActivity.kt`](../app/src/main/java/com/example/e_commerceapp/MainActivity.kt) | Activity duy nhất: áp theme, mở `ShopApp` |
| `AppViewModel` | [`app/src/main/java/com/example/e_commerceapp/app/AppViewModel.kt`](../app/src/main/java/com/example/e_commerceapp/app/AppViewModel.kt) | Giữ `AppContainer` qua xoay màn hình; nút "Thử lại" khi mất mạng |
| `AppContainer` | [`app/src/main/java/com/example/e_commerceapp/app/AppContainer.kt`](../app/src/main/java/com/example/e_commerceapp/app/AppContainer.kt) | Chọn nguồn dữ liệu (API hoặc giả) và tạo các repository |
| `build.gradle.kts` | [`app/build.gradle.kts`](../app/build.gradle.kts) | Sinh `BuildConfig.API_BASE_URL` từ `api.baseUrl` trong `local.properties` |

### Điều hướng

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `ShopApp` | [`app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/ShopApp.kt) | NavHost chính: tạo 4 ViewModel, nối route với màn hình khách hàng |
| `AppDestination` | [`app/src/main/java/com/example/e_commerceapp/ui/navigation/AppDestination.kt`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/AppDestination.kt) | Hằng số route và 5 tab |
| `BottomNavigationBar` | [`app/src/main/java/com/example/e_commerceapp/ui/navigation/BottomNavigationBar.kt`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/BottomNavigationBar.kt) | Thanh 5 tab, số trên icon giỏ hàng |
| `SellerNavigation (SellerRoutes, ActiveShopArea)` | [`app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/SellerNavigation.kt) | Route và màn hình người bán |
| `AdminNavigation (AdminRoutes, AdminFrame)` | [`app/src/main/java/com/example/e_commerceapp/ui/navigation/AdminNavigation.kt`](../app/src/main/java/com/example/e_commerceapp/ui/navigation/AdminNavigation.kt) | Route và màn hình quản trị |

### Dùng chung cho giao diện

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `ActionViewModel, ActionState` | [`app/src/main/java/com/example/e_commerceapp/ui/common/ActionViewModel.kt`](../app/src/main/java/com/example/e_commerceapp/ui/common/ActionViewModel.kt) | Lớp cha của mọi ViewModel: `runAction`, `retry`, `clearError` |
| `ActionErrorDialog, ActionFeedback, ConnectionErrorBanner` | [`app/src/main/java/com/example/e_commerceapp/ui/common/ActionFeedback.kt`](../app/src/main/java/com/example/e_commerceapp/ui/common/ActionFeedback.kt) | Vòng tải, hộp thoại lỗi, banner mất kết nối |
| `VariantArtwork` | [`app/src/main/java/com/example/e_commerceapp/ui/components/VariantArtwork.kt`](../app/src/main/java/com/example/e_commerceapp/ui/components/VariantArtwork.kt) | Ảnh sản phẩm theo phiên bản |

### Tài khoản (UC01–UC03, UC07)

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `AuthScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/auth/AuthScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/auth/AuthScreen.kt) | Form đăng nhập / đăng ký |
| `AccountScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountScreen.kt) | Tab Tài khoản và menu |
| `ProfileScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/profile/ProfileScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/ProfileScreen.kt) | Sửa hồ sơ |
| `ChangePasswordScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/profile/ChangePasswordScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/ChangePasswordScreen.kt) | Đổi mật khẩu |
| `AddressScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/address/AddressScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/address/AddressScreen.kt) | Sổ địa chỉ |
| `AccountViewModel` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountViewModel.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/profile/AccountViewModel.kt) | Đăng nhập, đăng ký, hồ sơ, mật khẩu, địa chỉ |

### Mua sắm (UC04–UC06)

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `CatalogScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogScreen.kt) | Trang chủ / Danh mục / Tìm kiếm |
| `CatalogViewModel` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogViewModel.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogViewModel.kt) | Sản phẩm, danh mục, gian hàng |
| `CatalogFilter (filterProducts, customerVisibleProducts)` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogFilter.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/CatalogFilter.kt) | Hàm lọc sản phẩm trên máy |
| `ProductStats (buildProductStats)` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/ProductStats.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/catalog/ProductStats.kt) | Tính số sao, số đã bán từ đơn hàng |
| `ProductDetailScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/productdetail/ProductDetailScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/productdetail/ProductDetailScreen.kt) | Chi tiết sản phẩm, chọn phiên bản, thêm vào giỏ |
| `ShopScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/shop/ShopScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/shop/ShopScreen.kt) | Trang gian hàng |

### Giỏ hàng, đơn hàng (UC08–UC11)

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `CartScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartScreen.kt) | Giỏ hàng, địa chỉ, voucher, thanh toán, nút đặt hàng |
| `CartViewModel (CheckoutChoices)` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartViewModel.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CartViewModel.kt) | Thêm/sửa/xóa giỏ, áp voucher, đặt hàng |
| `CheckoutSummary (buildShopGroups)` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CheckoutSummary.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/cart/CheckoutSummary.kt) | Nhóm món theo shop, tính tiền hiển thị |
| `OrdersScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersScreen.kt) | Danh sách đơn của khách |
| `OrderDetailScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrderDetailScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrderDetailScreen.kt) | Chi tiết đơn: hủy, nhận hàng, chấm sao, bình luận |
| `OrdersViewModel (customerOrders)` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersViewModel.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/orders/OrdersViewModel.kt) | Hủy, hoàn thành, chấm sao, bình luận |
| `OrderStatus` | [`app/src/main/java/com/example/e_commerceapp/core/model/OrderStatus.kt`](../app/src/main/java/com/example/e_commerceapp/core/model/OrderStatus.kt) | 6 trạng thái đơn, `canCancel` |

### Người bán (UC12–UC16)

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `SellerScreen (RegisterShopForm, EditShopScreen)` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerScreen.kt) | Tổng quan shop, đăng ký shop, sửa thông tin shop |
| `SellerProductsScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductsScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductsScreen.kt) | Danh sách sản phẩm, ẩn/ngừng bán, sửa kho |
| `SellerProductFormScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductFormScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerProductFormScreen.kt) | Form sản phẩm và biến thể |
| `SellerOrdersScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerOrdersScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerOrdersScreen.kt) | Xác nhận, từ chối, bàn giao, đã giao |
| `SellerVouchersScreen (SellerVoucherFormScreen)` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerVouchersScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerVouchersScreen.kt) | Danh sách và form voucher của shop |
| `SellerStatsScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerStatsScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerStatsScreen.kt) | Màn hình thống kê |
| `SellerStats` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerStats.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerStats.kt) | Hàm tính doanh thu, bán chạy, sắp hết hàng |
| `SellerViewModel (findShopOf)` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/seller/SellerViewModel.kt) | Mọi thao tác của người bán |

### Quản trị viên (UC17–UC23)

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `AdminScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminScreen.kt) | Tổng quan toàn sàn và menu |
| `AdminUsersScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminUsersScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminUsersScreen.kt) | Khóa / mở khóa tài khoản |
| `AdminShopsScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminShopsScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminShopsScreen.kt) | Duyệt, tạm ngưng, mở lại, đóng shop |
| `AdminCategoriesScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminCategoriesScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminCategoriesScreen.kt) | Cây danh mục và hoa hồng |
| `AdminVouchersScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminVouchersScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminVouchersScreen.kt) | Voucher toàn sàn |
| `AdminCarriersScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminCarriersScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminCarriersScreen.kt) | Đơn vị vận chuyển |
| `AdminReportsScreen` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminReportsScreen.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminReportsScreen.kt) | Màn hình báo cáo |
| `AdminReports` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminReports.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminReports.kt) | Hàm tính doanh thu, hoa hồng, tỉ lệ hủy, top bán chạy |
| `AdminRules (shopActions, parseCommissionPercent, voucherFromForm)` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminRules.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/AdminRules.kt) | Hàm phụ cho màn hình admin |
| `ManagementViewModel` | [`app/src/main/java/com/example/e_commerceapp/ui/feature/admin/ManagementViewModel.kt`](../app/src/main/java/com/example/e_commerceapp/ui/feature/admin/ManagementViewModel.kt) | Mọi thao tác của quản trị viên |

### Repository (interface)

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `ProductRepository, CartRepository, VoucherRepository, OrderRepository, AccountRepository, ManagementRepository` | [`app/src/main/java/com/example/e_commerceapp/data/repository/`](../app/src/main/java/com/example/e_commerceapp/data/repository/) | Các interface mà ViewModel dùng |
| `OrderRepository (CheckoutOptions, SHIPPING_FEE)` | [`app/src/main/java/com/example/e_commerceapp/data/repository/OrderRepository.kt`](../app/src/main/java/com/example/e_commerceapp/data/repository/OrderRepository.kt) | Interface đơn hàng, lựa chọn khi đặt hàng, phí ship |

### Gọi backend (data/remote)

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `ApiClient` | [`app/src/main/java/com/example/e_commerceapp/data/remote/ApiClient.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/ApiClient.kt) | Retrofit + OkHttp, gắn JWT, đổi lỗi HTTP thành thông báo |
| `Session` | [`app/src/main/java/com/example/e_commerceapp/data/remote/Session.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/Session.kt) | Lưu JWT trong SharedPreferences |
| `AccountApi, CartApi` | [`app/src/main/java/com/example/e_commerceapp/data/remote/account/AccountApi.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/AccountApi.kt) | Retrofit interface: tài khoản, địa chỉ, giỏ hàng |
| `ApiAccountRepository` | [`app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiAccountRepository.kt) | Cài đặt AccountRepository |
| `ApiCartRepository` | [`app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiCartRepository.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/account/ApiCartRepository.kt) | Cài đặt CartRepository |
| `CatalogApi` | [`app/src/main/java/com/example/e_commerceapp/data/remote/catalog/CatalogApi.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/CatalogApi.kt) | Retrofit interface: danh mục, shop, sản phẩm, voucher |
| `ApiProductRepository` | [`app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiProductRepository.kt) | Cài đặt ProductRepository (cả phần người bán và admin) |
| `ApiVoucherRepository` | [`app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiVoucherRepository.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/catalog/ApiVoucherRepository.kt) | Cài đặt VoucherRepository |
| `OrderApi, ManagementApi` | [`app/src/main/java/com/example/e_commerceapp/data/remote/order/OrderApi.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/OrderApi.kt) | Retrofit interface: đơn hàng, tài khoản admin, vận chuyển |
| `ApiOrderRepository` | [`app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiOrderRepository.kt) | Cài đặt OrderRepository |
| `ApiManagementRepository` | [`app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiManagementRepository.kt`](../app/src/main/java/com/example/e_commerceapp/data/remote/order/ApiManagementRepository.kt) | Cài đặt ManagementRepository |

### Dữ liệu giả (data/mock)

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `MockStore` | [`app/src/main/java/com/example/e_commerceapp/data/mock/MockStore.kt`](../app/src/main/java/com/example/e_commerceapp/data/mock/MockStore.kt) | Kho dữ liệu trong bộ nhớ dùng chung |
| `MockData` | [`app/src/main/java/com/example/e_commerceapp/data/mock/MockData.kt`](../app/src/main/java/com/example/e_commerceapp/data/mock/MockData.kt) | Dữ liệu mẫu |
| `MockCartRepository` | [`app/src/main/java/com/example/e_commerceapp/data/mock/MockCartRepository.kt`](../app/src/main/java/com/example/e_commerceapp/data/mock/MockCartRepository.kt) | Giỏ hàng giả |
| `MockOrderRepository` | [`app/src/main/java/com/example/e_commerceapp/data/mock/MockOrderRepository.kt`](../app/src/main/java/com/example/e_commerceapp/data/mock/MockOrderRepository.kt) | Đặt hàng, hủy đơn giả |
| `MockVoucherRepository` | [`app/src/main/java/com/example/e_commerceapp/data/mock/MockVoucherRepository.kt`](../app/src/main/java/com/example/e_commerceapp/data/mock/MockVoucherRepository.kt) | Kiểm tra voucher giả |

### Backend

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `app.js` | [`backend/src/app.js`](../backend/src/app.js) | Tạo Express app, gắn các route |
| `middleware/auth.js (requireAuth, requireSeller, requireAdmin)` | [`backend/src/middleware/auth.js`](../backend/src/middleware/auth.js) | Kiểm tra JWT và phân quyền |
| `errors.js` | [`backend/src/errors.js`](../backend/src/errors.js) | Đổi lỗi PostgreSQL thành thông báo tiếng Việt |
| `routes/auth.js` | [`backend/src/routes/auth.js`](../backend/src/routes/auth.js) | `/auth/*`, `/me` |
| `routes/catalog.js` | [`backend/src/routes/catalog.js`](../backend/src/routes/catalog.js) | `/categories`, `/shops`, `/products`, `/carriers` |
| `routes/addresses.js` | [`backend/src/routes/addresses.js`](../backend/src/routes/addresses.js) | `/addresses` |
| `routes/cart.js` | [`backend/src/routes/cart.js`](../backend/src/routes/cart.js) | `/cart` |
| `routes/vouchers.js` | [`backend/src/routes/vouchers.js`](../backend/src/routes/vouchers.js) | `/vouchers`, `/vouchers/validate` |
| `routes/orders.js` | [`backend/src/routes/orders.js`](../backend/src/routes/orders.js) | `/orders/*`, `/reviews` |
| `routes/seller/shop.js` | [`backend/src/routes/seller/shop.js`](../backend/src/routes/seller/shop.js) | `/seller/shop` |
| `routes/seller/products.js` | [`backend/src/routes/seller/products.js`](../backend/src/routes/seller/products.js) | `/seller/products`, `/seller/variants` |
| `routes/seller/orders.js` | [`backend/src/routes/seller/orders.js`](../backend/src/routes/seller/orders.js) | `/seller/orders/*` |
| `routes/seller/vouchers.js` | [`backend/src/routes/seller/vouchers.js`](../backend/src/routes/seller/vouchers.js) | `/seller/vouchers` |
| `routes/admin/users.js` | [`backend/src/routes/admin/users.js`](../backend/src/routes/admin/users.js) | `/admin/users` |
| `routes/admin/shops.js` | [`backend/src/routes/admin/shops.js`](../backend/src/routes/admin/shops.js) | `/admin/shops` |
| `routes/admin/categories.js` | [`backend/src/routes/admin/categories.js`](../backend/src/routes/admin/categories.js) | `/admin/categories` |
| `routes/admin/vouchers.js` | [`backend/src/routes/admin/vouchers.js`](../backend/src/routes/admin/vouchers.js) | `/admin/vouchers` |
| `routes/admin/carriers.js` | [`backend/src/routes/admin/carriers.js`](../backend/src/routes/admin/carriers.js) | `/admin/carriers` |
| `routes/admin/orders.js` | [`backend/src/routes/admin/orders.js`](../backend/src/routes/admin/orders.js) | `/admin/orders` |

### Database

| Class / file | Đường dẫn đầy đủ | Vai trò |
| --- | --- | --- |
| `schema.sql (bảng, trigger, hàm checkout())` | [`docs/database/schema.sql`](database/schema.sql) | Toàn bộ schema và quy tắc nghiệp vụ |
