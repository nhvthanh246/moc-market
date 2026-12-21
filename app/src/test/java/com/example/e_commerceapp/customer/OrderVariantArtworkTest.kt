package com.example.e_commerceapp.customer

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.mock.*
import com.example.e_commerceapp.data.repository.CheckoutOptions
import com.example.e_commerceapp.ui.components.orderItemVariant
import com.example.e_commerceapp.ui.components.variantImageRes
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class OrderVariantArtworkTest {
    @Test fun allSixteenPurchasedVariantsResolveToTheSameImageAfterCheckout() = runTest {
        val store = MockStore()
        val cart = MockCartRepository(store)
        val orders = MockOrderRepository(store, MockVoucherRepository(store))
        val products = MockData.products()
        val expected = products.flatMap { product -> product.variants.map { variant ->
            assertTrue(cart.add(product, variant))
            variant.id to (product to variant)
        } }.toMap()
        orders.checkout(CheckoutOptions())
        val purchased = orders.orders.value.filter { it.status == OrderStatus.PENDING }.flatMap { it.items }
        assertEquals(16, purchased.size)
        assertTrue(cart.cart.value.isEmpty())
        purchased.forEach { item ->
            val (product, variant) = expected.getValue(item.variantId)
            assertEquals(product.id, item.productId)
            assertEquals(variant.label, item.variant)
            assertEquals(variant.price, item.unitPrice)
            assertEquals(1, item.quantity)
            assertEquals(variant, orderItemVariant(item, product))
            assertEquals(variantImageRes(product, variant), variantImageRes(product, orderItemVariant(item, product)!!))
            if (variant.id.endsWith("-b")) assertNotNull(variantImageRes(product, variant))
            else assertNull(variantImageRes(product, variant))
        }
    }

    @Test fun orderResolutionUsesIdsNotHistoricalNamesPricesOrVariantLabels() {
        val product = MockData.products().last()
        product.variants.forEach { variant ->
            val item = OrderItem("Historical name", "Historical label", 123, 2, product.id, variant.id)
            assertEquals(variant, orderItemVariant(item, product))
            assertNull(orderItemVariant(item.copy(productId = "other"), product))
            assertNull(orderItemVariant(item.copy(variantId = "missing"), product))
            assertNull(orderItemVariant(item, null))
            assertNull(orderItemVariant(item, product.copy(variants = emptyList())))
        }
    }

    @Test fun cartApiShapedProductsWithOnlyOneVariantKeepPremiumMapping() {
        MockData.products().forEachIndexed { index, mock ->
            val sku = "P" + (index + 1).toString().padStart(2, '0') + "-CC"
            val variant = mock.variants[1].copy(id = "generated-$index", sku = sku)
            val names = listOf("headphones", "tote_bag", "sneakers", "desk_lamp", "camera", "cream", "linen_shirt", "thermos")
            val product = mock.copy(id = "generated-product-$index", variants = listOf(variant),
                imageUrl = "https://example.invalid/images/product_${names[index]}.jpg")
            val item = OrderItem(mock.name, variant.label, variant.price, 1, product.id, variant.id)
            assertNotNull(variantImageRes(product, variant))
            assertEquals(variant, orderItemVariant(item, product))
        }
    }
}
