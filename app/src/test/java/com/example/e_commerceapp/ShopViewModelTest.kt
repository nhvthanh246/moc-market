package com.example.e_commerceapp

import com.example.e_commerceapp.app.AppContainer
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.runBlocking

class ShopViewModelTest {
    @Test
    fun cartMergesVariantsAndRespectsStock() = runBlocking {
        val container = AppContainer()
        val product = container.products.products.value.first()
        val variant = product.variants.first()
        repeat(variant.stock) {
            assertTrue(container.cart.add(product, variant))
        }
        assertFalse(container.cart.add(product, variant))
        assertEquals(1, container.cart.cart.value.size)
        container.cart.changeQuantity(variant.id, 1)
        assertEquals(variant.stock, container.cart.cart.value.single().quantity)
    }

    @Test
    fun checkoutSplitsShopsAndCancellationRestoresStockOnlyOnce() = runBlocking {
        val container = AppContainer()
        val products = container.products.products.value.take(2)
        for (product in products) {
            container.cart.add(product, product.variants.first())
        }
        container.orders.checkout()
        assertTrue(container.cart.cart.value.isEmpty())
        val newOrders = container.orders.orders.value.filter { order -> order.status == OrderStatus.PENDING }
        assertEquals(2, newOrders.size)
        assertEquals(2, newOrders.map { order -> order.id }.distinct().size)

        val product = products.first()
        val variant = product.variants.first()
        val order = newOrders.first { order -> order.shopId == product.shopId }
        assertEquals(1, container.products.stockUsed.value[variant.id])
        container.orders.cancel(order.id)
        container.orders.cancel(order.id)
        assertEquals(0, container.products.stockUsed.value[variant.id])
        assertEquals(variant.price, order.subtotal)
        assertEquals(variant.price + SHIPPING_FEE, order.total)
    }

    @Test
    fun reducingLastItemRemovesIt() = runBlocking {
        val container = AppContainer()
        val product = container.products.products.value.first()
        val variant = product.variants.first()
        container.cart.add(product, variant)
        container.cart.changeQuantity(variant.id, -1)
        assertTrue(container.cart.cart.value.isEmpty())
    }

    @Test
    fun variantsStaySeparateAndRemoveOnlySelectedVariant() = runBlocking {
        val container = AppContainer()
        val product = container.products.products.value.first()
        container.cart.add(product, product.variants[0])
        container.cart.add(product, product.variants[1])
        assertEquals(2, container.cart.cart.value.size)
        container.cart.remove(product.variants[0].id)
        assertEquals(product.variants[1].id, container.cart.cart.value.single().variant.id)
    }

    @Test
    fun profileSnapshotAndSellerConfirmationUseSharedRepositories() = runBlocking {
        val container = AppContainer()
        val defaultAddress = container.account.addresses.value.first { address -> address.isDefault }
        val product = container.products.products.value.first { product -> product.shopId == "shop-moc" }
        container.cart.add(product, product.variants.first())
        container.orders.checkout()
        val order = container.orders.orders.value.first()
        container.account.saveAddress(defaultAddress.copy(line = "Địa chỉ mới"))
        assertEquals(defaultAddress.fullText, container.orders.orders.value.first().address)
        container.orders.confirm(order.id)
        assertEquals(OrderStatus.CONFIRMED, container.orders.orders.value.first().status)
        container.orders.cancel(order.id)
        assertEquals(OrderStatus.CANCELLED, container.orders.orders.value.first().status)
    }

    @Test
    fun completedOrdersCannotBeCancelled() = runBlocking {
        val container = AppContainer()
        val completedOrder = container.orders.orders.value.first()
        container.orders.cancel(completedOrder.id)
        assertEquals(OrderStatus.COMPLETED, container.orders.orders.value.first().status)
    }

    @Test
    fun loginRegisterAndLogout() = runBlocking {
        val container = AppContainer()
        assertNotNull(runCatching { container.account.login("admin@example.com", "sai-mat-khau") }.exceptionOrNull())
        assertNotNull(runCatching { container.account.login("khongco@example.com", "123456") }.exceptionOrNull())
        container.account.login("admin@example.com", "123456")
        assertTrue(container.account.account.value.signedIn)
        assertTrue(container.account.account.value.isAdmin)
        container.account.logout()
        assertFalse(container.account.account.value.signedIn)
        assertFalse(container.account.account.value.isAdmin)
        container.account.register("Sinh viên", "student@example.com", "0911222333", "123456")
        assertEquals("student@example.com", container.account.account.value.profile.email)
        assertFalse(container.account.account.value.isAdmin)
        assertNotNull(runCatching { container.account.register("X", "student@example.com", "0911222444", "123456") }.exceptionOrNull())
    }

    @Test
    fun lockedAccountCannotLogIn() = runBlocking {
        val container = AppContainer()
        container.management.setUserLocked("urban@example.com", true)
        val error = runCatching { container.account.login("urban@example.com", "123456") }.exceptionOrNull()
        assertNotNull(error)
        assertFalse(container.account.account.value.signedIn)
        container.management.setUserLocked("urban@example.com", false)
        container.account.login("urban@example.com", "123456")
        assertTrue(container.account.account.value.signedIn)
    }

    @Test
    fun voucherDiscountAndRefundOnCancel() = runBlocking {
        val container = AppContainer()
        val shirt = container.products.products.value.first { product -> product.id == "7" }
        container.cart.add(shirt, shirt.variants.first())
        val wrongShop = runCatching {
            container.orders.checkout(CheckoutOptions(voucherCodes = mapOf("shop-moc" to "SOUND50K")))
        }.exceptionOrNull()
        assertNotNull(wrongShop)
        assertEquals(1, container.cart.cart.value.size)

        container.orders.checkout(CheckoutOptions(
            voucherCodes = mapOf("shop-moc" to "moc10"),
            paymentMethods = mapOf("shop-moc" to PaymentMethod.E_WALLET)
        ))
        val order = container.orders.orders.value.first()
        assertEquals(29900, order.discount)
        assertEquals(299000 + SHIPPING_FEE - 29900, order.total)
        assertEquals(PaymentStatus.SUCCEEDED, order.paymentStatus)
        assertEquals(1, container.vouchers.vouchers.value.first { voucher -> voucher.code == "MOC10" }.usedCount)

        container.orders.cancel(order.id)
        assertEquals(0, container.vouchers.vouchers.value.first { voucher -> voucher.code == "MOC10" }.usedCount)
        assertEquals(PaymentStatus.REFUNDED, container.orders.orders.value.first().paymentStatus)
    }

    @Test
    fun expiredAndMinimumVoucherRulesAreChecked() = runBlocking {
        val container = AppContainer()
        assertNotNull(runCatching { container.vouchers.validate("HETHAN", "shop-moc", 1_000_000) }.exceptionOrNull())
        assertNotNull(runCatching { container.vouchers.validate("MOC10", "shop-moc", 100_000) }.exceptionOrNull())
        assertEquals("FREESHIP30", container.vouchers.validate("freeship30", "shop-home", 300_000).code)
    }

    @Test
    fun fullOrderLifecycleAndRatingOnce() = runBlocking {
        val container = AppContainer()
        val lamp = container.products.products.value.first { product -> product.id == "4" }
        container.cart.add(lamp, lamp.variants.first())
        container.orders.checkout()
        val orderId = container.orders.orders.value.first().id
        val variantId = lamp.variants.first().id

        assertNotNull(runCatching { container.orders.ship(orderId, "ghn", "X1") }.exceptionOrNull())
        container.orders.confirm(orderId)
        container.orders.ship(orderId, "ghn", "GHN999")
        container.orders.cancel(orderId)
        assertEquals(OrderStatus.SHIPPING, container.orders.orders.value.first().status)
        assertNotNull(runCatching { container.orders.rate(orderId, variantId, 5) }.exceptionOrNull())
        container.orders.markDelivered(orderId)
        container.orders.complete(orderId)
        container.orders.rate(orderId, variantId, 4)
        assertNotNull(runCatching { container.orders.rate(orderId, variantId, 5) }.exceptionOrNull())
        container.orders.addReview(orderId, variantId, "Đèn đẹp")
        container.orders.addReview(orderId, variantId, "Dùng 1 tuần vẫn tốt")
        val order = container.orders.orders.value.first()
        assertEquals(4, order.items.single().rating)
        assertEquals(PaymentStatus.SUCCEEDED, order.paymentStatus)
        assertEquals("GHN999", order.shipment?.trackingCode)
        assertEquals(2, container.orders.reviews.value.count { review -> review.orderId == orderId })
    }

    @Test
    fun sellerRejectRestoresStock() = runBlocking {
        val container = AppContainer()
        val bag = container.products.products.value.first { product -> product.id == "2" }
        val variant = bag.variants.first()
        container.cart.add(bag, variant)
        container.orders.checkout()
        val orderId = container.orders.orders.value.first().id
        assertNotNull(runCatching { container.orders.reject(orderId, "") }.exceptionOrNull())
        container.orders.reject(orderId, "Hết hàng")
        assertEquals(OrderStatus.CANCELLED, container.orders.orders.value.first().status)
        assertEquals(0, container.products.stockUsed.value[variant.id])
    }

    @Test
    fun addressesKeepExactlyOneDefault() = runBlocking {
        val container = AppContainer()
        container.account.saveAddress(Address("", "Nhà bà", "Minh Anh", "0901234567", "5 Lê Lợi"))
        val added = container.account.addresses.value.last()
        container.account.setDefaultAddress(added.id)
        assertEquals(listOf(added.id), container.account.addresses.value.filter { it.isDefault }.map { it.id })
        container.account.deleteAddress(added.id)
        assertEquals(1, container.account.addresses.value.count { it.isDefault })
    }

    @Test
    fun catalogManagementRules() = runBlocking {
        val container = AppContainer()
        assertNotNull(runCatching { container.products.registerShop("minhanh@example.com", "Shop 2", "") }.exceptionOrNull())
        container.products.registerShop("new@example.com", "Shop Mới", "Mô tả")
        assertEquals(ShopStatus.PENDING, container.products.shops.value.last().status)
        val newProduct = Product("", "Mũ", "", "", 0, "", "", listOf(Variant("", "M", 100000, 5, sku = "SP1-TC")), "fashion", "shop-moc")
        assertNotNull(runCatching { container.products.saveProduct(newProduct) }.exceptionOrNull())
        container.products.saveProduct(newProduct.copy(variants = listOf(Variant("", "M", 100000, 5, sku = "MU-M"))))
        assertEquals("Mũ", container.products.products.value.last().name)
        val loop = runCatching { container.products.saveCategory(Category("fashion", "Thời trang", parentId = "fashion-women")) }
        assertNotNull(loop.exceptionOrNull())
    }
}
