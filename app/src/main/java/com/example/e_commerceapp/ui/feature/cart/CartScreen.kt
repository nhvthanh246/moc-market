package com.example.e_commerceapp.ui.feature.cart

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.ui.components.*
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

class CartActions(
    val changeQuantity: (String, Int) -> Unit,
    val remove: (String) -> Unit,
    val selectAddress: (String) -> Unit,
    val selectPayment: (String, PaymentMethod) -> Unit,
    val applyVoucher: (shopId: String, code: String, subtotal: Long) -> Unit,
    val openAddresses: () -> Unit,
    val checkout: () -> Unit
)

@Composable
fun CartScreen(
    cartItems: List<CartItem>,
    addresses: List<Address>,
    choices: CheckoutChoices,
    actions: CartActions
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val groups = buildShopGroups(cartItems, choices.vouchers)
    val selectedAddress = addresses.find { address -> address.id == choices.addressId }
        ?: addresses.find { address -> address.isDefault }

    if (confirm) {
        ConfirmCheckoutDialog(
            address = selectedAddress,
            orderCount = groups.size,
            total = grandTotal(groups),
            onConfirm = {
                confirm = false
                actions.checkout()
            },
            onDismiss = { confirm = false }
        )
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = Space.page, end = Space.page, top = Space.md, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                    Text("Giỏ hàng", style = MaterialTheme.typography.headlineMedium)
                    if (cartItems.isNotEmpty()) {
                        Text(
                            "${cartItems.sumOf { it.quantity }} sản phẩm từ ${groups.size} gian hàng",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (cartItems.isEmpty()) {
                item { EmptyState("Giỏ hàng đang trống", "Khám phá sản phẩm và thêm món bạn thích.") }
            } else {
                item { AddressPicker(addresses, selectedAddress, actions.selectAddress, actions.openAddresses) }
                for (group in groups) {
                    item(key = "shop-" + group.shopId) {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                            Text(
                                group.shopName,
                                modifier = Modifier.fillMaxWidth().padding(Space.sm),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    items(group.lines, key = { line -> line.variant.id }) { line ->
                        CartLineCard(line, actions.changeQuantity, actions.remove)
                    }
                    item(key = "checkout-" + group.shopId) {
                        ShopCheckoutCard(
                            group = group,
                            appliedVoucher = choices.vouchers[group.shopId],
                            voucherError = choices.voucherErrors[group.shopId],
                            paymentMethod = choices.paymentMethods[group.shopId] ?: PaymentMethod.COD,
                            actions = actions
                        )
                    }
                }
            }
        }
        if (cartItems.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.page, vertical = Space.sm),
                    verticalArrangement = Arrangement.spacedBy(Space.xs)
                ) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                        Text("Tổng thanh toán", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(money(grandTotal(groups)), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        "${groups.size} đơn hàng, mỗi gian hàng một đơn",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { confirm = true },
                        enabled = selectedAddress != null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = MarketComponentDefaults.primaryButtonColors()
                    ) { Text("Đặt hàng") }
                }
            }
        }
    }
}

@Composable
private fun CartLineCard(line: CartItem, changeQuantity: (String, Int) -> Unit, remove: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = MarketComponentDefaults.cardColors(),
        border = MarketComponentDefaults.cardBorder()
    ) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                VariantArtwork(line.product, line.variant, Modifier.size(80.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                    Text(line.product.name, style = MaterialTheme.typography.titleMedium)
                    Text(line.variant.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(line.variant.price), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = MarketComponentDefaults.cardBorder()
                ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { changeQuantity(line.variant.id, -1) },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("−") }
                    Text(line.quantity.toString(), modifier = Modifier.animateContentSize().widthIn(min = 32.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                    TextButton(
                        onClick = { changeQuantity(line.variant.id, 1) },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("+") }
                }
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = { remove(line.variant.id) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Xóa", fontWeight = FontWeight.SemiBold) }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MoneyRow("Tạm tính", money(line.variant.price * line.quantity), bold = true)
        }
    }
}

@Composable
private fun AddressPicker(
    addresses: List<Address>,
    selectedAddress: Address?,
    onSelect: (String) -> Unit,
    openAddresses: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = MarketComponentDefaults.cardColors(),
        border = MarketComponentDefaults.cardBorder()
    ) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text("Địa chỉ nhận hàng", style = MaterialTheme.typography.titleMedium)
            if (addresses.isEmpty()) {
                Text("Bạn chưa có địa chỉ nào. Hãy thêm địa chỉ để đặt hàng.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            addresses.forEach { address ->
                val selected = address.id == selectedAddress?.id
                Surface(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = selected, role = Role.RadioButton) { onSelect(address.id) },
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        Modifier.padding(Space.sm),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(Space.sm)
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = null,
                            modifier = Modifier.padding(top = Space.xxs),
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MaterialTheme.colorScheme.primary,
                                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                            Text(address.label + if (address.isDefault) " (mặc định)" else "", style = MaterialTheme.typography.titleSmall)
                            Text(address.recipientName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(address.phone, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(address.line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            TextButton(onClick = openAddresses) { Text("Quản lý sổ địa chỉ") }
        }
    }
}

@Composable
private fun ShopCheckoutCard(
    group: ShopGroupSummary,
    appliedVoucher: Voucher?,
    voucherError: String?,
    paymentMethod: PaymentMethod,
    actions: CartActions
) {
    var code by rememberSaveable(group.shopId) { mutableStateOf(appliedVoucher?.code ?: "") }
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = MarketComponentDefaults.cardColors(),
        border = MarketComponentDefaults.cardBorder()
    ) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Text("Ưu đãi và thanh toán", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase() },
                    label = { Text("Mã voucher") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    colors = MarketComponentDefaults.inputColors()
                )
                Button(onClick = { actions.applyVoucher(group.shopId, code, group.subtotal) }) { Text("Áp dụng") }
            }
            if (voucherError != null) {
                Text(voucherError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (appliedVoucher != null) {
                Text("Đã áp dụng ${appliedVoucher.code}: ${appliedVoucher.description}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }
            PaymentMethodPicker(paymentMethod) { method -> actions.selectPayment(group.shopId, method) }
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                MoneyRow("Tiền hàng", money(group.subtotal))
                MoneyRow("Phí vận chuyển", money(group.shippingFee))
                MoneyRow("Giảm giá", "−" + money(group.discount))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MoneyRow("Thành tiền", money(group.total), bold = true)
            }
        }
    }
}

@Composable
private fun PaymentMethodPicker(selected: PaymentMethod, onSelect: (PaymentMethod) -> Unit) {
    Text("Phương thức thanh toán", style = MaterialTheme.typography.titleSmall)
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        PaymentMethod.entries.forEach { method ->
            val isSelected = method == selected
            Surface(
                modifier = Modifier.fillMaxWidth().selectable(selected = isSelected, role = Role.RadioButton) { onSelect(method) },
                shape = MaterialTheme.shapes.small,
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(Modifier.padding(Space.xs), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = isSelected, onClick = null)
                    Text(method.label, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun ConfirmCheckoutDialog(
    address: Address?,
    orderCount: Int,
    total: Long,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Xác nhận đặt hàng?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text("Giao đến: ${address?.fullText ?: "chưa chọn"}")
                Text("$orderCount đơn hàng")
                Text(money(total), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Đặt hàng") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Quay lại") } }
    )
}
