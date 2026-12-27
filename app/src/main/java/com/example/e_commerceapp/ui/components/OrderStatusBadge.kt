package com.example.e_commerceapp.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.e_commerceapp.core.model.OrderStatus
import com.example.e_commerceapp.ui.theme.LocalMarketSemanticColors

@Composable
fun OrderStatusBadge(status: OrderStatus, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val semantic = LocalMarketSemanticColors.current
    val (container, content) = when (status) {
        OrderStatus.PENDING -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        OrderStatus.CONFIRMED -> semantic.confirmedContainer to semantic.onConfirmed
        OrderStatus.SHIPPING -> semantic.shippingContainer to semantic.onShipping
        OrderStatus.DELIVERED, OrderStatus.COMPLETED -> scheme.primaryContainer to scheme.onPrimaryContainer
        OrderStatus.CANCELLED, OrderStatus.FAILED -> scheme.errorContainer to scheme.onErrorContainer
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = container
    ) {
        Text(
            status.label,
            modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xxs),
            style = MaterialTheme.typography.labelMedium,
            color = content
        )
    }
}
