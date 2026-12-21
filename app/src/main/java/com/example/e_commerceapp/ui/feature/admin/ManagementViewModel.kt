package com.example.e_commerceapp.ui.feature.admin

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import com.example.e_commerceapp.ui.common.ActionViewModel

class ManagementViewModel(
    private val management: ManagementRepository,
    private val productRepository: ProductRepository,
    orderRepository: OrderRepository,
    private val voucherRepository: VoucherRepository
) : ActionViewModel() {
    val users = management.users
    val carriers = management.carriers
    val shops = productRepository.shops
    val products = productRepository.products
    val categories = productRepository.categories
    val orders = orderRepository.orders
    val vouchers = voucherRepository.vouchers

    fun setUserLocked(email: String, locked: Boolean) {
        runAction { management.setUserLocked(email, locked) }
    }

    fun setShopStatus(shopId: String, status: ShopStatus) {
        runAction { productRepository.setShopStatus(shopId, status) }
    }

    fun saveCategory(id: String, name: String, parentId: String?, commissionPercent: String, onSaved: () -> Unit) {
        runAction {
            val rate = parseCommissionPercent(commissionPercent)
            productRepository.saveCategory(Category(id = id, name = name, parentId = parentId, commissionRate = rate))
            onSaved()
        }
    }

    fun saveVoucher(form: VoucherForm, onSaved: () -> Unit) {
        runAction {
            voucherRepository.saveVoucher(voucherFromForm(form))
            onSaved()
        }
    }

    fun setVoucherActive(voucherId: String, active: Boolean) {
        runAction { voucherRepository.setVoucherActive(voucherId, active) }
    }

    fun saveCarrier(id: String, name: String, active: Boolean, onSaved: () -> Unit) {
        runAction {
            management.saveCarrier(ShippingCarrier(id = id, name = name, active = active))
            onSaved()
        }
    }

    fun setCarrierActive(carrierId: String, active: Boolean) {
        runAction { management.setCarrierActive(carrierId, active) }
    }
}
