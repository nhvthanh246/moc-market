package com.example.e_commerceapp.data.mock

import com.example.e_commerceapp.R
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.flow.asStateFlow

class MockProductRepository(private val store: MockStore) : ProductRepository {
    override val products = store.products.asStateFlow()
    override val stockUsed = store.stockUsed.asStateFlow()
    override val categories = store.categories.asStateFlow()
    override val shops = store.shops.asStateFlow()

    override suspend fun refresh() {
    }

    override suspend fun saveProduct(product: Product) {
        check(product.name.isNotBlank()) { "Vui lòng nhập tên sản phẩm." }
        check(product.variants.isNotEmpty()) { "Sản phẩm phải có ít nhất một biến thể." }
        check(product.variants.all { variant -> variant.price > 0 }) { "Giá bán phải lớn hơn 0." }
        check(product.variants.all { variant -> variant.stock >= 0 }) { "Tồn kho không được âm." }
        val category = store.categories.value.find { item -> item.id == product.categoryId }
        checkNotNull(category) { "Vui lòng chọn danh mục." }
        val shop = store.shops.value.find { item -> item.id == product.shopId }
        checkNotNull(shop) { "Không tìm thấy gian hàng." }

        val productId = product.id.ifBlank { store.newId("p") }
        val variants = product.variants.map { variant ->
            val variantId = variant.id.ifBlank { store.newId("$productId-v") }
            variant.copy(id = variantId, sku = variant.sku.ifBlank { variantId.uppercase() })
        }
        val skus = variants.map { variant -> variant.sku.uppercase() }
        check(skus.distinct().size == skus.size) { "SKU bị trùng trong sản phẩm." }
        val otherSkus = store.products.value.filter { item -> item.id != productId }
            .flatMap { item -> item.variants }.map { variant -> variant.sku.uppercase() }
        check(skus.none { sku -> sku in otherSkus }) { "SKU đã được dùng ở sản phẩm khác." }

        val saved = product.copy(
            id = productId,
            variants = variants,
            category = category.name,
            shop = shop.name,
            imageRes = if (product.imageRes == 0) R.drawable.app_logo else product.imageRes
        )
        store.products.value = if (store.products.value.any { item -> item.id == productId }) {
            store.products.value.map { item -> if (item.id == productId) saved else item }
        } else {
            store.products.value + saved
        }
    }

    override suspend fun setProductStatus(productId: String, status: ProductStatus) {
        store.products.value = store.products.value.map { item ->
            if (item.id == productId) item.copy(status = status) else item
        }
    }

    override suspend fun setAvailableStock(variantId: String, available: Int) {
        check(available >= 0) { "Tồn kho không được âm." }
        val used = store.stockUsed.value[variantId] ?: 0
        store.products.value = store.products.value.map { product ->
            product.copy(variants = product.variants.map { variant ->
                if (variant.id == variantId) variant.copy(stock = available + used) else variant
            })
        }
    }

    override suspend fun registerShop(ownerEmail: String, name: String, description: String) {
        check(name.isNotBlank()) { "Vui lòng nhập tên gian hàng." }
        check(store.shops.value.none { shop -> shop.ownerEmail.equals(ownerEmail, ignoreCase = true) }) {
            "Mỗi tài khoản chỉ được mở một gian hàng."
        }
        check(store.shops.value.none { shop -> shop.name.equals(name.trim(), ignoreCase = true) }) {
            "Tên gian hàng đã tồn tại."
        }
        store.shops.value = store.shops.value +
            Shop(store.newId("shop"), name.trim(), ownerEmail, description.trim(), ShopStatus.PENDING)
    }

    override suspend fun updateShop(shop: Shop) {
        check(shop.name.isNotBlank()) { "Vui lòng nhập tên gian hàng." }
        check(store.shops.value.none { item -> item.name.equals(shop.name.trim(), ignoreCase = true) && item.id != shop.id }) {
            "Tên gian hàng đã tồn tại."
        }
        val old = store.shops.value.find { item -> item.id == shop.id } ?: return
        val updated = old.copy(name = shop.name.trim(), description = shop.description.trim())
        store.shops.value = store.shops.value.map { item -> if (item.id == shop.id) updated else item }
        store.products.value = store.products.value.map { product ->
            if (product.shopId == shop.id) product.copy(shop = updated.name) else product
        }
    }

    override suspend fun setShopStatus(shopId: String, status: ShopStatus) {
        store.shops.value = store.shops.value.map { shop -> if (shop.id == shopId) shop.copy(status = status) else shop }
    }

    override suspend fun saveCategory(category: Category) {
        check(category.name.isNotBlank()) { "Vui lòng nhập tên danh mục." }
        check(category.commissionRate in 0.0..1.0) { "Tỉ lệ hoa hồng phải từ 0 đến 100%." }
        val categoryId = category.id.ifBlank { store.newId("cat") }
        var parentId = category.parentId
        while (parentId != null) {
            check(parentId != categoryId) { "Danh mục cha không hợp lệ (tạo vòng lặp)." }
            parentId = store.categories.value.find { item -> item.id == parentId }?.parentId
        }
        check(store.categories.value.none { item ->
            item.id != categoryId && item.parentId == category.parentId && item.name.equals(category.name.trim(), ignoreCase = true)
        }) { "Danh mục cùng cấp đã có tên này." }

        val saved = category.copy(id = categoryId, name = category.name.trim())
        store.categories.value = if (store.categories.value.any { item -> item.id == categoryId }) {
            store.categories.value.map { item -> if (item.id == categoryId) saved else item }
        } else {
            store.categories.value + saved
        }
        store.products.value = store.products.value.map { product ->
            if (product.categoryId == categoryId) product.copy(category = saved.name) else product
        }
    }
}
