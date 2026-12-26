package com.example.e_commerceapp.remote.account

import com.example.e_commerceapp.core.model.Product
import com.example.e_commerceapp.core.model.Variant
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.remote.Session
import com.example.e_commerceapp.data.remote.account.ApiCartRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ApiCartRepositoryTest {
    private val backend = FakeBackend()
    private val server = MockWebServer()
    private val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
    private lateinit var session: Session
    private lateinit var client: ApiClient

    private val variant = Variant(id = "1", label = "Tiêu chuẩn", price = 690000, stock = 2, sku = "P01-TC")
    private val product = Product(
        id = "1", name = "Tai nghe không dây Studio", category = "Âm thanh", shop = "Sound House",
        imageRes = 0, description = "", rating = "", variants = listOf(variant), categoryId = "7", shopId = "1"
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        server.dispatcher = backend
        server.start()
        session = Session(null)
        client = ApiClient(server.url("/").toString(), session)
    }

    @After
    fun tearDown() {
        scope.cancel()
        server.close()
        Dispatchers.resetMain()
    }

    @Test
    fun addWhenSignedOutAsksToLogin() = runTest {
        val repository = ApiCartRepository(client, scope)
        val error = expectError { repository.add(product, variant) }
        assertEquals("Vui lòng đăng nhập để thêm vào giỏ hàng.", error.message)
        val changeError = expectError { repository.changeQuantity("1", 1) }
        assertEquals("Vui lòng đăng nhập để thêm vào giỏ hàng.", changeError.message)
    }

    @Test
    fun addBuildsFullCartItemAndStopsAtStock() = runTest {
        session.save(FakeBackend.TOKEN)
        val repository = ApiCartRepository(client, scope)

        assertTrue(repository.add(product, variant))
        val item = repository.cart.value.single()
        assertEquals(1, item.quantity)
        assertEquals("1", item.product.id)
        assertEquals("Tai nghe không dây Studio", item.product.name)
        assertEquals("Sound House", item.product.shop)
        assertEquals("1", item.product.shopId)
        assertEquals("7", item.product.categoryId)
        assertEquals("Âm thanh", item.product.category)
        assertEquals(server.url("/images/product_headphones.jpg").toString(), item.product.imageUrl)
        assertEquals("1", item.variant.id)
        assertEquals(690000L, item.variant.price)
        assertEquals("Tiêu chuẩn", item.variant.label)
        assertEquals("P01-TC", item.variant.sku)
        assertEquals("", item.variant.size)
        assertEquals("", item.variant.color)

        assertTrue(repository.add(product, variant))
        assertEquals(2, repository.cart.value.single().quantity)
        assertFalse(repository.add(product, variant))
        assertEquals(2, repository.cart.value.single().quantity)
    }

    @Test
    fun serverStockErrorReturnsFalse() = runTest {
        session.save(FakeBackend.TOKEN)
        val repository = ApiCartRepository(client, scope)
        backend.stock = 0
        assertFalse(repository.add(product, variant.copy(stock = 5)))
        assertTrue(repository.cart.value.isEmpty())
    }

    @Test
    fun changeQuantityToZeroRemovesAndLogoutClears() = runTest {
        session.save(FakeBackend.TOKEN)
        backend.cartQuantity = 1
        val repository = ApiCartRepository(client, scope)
        waitFor { repository.cart.value.isNotEmpty() }

        repository.changeQuantity("1", 1)
        assertEquals(2, repository.cart.value.single().quantity)
        repository.changeQuantity("1", 1)
        assertEquals(2, repository.cart.value.single().quantity)
        repository.changeQuantity("1", -2)
        assertTrue(repository.cart.value.isEmpty())
        assertTrue(backend.requests.any { it.startsWith("DELETE /cart/items/1") })

        backend.cartQuantity = 1
        repository.refresh()
        assertEquals(1, repository.cart.value.size)
        session.clear()
        waitFor { repository.cart.value.isEmpty() }
    }

    @Test
    fun removeDeletesOnServer() = runTest {
        session.save(FakeBackend.TOKEN)
        backend.cartQuantity = 2
        val repository = ApiCartRepository(client, scope)
        repository.refresh()
        assertEquals(1, repository.cart.value.size)
        repository.remove("1")
        assertTrue(repository.cart.value.isEmpty())
        assertEquals(0, backend.cartQuantity)
    }
}
