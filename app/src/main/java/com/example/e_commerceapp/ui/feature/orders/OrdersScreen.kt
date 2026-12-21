package com.example.e_commerceapp.ui.feature.orders

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.ui.components.*
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

@Composable
fun OrdersScreen(orders: List<Order>, products: List<Product> = emptyList(), open: (String) -> Unit) {
    var filter by rememberSaveable { mutableStateOf<OrderStatus?>(null) }
    val visible = orders.filter { order -> filter == null || order.status == filter }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.page, end = Space.page, top = Space.md, bottom = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                Text("Đơn hàng của tôi", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    "${orders.size} đơn hàng",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                item {
                    FilterChip(
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = filter == null,
                        onClick = { filter = null },
                        label = { Text("Tất cả") },
                        shape = MaterialTheme.shapes.small,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
                items(OrderStatus.entries) { status ->
                    val count = orders.count { order -> order.status == status }
                    FilterChip(
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = filter == status,
                        onClick = { filter = status },
                        label = { Text("${status.label} ($count)") },
                        shape = MaterialTheme.shapes.small,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
        if (visible.isEmpty()) {
            item { EmptyState("Chưa có đơn hàng", "Đơn hàng tương ứng sẽ hiển thị tại đây.") }
        }
        items(visible, key = { order -> order.id }) { order ->
            OrderSummaryCard(order, products) { open(order.id) }
        }
    }
}

@Composable
private fun OrderSummaryCard(order: Order, products: List<Product>, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = MarketComponentDefaults.cardColors(),
        border = MarketComponentDefaults.cardBorder()
    ) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text(order.shop, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                OrderStatusBadge(order.status)
            }
            Text(
                "${order.id} • ${order.date}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            order.items.forEach { item ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        modifier = Modifier.size(64.dp),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        OrderItemArtwork(item, products, Modifier.fillMaxSize())
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(item.variant, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    order.paymentMethod.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val scheme = MaterialTheme.colorScheme
                val (container, content) = when (order.paymentStatus) {
                    PaymentStatus.SUCCEEDED -> scheme.primaryContainer to scheme.onPrimaryContainer
                    PaymentStatus.FAILED -> scheme.errorContainer to scheme.onErrorContainer
                    PaymentStatus.PENDING -> scheme.tertiaryContainer to scheme.onTertiaryContainer
                    PaymentStatus.REFUNDED -> scheme.surfaceVariant to scheme.onSurface
                }
                Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.extraSmall) {
                    Text(
                        order.paymentStatus.label,
                        modifier = Modifier.padding(horizontal = Space.xs, vertical = Space.xxs),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
                verticalArrangement = Arrangement.spacedBy(Space.xxs)
            ) {
                Text("Tổng tiền", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text(money(order.total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
