package com.example.e_commerceapp.ui.feature.catalog

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.R
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.components.*
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

@Composable
fun CatalogScreen(
    products: List<Product>,
    categories: List<Category>,
    stats: Map<String, ProductStats>,
    mode: String,
    open: (String) -> Unit,
    search: () -> Unit,
    isLoading: Boolean = false
) {
    var query by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var priceRange by rememberSaveable { mutableStateOf(PriceRange.ALL) }
    var minRating by rememberSaveable { mutableStateOf(0.0) }
    val filtered = filterProducts(products, categories, stats, query, categoryId, priceRange, minRating)

    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = when {
            maxWidth / fontScale < 360.dp -> 1
            maxWidth >= 840.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Space.page, end = Space.page, top = Space.sm, bottom = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.sm)
        ) {
            if (mode == "home") {
                item { HomeHeader(search) }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Text(
                            if (mode == "search") "Tìm kiếm sản phẩm" else "Khám phá danh mục",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            if (mode == "search") "Tìm món đồ phù hợp với bạn" else "Chọn danh mục và bộ lọc yêu thích",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Tìm tên sản phẩm") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = MarketComponentDefaults.inputColors(),
                        singleLine = true
                    )
                }
            }
            if (categories.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                        Text("Danh mục", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CategoryChips(categories, categoryId) { selected -> categoryId = selected }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                    Text("Mức giá", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChipRow(PriceRange.entries, priceRange, { range -> range.label }) { range -> priceRange = range }
                    Text("Đánh giá", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChipRow(ratingFilterOptions, minRating, ::ratingFilterLabel) { rating -> minRating = rating }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                    Text(
                        if (mode == "home") "Gợi ý dành cho bạn" else "Sản phẩm",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        if (isLoading && products.isEmpty()) "Đang tải sản phẩm" else "${filtered.size} sản phẩm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isLoading && products.isEmpty()) {
                items(2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.gap)) {
                        repeat(columns) { CatalogProductPlaceholder(Modifier.weight(1f)) }
                    }
                }
            } else {
                if (filtered.isEmpty()) {
                    item {
                        EmptyState(
                            if (query.isNotBlank()) "Không tìm thấy sản phẩm" else "Chưa có sản phẩm phù hợp",
                            "Thử từ khóa, danh mục hoặc bộ lọc khác."
                        )
                    }
                }
                productGrid(filtered, stats, open, columns)
            }
        }
    }
}

@Composable
private fun HomeHeader(search: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm)
        ) {
            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = "Logo Mộc Market",
                modifier = Modifier.size(36.dp)
            )
            Column(Modifier.weight(1f)) {
                Text("MỘC MARKET", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text("Khám phá điều bạn thích", style = MaterialTheme.typography.titleMedium)
            }
        }
        OutlinedButton(
            onClick = search,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.medium,
            border = MarketComponentDefaults.cardBorder(),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            contentPadding = PaddingValues(horizontal = Space.md, vertical = Space.sm)
        ) {
            Icon(Icons.Default.Search, contentDescription = null)
            Spacer(Modifier.width(Space.sm))
            Text(
                "Tìm sản phẩm, thương hiệu…",
                modifier = Modifier.weight(1f),
            )
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary),
            shape = MaterialTheme.shapes.large
        ) {
            Column(Modifier.fillMaxWidth().heightIn(min = 160.dp).padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                Text("CHỌN ĐIỀU TINH TẾ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondary)
                Text("Một chút mới mẻ cho mỗi ngày", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondary)
                Text(
                    "Khám phá bộ sưu tập từ những gian hàng yêu thích.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondary
                )
                FilledTonalButton(
                    onClick = search,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                ) {
                    Text("Khám phá ngay")
                }
            }
        }
    }
}

@Composable
private fun CategoryChips(categories: List<Category>, selectedId: String?, onSelect: (String?) -> Unit) {
    val topLevel = categories.filter { category -> category.parentId == null }
    val selected = categories.find { category -> category.id == selectedId }
    val selectedTopId = if (selected?.parentId != null) selected.parentId else selectedId
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            item {
                CatalogChip("Tất cả", selectedId == null) { onSelect(null) }
            }
            items(topLevel, key = { category -> category.id }) { category ->
                CatalogChip(category.name, selectedTopId == category.id) { onSelect(category.id) }
            }
        }
        val children = categories.filter { category -> category.parentId != null && category.parentId == selectedTopId }
        if (children.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                items(children, key = { category -> category.id }) { child ->
                    CatalogChip(child.name, selectedId == child.id) {
                        onSelect(if (selectedId == child.id) selectedTopId else child.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        label = { Text(label) },
        shape = MaterialTheme.shapes.small,
        colors = MarketComponentDefaults.filterChipColors()
    )
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        items(options) { option ->
            CatalogChip(label(option), option == selected) { onSelect(option) }
        }
    }
}

fun LazyListScope.productGrid(
    products: List<Product>,
    stats: Map<String, ProductStats>,
    open: (String) -> Unit,
    columns: Int = 2
) {
    items(products.chunked(columns.coerceAtLeast(1)), key = { row -> row.first().id }) { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(Space.gap)) {
            row.forEach { product ->
                ProductCard(
                    product = product,
                    onClick = { open(product.id) },
                    modifier = Modifier.weight(1f),
                    statsText = statsText(stats[product.id] ?: ProductStats())
                )
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
