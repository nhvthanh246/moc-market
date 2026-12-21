package com.example.e_commerceapp.data.remote.catalog

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.CancellationException

class ApiProductRepository(private val client: ApiClient, scope: CoroutineScope) : ProductRepository {
    private val api = client.create<CatalogApi>()

    private val productState = MutableStateFlow<List<Product>>(emptyList())
    private val categoryState = MutableStateFlow<List<Category>>(emptyList())
    private val shopState = MutableStateFlow<List<Shop>>(emptyList())
    private val stockUsedState = MutableStateFlow<Map<String, Int>>(emptyMap())

    private var sellerProducts: Map<String, ProductDto> = emptyMap()

    override val products: StateFlow<List<Product>> = productState.asStateFlow()
    override val stockUsed: StateFlow<Map<String, Int>> = stockUsedState.asStateFlow()
    override val categories: StateFlow<List<Category>> = categoryState.asStateFlow()
    override val shops: StateFlow<List<Shop>> = shopState.asStateFlow()

    init {
        scope.launch {
            client.session.token.collectLatest {
                try {
                    refresh()
                } catch (exception: CancellationException) {
                    throw exception
                } catch (ignored: Exception) {
                }
            }
        }
    }

    override suspend fun refresh() {
        val categoryList = client.call { flattenCategories(api.categories()) }
        val publicShops = client.call { api.shops() }
        val publicProducts = loadPublicProducts()

        val me = if (client.session.token.value != null) quietly { api.me() } else null
        val ownShop = if (me?.shop != null) quietly { api.sellerShop() } else null
        val ownProducts = if (ownShop != null) quietly { api.sellerProducts() } ?: emptyList() else emptyList()
        val adminShops = if (me?.role == "admin") quietly { api.adminShops() } ?: emptyList() else emptyList()

        val shopById = LinkedHashMap<Long, ShopDto>()
        (publicShops + adminShops + listOfNotNull(ownShop)).forEach { shop -> shopById[shop.id] = shop }
        val productById = LinkedHashMap<Long, ProductDto>()
        (publicProducts + ownProducts).forEach { product -> productById[product.id] = product }

        sellerProducts = ownProducts.associateBy { product -> product.id.toString() }
        categoryState.value = categoryList
        shopState.value = shopById.values.map { shop -> shop.toShop() }
        productState.value = productById.values.map { product -> product.toProduct(client::absoluteUrl) }
    }

    private suspend fun loadPublicProducts(): List<ProductDto> {
        val result = mutableListOf<ProductDto>()
        var page = 1
        while (true) {
            val pageDto = client.call { api.products(page, PAGE_SIZE) }
            result += pageDto.items
            if (pageDto.items.isEmpty() || result.size >= pageDto.total) break
            page++
        }
        return result
    }

    private suspend fun <T> quietly(block: suspend () -> T): T? = try {
        client.call { block() }
    } catch (exception: CancellationException) {
        throw exception
    } catch (ignored: IllegalStateException) {
        null
    }

    override suspend fun saveProduct(product: Product) {
        check(product.name.isNotBlank()) { "Vui lòng nhập tên sản phẩm." }
        check(product.variants.isNotEmpty()) { "Sản phẩm phải có ít nhất một biến thể." }
        check(product.variants.all { variant -> variant.price > 0 }) { "Giá bán phải lớn hơn 0." }
        check(product.variants.all { variant -> variant.stock >= 0 }) { "Tồn kho không được âm." }
        check(product.categoryId.isNotBlank()) { "Vui lòng chọn danh mục." }
        val categoryId = idToLong(product.categoryId, "danh mục")
        val description = product.description.trim().ifBlank { null }
        val image = relativeImageUrl(product.imageUrl)

        if (product.id.isBlank()) {
            val variants = product.variants.mapIndexed { index, variant -> variant.toBody(skuOf(variant, index)) }
            client.call { api.createProduct(NewProductBody(categoryId, product.name.trim(), description, image, variants)) }
        } else {
            val productId = idToLong(product.id, "sản phẩm")
            client.call { api.updateProduct(productId, ProductInfoBody(categoryId, product.name.trim(), description, image)) }
            syncVariants(productId, product.variants)
        }
        refresh()
    }

    private suspend fun syncVariants(productId: Long, variants: List<Variant>) {
        val old = sellerProducts[productId.toString()]?.variants.orEmpty().filter { variant -> variant.isActive }
        variants.forEachIndexed { index, variant ->
            val body = variant.toBody(skuOf(variant, index))
            if (variant.id.isBlank()) {
                client.call { api.addVariant(productId, body) }
            } else {
                client.call { api.updateVariant(idToLong(variant.id, "biến thể"), body) }
            }
        }
        val keptIds = variants.map { variant -> variant.id }.toSet()
        for (removed in old.filter { variant -> variant.id.toString() !in keptIds }) {
            try {
                client.call { api.deleteVariant(removed.id) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (inUse: IllegalStateException) {
                val body = VariantBody(removed.sku, removed.color, removed.size, removed.price, removed.stockQuantity, false)
                client.call { api.updateVariant(removed.id, body) }
            }
        }
    }

    private fun skuOf(variant: Variant, index: Int): String =
        variant.sku.trim().ifBlank { "SP${System.currentTimeMillis()}-${index + 1}" }

    private fun relativeImageUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return if (url.startsWith(client.baseUrl)) "/" + url.removePrefix(client.baseUrl) else url
    }

    override suspend fun setProductStatus(productId: String, status: ProductStatus) {
        client.call { api.changeProductStatus(idToLong(productId, "sản phẩm"), productStatusAction(status)) }
        refresh()
    }

    override suspend fun setAvailableStock(variantId: String, available: Int) {
        check(available >= 0) { "Tồn kho không được âm." }
        val variant = sellerProducts.values.flatMap { product -> product.variants }
            .find { item -> item.id.toString() == variantId }
        checkNotNull(variant) { "Không tìm thấy biến thể trong gian hàng của bạn." }
        val body = VariantBody(variant.sku, variant.color, variant.size, variant.price, available, variant.isActive)
        client.call { api.updateVariant(variant.id, body) }
        refresh()
    }

    override suspend fun registerShop(ownerEmail: String, name: String, description: String) {
        check(name.isNotBlank()) { "Vui lòng nhập tên gian hàng." }
        client.call { api.registerShop(ShopBody(name.trim(), description.trim().ifBlank { null })) }
        refresh()
    }

    override suspend fun updateShop(shop: Shop) {
        check(shop.name.isNotBlank()) { "Vui lòng nhập tên gian hàng." }
        client.call { api.updateShop(ShopBody(shop.name.trim(), shop.description.trim().ifBlank { null })) }
        refresh()
    }

    override suspend fun setShopStatus(shopId: String, status: ShopStatus) {
        val current = shopState.value.find { shop -> shop.id == shopId }?.status
        val action = when (status) {
            ShopStatus.ACTIVE -> if (current == ShopStatus.PENDING) "approve" else "reopen"
            ShopStatus.SUSPENDED -> "suspend"
            ShopStatus.CLOSED -> "close"
            ShopStatus.PENDING -> throw IllegalStateException("Không thể chuyển gian hàng về trạng thái chờ duyệt.")
        }
        client.call { api.changeShopStatus(idToLong(shopId, "gian hàng"), action) }
        refresh()
    }

    override suspend fun saveCategory(category: Category) {
        check(category.name.isNotBlank()) { "Vui lòng nhập tên danh mục." }
        check(category.commissionRate in 0.0..1.0) { "Tỉ lệ hoa hồng phải từ 0 đến 100%." }
        val parentId = category.parentId?.takeIf { id -> id.isNotBlank() }?.let { id -> idToLong(id, "danh mục cha") }
        val body = CategoryBody(category.name.trim(), parentId, category.commissionRate)
        if (category.id.isBlank()) {
            client.call { api.createCategory(body) }
        } else {
            client.call { api.updateCategory(idToLong(category.id, "danh mục"), body) }
        }
        refresh()
    }

    private companion object {
        const val PAGE_SIZE = 100
    }
}
