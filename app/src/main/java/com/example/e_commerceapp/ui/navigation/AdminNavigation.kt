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
import androidx.navigation.compose.composable
import com.example.e_commerceapp.app.AppContainer
import com.example.e_commerceapp.ui.common.ActionFeedback
import com.example.e_commerceapp.ui.feature.admin.*

object AdminRoutes {
    const val USERS = "admin/users"
    const val SHOPS = "admin/shops"
    const val CATEGORIES = "admin/categories"
    const val VOUCHERS = "admin/vouchers"
    const val CARRIERS = "admin/carriers"
    const val REPORTS = "admin/reports"

    val menu = listOf(
        AdminMenuItem("Tài khoản", "Tìm kiếm, khóa và mở khóa tài khoản", USERS),
        AdminMenuItem("Gian hàng", "Duyệt, tạm ngưng, mở lại, đóng gian hàng", SHOPS),
        AdminMenuItem("Danh mục", "Cây danh mục và tỉ lệ hoa hồng", CATEGORIES),
        AdminMenuItem("Voucher toàn sàn", "Tạo, sửa, bật/tắt voucher", VOUCHERS),
        AdminMenuItem("Đơn vị vận chuyển", "Thêm, đổi tên, bật/tắt", CARRIERS),
        AdminMenuItem("Báo cáo", "Doanh thu, hoa hồng, tỉ lệ hủy, top bán chạy", REPORTS)
    )
}

fun NavGraphBuilder.adminGraph(container: AppContainer, nav: NavController) {
    composable(AppDestination.ADMIN) {
        val admin = adminViewModel(container)
        val users by admin.users.collectAsStateWithLifecycle()
        val shops by admin.shops.collectAsStateWithLifecycle()
        val products by admin.products.collectAsStateWithLifecycle()
        val orders by admin.orders.collectAsStateWithLifecycle()
        AdminFrame(admin) {
            AdminScreen(users, shops, products, orders, AdminRoutes.menu, onOpen = { route -> nav.navigate(route) })
        }
    }
    composable(AdminRoutes.USERS) {
        val admin = adminViewModel(container)
        val users by admin.users.collectAsStateWithLifecycle()
        val shops by admin.shops.collectAsStateWithLifecycle()
        AdminFrame(admin) {
            AdminUsersScreen(users, shops, admin::setUserLocked)
        }
    }
    composable(AdminRoutes.SHOPS) {
        val admin = adminViewModel(container)
        val shops by admin.shops.collectAsStateWithLifecycle()
        val products by admin.products.collectAsStateWithLifecycle()
        AdminFrame(admin) {
            AdminShopsScreen(shops, products, admin::setShopStatus)
        }
    }
    composable(AdminRoutes.CATEGORIES) {
        val admin = adminViewModel(container)
        val categories by admin.categories.collectAsStateWithLifecycle()
        val products by admin.products.collectAsStateWithLifecycle()
        AdminFrame(admin) {
            AdminCategoriesScreen(categories, products, admin::saveCategory)
        }
    }
    composable(AdminRoutes.VOUCHERS) {
        val admin = adminViewModel(container)
        val vouchers by admin.vouchers.collectAsStateWithLifecycle()
        AdminFrame(admin) {
            AdminVouchersScreen(vouchers, admin::saveVoucher, admin::setVoucherActive)
        }
    }
    composable(AdminRoutes.CARRIERS) {
        val admin = adminViewModel(container)
        val carriers by admin.carriers.collectAsStateWithLifecycle()
        AdminFrame(admin) {
            AdminCarriersScreen(carriers, admin::saveCarrier, admin::setCarrierActive)
        }
    }
    composable(AdminRoutes.REPORTS) {
        val admin = adminViewModel(container)
        val orders by admin.orders.collectAsStateWithLifecycle()
        val shops by admin.shops.collectAsStateWithLifecycle()
        val products by admin.products.collectAsStateWithLifecycle()
        val categories by admin.categories.collectAsStateWithLifecycle()
        AdminFrame(admin) {
            AdminReportsScreen(orders, shops, products, categories)
        }
    }
}

@Composable
private fun AdminFrame(admin: ManagementViewModel, content: @Composable () -> Unit) {
    val action by admin.action.collectAsStateWithLifecycle()
    Box {
        content()
        ActionFeedback(action, admin::clearError, admin::retry)
    }
}

@Composable
private fun adminViewModel(container: AppContainer): ManagementViewModel = viewModel(factory = viewModelFactory {
    initializer { ManagementViewModel(container.management, container.products, container.orders, container.vouchers) }
})
