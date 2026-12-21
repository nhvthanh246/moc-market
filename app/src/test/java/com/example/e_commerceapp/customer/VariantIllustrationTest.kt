package com.example.e_commerceapp.customer

import com.example.e_commerceapp.R
import com.example.e_commerceapp.data.mock.MockCartRepository
import com.example.e_commerceapp.data.mock.MockData
import com.example.e_commerceapp.data.mock.MockStore
import com.example.e_commerceapp.ui.feature.productdetail.variantIllustrationRes
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class VariantIllustrationTest {
    private val expected = listOf(
        R.drawable.product_headphones_premium, R.drawable.product_tote_bag_premium,
        R.drawable.product_sneakers_premium, R.drawable.product_desk_lamp_premium,
        R.drawable.product_camera_premium, R.drawable.product_cream_premium,
        R.drawable.product_linen_shirt_premium, R.drawable.product_thermos_premium
    )

    @Test fun allEightProductsSwitchBackWithoutChangingTheirData() {
        val products = MockData.products()
        assertEquals(8, products.size)
        products.forEachIndexed { index, product ->
            val standard = product.variants[0]
            val premium = product.variants[1]
            repeat(30) {
                assertNull(variantIllustrationRes(product, standard))
                assertEquals(expected[index], variantIllustrationRes(product, premium))
                assertNull(variantIllustrationRes(product, standard))
            }
        }
        assertEquals(products, MockData.products())
    }

    @Test fun backendSkusWorkWithGeneratedIdsRatherThanMockIds() {
        MockData.products().forEachIndexed { index, mock ->
            val prefix = "P" + (index + 1).toString().padStart(2, '0')
            val variants = mock.variants.mapIndexed { i, variant ->
                variant.copy(id = "server-${index * 20 + i}", sku = prefix + if (i == 0) "-TC" else "-CC")
            }
            val filenames = listOf("headphones", "tote_bag", "sneakers", "desk_lamp", "camera", "cream", "linen_shirt", "thermos")
            val product = mock.copy(id = "server-product-$index", imageRes = R.drawable.app_logo,
                imageUrl = "https://example.invalid/images/product_${filenames[index]}.jpg", variants = variants)
            assertNull(variantIllustrationRes(product, variants[0]))
            assertEquals(expected[index], variantIllustrationRes(product, variants[1]))
            assertNull(variantIllustrationRes(product.copy(imageUrl = "https://example.invalid/other.jpg"), variants[1]))
        }
    }

    @Test fun unknownAndMismatchedReferencesFallBack() {
        val product = MockData.products().first()
        val premium = product.variants[1]
        assertNull(variantIllustrationRes(product.copy(id = "unknown"), premium))
        assertNull(variantIllustrationRes(product, premium.copy(id = "not-in-product")))
        val renamed = premium.copy(label = "Display name may change")
        assertNotNull(variantIllustrationRes(product.copy(variants = listOf(renamed)), renamed))
        val unknownSku = premium.copy(sku = "other")
        assertNull(variantIllustrationRes(product.copy(variants = listOf(unknownSku)), unknownSku))
    }

    @Test fun addingBothVariantsForAllProductsKeepsOriginalIdsPricesQuantitiesAndArtwork() = runTest {
        val cart = MockCartRepository(MockStore())
        MockData.products().forEach { product ->
            product.variants.forEach { variant ->
                variantIllustrationRes(product, variant)
                assertTrue(cart.add(product, variant))
                val line = cart.cart.value.single { it.variant.id == variant.id }
                assertEquals(variant, line.variant)
                assertEquals(variant.price, line.variant.price)
                assertEquals(1, line.quantity)
                assertEquals(product, line.product)
                assertEquals(product.imageRes, line.product.imageRes)
                assertEquals(product.imageUrl, line.product.imageUrl)
            }
        }
        assertEquals(16, cart.cart.value.size)
    }
}
