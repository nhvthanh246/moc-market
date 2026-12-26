package com.example.e_commerceapp.ui.feature.seller

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.ui.components.EmptyState
import com.example.e_commerceapp.ui.components.MoneyRow
import com.example.e_commerceapp.ui.components.OrderStatusBadge
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults
import com.example.e_commerceapp.ui.components.Space

@Composable
fun SellerOrdersScreen(
    orders: List<Order>,
    carriers: List<ShippingCarrier>,
    onConfirm: (String) -> Unit,
    onReject: (String, String) -> Unit,
    onShip: (String, String, String) -> Unit,
    onMarkDelivered: (String) -> Unit,
    onMarkFailed: (String) -> Unit = {}
) {
    var failingOrderId by remember { mutableStateOf<String?>(null) }
    var selectedStatus by rememberSaveable { mutableStateOf(OrderStatus.PENDING) }
    var rejectingOrderId by remember { mutableStateOf<String?>(null) }
    var shippingOrderId by remember { mutableStateOf<String?>(null) }

    val visibleOrders = orders.filter { order -> order.status == selectedStatus }

    Column(Modifier.fillMaxSize()) {
        StatusFilter(orders, selectedStatus) { status -> selectedStatus = status }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(Space.page),
            verticalArrangement = Arrangement.spacedBy(Space.gap)
        ) {
            if (visibleOrders.isEmpty()) {
                item { EmptyState("Không có đơn", "Chưa có đơn nào ở trạng thái \"${selectedStatus.label}\".") }
            }
            items(visibleOrders, key = { order -> order.id }) { order ->
                SellerOrderCard(
                    order = order,
                    onConfirm = { onConfirm(order.id) },
                    onReject = { rejectingOrderId = order.id },
                    onShip = { shippingOrderId = order.id },
                    onMarkDelivered = { onMarkDelivered(order.id) },
                    onMarkFailed = { failingOrderId = order.id }
                )
            }
        }
    }

    val rejectId = rejectingOrderId
    if (rejectId != null) {
        RejectDialog(
            orderId = rejectId,
            onDismiss = { rejectingOrderId = null },
            onSubmit = { reason ->
                onReject(rejectId, reason)
                rejectingOrderId = null
            }
        )
    }
    val failId = failingOrderId
    if (failId != null) {
        AlertDialog(
            onDismissRequest = { failingOrderId = null },
            title = { Text("Giao thất bại đơn $failId?") },
            text = { Text("Đơn sẽ chuyển sang trạng thái \"Giao thất bại\" và số lượng tồn kho được hoàn lại.") },
            confirmButton = {
                TextButton(onClick = {
                    onMarkFailed(failId)
                    failingOrderId = null
                }) { Text("Xác nhận") }
            },
            dismissButton = { TextButton(onClick = { failingOrderId = null }) { Text("Hủy") } }
        )
    }
    val shipId = shippingOrderId
    if (shipId != null) {
        ShipDialog(
            orderId = shipId,
            carriers = carriers,
            onDismiss = { shippingOrderId = null },
            onSubmit = { carrierId, trackingCode ->
                onShip(shipId, carrierId, trackingCode)
                shippingOrderId = null
            }
        )
    }
}

@Composable
private fun StatusFilter(orders: List<Order>, selected: OrderStatus, onSelect: (OrderStatus) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Space.page),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (status in OrderStatus.entries) {
            val count = orders.count { order -> order.status == status }
            FilterChip(
                selected = status == selected,
                onClick = { onSelect(status) },
                label = { Text("${status.label} ($count)") },
                shape = MaterialTheme.shapes.small,
                colors = MarketComponentDefaults.filterChipColors()
            )
        }
    }
}

@Composable
private fun SellerOrderCard(
    order: Order,
    onConfirm: () -> Unit,
    onReject: () -> Unit,
    onShip: () -> Unit,
    onMarkDelivered: () -> Unit,
    onMarkFailed: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth(), colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.fillMaxWidth().padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Đơn ${order.id}", style = MaterialTheme.typography.titleMedium)
                OrderStatusBadge(order.status)
            }
            Text("Ngày đặt: ${order.date}", style = MaterialTheme.typography.bodySmall)
            if (order.customerEmail.isNotBlank()) {
                Text("Khách: ${order.customerEmail}", style = MaterialTheme.typography.bodySmall)
            }
            Text("Giao đến: ${order.address}", style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            for (item in order.items) {
                Text("• ${item.name} (${item.variant}) x${item.quantity} — ${money(item.lineTotal)}")
            }
            HorizontalDivider()
            OrderMoneyLine("Tiền hàng", money(order.subtotal))
            OrderMoneyLine("Phí vận chuyển", money(order.shippingFee))
            if (order.discount > 0) {
                val code = if (order.voucherCode != null) " (${order.voucherCode})" else ""
                OrderMoneyLine("Giảm giá$code", "-" + money(order.discount))
            }
            MoneyRow("Tổng cộng", money(order.total), bold = true)
            Text(
                "Thanh toán: ${order.paymentMethod.label} • ${order.paymentStatus.label}",
                style = MaterialTheme.typography.bodySmall
            )
            val shipment = order.shipment
            if (shipment != null) {
                Text("Vận chuyển: ${shipment.carrierName} • Mã ${shipment.trackingCode}", style = MaterialTheme.typography.bodySmall)
            }
            OrderActions(order.status, onConfirm, onReject, onShip, onMarkDelivered, onMarkFailed)
        }
    }
}

@Composable
private fun OrderMoneyLine(title: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title)
        Text(value)
    }
}

@Composable
private fun OrderActions(
    status: OrderStatus,
    onConfirm: () -> Unit,
    onReject: () -> Unit,
    onShip: () -> Unit,
    onMarkDelivered: () -> Unit,
    onMarkFailed: () -> Unit
) {
    if (status == OrderStatus.PENDING) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onConfirm) { Text("Xác nhận") }
            OutlinedButton(onClick = onReject) { Text("Từ chối") }
        }
    } else if (status == OrderStatus.CONFIRMED) {
        Button(onClick = onShip) { Text("Bàn giao vận chuyển") }
    } else if (status == OrderStatus.SHIPPING) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onMarkDelivered) { Text("Đã giao") }
            OutlinedButton(onClick = onMarkFailed) { Text("Giao thất bại") }
        }
    }
}

@Composable
private fun RejectDialog(orderId: String, onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Từ chối đơn $orderId") },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Lý do (ví dụ: hết hàng)") },
                minLines = 2
            )
        },
        confirmButton = { TextButton(onClick = { onSubmit(reason) }) { Text("Từ chối đơn") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
private fun ShipDialog(
    orderId: String,
    carriers: List<ShippingCarrier>,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var carrierId by remember { mutableStateOf(carriers.firstOrNull()?.id ?: "") }
    var trackingCode by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bàn giao đơn $orderId") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Đơn vị vận chuyển")
                if (carriers.isEmpty()) {
                    Text("Chưa có đơn vị vận chuyển nào.", color = MaterialTheme.colorScheme.error)
                }
                for (carrier in carriers) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .selectable(selected = carrier.id == carrierId, onClick = { carrierId = carrier.id }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = carrier.id == carrierId, onClick = { carrierId = carrier.id })
                        Text(carrier.name)
                    }
                }
                OutlinedTextField(
                    value = trackingCode,
                    onValueChange = { trackingCode = it },
                    label = { Text("Mã vận đơn") },
                    singleLine = true
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSubmit(carrierId, trackingCode) }) { Text("Bàn giao") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}
