package com.example.e_commerceapp.ui.feature.seller

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.core.util.todayIso
import com.example.e_commerceapp.ui.components.EmptyState
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults
import com.example.e_commerceapp.ui.components.Space

@Composable
fun SellerVouchersScreen(
    vouchers: List<Voucher>,
    onAddVoucher: () -> Unit,
    onEditVoucher: (String) -> Unit,
    onSetActive: (String, Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Space.page),
        verticalArrangement = Arrangement.spacedBy(Space.gap)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Voucher của shop", style = MaterialTheme.typography.headlineSmall)
                Button(onClick = onAddVoucher) { Text("Tạo mới") }
            }
        }
        if (vouchers.isEmpty()) {
            item { EmptyState("Chưa có voucher", "Tạo voucher để thu hút khách mua hàng.") }
        }
        items(vouchers, key = { voucher -> voucher.id }) { voucher ->
            VoucherCard(
                voucher = voucher,
                onEdit = { onEditVoucher(voucher.id) },
                onSetActive = { active -> onSetActive(voucher.id, active) }
            )
        }
    }
}

@Composable
private fun VoucherCard(voucher: Voucher, onEdit: () -> Unit, onSetActive: (Boolean) -> Unit) {
    Card(colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.fillMaxWidth().padding(Space.md), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(voucher.code, style = MaterialTheme.typography.titleMedium)
                    Text(voucherDiscountText(voucher))
                }
                Switch(checked = voucher.active, onCheckedChange = onSetActive)
            }
            Text("Đơn tối thiểu: ${money(voucher.minOrderValue)}", style = MaterialTheme.typography.bodySmall)
            Text("Hiệu lực: ${voucher.startDate} đến ${voucher.endDate}", style = MaterialTheme.typography.bodySmall)
            Text(
                "Còn ${voucher.remaining}/${voucher.usageLimit} lượt • ${if (voucher.active) "Đang áp dụng" else "Đã tắt"}",
                style = MaterialTheme.typography.bodySmall
            )
            TextButton(onClick = onEdit) { Text("Sửa") }
        }
    }
}

private fun voucherDiscountText(voucher: Voucher): String {
    val maxDiscount = voucher.maxDiscount
    if (voucher.type == DiscountType.PERCENT && maxDiscount != null) {
        return "${voucher.description}, tối đa ${money(maxDiscount)}"
    }
    return voucher.description
}

@Composable
fun SellerVoucherFormScreen(voucher: Voucher?, onSave: (Voucher) -> Unit) {
    var code by rememberSaveable { mutableStateOf(voucher?.code ?: "") }
    var type by rememberSaveable { mutableStateOf(voucher?.type ?: DiscountType.FIXED) }
    var value by rememberSaveable { mutableStateOf(voucher?.value?.toString() ?: "") }
    var maxDiscount by rememberSaveable { mutableStateOf(voucher?.maxDiscount?.toString() ?: "") }
    var minOrder by rememberSaveable { mutableStateOf(voucher?.minOrderValue?.toString() ?: "0") }
    var startDate by rememberSaveable { mutableStateOf(voucher?.startDate ?: todayIso()) }
    var endDate by rememberSaveable { mutableStateOf(voucher?.endDate ?: "") }
    var usageLimit by rememberSaveable { mutableStateOf(voucher?.usageLimit?.toString() ?: "100") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.page),
        verticalArrangement = Arrangement.spacedBy(Space.gap)
    ) {
        Text(if (voucher == null) "Tạo voucher" else "Sửa voucher", style = MaterialTheme.typography.headlineSmall)
        VoucherField("Mã voucher", code) { code = it }
        Text("Loại giảm giá")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = type == DiscountType.FIXED, onClick = { type = DiscountType.FIXED }, label = { Text("Số tiền") })
            FilterChip(selected = type == DiscountType.PERCENT, onClick = { type = DiscountType.PERCENT }, label = { Text("Phần trăm") })
        }
        val valueLabel = if (type == DiscountType.FIXED) "Số tiền giảm (đ)" else "Phần trăm giảm (1-100)"
        VoucherField(valueLabel, value, isNumber = true) { value = it }
        if (type == DiscountType.PERCENT) {
            VoucherField("Giảm tối đa (đ, để trống = không giới hạn)", maxDiscount, isNumber = true) { maxDiscount = it }
        }
        VoucherField("Giá trị đơn tối thiểu (đ)", minOrder, isNumber = true) { minOrder = it }
        VoucherField("Ngày bắt đầu (yyyy-MM-dd)", startDate) { startDate = it }
        VoucherField("Ngày kết thúc (yyyy-MM-dd)", endDate) { endDate = it }
        VoucherField("Số lượt sử dụng", usageLimit, isNumber = true) { usageLimit = it }

        Button(
            onClick = {
                val saved = Voucher(
                    id = voucher?.id ?: "",
                    code = code,
                    shopId = voucher?.shopId,
                    type = type,
                    value = value.trim().toLongOrNull() ?: 0,
                    maxDiscount = if (type == DiscountType.PERCENT) maxDiscount.trim().toLongOrNull() else null,
                    minOrderValue = minOrder.trim().toLongOrNull() ?: 0,
                    startDate = startDate.trim(),
                    endDate = endDate.trim(),
                    usageLimit = usageLimit.trim().toIntOrNull() ?: 0,
                    usedCount = voucher?.usedCount ?: 0,
                    active = voucher?.active ?: true
                )
                onSave(saved)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Lưu voucher")
        }
    }
}

@Composable
private fun VoucherField(label: String, value: String, isNumber: Boolean = false, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = if (isNumber) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        modifier = Modifier.fillMaxWidth()
    )
}
