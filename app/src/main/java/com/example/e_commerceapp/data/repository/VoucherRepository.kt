package com.example.e_commerceapp.data.repository

import com.example.e_commerceapp.core.model.*
import kotlinx.coroutines.flow.StateFlow

interface VoucherRepository {
    val vouchers: StateFlow<List<Voucher>>

    suspend fun validate(code: String, shopId: String, subtotal: Long): Voucher

    suspend fun saveVoucher(voucher: Voucher)
    suspend fun setVoucherActive(voucherId: String, active: Boolean)
    suspend fun refresh() {}
}
