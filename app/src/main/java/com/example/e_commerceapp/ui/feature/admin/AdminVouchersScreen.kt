package com.example.e_commerceapp.ui.feature.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Add
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.core.util.todayIso
import com.example.e_commerceapp.ui.components.Space

@Composable
fun AdminVouchersScreen(
    vouchers: List<Voucher>,
    onSave: (VoucherForm, () -> Unit) -> Unit
) {
    val platformVouchers = vouchers.filter { voucher -> voucher.shopId == null }
    var editing by remember { mutableStateOf<VoucherForm?>(null) }

    Column(Modifier.fillMaxSize().padding(horizontal = Space.page)) {
        FlowRow(Modifier.fillMaxWidth().padding(vertical = Space.gap), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Voucher toàn sàn", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                editing = VoucherForm(startDate = todayIso())
            }) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(8.dp)); Text("Thêm") }
        }
        if (platformVouchers.isEmpty()) {
            AdminEmpty("Chưa có voucher", "Bấm Thêm để tạo voucher toàn sàn.")
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Space.gap)) {
            items(platformVouchers, key = { voucher -> voucher.id }) { voucher ->
                VoucherRow(
                    voucher = voucher,
                    onEdit = { editing = voucherFormOf(voucher) }
                )
            }
        }
    }

    val form = editing
    if (form != null) {
        VoucherDialog(
            initial = form,
            onSave = { filled -> onSave(filled) { editing = null } },
            onDismiss = { editing = null }
        )
    }
}

@Composable
private fun VoucherRow(voucher: Voucher, onEdit: () -> Unit) {
    AdminPanel {
        AdminIcon(Icons.Outlined.LocalOffer)
        Text(voucher.code, style = MaterialTheme.typography.titleLarge)
        Text("Giảm ${money(voucher.value)}", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        AdminSupporting("Đơn tối thiểu ${money(voucher.minOrderValue)}")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        AdminSupporting("Bắt đầu: ${voucher.startDate}")
        AdminSupporting("Kết thúc: ${voucher.endDate}")
        Text("Đã dùng ${voucher.usedCount}/${voucher.usageLimit}", style = MaterialTheme.typography.labelLarge)
        if (voucher.usageLimit > 0 && voucher.usedCount >= 0) {
            LinearProgressIndicator(
                progress = { (voucher.usedCount.toFloat() / voucher.usageLimit).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer)
        }
        val validity = voucherValidity(voucher, todayIso())
        AdminBadge(validity, if (validity == VALID_LABEL) AdminTone.SUCCESS else AdminTone.NEUTRAL)
        AdminAction("Sửa", onClick = onEdit)
    }
}

private const val VALID_LABEL = "Đang hiệu lực"

private fun voucherValidity(voucher: Voucher, today: String): String = when {
    today < voucher.startDate -> "Chưa bắt đầu"
    today > voucher.endDate -> "Đã hết hạn"
    voucher.remaining <= 0 -> "Hết lượt"
    else -> VALID_LABEL
}

@Composable
private fun VoucherDialog(initial: VoucherForm, onSave: (VoucherForm) -> Unit, onDismiss: () -> Unit) {
    var form by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        title = { Text(if (initial.id.isEmpty()) "Tạo voucher toàn sàn" else "Sửa voucher") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FormField("Mã voucher", form.code) { text -> form = form.copy(code = text) }
                FormField("Số tiền giảm (đ)", form.value, isNumber = true) { text -> form = form.copy(value = text) }
                FormField("Đơn tối thiểu (đ)", form.minOrderValue, isNumber = true) { text -> form = form.copy(minOrderValue = text) }
                FormField("Ngày bắt đầu (yyyy-MM-dd)", form.startDate) { text -> form = form.copy(startDate = text) }
                FormField("Ngày kết thúc (yyyy-MM-dd)", form.endDate) { text -> form = form.copy(endDate = text) }
                FormField("Số lượt sử dụng", form.usageLimit, isNumber = true) { text -> form = form.copy(usageLimit = text) }
            }
        },
        confirmButton = { Button(onClick = { onSave(form) }) { Text("Lưu") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
private fun FormField(label: String, value: String, isNumber: Boolean = false, onChange: (String) -> Unit) {
    val keyboard = if (isNumber) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        shape = MaterialTheme.shapes.small,
        singleLine = true,
        keyboardOptions = keyboard,
        modifier = Modifier.fillMaxWidth()
    )
}
