package com.example.e_commerceapp.remote.catalog

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.remote.Session
import com.example.e_commerceapp.data.remote.catalog.ApiProductRepository
import com.example.e_commerceapp.data.remote.catalog.ApiVoucherRepository
import com.example.e_commerceapp.data.remote.catalog.isoToDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
class ApiCatalogRepositoryTest {
    private val server = MockWebServer()
    private val routes = mutableMapOf<String, MockResponse>()
    private val requests = CopyOnWriteArrayList<RecordedRequest>()
    private lateinit var scope: CoroutineScope

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests += request
                if (request.url.encodedPath == "/products" && request.url.queryParameter("page") != "1") {
                    return json("""{"items":[],"page":2,"size":100,"total":8}""")
                }
                return routes["${request.method} ${request.url.encodedPath}"]
                    ?: json("""{"error":{"code":"NOT_FOUND","message":"Không có API"}}""", 404)
            }
        }
        server.start()
        routes["GET /categories"] = json(CatalogFixtures.CATEGORIES)
        routes["GET /shops"] = json(CatalogFixtures.SHOPS)
        routes["GET /products"] = json(CatalogFixtures.PRODUCTS_PAGE_1)
        routes["GET /vouchers"] = json(CatalogFixtures.VOUCHERS)
    }

    @After
    fun tearDown() {
        scope.cancel()
        server.close()
        Dispatchers.resetMain()
    }

    private fun json(body: String, code: Int = 200): MockResponse =
        MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()

    private fun client(token: String? = null): ApiClient {
        val session = Session(null)
        if (token != null) session.save(token)
        return ApiClient(server.url("/").toString(), session)
    }

    private fun signInAsSeller() {
        routes["GET /me"] = json(CatalogFixtures.ME_SELLER)
        routes["GET /seller/shop"] = json(CatalogFixtures.SELLER_SHOP)
        routes["GET /seller/products"] = json(CatalogFixtures.SELLER_PRODUCTS)
        routes["GET /seller/vouchers"] = json(CatalogFixtures.SELLER_VOUCHERS)
    }

    private fun bodyOf(method: String, path: String): JsonObject {
        val request = requests.last { item -> item.method == method && item.url.encodedPath == path }
        return Json.parseToJsonElement(request.body!!.utf8()).jsonObject
    }

    private fun writes(): List<String> =
        requests.filter { request -> request.method != "GET" }.map { request -> "${request.method} ${request.url.encodedPath}" }

    @Test
    fun publicProductsAreMappedWithIdsImageStatusAndStock() = runBlocking {
        val repository = ApiProductRepository(client(), scope)
        repository.refresh()

        val products = repository.products.value
        assertEquals(listOf("8", "7"), products.map { product -> product.id })
        val thermos = products.first()
        assertEquals("Bình giữ nhiệt Travel", thermos.name)
        assertEquals("4", thermos.shopId)
        assertEquals("Nhà Xinh", thermos.shop)
        assertEquals("3", thermos.categoryId)
        assertEquals("Nhà cửa", thermos.category)
        assertEquals(ProductStatus.ACTIVE, thermos.status)
        assertEquals(server.url("/images/product_thermos.jpg").toString(), thermos.imageUrl)
        assertEquals(listOf("15", "16"), thermos.variants.map { variant -> variant.id })
        val standard = thermos.variants.first()
        assertEquals("Tiêu chuẩn", standard.label)
        assertEquals("P08-TC", standard.sku)
        assertEquals(219000L, standard.price)
        assertEquals(20, standard.stock)
        assertEquals("", standard.color)
        assertEquals("", standard.size)
        assertEquals(server.url("/images/product_thermos.jpg").toString(), standard.imageUrl)
        assertEquals(server.url("/images/product_thermos_premium.jpg").toString(), thermos.variants[1].imageUrl)
        assertTrue(repository.stockUsed.value.isEmpty())

        assertTrue(requests.none { request -> request.url.encodedPath.startsWith("/seller") || request.url.encodedPath.startsWith("/admin") })
        val shops = repository.shops.value
        assertEquals(5, shops.size)
        assertTrue(shops.all { shop -> shop.status == ShopStatus.ACTIVE && shop.ownerEmail == "" })
    }

    @Test
    fun categoryTreeIsFlattenedWithParentAndCommission() = runBlocking {
        val repository = ApiProductRepository(client(), scope)
        repository.refresh()

        val categories = repository.categories.value
        assertEquals(listOf("1", "5", "6", "2", "7", "3", "4"), categories.map { category -> category.id })
        val shoes = categories.first { category -> category.id == "6" }
        assertEquals("Giày dép", shoes.name)
        assertEquals("1", shoes.parentId)
        assertEquals(0.04, shoes.commissionRate, 0.0001)
        assertNull(categories.first().parentId)
    }

    @Test
    fun sellerSeesAllOwnProductsAndOwnShopEmail() = runBlocking {
        signInAsSeller()
        routes["GET /seller/products"] = json(CatalogFixtures.SELLER_PRODUCTS.replaceFirst("\"status\":\"active\"", "\"status\":\"hidden\""))
        val repository = ApiProductRepository(client("token"), scope)
        repository.refresh()

        val tote = repository.products.value.first { product -> product.id == "2" }
        assertEquals(ProductStatus.HIDDEN, tote.status)
        assertEquals(setOf("8", "7", "2"), repository.products.value.map { product -> product.id }.toSet())
        val myShop = repository.shops.value.first { shop -> shop.id == "2" }
        assertEquals("minhanh@example.com", myShop.ownerEmail)
        assertTrue(requests.none { request -> request.url.encodedPath == "/admin/shops" })
    }

    @Test
    fun forbiddenRoleEndpointsAreIgnoredQuietly() = runBlocking {
        routes["GET /me"] = json(CatalogFixtures.ME_SELLER)
        routes["GET /seller/shop"] = json(CatalogFixtures.NO_SHOP_ERROR, 404)
        val repository = ApiProductRepository(client("token"), scope)
        repository.refresh()
        assertEquals(2, repository.products.value.size)
    }

    @Test
    fun saveNewProductSendsProductWithVariants() = runBlocking {
        signInAsSeller()
        routes["POST /seller/products"] = json(CatalogFixtures.SELLER_PRODUCTS.let { list ->
            Json.parseToJsonElement(list).jsonArray.first().toString()
        }, 201)
        val repository = ApiProductRepository(client("token"), scope)
        repository.refresh()

        val product = Product(
            id = "", name = "Khăn len", category = "", shop = "", imageRes = 0, description = "Ấm áp",
            rating = "", categoryId = "5", shopId = "2",
            variants = listOf(
                Variant(id = "", label = "Tiêu chuẩn", price = 150000, stock = 3, sku = "KHAN-TC"),
                Variant(id = "", label = "", price = 170000, stock = 5, color = "Đỏ", size = "L")
            )
        )
        repository.saveProduct(product)

        assertEquals(listOf("POST /seller/products"), writes())
        val body = bodyOf("POST", "/seller/products")
        assertEquals(5L, body["categoryId"]!!.jsonPrimitive.long)
        assertEquals("Khăn len", body["name"]!!.jsonPrimitive.content)
        val variants = body["variants"]!!.jsonArray.map { item -> item.jsonObject }
        assertEquals("Tiêu chuẩn", variants[0]["label"]!!.jsonPrimitive.content)
        assertNull(variants[0]["color"])
        assertNull(variants[0]["size"])
        assertNull(variants[0]["isActive"])
        assertEquals("KHAN-TC", variants[0]["sku"]!!.jsonPrimitive.content)
        assertEquals(3L, variants[0]["stockQuantity"]!!.jsonPrimitive.long)
        assertEquals("Mặc định", variants[1]["label"]!!.jsonPrimitive.content)
        assertEquals("Đỏ", variants[1]["color"]!!.jsonPrimitive.content)
        assertEquals("L", variants[1]["size"]!!.jsonPrimitive.content)
        assertNull(variants[1]["sku"])
    }

    @Test
    fun updateProductSyncsVariants() = runBlocking {
        signInAsSeller()
        val toteJson = Json.parseToJsonElement(CatalogFixtures.SELLER_PRODUCTS).jsonArray.first().toString()
        routes["PUT /seller/products/2"] = json(toteJson)
        routes["PUT /seller/variants/3"] = json("""{"id":3,"productId":2,"sku":"P02-TC","label":"Tiêu chuẩn","color":null,"size":null,"price":199000,"stockQuantity":7,"imageUrl":"/images/product_tote_bag.jpg"}""")
        routes["POST /seller/products/2/variants"] = json("""{"id":30,"productId":2,"sku":"P02-XL","label":"Lớn","color":null,"size":null,"price":250000,"stockQuantity":4,"imageUrl":"/images/product_tote_bag.jpg"}""", 201)
        routes["DELETE /seller/variants/4"] = MockResponse.Builder().code(204).build()
        val repository = ApiProductRepository(client("token"), scope)
        repository.refresh()

        val tote = repository.products.value.first { product -> product.id == "2" }
        assertEquals(server.url("/images/product_tote_bag.jpg").toString(), tote.imageUrl)
        val edited = tote.copy(
            variants = listOf(
                tote.variants.first { variant -> variant.id == "3" }.copy(price = 199000, stock = 7),
                Variant(id = "", label = "Lớn", price = 250000, stock = 4, sku = "P02-XL")
            )
        )
        repository.saveProduct(edited)

        assertEquals(
            listOf("PUT /seller/products/2", "PUT /seller/variants/3", "POST /seller/products/2/variants", "DELETE /seller/variants/4"),
            writes()
        )
        assertNull(bodyOf("PUT", "/seller/products/2")["imageUrl"])
        val variantBody = bodyOf("PUT", "/seller/variants/3")
        assertEquals(199000L, variantBody["price"]!!.jsonPrimitive.long)
        assertEquals(7L, variantBody["stockQuantity"]!!.jsonPrimitive.long)
        assertEquals("Tiêu chuẩn", variantBody["label"]!!.jsonPrimitive.content)
        assertEquals("P02-TC", variantBody["sku"]!!.jsonPrimitive.content)
        assertNull(variantBody["isActive"])
        assertEquals("/images/product_tote_bag.jpg", variantBody["imageUrl"]!!.jsonPrimitive.content)
        val addedBody = bodyOf("POST", "/seller/products/2/variants")
        assertEquals("Lớn", addedBody["label"]!!.jsonPrimitive.content)
        assertEquals("/images/product_tote_bag.jpg", addedBody["imageUrl"]!!.jsonPrimitive.content)
    }

    @Test
    fun keepingProductImageKeepsPremiumVariantImage() = runBlocking {
        signInAsSeller()
        val toteJson = Json.parseToJsonElement(CatalogFixtures.SELLER_PRODUCTS).jsonArray.first().toString()
        routes["PUT /seller/products/2"] = json(toteJson)
        routes["PUT /seller/variants/3"] = json("""{"id":3,"productId":2,"sku":"P02-TC","label":"Tiêu chuẩn","price":189000,"stockQuantity":19}""")
        routes["PUT /seller/variants/4"] = json("""{"id":4,"productId":2,"sku":"P02-CC","label":"Cao cấp","price":289000,"stockQuantity":8}""")
        val repository = ApiProductRepository(client("token"), scope)
        repository.refresh()

        val tote = repository.products.value.first { product -> product.id == "2" }
        repository.saveProduct(tote.copy(name = "Túi tote Everyday 2"))

        assertEquals("/images/product_tote_bag_premium.jpg", bodyOf("PUT", "/seller/variants/4")["imageUrl"]!!.jsonPrimitive.content)
        assertTrue(writes().none { write -> write.startsWith("DELETE") })
    }

    @Test
    fun changingProductImageUpdatesEveryVariantImage() = runBlocking {
        signInAsSeller()
        val toteJson = Json.parseToJsonElement(CatalogFixtures.SELLER_PRODUCTS).jsonArray.first().toString()
        routes["PUT /seller/products/2"] = json(toteJson)
        routes["PUT /seller/variants/3"] = json("""{"id":3,"productId":2,"sku":"P02-TC","label":"Tiêu chuẩn","price":189000,"stockQuantity":19}""")
        routes["PUT /seller/variants/4"] = json("""{"id":4,"productId":2,"sku":"P02-CC","label":"Cao cấp","price":289000,"stockQuantity":8}""")
        val repository = ApiProductRepository(client("token"), scope)
        repository.refresh()

        val tote = repository.products.value.first { product -> product.id == "2" }
        repository.saveProduct(tote.copy(imageUrl = "https://cdn.example.com/tote.jpg"))

        assertEquals("https://cdn.example.com/tote.jpg", bodyOf("PUT", "/seller/products/2")["imageUrl"]!!.jsonPrimitive.content)
        assertEquals("https://cdn.example.com/tote.jpg", bodyOf("PUT", "/seller/variants/4")["imageUrl"]!!.jsonPrimitive.content)
    }

    @Test
    fun deletingVariantInUseShowsServerError() = runBlocking {
        signInAsSeller()
        val toteJson = Json.parseToJsonElement(CatalogFixtures.SELLER_PRODUCTS).jsonArray.first().toString()
        routes["PUT /seller/products/2"] = json(toteJson)
        routes["PUT /seller/variants/3"] = json("""{"id":3,"productId":2,"sku":"P02-TC","label":"Tiêu chuẩn","price":189000,"stockQuantity":19}""")
        routes["DELETE /seller/variants/4"] = json("""{"error":{"code":"BUSINESS_RULE","message":"Biến thể đã có trong đơn hàng"}}""", 400)
        val repository = ApiProductRepository(client("token"), scope)
        repository.refresh()

        val tote = repository.products.value.first { product -> product.id == "2" }
        val error = runCatching { repository.saveProduct(tote.copy(variants = tote.variants.take(1))) }.exceptionOrNull()
        assertEquals("Biến thể đã có trong đơn hàng", error?.message)
        assertTrue(writes().none { write -> write == "PUT /seller/variants/4" })
    }

    @Test
    fun registerAndUpdateShopSendOnlyName() = runBlocking {
        signInAsSeller()
        routes["PUT /seller/shop"] = json(CatalogFixtures.SELLER_SHOP)
        routes["POST /seller/shop"] = json(CatalogFixtures.SELLER_SHOP, 201)
        val repository = ApiProductRepository(client("token"), scope)
        repository.refresh()

        repository.updateShop(Shop(id = "2", name = " Mộc Studio Mới "))
        repository.registerShop("minhanh@example.com", "Shop thứ hai")

        assertEquals(setOf("name"), bodyOf("PUT", "/seller/shop").keys)
        assertEquals("Mộc Studio Mới", bodyOf("PUT", "/seller/shop")["name"]!!.jsonPrimitive.content)
        assertEquals(setOf("name"), bodyOf("POST", "/seller/shop").keys)
    }

    @Test
    fun sellerActionErrorShowsServerMessage() = runBlocking {
        signInAsSeller()
        routes["POST /seller/products/2/hide"] =
            json("""{"error":{"code":"NOT_FOUND","message":"Không tìm thấy sản phẩm trong gian hàng của bạn"}}""", 404)
        val repository = ApiProductRepository(client("token"), scope)
        repository.refresh()
        val error = runCatching { repository.setProductStatus("2", ProductStatus.HIDDEN) }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertEquals("Không tìm thấy sản phẩm trong gian hàng của bạn", error!!.message)
    }

    @Test
    fun adminReopensClosedShop() = runBlocking {
        routes["GET /me"] = json("""{"id":7,"email":"admin@example.com","role":"admin","isSeller":false,"shop":null}""")
        routes["GET /admin/shops"] = json(CatalogFixtures.ADMIN_SHOPS.replaceFirst("\"status\":\"active\"", "\"status\":\"closed\""))
        routes["POST /admin/shops/1/reopen"] = json("""{"id":1,"name":"Sound House","status":"active"}""")
        val repository = ApiProductRepository(client("token"), scope)
        repository.refresh()

        val soundHouse = repository.shops.value.first { shop -> shop.id == "1" }
        assertEquals(ShopStatus.CLOSED, soundHouse.status)
        assertEquals("sound@example.com", soundHouse.ownerEmail)
        repository.setShopStatus("1", ShopStatus.ACTIVE)
        assertEquals(listOf("POST /admin/shops/1/reopen"), writes())
    }

    @Test
    fun voucherValidateReturnsVoucher() = runBlocking {
        routes["POST /vouchers/validate"] = json(CatalogFixtures.VALIDATE_OK)
        val repository = ApiVoucherRepository(client("token"), scope)

        val voucher = repository.validate("moc10", "2", 300000)
        assertEquals("1", voucher.id)
        assertEquals("MOC10", voucher.code)
        assertEquals("2", voucher.shopId)
        assertEquals(10000L, voucher.value)
        assertEquals(150000L, voucher.minOrderValue)
        assertEquals(10000L, voucher.discountFor(300000))
        assertEquals(5000L, voucher.discountFor(5000))
        assertEquals("2026-12-12", voucher.startDate)
        assertEquals("2027-12-13", voucher.endDate)
        val body = bodyOf("POST", "/vouchers/validate")
        assertEquals(2L, body["shopId"]!!.jsonPrimitive.long)
        assertEquals(300000L, body["subtotal"]!!.jsonPrimitive.long)
    }

    @Test
    fun voucherValidateErrorUsesServerMessage() = runBlocking {
        routes["POST /vouchers/validate"] = json(CatalogFixtures.VALIDATE_ERROR, 400)
        val repository = ApiVoucherRepository(client("token"), scope)

        val error = runCatching { repository.validate("MOC10", "2", 1000) }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
        assertEquals("Đơn chưa đạt giá trị tối thiểu 150000 để dùng voucher MOC10", error!!.message)
    }

    @Test
    fun sellerVouchersAreMergedAndSavedWithDates() = runBlocking {
        signInAsSeller()
        routes["PUT /seller/vouchers/1"] = json(Json.parseToJsonElement(CatalogFixtures.SELLER_VOUCHERS).jsonArray.first().toString())
        val repository = ApiVoucherRepository(client("token"), scope)
        repository.refresh()

        assertEquals(setOf("MOCMARKET20K", "MOC10"), repository.vouchers.value.map { voucher -> voucher.code }.toSet())
        val moc10 = repository.vouchers.value.first { voucher -> voucher.code == "MOC10" }
        repository.saveVoucher(moc10.copy(endDate = "2027-01-31", usageLimit = 200))

        assertEquals(listOf("PUT /seller/vouchers/1"), writes())
        val body = bodyOf("PUT", "/seller/vouchers/1")
        assertEquals(
            setOf("code", "discountValue", "minOrderValue", "startAt", "endAt", "usageLimit"),
            body.keys
        )
        assertEquals(10000L, body["discountValue"]!!.jsonPrimitive.long)
        assertEquals("2027-01-31T23:59:59+07:00", body["endAt"]!!.jsonPrimitive.content)
        assertEquals("${moc10.startDate}T00:00:00+07:00", body["startAt"]!!.jsonPrimitive.content)
        assertEquals(200L, body["usageLimit"]!!.jsonPrimitive.long)
    }

    @Test
    fun isoDatesUseVietnamTime() {
        assertEquals("2026-12-14", isoToDate("2026-12-13T18:00:00.000Z"))
    }
}
