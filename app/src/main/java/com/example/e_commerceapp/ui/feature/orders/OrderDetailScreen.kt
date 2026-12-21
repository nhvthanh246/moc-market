package com.example.e_commerceapp.ui.feature.orders

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.ui.components.*
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

class OrderDetailActions(
    val cancel: (orderId: String) -> Unit,
    val complete: (orderId: String) -> Unit,
    val rate: (orderId: String, variantId: String, stars: Int) -> Unit,
    val addReview: (orderId: String, variantId: String, comment: String, onSuccess: () -> Unit) -> Unit
)

@Composable
fun OrderDetailScreen(order: Order?, reviews: List<Review>, actions: OrderDetailActions, products: List<Product> = emptyList()) {
    if (order == null) {
        EmptyState("Không tìm thấy đơn hàng", "Vui lòng quay lại.")
        return
    }
    var confirmCancel by rememberSaveable { mutableStateOf(false) }
    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text("Hủy đơn hàng?") },
            text = { Text("Số lượng tồn kho và lượt dùng voucher sẽ được hoàn lại.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmCancel = false
                    actions.cancel(order.id)
                }) { Text("Hủy đơn") }
            },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Giữ đơn") } }
        )
    }

    LazyColumn(contentPadding = PaddingValues(start = Space.page, end = Space.page, top = Space.lg, bottom = Space.xl), verticalArrangement = Arrangement.spacedBy(Space.lg)) {
        item { OrderHeader(order) }
        item { ShippingSection(order) }
        item { Text(order.shop, style = MaterialTheme.typography.titleLarge) }
        items(order.items, key = { item -> item.variantId }) { item ->
            OrderItemCard(order, item, reviews, actions, products)
        }
        item { PaymentSection(order) }
        item { OrderButtons(order, actions, onCancelClick = { confirmCancel = true }) }
    }
}

@Composable
private fun OrderHeader(order: Order) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text("Chi tiết đơn hàng", style = MaterialTheme.typography.headlineMedium)
        Text(order.id, style = MaterialTheme.typography.titleMedium)
        Text("Ngày đặt: ${order.date}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OrderStatusBadge(order.status)
        val reason = order.cancelReason
        if (order.status == OrderStatus.CANCELLED && reason != null) {
            Text("Lý do hủy: $reason", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ShippingSection(order: Order) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = MarketComponentDefaults.cardColors(),
        border = MarketComponentDefaults.cardBorder()
    ) {
      Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text("Địa chỉ nhận hàng", style = MaterialTheme.typography.titleMedium)
        Text(order.address, style = MaterialTheme.typography.bodyMedium)
        val shipment = order.shipment
        if (shipment != null) {
            Spacer(Modifier.height(8.dp))
            Text("Vận chuyển", style = MaterialTheme.typography.titleMedium)
            Text("Đơn vị: ${shipment.carrierName}")
            Text("Mã vận đơn: ${shipment.trackingCode}")
        }
      }
    }
}

@Composable
private fun PaymentSection(order: Order) {
    Card(modifier = Modifier.fillMaxWidth(), colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text("Thanh toán", style = MaterialTheme.typography.titleMedium)
            Text("${order.paymentMethod.label} • ${order.paymentStatus.label}")
            MoneyRow("Tiền hàng", money(order.subtotal))
            MoneyRow("Phí vận chuyển", money(order.shippingFee))
            val voucherName = order.voucherCode ?: "không dùng"
            MoneyRow("Giảm giá (voucher: $voucherName)", "−" + money(order.discount))
            MoneyRow("Tổng tiền", money(order.total), bold = true)
        }
    }
}

@Composable
private fun OrderButtons(order: Order, actions: OrderDetailActions, onCancelClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (order.status == OrderStatus.DELIVERED) {
            Button(onClick = { actions.complete(order.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = MarketComponentDefaults.primaryButtonColors()) {
                Text("Đã nhận hàng")
            }
        }
        if (order.status.canCancel) {
            OutlinedButton(onClick = onCancelClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Hủy đơn hàng")
            }
        }
        if (order.status == OrderStatus.COMPLETED) {
            Text("Đơn đã hoàn thành. Bạn có thể chấm sao và bình luận cho từng sản phẩm ở trên.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun OrderItemCard(order: Order, item: OrderItem, reviews: List<Review>, actions: OrderDetailActions, products: List<Product>) {
    Card(modifier = Modifier.fillMaxWidth(), colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Surface(
                    modifier = Modifier.size(72.dp),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    OrderItemArtwork(item, products, Modifier.fillMaxSize())
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                    Text("${item.variant} × ${item.quantity}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(item.lineTotal), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (order.status == OrderStatus.COMPLETED) {
                HorizontalDivider()
                RatingSection(item) { stars -> actions.rate(order.id, item.variantId, stars) }
                val itemReviews = reviews.filter { review -> review.orderId == order.id && review.variantId == item.variantId }
                CommentSection(itemReviews) { comment, onSuccess ->
                    actions.addReview(order.id, item.variantId, comment, onSuccess)
                }
            }
        }
    }
}

@Composable
private fun RatingSection(item: OrderItem, submit: (Int) -> Unit) {
    val rating = item.rating
    if (rating != null) {
        Text("Bạn đã chấm:")
        StarDisplay(rating)
        return
    }
    var selectedStars by rememberSaveable(item.variantId) { mutableStateOf(0) }
    Text("Chấm sao cho sản phẩm (chỉ một lần)")
    StarPicker(selectedStars) { stars -> selectedStars = stars }
    Button(onClick = { submit(selectedStars) }, enabled = selectedStars > 0) {
        Text("Gửi số sao")
    }
}

@Composable
private fun CommentSection(itemReviews: List<Review>, submit: (String, () -> Unit) -> Unit) {
    var comment by rememberSaveable { mutableStateOf("") }
    for (review in itemReviews) {
        Text("“${review.comment}” • ${review.date}", style = MaterialTheme.typography.bodySmall)
    }
    OutlinedTextField(
        value = comment,
        onValueChange = { comment = it },
        label = { Text("Viết bình luận") },
        modifier = Modifier.fillMaxWidth(),
        colors = MarketComponentDefaults.inputColors(),
        shape = MaterialTheme.shapes.small
    )
    Button(onClick = { submit(comment) { comment = "" } }, enabled = comment.isNotBlank()) {
        Text("Gửi bình luận")
    }
}
