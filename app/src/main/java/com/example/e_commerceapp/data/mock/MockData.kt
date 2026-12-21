package com.example.e_commerceapp.data.mock

import com.example.e_commerceapp.R
import com.example.e_commerceapp.core.model.*

object MockData {
    const val DEMO_EMAIL = "minhanh@example.com"
    const val DEMO_PASSWORD = "123456"

    val shops = listOf(
        Shop("shop-sound", "Sound House", ownerEmail = "sound@example.com", description = "Thiết bị âm thanh và máy ảnh."),
        Shop("shop-moc", "Mộc Studio", ownerEmail = DEMO_EMAIL, description = "Thời trang tối giản, chất liệu tự nhiên."),
        Shop("shop-urban", "Urban Store", ownerEmail = "urban@example.com", description = "Giày và phụ kiện đường phố."),
        Shop("shop-home", "Nhà Xinh", ownerEmail = "nhaxinh@example.com", description = "Đồ dùng trong nhà."),
        Shop("shop-beauty", "Pure Beauty", ownerEmail = "beauty@example.com", description = "Mỹ phẩm chăm sóc da."),
        Shop("shop-handmade", "Handmade House", ownerEmail = "handmade@example.com",
            description = "Đồ thủ công.", status = ShopStatus.PENDING)
    )

    val categories = listOf(
        Category("fashion", "Thời trang", commissionRate = 0.06),
        Category("electronics", "Điện tử", commissionRate = 0.04),
        Category("home", "Nhà cửa", commissionRate = 0.05),
        Category("beauty", "Làm đẹp", commissionRate = 0.07),
        Category("fashion-women", "Áo nữ", parentId = "fashion", commissionRate = 0.06),
        Category("fashion-shoes", "Giày dép", parentId = "fashion", commissionRate = 0.06),
        Category("electronics-audio", "Âm thanh", parentId = "electronics", commissionRate = 0.04)
    )

    fun products() = listOf(
        product("1", "Tai nghe không dây Studio", "Điện tử", "Sound House", R.drawable.product_headphones, 690000),
        product("2", "Túi tote Everyday", "Thời trang", "Mộc Studio", R.drawable.product_tote_bag, 189000),
        product("3", "Giày sneaker Urban", "Thời trang", "Urban Store", R.drawable.product_sneakers, 549000),
        product("4", "Đèn bàn Nordic", "Nhà cửa", "Nhà Xinh", R.drawable.product_desk_lamp, 329000),
        product("5", "Máy ảnh Mini Retro", "Điện tử", "Sound House", R.drawable.product_camera, 1290000),
        product("6", "Kem dưỡng Daily Care", "Làm đẹp", "Pure Beauty", R.drawable.product_cream, 259000),
        product("7", "Áo sơ mi Linen", "Thời trang", "Mộc Studio", R.drawable.product_linen_shirt, 299000),
        product("8", "Bình giữ nhiệt Travel", "Nhà cửa", "Nhà Xinh", R.drawable.product_thermos, 219000)
    )
    private fun product(id: String, name: String, category: String, shop: String, imageRes: Int, price: Long) =
        Product(id, name, category, shop, imageRes,
            "Thiết kế tinh tế, chất liệu được chọn lọc dành cho cuộc sống mỗi ngày. Sản phẩm từ gian hàng $shop. Bảo hành 12 tháng, hỗ trợ đổi trả trong 7 ngày.",
            "4.8",
            listOf(
                Variant("$id-a", "Tiêu chuẩn", price, 20, sku = "SP$id-TC"),
                Variant("$id-b", "Cao cấp", price + 100000, 8, sku = "SP$id-CC")
            ),
            categories.first { it.name == category }.id, shops.first { it.name == shop }.id)

    fun addresses() = listOf(
        Address("addr-1", "Nhà riêng", "Nguyễn Minh Anh", "0901234567", "12 Nguyễn Văn Bảo, TP. Hồ Chí Minh", isDefault = true),
        Address("addr-2", "Cơ quan", "Nguyễn Minh Anh", "0901234567", "2 Nguyễn Huệ, Quận 1, TP. Hồ Chí Minh")
    )

    fun vouchers() = listOf(
        Voucher("v-1", "MOC10", "shop-moc", DiscountType.PERCENT, 10, maxDiscount = 30000, minOrderValue = 150000,
            startDate = "2026-01-01", endDate = "2027-12-31", usageLimit = 100),
        Voucher("v-2", "SOUND50K", "shop-sound", DiscountType.FIXED, 50000, minOrderValue = 500000,
            startDate = "2026-01-01", endDate = "2027-12-31", usageLimit = 50),
        Voucher("v-3", "FREESHIP30", null, DiscountType.FIXED, 30000, minOrderValue = 300000,
            startDate = "2026-01-01", endDate = "2027-12-31", usageLimit = 500),
        Voucher("v-4", "HETHAN", null, DiscountType.FIXED, 20000,
            startDate = "2026-01-01", endDate = "2026-01-31", usageLimit = 10)
    )

    fun carriers() = listOf(
        ShippingCarrier("ghn", "Giao Hàng Nhanh"),
        ShippingCarrier("ghtk", "Giao Hàng Tiết Kiệm"),
        ShippingCarrier("vtp", "Viettel Post")
    )

    fun users() = listOf(
        UserAccount(DEMO_EMAIL, "Nguyễn Minh Anh", "0901234567"),
        UserAccount("sound@example.com", "Trần Văn Âm", "0902000001"),
        UserAccount("urban@example.com", "Lê Thị Phố", "0902000002"),
        UserAccount("nhaxinh@example.com", "Phạm Văn Nhà", "0902000003"),
        UserAccount("beauty@example.com", "Đỗ Thị Đẹp", "0902000004"),
        UserAccount("handmade@example.com", "Vũ Văn Thủ", "0902000005"),
        UserAccount("admin@example.com", "Quản trị viên", "0909000000", isAdmin = true)
    )

    fun orders() = listOf(
        Order("DH1001", "Mộc Studio", "25/11/2026", OrderStatus.COMPLETED,
            listOf(OrderItem("Túi tote Everyday", "Tiêu chuẩn", 189000, 1, "2", "2-a")),
            "Nguyễn Minh Anh - 0901234567 - 12 Nguyễn Văn Bảo, TP. Hồ Chí Minh", "shop-moc",
            customerEmail = DEMO_EMAIL, shippingFee = SHIPPING_FEE_SEED, paymentStatus = PaymentStatus.SUCCEEDED,
            shipment = Shipment("ghn", "Giao Hàng Nhanh", "GHN100100")),
        Order("DH1000", "Sound House", "18/11/2026", OrderStatus.COMPLETED,
            listOf(OrderItem("Tai nghe không dây Studio", "Tiêu chuẩn", 690000, 1, "1", "1-a", rating = 5)),
            "Nguyễn Minh Anh - 0901234567 - 2 Nguyễn Huệ, Quận 1, TP. Hồ Chí Minh", "shop-sound",
            customerEmail = DEMO_EMAIL, shippingFee = SHIPPING_FEE_SEED, discount = 50000, voucherCode = "SOUND50K",
            paymentMethod = PaymentMethod.E_WALLET, paymentStatus = PaymentStatus.SUCCEEDED,
            shipment = Shipment("ghtk", "Giao Hàng Tiết Kiệm", "GHTK55501")),
        Order("DH0999", "Urban Store", "02/11/2026", OrderStatus.CANCELLED,
            listOf(OrderItem("Giày sneaker Urban", "Tiêu chuẩn", 549000, 1, "3", "3-a")),
            "Nguyễn Minh Anh - 0901234567 - 12 Nguyễn Văn Bảo, TP. Hồ Chí Minh", "shop-urban",
            customerEmail = DEMO_EMAIL, shippingFee = SHIPPING_FEE_SEED, paymentStatus = PaymentStatus.FAILED,
            cancelReason = "Khách hàng đổi ý")
    )

    fun reviews() = listOf(
        Review("rv-1", "DH1000", "1", "1-a", "Nguyễn Minh Anh", "Âm thanh hay, pin trâu.", "20/11/2026")
    )

    private const val SHIPPING_FEE_SEED = 30_000L
}
