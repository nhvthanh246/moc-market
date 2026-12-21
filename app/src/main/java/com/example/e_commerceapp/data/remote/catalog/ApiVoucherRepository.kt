package com.example.e_commerceapp.data.remote.catalog

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.CancellationException

class ApiVoucherRepository(private val client: ApiClient, scope: CoroutineScope) : VoucherRepository {
    private val api = client.create<CatalogApi>()
    private val voucherState = MutableStateFlow<List<Voucher>>(emptyList())

    private var raw: Map<String, VoucherDto> = emptyMap()

    override val vouchers: StateFlow<List<Voucher>> = voucherState.asStateFlow()

    init {
        scope.launch {
            client.session.token.collectLatest {
                try {
                    refresh()
                } catch (exception: CancellationException) {
                    throw exception
                } catch (ignored: Exception) {
                }
            }
        }
    }

    override suspend fun refresh() {
        val list = client.call { api.vouchers() }.toMutableList()
        if (client.session.token.value != null) {
            val me = quietly { api.me() }
            if (me?.shop != null) list += quietly { api.sellerVouchers() }.orEmpty()
            if (me?.role == "admin") list += quietly { api.adminVouchers() }.orEmpty()
        }
        val byId = LinkedHashMap<Long, VoucherDto>()
        list.forEach { voucher -> byId[voucher.id] = voucher }
        raw = byId.values.associateBy { voucher -> voucher.id.toString() }
        voucherState.value = byId.values.map { voucher -> voucher.toVoucher() }
    }

    private suspend fun <T> quietly(block: suspend () -> T): T? = try {
        client.call { block() }
    } catch (exception: CancellationException) {
        throw exception
    } catch (ignored: IllegalStateException) {
        null
    }

    override suspend fun validate(code: String, shopId: String, subtotal: Long): Voucher {
        check(code.isNotBlank()) { "Vui lòng nhập mã voucher." }
        val body = ValidateVoucherBody(code.trim(), idToLong(shopId, "gian hàng"), subtotal)
        return client.call { api.validateVoucher(body) }.voucher.toVoucher()
    }

    override suspend fun saveVoucher(voucher: Voucher) {
        check(voucher.code.isNotBlank()) { "Vui lòng nhập mã voucher." }
        val old = raw[voucher.id]
        val body = voucher.toBody(refundUsageOnCancel = old?.refundUsageOnCancel ?: true)
        val isShopVoucher = voucher.shopId != null
        if (voucher.id.isBlank()) {
            client.call { if (isShopVoucher) api.createSellerVoucher(body) else api.createAdminVoucher(body) }
        } else {
            val id = idToLong(voucher.id, "voucher")
            client.call { if (isShopVoucher) api.updateSellerVoucher(id, body) else api.updateAdminVoucher(id, body) }
        }
        refresh()
    }

    override suspend fun setVoucherActive(voucherId: String, active: Boolean) {
        val voucher = raw[voucherId]
        checkNotNull(voucher) { "Không tìm thấy voucher." }
        if (voucher.isActive == active) return
        val body = voucher.toBody(active)
        client.call {
            if (voucher.shopId != null) api.updateSellerVoucher(voucher.id, body) else api.updateAdminVoucher(voucher.id, body)
        }
        refresh()
    }
}
