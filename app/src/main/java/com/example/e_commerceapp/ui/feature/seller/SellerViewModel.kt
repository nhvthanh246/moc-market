package com.example.e_commerceapp.ui.feature.seller

import androidx.lifecycle.viewModelScope
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import com.example.e_commerceapp.ui.common.ActionViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

fun findShopOf(shops: List<Shop>, email: String): Shop? =
    shops.find { shop -> shop.ownerEmail.equals(email, ignoreCase = true) }

fun isIsoDate(text: String): Boolean = Regex("\\d{4}-\\d{2}-\\d{2}").matches(text)

class SellerViewModel(
    private val productRepository: ProductRepository,
    private val orderRepository: OrderRepository,
    private val voucherRepository: VoucherRepository,
    managementRepository: ManagementRepository,
    accountRepository: AccountRepository
) : ActionViewModel() {
    val products = productRepository.products
    val stockUsed = productRepository.stockUsed
    val categories = productRepository.categories
    val orders = orderRepository.orders
    val vouchers = voucherRepository.vouchers
    val carriers = managementRepository.carriers
    val account = accountRepository.account

    val shop: StateFlow<Shop?> = combine(productRepository.shops, accountRepository.account) { shops, account ->
        findShopOf(shops, account.profile.email)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        findShopOf(productRepository.shops.value, accountRepository.account.value.profile.email)
    )

    fun registerShop(name: String, description: String) {
        val email = account.value.profile.email
        runAction { productRepository.registerShop(email, name, description) }
    }

    fun updateShop(name: String, description: String, onSuccess: () -> Unit) {
        val currentShop = shop.value ?: return
        runAction {
            productRepository.updateShop(currentShop.copy(name = name, description = description))
            onSuccess()
        }
    }

    fun saveProduct(product: Product, onSuccess: () -> Unit) {
        val currentShop = shop.value ?: return
        val used = stockUsed.value
        runAction {
            check(product.variants.all { variant -> variant.stock >= 0 }) { "Tồn kho không được âm." }
            val variants = product.variants.map { variant ->
                val sold = if (variant.id.isBlank()) 0 else used[variant.id] ?: 0
                variant.copy(stock = variant.stock + sold)
            }
            productRepository.saveProduct(product.copy(shopId = currentShop.id, variants = variants))
            onSuccess()
        }
    }

    fun setProductStatus(productId: String, status: ProductStatus) {
        runAction { productRepository.setProductStatus(productId, status) }
    }

    fun setAvailableStock(variantId: String, available: Int) {
        runAction { productRepository.setAvailableStock(variantId, available) }
    }

    fun confirmOrder(orderId: String) {
        runAction { orderRepository.confirm(orderId) }
    }

    fun rejectOrder(orderId: String, reason: String) {
        runAction {
            check(reason.isNotBlank()) { "Vui lòng nhập lý do từ chối." }
            orderRepository.reject(orderId, reason.trim())
        }
    }

    fun shipOrder(orderId: String, carrierId: String, trackingCode: String) {
        runAction {
            check(carrierId.isNotBlank()) { "Vui lòng chọn đơn vị vận chuyển." }
            check(trackingCode.isNotBlank()) { "Vui lòng nhập mã vận đơn." }
            orderRepository.ship(orderId, carrierId, trackingCode.trim())
        }
    }

    fun markDelivered(orderId: String) {
        runAction { orderRepository.markDelivered(orderId) }
    }

    fun saveVoucher(voucher: Voucher, onSuccess: () -> Unit) {
        val currentShop = shop.value ?: return
        runAction {
            check(isIsoDate(voucher.startDate) && isIsoDate(voucher.endDate)) { "Ngày phải có dạng yyyy-MM-dd, ví dụ 2026-12-31." }
            check(voucher.usageLimit >= voucher.usedCount) { "Số lượt không được nhỏ hơn số lượt đã dùng (${voucher.usedCount})." }
            voucherRepository.saveVoucher(voucher.copy(shopId = currentShop.id))
            onSuccess()
        }
    }

    fun setVoucherActive(voucherId: String, active: Boolean) {
        runAction { voucherRepository.setVoucherActive(voucherId, active) }
    }
}
