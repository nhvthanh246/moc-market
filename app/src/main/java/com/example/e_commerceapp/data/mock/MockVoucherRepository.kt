package com.example.e_commerceapp.data.mock

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.todayIso
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.flow.asStateFlow

class MockVoucherRepository(private val store: MockStore) : VoucherRepository {
    override val vouchers = store.vouchers.asStateFlow()

    override suspend fun validate(code: String, shopId: String, subtotal: Long): Voucher {
        val voucher = store.vouchers.value.find { item -> item.code.equals(code.trim(), ignoreCase = true) }
        checkNotNull(voucher) { "Mã voucher $code không tồn tại." }
        check(voucher.active) { "Voucher ${voucher.code} đã ngừng áp dụng." }
        check(voucher.shopId == null || voucher.shopId == shopId) {
            "Voucher ${voucher.code} không áp dụng cho gian hàng này."
        }
        val today = todayIso()
        check(today >= voucher.startDate && today <= voucher.endDate) {
            "Voucher ${voucher.code} ngoài thời gian hiệu lực."
        }
        check(voucher.remaining > 0) { "Voucher ${voucher.code} đã hết lượt sử dụng." }
        check(subtotal >= voucher.minOrderValue) {
            "Đơn chưa đạt giá trị tối thiểu để dùng voucher ${voucher.code}."
        }
        return voucher
    }

    override suspend fun saveVoucher(voucher: Voucher) {
        val code = voucher.code.trim().uppercase()
        check(code.isNotEmpty()) { "Vui lòng nhập mã voucher." }
        check(voucher.value > 0) { "Giá trị giảm phải lớn hơn 0." }
        check(voucher.type != DiscountType.PERCENT || voucher.value <= 100) { "Phần trăm giảm tối đa 100." }
        check(voucher.endDate > voucher.startDate) { "Ngày kết thúc phải sau ngày bắt đầu." }
        check(voucher.usageLimit > 0) { "Số lượt sử dụng phải lớn hơn 0." }
        check(store.vouchers.value.none { item -> item.code.equals(code, ignoreCase = true) && item.id != voucher.id }) {
            "Mã voucher đã tồn tại."
        }
        val cleaned = voucher.copy(code = code)
        store.vouchers.value = if (voucher.id.isBlank()) {
            store.vouchers.value + cleaned.copy(id = store.newId("v"))
        } else {
            store.vouchers.value.map { item -> if (item.id == voucher.id) cleaned else item }
        }
    }

    override suspend fun setVoucherActive(voucherId: String, active: Boolean) {
        store.vouchers.value = store.vouchers.value.map { item ->
            if (item.id == voucherId) item.copy(active = active) else item
        }
    }
}
