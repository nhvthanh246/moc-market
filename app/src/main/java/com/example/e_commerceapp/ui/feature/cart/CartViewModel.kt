package com.example.e_commerceapp.ui.feature.cart

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.repository.*
import com.example.e_commerceapp.ui.common.ActionViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CheckoutChoices(
    val addressId: String? = null,
    val vouchers: Map<String, Voucher> = emptyMap(),
    val voucherErrors: Map<String, String> = emptyMap(),
    val paymentMethods: Map<String, PaymentMethod> = emptyMap()
)

class CartViewModel(
    private val cartRepository: CartRepository,
    private val orderRepository: OrderRepository,
    accountRepository: AccountRepository,
    private val voucherRepository: VoucherRepository
) : ActionViewModel() {
    val cart = cartRepository.cart
    val account = accountRepository.account
    val addresses = accountRepository.addresses

    private val mutableChoices = MutableStateFlow(CheckoutChoices())
    val choices = mutableChoices.asStateFlow()

    fun add(product: Product, variant: Variant, onResult: (Boolean) -> Unit) {
        runAction {
            check(account.value.signedIn) { "Vui lòng đăng nhập để thêm vào giỏ hàng." }
            val added = cartRepository.add(product, variant)
            onResult(added)
        }
    }

    fun changeQuantity(variantId: String, delta: Int) {
        runAction { cartRepository.changeQuantity(variantId, delta) }
    }

    fun remove(variantId: String) {
        runAction { cartRepository.remove(variantId) }
    }

    fun selectAddress(addressId: String) {
        mutableChoices.value = mutableChoices.value.copy(addressId = addressId)
    }

    fun selectPayment(shopId: String, method: PaymentMethod) {
        val methods = mutableChoices.value.paymentMethods + (shopId to method)
        mutableChoices.value = mutableChoices.value.copy(paymentMethods = methods)
    }

    fun applyVoucher(shopId: String, code: String, subtotal: Long) {
        val current = mutableChoices.value
        if (code.isBlank()) {
            mutableChoices.value = current.copy(
                vouchers = current.vouchers - shopId,
                voucherErrors = current.voucherErrors - shopId
            )
            return
        }
        viewModelScope.launch {
            try {
                val voucher = voucherRepository.validate(code.trim(), shopId, subtotal)
                val latest = mutableChoices.value
                mutableChoices.value = latest.copy(
                    vouchers = latest.vouchers + (shopId to voucher),
                    voucherErrors = latest.voucherErrors - shopId
                )
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (exception: IllegalStateException) {
                val latest = mutableChoices.value
                mutableChoices.value = latest.copy(
                    vouchers = latest.vouchers - shopId,
                    voucherErrors = latest.voucherErrors + (shopId to (exception.message ?: "Mã không hợp lệ."))
                )
            }
        }
    }

    fun checkout(onSuccess: () -> Unit) {
        val current = mutableChoices.value
        val addressStillExists = addresses.value.any { address -> address.id == current.addressId }
        val options = CheckoutOptions(
            addressId = if (addressStillExists) current.addressId else null,
            voucherCodes = current.vouchers.mapValues { entry -> entry.value.code },
            paymentMethods = current.paymentMethods
        )
        runAction {
            check(account.value.signedIn) { "Vui lòng đăng nhập để đặt hàng." }
            orderRepository.checkout(options)
            cartRepository.refresh()
            mutableChoices.value = CheckoutChoices()
            onSuccess()
        }
    }
}
