package com.example.e_commerceapp.remote.order

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.remote.Session
import com.example.e_commerceapp.data.remote.order.ApiManagementRepository
import com.example.e_commerceapp.data.remote.order.ApiOrderRepository
import com.example.e_commerceapp.data.remote.order.OrderDto
import com.example.e_commerceapp.data.remote.order.orderDate
import com.example.e_commerceapp.data.remote.order.toOrder
import com.example.e_commerceapp.data.repository.CheckoutOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Headers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.Collections
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class ApiOrderRepositoryTest {
    private val server = MockWebServer()
    private val requests: MutableList<RecordedRequest> = Collections.synchronizedList(mutableListOf())
    private val routes = mutableMapOf<String, MockResponse>()
    private val idleScope = CoroutineScope(StandardTestDispatcher())
    private lateinit var session: Session
    private lateinit var client: ApiClient

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests.add(request)
                val key = request.method + " " + request.url.encodedPath
                return routes[key] ?: json(404, """{"error":{"code":"NOT_FOUND","message":"Không có API $key"}}""")
            }
        }
        server.start()
        session = Session(null)
        session.save("token-lan")
        client = ApiClient(server.url("/").toString(), session)
    }

    @After
    fun tearDown() {
        server.close()
        Dispatchers.resetMain()
    }

    private fun json(code: Int, body: String) =
        MockResponse(code, Headers.headersOf("Content-Type", "application/json"), body)

    private fun route(key: String, body: String, code: Int = 200) {
        routes[key] = json(code, body)
    }

    private fun forbidden(key: String) =
        route(key, """{"error":{"code":"FORBIDDEN","message":"Bạn chưa có gian hàng"}}""", 403)

    private fun customerRoutes() {
        route("GET /orders", "[$SHIPPED_ORDER]")
        forbidden("GET /seller/orders")
        forbidden("GET /admin/orders")
        route("GET /reviews", REVIEWS)
    }

    @Test
    fun mapsOrderJson() {
        val order = client.json.decodeFromString<OrderDto>(SHIPPED_ORDER)
            .toOrder(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        assertEquals("DH3", order.id)
        assertEquals("Sound House", order.shop)
        assertEquals("1", order.shopId)
        assertEquals("13/12/2026", order.date)
        assertEquals(OrderStatus.SHIPPING, order.status)
        assertEquals("lan@example.com", order.customerEmail)
        assertEquals("45 Lê Lợi, Quận Hải Châu, Đà Nẵng", order.address)
        assertEquals(30000L, order.shippingFee)
        assertEquals(20000L, order.discount)
        assertEquals("MOCMARKET20K", order.voucherCode)
        assertEquals(700000L, order.total)
        assertEquals(PaymentMethod.E_WALLET, order.paymentMethod)
        assertEquals(PaymentStatus.SUCCEEDED, order.paymentStatus)
        assertEquals(Shipment("1", "GHN", "GHN123"), order.shipment)
        val item = order.items.single()
        assertEquals("Tai nghe không dây Studio", item.name)
        assertEquals("Tiêu chuẩn", item.variant)
        assertEquals("1", item.productId)
        assertEquals("1", item.variantId)
        assertEquals(690000L, item.unitPrice)
        assertNull(item.rating)
        assertEquals("/images/product_headphones.jpg", item.imageUrl)
        assertEquals(0.03, item.commissionRate!!, 0.0001)
    }

    @Test
    fun mapsFailedStatusAndAbsoluteItemImage() {
        val order = client.json.decodeFromString<OrderDto>(SHIPPED_ORDER.replace("\"status\":\"shipping\"", "\"status\":\"failed\""))
            .toOrder(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"), client::absoluteUrl)
        assertEquals(OrderStatus.FAILED, order.status)
        assertEquals("Giao thất bại", order.status.label)
        assertEquals(server.url("/images/product_headphones.jpg").toString(), order.items.single().imageUrl)
    }

    @Test
    fun sellerMarksShippingOrderAsFailed() = runBlocking {
        customerRoutes()
        route("POST /seller/orders/3/fail", SHIPPED_ORDER.replace("\"status\":\"shipping\"", "\"status\":\"failed\""))
        ApiOrderRepository(client, idleScope).markFailed("DH3")
        assertTrue(requests.any { request -> request.method == "POST" && request.url.encodedPath == "/seller/orders/3/fail" })
    }

    @Test
    fun dateUsesLocalTimeZone() {
        assertEquals("13/12/2026", orderDate("2026-12-12T20:00:00.000Z", TimeZone.getTimeZone("Asia/Ho_Chi_Minh")))
        assertEquals("12/12/2026", orderDate("2026-12-12T20:00:00.000Z", TimeZone.getTimeZone("UTC")))
        assertEquals("", orderDate("sai"))
    }

    @Test
    fun refreshMergesOwnShopAndAdminOrdersWithoutDuplicates() = runBlocking {
        route("GET /orders", "[$SHIPPED_ORDER]")
        route("GET /seller/orders", "[$SHIPPED_ORDER]")
        route("GET /admin/orders", "[$SHIPPED_ORDER,$COMPLETED_ORDER]")
        route("GET /reviews", REVIEWS)
        val repository = ApiOrderRepository(client, idleScope)
        repository.refresh()

        assertEquals(listOf("DH3", "DH1"), repository.orders.value.map { order -> order.id })
        val completed = repository.orders.value[1]
        assertEquals("minhanh@example.com", completed.customerEmail)
        assertEquals(OrderStatus.COMPLETED, completed.status)
        assertEquals(5, completed.items.single().rating)
        assertEquals(PaymentMethod.COD, completed.paymentMethod)
        assertEquals(listOf("2", "1"), repository.reviews.value.map { review -> review.id })
        val review = repository.reviews.value[1]
        assertEquals("DH1", review.orderId)
        assertEquals("1", review.productId)
        assertEquals("1", review.variantId)
        assertEquals("Nguyễn Minh Anh", review.authorName)
        val ordersRequest = requests.first { request -> request.url.encodedPath == "/orders" }
        assertEquals("100", ordersRequest.url.queryParameter("size"))
        val byProduct = requests.first { request -> request.url.queryParameter("productIds") != null }
        assertEquals("1", byProduct.url.queryParameter("productIds"))
    }

    @Test
    fun customerIgnoresForbiddenSellerAndAdminEndpoints() = runBlocking {
        customerRoutes()
        val repository = ApiOrderRepository(client, idleScope)
        repository.refresh()
        assertEquals(listOf("DH3"), repository.orders.value.map { order -> order.id })
        assertEquals("token-lan", session.token.value)
    }

    @Test
    fun loadsAutomaticallyWhenTokenChanges() = runBlocking {
        customerRoutes()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        session.clear()
        val repository = ApiOrderRepository(client, scope)
        session.save("token-lan")
        withTimeout(5_000) {
            while (repository.orders.value.isEmpty()) delay(20)
        }
        assertEquals("DH3", repository.orders.value.single().id)
        session.clear()
        withTimeout(5_000) {
            while (repository.orders.value.isNotEmpty()) delay(20)
        }
        scope.cancel()
    }

    @Test
    fun checkoutSendsShopMapsAndPaysOnlineOrders() = runBlocking {
        customerRoutes()
        route("POST /orders/checkout", """{"orders":[$PENDING_ORDER]}""", 201)
        route("POST /orders/3/pay", SHIPPED_ORDER)
        val repository = ApiOrderRepository(client, idleScope)

        repository.checkout(
            CheckoutOptions(
                addressId = null,
                voucherCodes = mapOf("1" to " MOCMARKET20K ", "2" to ""),
                paymentMethods = mapOf("1" to PaymentMethod.E_WALLET)
            )
        )

        val checkout = requests.first { request -> request.url.encodedPath == "/orders/checkout" }
        val body = Json.parseToJsonElement(checkout.body!!.utf8()).jsonObject
        assertNull(body["addressId"])
        assertTrue(requests.none { request -> request.url.encodedPath == "/addresses" })
        assertEquals("""{"1":"MOCMARKET20K"}""", body["voucherCodes"].toString())
        assertEquals("""{"1":"e_wallet"}""", body["paymentMethods"].toString())
        assertEquals("Bearer token-lan", checkout.headers["Authorization"])
        assertTrue(requests.any { request -> request.method == "POST" && request.url.encodedPath == "/orders/3/pay" })
        assertEquals("DH3", repository.orders.value.single().id)
    }

    @Test
    fun codOrderIsNotPaid() = runBlocking {
        customerRoutes()
        route("POST /orders/checkout", """{"orders":[${PENDING_ORDER.replace("e_wallet", "cod")}]}""", 201)
        ApiOrderRepository(client, idleScope).checkout(CheckoutOptions(addressId = "45 Lê Lợi, Quận Hải Châu, Đà Nẵng"))
        assertTrue(requests.none { request -> request.url.encodedPath.endsWith("/pay") })
        val checkout = requests.first { request -> request.url.encodedPath == "/orders/checkout" }
        val body = Json.parseToJsonElement(checkout.body!!.utf8()).jsonObject
        assertEquals("45 Lê Lợi, Quận Hải Châu, Đà Nẵng", body["addressId"]!!.jsonPrimitive.content)
        assertTrue(body["addressId"]!!.jsonPrimitive.isString)
    }

    @Test
    fun actionErrorShowsBackendMessage() = runBlocking {
        customerRoutes()
        route(
            "POST /orders/3/cancel",
            """{"error":{"code":"BUSINESS_RULE","message":"Không thể chuyển đơn 3 từ \"Đang giao\" sang \"Đã hủy\""}}""",
            400
        )
        val repository = ApiOrderRepository(client, idleScope)
        try {
            repository.cancel("DH3", "Đổi ý")
            fail("Phải báo lỗi")
        } catch (exception: IllegalStateException) {
            assertEquals("Không thể chuyển đơn 3 từ \"Đang giao\" sang \"Đã hủy\"", exception.message)
        }
        val cancel = requests.first { request -> request.url.encodedPath == "/orders/3/cancel" }
        assertEquals("""{"reason":"Đổi ý"}""", cancel.body!!.utf8())
    }

    @Test
    fun sellerShipSendsCarrierAndTrackingCode() = runBlocking {
        customerRoutes()
        route("POST /seller/orders/3/ship", SHIPPED_ORDER)
        ApiOrderRepository(client, idleScope).ship("DH3", "1", " GHN123 ")
        val ship = requests.first { request -> request.url.encodedPath == "/seller/orders/3/ship" }
        assertEquals("""{"carrierId":1,"trackingCode":"GHN123"}""", ship.body!!.utf8())
    }

    @Test
    fun networkErrorHasVietnameseMessage() = runBlocking {
        val repository = ApiOrderRepository(client, idleScope)
        server.close()
        try {
            repository.confirm("DH3")
            fail("Phải báo lỗi")
        } catch (exception: IllegalStateException) {
            assertTrue(exception.message!!.startsWith("Không kết nối được máy chủ"))
        }
    }

    @Test
    fun managementMapsUsersAndCarriersAndLocksByEmail() = runBlocking {
        route("GET /admin/users", USERS)
        route("GET /admin/carriers", """[{"id":1,"name":"GHN"},{"id":4,"name":"J&T"}]""")
        route("POST /admin/users/6/lock", """{"id":6,"email":"lan@example.com","status":"locked"}""")
        val repository = ApiManagementRepository(client, idleScope)
        repository.refresh()

        val users = repository.users.value
        assertEquals(listOf("minhanh@example.com", "lan@example.com", "admin@example.com"), users.map { user -> user.email })
        assertEquals(UserAccount("admin@example.com", "Quản trị viên", "0909000000", isAdmin = true), users[2])
        assertTrue(users[1].locked.not())
        assertEquals(
            listOf(ShippingCarrier("1", "GHN"), ShippingCarrier("4", "J&T")),
            repository.carriers.value
        )

        repository.setUserLocked("LAN@example.com", true)
        assertTrue(requests.any { request -> request.method == "POST" && request.url.encodedPath == "/admin/users/6/lock" })
        try {
            repository.setUserLocked("khongco@example.com", true)
            fail("Phải báo lỗi")
        } catch (exception: IllegalStateException) {
            assertEquals("Không tìm thấy tài khoản.", exception.message)
        }
    }

    @Test
    fun nonAdminGetsPublicCarriers() = runBlocking {
        forbidden("GET /admin/users")
        route("GET /carriers", """[{"id":1,"name":"GHN"},{"id":2,"name":"GHTK"}]""")
        val repository = ApiManagementRepository(client, idleScope)
        repository.refresh()
        assertTrue(repository.users.value.isEmpty())
        assertEquals(listOf("GHN", "GHTK"), repository.carriers.value.map { carrier -> carrier.name })
        assertTrue(requests.none { request -> request.url.encodedPath == "/admin/carriers" })
    }

    @Test
    fun saveCarrierCreatesOrUpdates() = runBlocking {
        route("GET /admin/users", USERS)
        route("GET /admin/carriers", """[{"id":1,"name":"GHN"}]""")
        route("POST /admin/carriers", """{"id":5,"name":"Ahamove"}""", 201)
        route("PUT /admin/carriers/1", """{"id":1,"name":"Giao Hàng Nhanh"}""")
        val repository = ApiManagementRepository(client, idleScope)
        repository.refresh()

        repository.saveCarrier(ShippingCarrier("", " Ahamove "))
        val create = requests.first { request -> request.method == "POST" && request.url.encodedPath == "/admin/carriers" }
        assertEquals("""{"name":"Ahamove"}""", create.body!!.utf8())

        repository.saveCarrier(ShippingCarrier("1", "Giao Hàng Nhanh"))
        val update = requests.first { request -> request.method == "PUT" }
        assertEquals("""{"name":"Giao Hàng Nhanh"}""", update.body!!.utf8())
    }

    private companion object {
        const val SHIPPED_ORDER = """{"id":3,"customerId":6,"customerName":"Trần Thị Lan","customerEmail":"lan@example.com","shopId":1,"shopName":"Sound House","status":"shipping","shippingAddress":"45 Lê Lợi, Quận Hải Châu, Đà Nẵng","subtotal":690000,"shippingFee":30000,"discountAmount":20000,"totalAmount":700000,"voucherCode":"MOCMARKET20K","createdAt":"2026-12-13T06:36:10.790Z","items":[{"variantId":1,"productId":1,"productName":"Tai nghe không dây Studio","variantLabel":"Tiêu chuẩn","imageUrl":"/images/product_headphones.jpg","unitPrice":690000,"quantity":1,"lineTotal":690000,"commissionRate":0.03,"rating":null,"ratedAt":null}],"payments":[{"id":3,"method":"e_wallet","status":"succeeded","amount":700000,"transactionRef":"SIM-3","createdAt":"2026-12-13T06:36:10.790Z","paidAt":"2026-12-13T06:36:10.880Z"}],"shipment":{"carrierId":1,"carrierName":"GHN","trackingCode":"GHN123","createdAt":"2026-12-13T06:36:10.956Z","deliveredAt":null}}"""

        const val PENDING_ORDER = """{"id":3,"customerId":6,"customerName":"Trần Thị Lan","customerEmail":"lan@example.com","shopId":1,"shopName":"Sound House","status":"pending","shippingAddress":"45 Lê Lợi, Quận Hải Châu, Đà Nẵng","subtotal":690000,"shippingFee":30000,"discountAmount":20000,"totalAmount":700000,"voucherCode":"MOCMARKET20K","createdAt":"2026-12-13T06:36:10.790Z","items":[{"variantId":1,"productId":1,"productName":"Tai nghe không dây Studio","variantLabel":"Tiêu chuẩn","imageUrl":"/images/product_headphones.jpg","unitPrice":690000,"quantity":1,"lineTotal":690000,"commissionRate":0.03,"rating":null,"ratedAt":null}],"payments":[{"id":3,"method":"e_wallet","status":"pending","amount":700000,"transactionRef":null,"createdAt":"2026-12-13T06:36:10.790Z","paidAt":null}],"shipment":null}"""

        const val COMPLETED_ORDER = """{"id":1,"customerId":1,"customerName":"Nguyễn Minh Anh","customerEmail":"minhanh@example.com","shopId":1,"shopName":"Sound House","status":"completed","shippingAddress":"12 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM","subtotal":690000,"shippingFee":30000,"discountAmount":0,"totalAmount":720000,"voucherCode":null,"createdAt":"2026-12-13T06:39:28.139Z","items":[{"variantId":1,"productId":1,"productName":"Tai nghe không dây Studio","variantLabel":"Tiêu chuẩn","imageUrl":"/images/product_headphones.jpg","unitPrice":690000,"quantity":1,"lineTotal":690000,"commissionRate":0.03,"rating":5,"ratedAt":"2026-12-13T06:39:28.139Z"}],"payments":[{"id":1,"method":"cod","status":"succeeded","amount":720000,"transactionRef":null,"createdAt":"2026-12-13T06:39:28.139Z","paidAt":"2026-12-13T06:39:28.139Z"}],"shipment":{"carrierId":1,"carrierName":"GHN","trackingCode":"GHN00000001","createdAt":"2026-12-13T06:39:28.139Z","deliveredAt":"2026-12-13T06:39:28.139Z"}}"""

        const val REVIEWS = """[{"id":2,"orderId":2,"productId":2,"variantId":3,"comment":"Sản phẩm đúng mô tả, giao hàng nhanh.","rating":5,"variantLabel":"Tiêu chuẩn","customerName":"Nguyễn Minh Anh","createdAt":"2026-12-13T06:36:09.845Z"},{"id":1,"orderId":1,"productId":1,"variantId":1,"comment":"Sản phẩm đúng mô tả, giao hàng nhanh.","rating":5,"variantLabel":"Tiêu chuẩn","customerName":"Nguyễn Minh Anh","createdAt":"2026-12-13T06:36:09.845Z"}]"""

        const val USERS = """{"items":[{"id":1,"username":"minhanh","email":"minhanh@example.com","phone":"0901234567","fullName":"Nguyễn Minh Anh","role":"customer","isSeller":true,"status":"active","shop":{"id":2,"name":"Mộc Studio","status":"active"},"createdAt":"2026-12-13T06:36:09.845Z"},{"id":6,"username":"lan","email":"lan@example.com","phone":"0903000001","fullName":"Trần Thị Lan","role":"customer","isSeller":false,"status":"active","shop":null,"createdAt":"2026-12-13T06:36:09.845Z"},{"id":7,"username":"admin","email":"admin@example.com","phone":"0909000000","fullName":"Quản trị viên","role":"admin","isSeller":false,"status":"active","shop":null,"createdAt":"2026-12-13T06:36:09.845Z"}],"page":1,"size":20}"""
    }
}
