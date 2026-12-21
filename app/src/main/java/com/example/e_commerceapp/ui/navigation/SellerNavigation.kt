package com.example.e_commerceapp.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.e_commerceapp.app.AppContainer
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.common.ActionFeedback
import com.example.e_commerceapp.ui.feature.seller.*

object SellerRoutes {
    const val PRODUCTS = "seller/products"
    const val PRODUCT_FORM = "seller/product/{id}"
    const val ORDERS = "seller/orders"
    const val VOUCHERS = "seller/vouchers"
    const val VOUCHER_FORM = "seller/voucher/{id}"
    const val STATS = "seller/stats"
    const val EDIT_SHOP = "seller/shop"

    const val NEW_ID = "new"

    fun productForm(productId: String) = "seller/product/$productId"
    fun voucherForm(voucherId: String) = "seller/voucher/$voucherId"
}

fun NavGraphBuilder.sellerGraph(container: AppContainer, nav: NavController) {
    composable(AppDestination.SELLER) {
        val seller = sellerViewModel(container)
        val shop by seller.shop.collectAsStateWithLifecycle()
        val products by seller.products.collectAsStateWithLifecycle()
        val stockUsed by seller.stockUsed.collectAsStateWithLifecycle()
        val orders by seller.orders.collectAsStateWithLifecycle()
        val vouchers by seller.vouchers.collectAsStateWithLifecycle()
        val action by seller.action.collectAsStateWithLifecycle()
        val shopId = shop?.id
        Box {
            SellerScreen(
                shop = shop,
                products = products.filter { product -> product.shopId == shopId },
                stockUsed = stockUsed,
                orders = orders.filter { order -> order.shopId == shopId },
                vouchers = vouchers.filter { voucher -> voucher.shopId == shopId },
                onRegisterShop = seller::registerShop,
                onOpen = { section -> nav.navigate(routeOf(section)) }
            )
            ActionFeedback(action, seller::clearError, seller::retry)
        }
    }

    composable(SellerRoutes.EDIT_SHOP) {
        val seller = sellerViewModel(container)
        ActiveShopArea(seller) { shop ->
            EditShopScreen(shop) { name, description ->
                seller.updateShop(name, description) { nav.popBackStack() }
            }
        }
    }

    composable(SellerRoutes.PRODUCTS) {
        val seller = sellerViewModel(container)
        val products by seller.products.collectAsStateWithLifecycle()
        val stockUsed by seller.stockUsed.collectAsStateWithLifecycle()
        ActiveShopArea(seller) { shop ->
            SellerProductsScreen(
                products = products.filter { product -> product.shopId == shop.id },
                stockUsed = stockUsed,
                onAddProduct = { nav.navigate(SellerRoutes.productForm(SellerRoutes.NEW_ID)) },
                onEditProduct = { productId -> nav.navigate(SellerRoutes.productForm(productId)) },
                onSetStatus = seller::setProductStatus,
                onSetAvailableStock = seller::setAvailableStock
            )
        }
    }

    composable(SellerRoutes.PRODUCT_FORM, arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStack ->
        val seller = sellerViewModel(container)
        val products by seller.products.collectAsStateWithLifecycle()
        val stockUsed by seller.stockUsed.collectAsStateWithLifecycle()
        val categories by seller.categories.collectAsStateWithLifecycle()
        val productId = backStack.arguments?.getString("id") ?: SellerRoutes.NEW_ID
        ActiveShopArea(seller) { shop ->
            val product = products.find { item -> item.id == productId && item.shopId == shop.id }
            if (productId != SellerRoutes.NEW_ID && product == null) {
                SellerBlockedScreen(shop = null, message = "Không tìm thấy sản phẩm.")
            } else {
                SellerProductFormScreen(product, stockUsed, categories) { edited ->
                    seller.saveProduct(edited) { nav.popBackStack() }
                }
            }
        }
    }

    composable(SellerRoutes.ORDERS) {
        val seller = sellerViewModel(container)
        val orders by seller.orders.collectAsStateWithLifecycle()
        val carriers by seller.carriers.collectAsStateWithLifecycle()
        ActiveShopArea(seller) { shop ->
            SellerOrdersScreen(
                orders = orders.filter { order -> order.shopId == shop.id },
                carriers = carriers,
                onConfirm = seller::confirmOrder,
                onReject = seller::rejectOrder,
                onShip = seller::shipOrder,
                onMarkDelivered = seller::markDelivered
            )
        }
    }

    composable(SellerRoutes.VOUCHERS) {
        val seller = sellerViewModel(container)
        val vouchers by seller.vouchers.collectAsStateWithLifecycle()
        ActiveShopArea(seller) { shop ->
            SellerVouchersScreen(
                vouchers = vouchers.filter { voucher -> voucher.shopId == shop.id },
                onAddVoucher = { nav.navigate(SellerRoutes.voucherForm(SellerRoutes.NEW_ID)) },
                onEditVoucher = { voucherId -> nav.navigate(SellerRoutes.voucherForm(voucherId)) },
                onSetActive = seller::setVoucherActive
            )
        }
    }

    composable(SellerRoutes.VOUCHER_FORM, arguments = listOf(navArgument("id") { type = NavType.StringType })) { backStack ->
        val seller = sellerViewModel(container)
        val vouchers by seller.vouchers.collectAsStateWithLifecycle()
        val voucherId = backStack.arguments?.getString("id") ?: SellerRoutes.NEW_ID
        ActiveShopArea(seller) { shop ->
            val voucher = vouchers.find { item -> item.id == voucherId && item.shopId == shop.id }
            if (voucherId != SellerRoutes.NEW_ID && voucher == null) {
                SellerBlockedScreen(shop = null, message = "Không tìm thấy voucher.")
            } else {
                SellerVoucherFormScreen(voucher) { edited ->
                    seller.saveVoucher(edited) { nav.popBackStack() }
                }
            }
        }
    }

    composable(SellerRoutes.STATS) {
        val seller = sellerViewModel(container)
        val orders by seller.orders.collectAsStateWithLifecycle()
        val products by seller.products.collectAsStateWithLifecycle()
        val stockUsed by seller.stockUsed.collectAsStateWithLifecycle()
        val categories by seller.categories.collectAsStateWithLifecycle()
        ActiveShopArea(seller) { shop ->
            SellerStatsScreen(
                orders = orders.filter { order -> order.shopId == shop.id },
                products = products.filter { product -> product.shopId == shop.id },
                stockUsed = stockUsed,
                categories = categories
            )
        }
    }
}

private fun routeOf(section: SellerSection): String {
    return when (section) {
        SellerSection.PRODUCTS -> SellerRoutes.PRODUCTS
        SellerSection.ADD_PRODUCT -> SellerRoutes.productForm(SellerRoutes.NEW_ID)
        SellerSection.ORDERS -> SellerRoutes.ORDERS
        SellerSection.VOUCHERS -> SellerRoutes.VOUCHERS
        SellerSection.STATS -> SellerRoutes.STATS
        SellerSection.EDIT_SHOP -> SellerRoutes.EDIT_SHOP
    }
}

@Composable
private fun ActiveShopArea(seller: SellerViewModel, content: @Composable (Shop) -> Unit) {
    val shop by seller.shop.collectAsStateWithLifecycle()
    val action by seller.action.collectAsStateWithLifecycle()
    val currentShop = shop
    Box {
        if (currentShop == null || currentShop.status != ShopStatus.ACTIVE) {
            SellerBlockedScreen(currentShop)
        } else {
            content(currentShop)
        }
        ActionFeedback(action, seller::clearError, seller::retry)
    }
}

@Composable
private fun sellerViewModel(container: AppContainer): SellerViewModel = viewModel(factory = viewModelFactory {
    initializer {
        SellerViewModel(container.products, container.orders, container.vouchers, container.management, container.account)
    }
})
