package com.example.e_commerceapp.ui.feature.seller

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.components.Space
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

data class VariantInput(
    val id: String = "",
    val label: String = "",
    val color: String = "",
    val size: String = "",
    val sku: String = "",
    val price: String = "",
    val stock: String = "",
    val imageUrl: String? = null
)

data class CategoryOption(val category: Category, val depth: Int)

fun categoryTree(categories: List<Category>, parentId: String? = null, depth: Int = 0): List<CategoryOption> {
    val result = mutableListOf<CategoryOption>()
    for (category in categories.filter { item -> item.parentId == parentId }) {
        result.add(CategoryOption(category, depth))
        result.addAll(categoryTree(categories, category.id, depth + 1))
    }
    return result
}

@Composable
fun SellerProductFormScreen(
    product: Product?,
    stockUsed: Map<String, Int>,
    categories: List<Category>,
    onSave: (Product) -> Unit
) {
    var name by remember { mutableStateOf(product?.name ?: "") }
    var description by remember { mutableStateOf(product?.description ?: "") }
    var categoryId by remember { mutableStateOf(product?.categoryId ?: "") }
    val variants = remember {
        val start = product?.variants?.map { variant ->
            VariantInput(
                id = variant.id,
                label = variant.label,
                color = variant.color,
                size = variant.size,
                sku = variant.sku,
                price = variant.price.toString(),
                stock = (variant.stock - (stockUsed[variant.id] ?: 0)).toString(),
                imageUrl = variant.imageUrl
            )
        } ?: listOf(VariantInput(label = "Tiêu chuẩn"))
        mutableStateListOf(*start.toTypedArray())
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Space.page),
        verticalArrangement = Arrangement.spacedBy(Space.gap)
    ) {
        Text(if (product == null) "Thêm sản phẩm" else "Sửa sản phẩm", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Tên sản phẩm") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Mô tả") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        CategoryPicker(categories, categoryId) { selectedId -> categoryId = selectedId }

        Text("Biến thể (${variants.size})", style = MaterialTheme.typography.titleMedium)
        for (index in variants.indices) {
            VariantEditor(
                number = index + 1,
                input = variants[index],
                canRemove = variants.size > 1,
                onChange = { changed -> variants[index] = changed },
                onRemove = { variants.removeAt(index) }
            )
        }
        OutlinedButton(onClick = { variants.add(VariantInput()) }, modifier = Modifier.fillMaxWidth()) {
            Text("+ Thêm biến thể")
        }

        Button(
            onClick = { onSave(buildProduct(product, name, description, categoryId, variants)) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Lưu sản phẩm")
        }
    }
}

private fun buildProduct(
    original: Product?,
    name: String,
    description: String,
    categoryId: String,
    inputs: List<VariantInput>
): Product {
    val variants = inputs.map { input ->
        Variant(
            id = input.id,
            label = input.label.trim().ifBlank { "Tiêu chuẩn" },
            price = input.price.trim().toLongOrNull() ?: 0,
            stock = input.stock.trim().toIntOrNull() ?: -1,
            sku = input.sku.trim(),
            color = input.color.trim(),
            size = input.size.trim(),
            imageUrl = input.imageUrl
        )
    }
    if (original != null) {
        return original.copy(name = name.trim(), description = description.trim(), categoryId = categoryId, variants = variants)
    }
    return Product(
        id = "",
        name = name.trim(),
        category = "",
        shop = "",
        imageRes = 0,
        description = description.trim(),
        rating = "Mới",
        variants = variants,
        categoryId = categoryId,
        shopId = ""
    )
}

@Composable
private fun CategoryPicker(categories: List<Category>, selectedId: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = categories.find { category -> category.id == selectedId }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(if (selected == null) "Chọn danh mục" else "Danh mục: ${selected.name}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (option in categoryTree(categories)) {
                val prefix = "— ".repeat(option.depth)
                DropdownMenuItem(
                    text = { Text(prefix + option.category.name) },
                    onClick = {
                        onSelect(option.category.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun VariantEditor(
    number: Int,
    input: VariantInput,
    canRemove: Boolean,
    onChange: (VariantInput) -> Unit,
    onRemove: () -> Unit
) {
    Card(colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.fillMaxWidth().padding(Space.sm), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Biến thể $number", style = MaterialTheme.typography.titleSmall)
                if (canRemove) {
                    TextButton(onClick = onRemove) { Text("Xóa") }
                }
            }
            SmallField("Loại biến thể", input.label) { onChange(input.copy(label = it)) }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 600.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        SmallField("Màu", input.color) { onChange(input.copy(color = it)) }
                        SmallField("Size", input.size) { onChange(input.copy(size = it)) }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        SmallField("Màu", input.color, Modifier.weight(1f)) { onChange(input.copy(color = it)) }
                        SmallField("Size", input.size, Modifier.weight(1f)) { onChange(input.copy(size = it)) }
                    }
                }
            }
            SmallField("SKU (để trống sẽ tự tạo)", input.sku) { onChange(input.copy(sku = it)) }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 600.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        SmallField("Giá (đ)", input.price, isNumber = true) { onChange(input.copy(price = it)) }
                        SmallField("Tồn kho", input.stock, isNumber = true) { onChange(input.copy(stock = it)) }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                        SmallField("Giá (đ)", input.price, Modifier.weight(1f), isNumber = true) { onChange(input.copy(price = it)) }
                        SmallField("Tồn kho", input.stock, Modifier.weight(1f), isNumber = true) { onChange(input.copy(stock = it)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    isNumber: Boolean = false,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = if (isNumber) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        modifier = modifier
    )
}
