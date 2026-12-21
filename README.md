# E-commerce App — Mobile Programming

Ứng dụng Android mô phỏng sàn thương mại điện tử đa gian hàng, được xây dựng trong khuôn khổ môn **Mobile Programming**.

Ứng dụng có ba vai trò:

- **Customer:** tìm kiếm sản phẩm, quản lý giỏ hàng, đặt và theo dõi đơn hàng.
- **Seller:** quản lý gian hàng và xử lý đơn hàng.
- **Admin:** quản lý, giám sát hoạt động toàn sàn.

## Trạng thái phát triển

Dự án đang phát triển theo hướng **Frontend First**: ưu tiên giao diện, trải nghiệm người dùng và luồng điều hướng.

Phiên bản hiện tại sử dụng **Mock Data và Mock Repository**, chưa tích hợp:

- Backend hoặc API thật.
- Database.
- Xác thực và phân quyền thật.
- Thanh toán hoặc vận chuyển thật.

Dữ liệu thay đổi chỉ tồn tại trong phiên chạy và được đặt lại khi tiến trình ứng dụng kết thúc.

## Công nghệ

- Kotlin.
- Jetpack Compose.
- Material 3.
- Navigation Compose.
- ViewModel, Coroutines và StateFlow.
- Kiến trúc MVVM đơn giản.
- Repository interface với mock implementation.

## Chức năng hiện có

### Customer

- Bottom Navigation: Trang chủ, Danh mục, Giỏ hàng, Đơn hàng, Tài khoản.
- Xem danh sách và chi tiết sản phẩm.
- Tìm kiếm theo tên, lọc danh mục và lọc giá cơ bản.
- Chọn biến thể sản phẩm.
- Thêm sản phẩm vào giỏ, thay đổi số lượng và xóa sản phẩm.
- Giới hạn số lượng theo tồn kho giả lập.
- Đặt hàng demo và tách đơn theo gian hàng.
- Xem lịch sử, chi tiết đơn hàng.
- Hủy đơn hợp lệ và hoàn tồn kho giả lập.
- Đăng nhập, đăng ký demo.
- Chỉnh sửa hồ sơ và địa chỉ nhận hàng.

### Seller

- Xem sản phẩm của gian hàng demo.
- Xem và xác nhận đơn đang chờ xử lý.

### Admin

- Khóa/mở khóa tài khoản demo.
- Duyệt/hoàn tác duyệt gian hàng demo.

Việc chuyển vai trò trong màn hình Tài khoản chỉ phục vụ trình diễn.
Một số chức năng quản lý nâng cao còn là placeholder.
Ảnh sản phẩm là ảnh thật lưu trong `res/drawable-nodpi` (nguồn: [docs/IMAGE_CREDITS.md](docs/IMAGE_CREDITS.md)).

## Chạy app với backend thật

Mặc định app dùng dữ liệu giả (không cần backend). Để dùng backend trong `backend/`:

1. Dùng backend trên cloud (mục 2 bên dưới), hoặc tự chạy backend theo `backend/README.md` (cổng mặc định 3000).
2. Tạo file `local.properties` ở thư mục gốc (không commit) với dòng:
   - Backend trên cloud (không cần bật PC): `api.baseUrl=https://moc-market-api-six.vercel.app/` — backend chạy trên Vercel, database trên Supabase (vùng Singapore). Cách deploy lại: `cd backend && npx vercel deploy --prod`.
   - Điện thoại thật nối qua adb: `api.baseUrl=http://127.0.0.1:3000/` rồi chạy `adb reverse tcp:3000 tcp:3000` (không cần mở tường lửa).
   - Emulator: `api.baseUrl=http://10.0.2.2:3000/`.
3. Build lại app. Tài khoản demo: `minhanh@example.com` (khách hàng, chủ shop Mộc Studio), `admin@example.com`; mật khẩu `123456`.

Nếu báo "Không kết nối được máy chủ", xem logcat tag `ApiClient`. Nếu lỗi là `socket failed`, gỡ app rồi cài lại (lỗi quyền INTERNET khi cập nhật từ bản cũ).

## Skill thiết kế cho Claude Code (tùy chọn)

Nhóm dùng skill [android-design](https://github.com/charliesbot/android-design) (Material 3 Expressive cho Jetpack Compose). Repo gốc chưa có giấy phép nên không đưa vào repo này; mỗi người tự cài trong Claude Code:

```
/plugin marketplace add charliesbot/android-design
/plugin install android-design@charliesbot-android-design
```

Skill `android-design-explore` (xem trước bản thiết kế) cần Java 21+ và Android SDK.

## Cấu trúc source

Đường dẫn: `app/src/main/java/com/example/e_commerceapp/`

```text
├── MainActivity.kt
├── app/                  # Khởi tạo và cung cấp dependency dùng chung
├── core/
│   ├── model/            # Model của ứng dụng
│   └── util/             # Hàm tiện ích
├── data/
│   ├── repository/       # Hợp đồng lấy/cập nhật dữ liệu
│   └── mock/             # Dữ liệu và repository giả lập
└── ui/
    ├── common/           # Xử lý trạng thái thao tác dùng chung
    ├── components/       # Component tái sử dụng
    ├── navigation/       # Navigation graph và Bottom Navigation
    ├── theme/            # Màu sắc và typography
    └── feature/          # Màn hình và ViewModel theo tính năng
```

Luồng xử lý:

```text
Screen → ViewModel → Repository interface → Mock implementation
```

Xem giải thích chi tiết tại [docs/STRUCTURE.md](docs/STRUCTURE.md).
