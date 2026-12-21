package com.example.e_commerceapp.customer

import com.example.e_commerceapp.app.AppContainer
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.SHIPPING_FEE
import com.example.e_commerceapp.ui.feature.address.validateAddress
import com.example.e_commerceapp.ui.feature.cart.*
import com.example.e_commerceapp.ui.feature.orders.customerOrders
import com.example.e_commerceapp.ui.feature.profile.validateNewPassword
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class CheckoutTest {
    @Test
    fun shopGroupsIncludeShippingAndVoucherDiscount() = runBlocking {
        val container = AppContainer()
        val products = container.products.products.value
        val tote = products.first { product -> product.id == "2" }
        val shirt = products.first { product -> product.id == "7" }
        val headphones = products.first { product -> product.id == "1" }
        container.cart.add(tote, tote.variants.first())
        container.cart.add(shirt, shirt.variants.first())
        container.cart.add(headphones, headphones.variants.first())

        val voucher = container.vouchers.validate("MOC10", "shop-moc", 488_000)
        val groups = buildShopGroups(container.cart.cart.value, mapOf("shop-moc" to voucher))
        assertEquals(2, groups.size)

        val moc = groups.first { group -> group.shopId == "shop-moc" }
        assertEquals(488_000L, moc.subtotal)
        assertEquals(SHIPPING_FEE, moc.shippingFee)
        assertEquals(30_000L, moc.discount)
        assertEquals(488_000L + SHIPPING_FEE - 30_000, moc.total)

        val sound = groups.first { group -> group.shopId == "shop-sound" }
        assertEquals(0L, sound.discount)
        assertEquals(690_000L + SHIPPING_FEE, sound.total)
        assertEquals(moc.total + sound.total, grandTotal(groups))
    }

    @Test
    fun applyVoucherKeepsValidCodeAndShowsError() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            checkVoucherChoices()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private suspend fun checkVoucherChoices() {
        val container = AppContainer()
        val viewModel = CartViewModel(container.cart, container.orders, container.account, container.vouchers)

        viewModel.applyVoucher("shop-moc", "MOC10", 189_000)
        assertEquals("MOC10", viewModel.choices.value.vouchers["shop-moc"]?.code)
        assertNull(viewModel.choices.value.voucherErrors["shop-moc"])

        viewModel.applyVoucher("shop-moc", "SOUND50K", 189_000)
        assertNull(viewModel.choices.value.vouchers["shop-moc"])
        assertEquals("Voucher SOUND50K không áp dụng cho gian hàng này.", viewModel.choices.value.voucherErrors["shop-moc"])

        viewModel.applyVoucher("shop-moc", "", 189_000)
        assertTrue(viewModel.choices.value.vouchers.isEmpty())
        assertTrue(viewModel.choices.value.voucherErrors.isEmpty())
    }

    @Test
    fun customerSeesOnlyOwnOrders() {
        val mine = Order("A", "Shop", "", OrderStatus.PENDING, emptyList(), "", "s1", customerEmail = "me@example.com")
        val other = mine.copy(id = "B", customerEmail = "other@example.com")
        assertEquals(listOf("A"), customerOrders(listOf(mine, other), "ME@example.com").map { order -> order.id })
    }

    @Test
    fun guestCannotAddOrCheckoutAndSignedInCustomerStillCan() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            val container = AppContainer()
            val viewModel = CartViewModel(container.cart, container.orders, container.account, container.vouchers)
            val product = container.products.products.value.first()
            val variant = product.variants.first()
            val initialOrders = container.orders.orders.value
            var addResultCalled = false
            var checkoutSucceeded = false

            assertFalse(container.account.account.value.signedIn)
            viewModel.add(product, variant) { addResultCalled = true }
            assertFalse(addResultCalled)
            assertTrue(container.cart.cart.value.isEmpty())
            assertEquals("Vui lòng đăng nhập để thêm vào giỏ hàng.", viewModel.action.value.error)

            container.cart.add(product, variant)
            val existingCart = container.cart.cart.value
            viewModel.checkout { checkoutSucceeded = true }
            assertFalse(checkoutSucceeded)
            assertEquals(initialOrders, container.orders.orders.value)
            assertEquals(existingCart, container.cart.cart.value)
            assertEquals("Vui lòng đăng nhập để đặt hàng.", viewModel.action.value.error)

            container.account.login("minhanh@example.com", "123456")
            viewModel.add(product, variant) { added -> assertTrue(added); addResultCalled = true }
            assertTrue(addResultCalled)
            viewModel.checkout { checkoutSucceeded = true }
            assertTrue(checkoutSucceeded)
            assertTrue(container.cart.cart.value.isEmpty())
            assertTrue(container.orders.orders.value.size > initialOrders.size)

            container.account.logout()
            viewModel.add(product, variant) { fail("Logged-out customer must be blocked") }
            assertTrue(container.cart.cart.value.isEmpty())
            assertEquals("Vui lòng đăng nhập để thêm vào giỏ hàng.", viewModel.action.value.error)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun blankEmailCannotExposeUnassignedOrders() {
        val order = Order("A", "Shop", "", OrderStatus.PENDING, emptyList(), "", "s1", customerEmail = "")
        assertTrue(customerOrders(listOf(order), "").isEmpty())
    }

    @Test
    fun formValidation() {
        assertEquals("", validateAddress("An", "0901234567", "1 Lê Lợi"))
        assertNotEquals("", validateAddress("An", "12345", "1 Lê Lợi"))
        assertNotEquals("", validateAddress("", "0901234567", "1 Lê Lợi"))

        assertEquals("", validateNewPassword("123456", "abcdef", "abcdef"))
        assertEquals("Mật khẩu nhập lại không khớp.", validateNewPassword("123456", "abcdef", "abcdeg"))
        assertEquals("Mật khẩu mới cần ít nhất 6 ký tự.", validateNewPassword("123456", "abc", "abc"))
    }
}
