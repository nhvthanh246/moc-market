package com.example.e_commerceapp

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.feature.cart.*
import com.example.e_commerceapp.ui.feature.orders.*
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.e_commerceapp.core.model.Product
import com.example.e_commerceapp.core.model.Variant
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.data.mock.MockData
import com.example.e_commerceapp.ui.feature.catalog.ProductStats
import com.example.e_commerceapp.ui.feature.productdetail.ProductDetailScreen
import com.example.e_commerceapp.ui.theme.EcommerceAppTheme
import org.junit.Assert.*
import org.junit.Test

class VariantImageScreenTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun find(node: AccessibilityNodeInfo?, value: String, description: Boolean): AccessibilityNodeInfo? {
        if (node == null) return null
        if ((if (description) node.contentDescription else node.text)?.toString() == value) return node
        for (index in 0 until node.childCount) {
            find(node.getChild(index), value, description)?.let { return it }
        }
        return null
    }

    private fun waitNode(value: String, description: Boolean = false): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            find(instrumentation.uiAutomation.rootInActiveWindow, value, description)?.let { return it }
            SystemClock.sleep(50)
        }
        throw AssertionError("Missing UI node: $value (description=$description)")
    }

    private fun click(value: String) {
        var node = waitNode(value)
        while (!node.isClickable) node = node.parent ?: throw AssertionError("Not clickable: $value")
        assertTrue(node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        instrumentation.waitForIdleSync()
    }

    @Test fun cartOrdersAndOrderDetailShowBothVariantsForAllEightProducts() {
        val products = MockData.products()
        val current = mutableStateOf(Triple(products.first(), products.first().variants.first(), 0))
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    val (product, variant, screen) = current.value
                    val item = OrderItem(product.name, variant.label, variant.price, 1, product.id, variant.id)
                    val order = MockData.orders().first().copy(
                        id = "TEST", status = OrderStatus.PENDING, shop = product.shop,
                        shopId = product.shopId, items = listOf(item)
                    )
                    EcommerceAppTheme {
                        key(product.id, variant.id, screen) {
                            when (screen) {
                                0 -> CartScreen(
                                    listOf(CartItem(product, variant, 1)), emptyList(), CheckoutChoices(),
                                    CartActions({ _, _ -> }, {}, {}, { _, _ -> }, { _, _, _ -> }, {}, {})
                                )
                                1 -> OrdersScreen(listOf(order), products) {}
                                else -> OrderDetailScreen(
                                    order, emptyList(),
                                    OrderDetailActions({}, {}, { _, _, _ -> }, { _, _, _, _ -> }),
                                    products
                                )
                            }
                        }
                    }
                }
            }
            products.forEach { product ->
                product.variants.forEach { variant ->
                    for (screen in 0..2) {
                        scenario.onActivity { current.value = Triple(product, variant, screen) }
                        waitNode(listOf("Giỏ hàng", "Đơn hàng của tôi", "Chi tiết đơn hàng")[screen])
                        val description = if (variant.id.endsWith("-b")) product.name + ", " + variant.label else product.name
                        waitNode(description, description = true)
                        waitNode(if (screen == 2) variant.label + " × 1" else variant.label)
                    }
                }
            }
        }
    }

    @Test fun everySampleProductRestoresStandardAndAddsTheSelectedVariant() {
        val products = MockData.products()
        val current = mutableStateOf(products.first())
        val added = mutableListOf<Pair<Product, Variant>>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    EcommerceAppTheme {
                        ProductDetailScreen(
                            product = current.value, stats = ProductStats(), reviews = emptyList(),
                            stock = { it.stock },
                            add = { product, variant, done -> added += product to variant; done(true) },
                            cart = {}, openShop = {}
                        )
                    }
                }
            }
            products.forEach { product ->
                scenario.onActivity { current.value = product }
                val standard = product.variants[0]
                val premium = product.variants[1]
                waitNode(product.name, description = true)
                waitNode(money(standard.price))
                click("Thêm vào giỏ hàng")
                scenario.onActivity {
                    assertEquals(product, added.last().first)
                    assertEquals(standard, added.last().second)
                }
                repeat(3) {
                    click("${premium.label} • ${money(premium.price)}")
                    waitNode(product.name + ", " + premium.label, description = true)
                    waitNode(money(premium.price))
                    waitNode("Còn ${premium.stock} sản phẩm")
                    click("${standard.label} • ${money(standard.price)}")
                    waitNode(product.name, description = true)
                    waitNode(money(standard.price))
                    waitNode("Còn ${standard.stock} sản phẩm")
                }
                click("${premium.label} • ${money(premium.price)}")
                waitNode(product.name + ", " + premium.label, description = true)
                click("Thêm vào giỏ hàng")
                scenario.onActivity {
                    assertEquals(product, added.last().first)
                    assertEquals(premium, added.last().second)
                }
            }
            scenario.onActivity { assertEquals(16, added.size) }
        }
    }
}
