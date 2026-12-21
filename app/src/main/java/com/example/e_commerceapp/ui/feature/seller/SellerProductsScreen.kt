package com.example.e_commerceapp.ui.feature.seller

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.ui.components.EmptyState
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults
import com.example.e_commerceapp.ui.components.Space

@Composable
fun SellerProductsScreen(
    products: List<Product>,
    stockUsed: Map<String, Int>,
    onAddProduct: () -> Unit,
    onEditProduct: (String) -> Unit,
    onSetStatus: (String, ProductStatus) -> Unit,
    onSetAvailableStock: (String, Int) -> Unit
) {
    var editingVariant by remember { mutableStateOf<Variant?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Space.page),
        verticalArrangement = Arrangement.spacedBy(Space.gap)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Sản phẩm (${products.size})", style = MaterialTheme.typography.headlineSmall)
                Button(onClick = onAddProduct) { Text("Thêm") }
            }
        }
        if (products.isEmpty()) {
            item { EmptyState("Chưa có sản phẩm", "Bấm \"Thêm\" để đăng sản phẩm đầu tiên.") }
        }
        items(products, key = { product -> product.id }) { product ->
            SellerProductCard(
                product = product,
                stockUsed = stockUsed,
                onEdit = { onEditProduct(product.id) },
                onSetStatus = { status -> onSetStatus(product.id, status) },
                onEditStock = { variant -> editingVariant = variant }
            )
        }
    }

    val variant = editingVariant
    if (variant != null) {
        val available = variant.stock - (stockUsed[variant.id] ?: 0)
        StockDialog(
            variant = variant,
            currentAvailable = available,
            onDismiss = { editingVariant = null },
            onSave = { newAvailable ->
                onSetAvailableStock(variant.id, newAvailable)
                editingVariant = null
            }
        )
    }
}

@Composable
private fun SellerProductCard(
    product: Product,
    stockUsed: Map<String, Int>,
    onEdit: () -> Unit,
    onSetStatus: (ProductStatus) -> Unit,
    onEditStock: (Variant) -> Unit
) {
    Card(colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.fillMaxWidth().padding(Space.md), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(product.name, style = MaterialTheme.typography.titleMedium)
            Text("${product.category} • ${product.status.label}", style = MaterialTheme.typography.bodySmall)
            for (variant in product.variants) {
                val available = variant.stock - (stockUsed[variant.id] ?: 0)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("${variant.label} • ${money(variant.price)}")
                        val warning = if (available <= LOW_STOCK_THRESHOLD) " (sắp hết)" else ""
                        Text(
                            "SKU ${variant.sku} • Còn $available$warning",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (available <= LOW_STOCK_THRESHOLD) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { onEditStock(variant) }) { Text("Sửa kho") }
                }
            }
            ProductStatusActions(product.status, onEdit, onSetStatus)
        }
    }
}

@Composable
private fun ProductStatusActions(status: ProductStatus, onEdit: () -> Unit, onSetStatus: (ProductStatus) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onEdit) { Text("Sửa") }
        if (status == ProductStatus.ACTIVE) {
            OutlinedButton(onClick = { onSetStatus(ProductStatus.HIDDEN) }) { Text("Ẩn") }
        } else {
            OutlinedButton(onClick = { onSetStatus(ProductStatus.ACTIVE) }) { Text("Hiện lại") }
        }
        if (status != ProductStatus.DISCONTINUED) {
            OutlinedButton(onClick = { onSetStatus(ProductStatus.DISCONTINUED) }) { Text("Ngừng bán") }
        }
    }
}

@Composable
private fun StockDialog(variant: Variant, currentAvailable: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var text by remember { mutableStateOf(currentAvailable.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tồn kho: ${variant.label}") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Số lượng còn lại có thể bán") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text.trim().toIntOrNull() ?: -1) }) { Text("Lưu") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}
