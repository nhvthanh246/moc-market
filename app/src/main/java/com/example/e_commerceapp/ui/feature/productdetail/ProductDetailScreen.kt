package com.example.e_commerceapp.ui.feature.productdetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.ui.components.*
import com.example.e_commerceapp.ui.feature.catalog.ProductStats
import com.example.e_commerceapp.ui.feature.catalog.ratingText
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

@Composable
fun ProductDetailScreen(
    product: Product?,
    stats: ProductStats,
    reviews: List<Review>,
    stock: (Variant) -> Int,
    add: (Product, Variant, (Boolean) -> Unit) -> Unit,
    cart: () -> Unit,
    openShop: (String) -> Unit
) {
    if (product == null) {
        EmptyState("Không tìm thấy sản phẩm", "Sản phẩm không tồn tại hoặc đã ngừng bán.")
        return
    }
    if (product.variants.isEmpty()) {
        EmptyState("Sản phẩm chưa khả dụng", "Sản phẩm này hiện chưa có phiên bản để đặt mua.")
        return
    }
    var selected by rememberSaveable(product.id) { mutableStateOf(0) }
    var message by rememberSaveable(product.id) { mutableStateOf("") }
    val variant = product.variants.getOrElse(selected) { product.variants.first() }
    val available = stock(variant)

    val stackActions = LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale > 1.3f
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = Space.page, end = Space.page, top = Space.md, bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.md)
        ) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        ProductVariantArtwork(
                            product,
                            variant,
                            Modifier.fillMaxWidth().aspectRatio(1.25f)
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    TextButton(
                        onClick = { openShop(product.shopId) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = Space.xs)
                    ) { Text(product.shop + " ›", style = MaterialTheme.typography.labelLarge) }
                    Text(product.name, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        money(variant.price),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        verticalArrangement = Arrangement.spacedBy(Space.xxs)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xxs)) {
                            if (stats.averageRating != null) {
                                Icon(Icons.Default.Star, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                            }
                            Text(ratingText(stats).removePrefix("★ "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Đã bán ${stats.soldCount}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text("Chọn phiên bản", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                        product.variants.forEachIndexed { index, item ->
                            FilterChip(
                                modifier = Modifier.heightIn(min = 48.dp),
                                selected = selected == index,
                                onClick = { selected = index; message = "" },
                                label = { Text("${item.label} • ${money(item.price)}") },
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, if (selected == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }
                    Text(
                        if (available > 0) "Còn $available sản phẩm" else "Tạm hết hàng",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (available > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    )
                }
            }
            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(Space.md))
                Text("Thông tin sản phẩm", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Space.xs))
                Text(
                    product.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Text(
                    "Giao hàng toàn quốc • Đổi trả trong 7 ngày",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(Space.md))
                Text("Đánh giá từ người mua (${reviews.size})", style = MaterialTheme.typography.titleLarge)
                if (reviews.isEmpty()) {
                    Spacer(Modifier.height(Space.xs))
                    Text("Chưa có bình luận nào.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(reviews, key = { review -> review.id }) { review -> ReviewCard(review) }
        }
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.page, vertical = Space.sm),
                verticalArrangement = Arrangement.spacedBy(Space.xs)
            ) {
                if (message.isNotEmpty()) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message == "Đã thêm vào giỏ hàng") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
                FlowRow(
                    maxItemsInEachRow = if (stackActions) 1 else 2,
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    verticalArrangement = Arrangement.spacedBy(Space.xs)
                ) {
                    OutlinedButton(
                        onClick = cart,
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = null)
                        Spacer(Modifier.width(Space.xs))
                        Text("Giỏ hàng")
                    }
                    Button(
                        onClick = {
                            add(product, variant) { added ->
                                message = if (added) "Đã thêm vào giỏ hàng" else "Đã đạt số lượng tồn kho"
                            }
                        },
                        enabled = available > 0,
                        modifier = Modifier.weight(if (stackActions) 1f else 1.7f).heightIn(min = 56.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = MarketComponentDefaults.primaryButtonColors()
                    ) {
                        Text("Thêm vào giỏ hàng", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewCard(review: Review) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = MarketComponentDefaults.cardColors(),
        border = MarketComponentDefaults.cardBorder()
    ) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(
                "${review.authorName} • ${review.date}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(review.comment, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
