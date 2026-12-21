package com.example.e_commerceapp.ui.feature.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Add
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.components.Space
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

@Composable
fun AdminCategoriesScreen(
    categories: List<Category>,
    products: List<Product>,
    onSave: (String, String, String?, String, () -> Unit) -> Unit
) {
    var editing by remember { mutableStateOf<Category?>(null) }
    val tree = categoryTree(categories)

    Column(Modifier.fillMaxSize().padding(horizontal = Space.page)) {
        FlowRow(Modifier.fillMaxWidth().padding(vertical = Space.gap), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Danh mục (${categories.size})", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth())
            Button(onClick = { editing = Category(id = "", name = "") }) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(8.dp)); Text("Thêm") }
        }
        if (categories.isEmpty()) AdminEmpty("Chưa có danh mục", "Bấm Thêm để tạo danh mục đầu tiên.")
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(tree, key = { node -> node.category.id }) { node ->
                val productCount = products.count { product -> product.categoryId == node.category.id }
                CategoryRow(node, productCount, onEdit = { editing = node.category })
            }
        }
    }

    val category = editing
    if (category != null) {
        CategoryDialog(
            category = category,
            categories = categories,
            onSave = { name, parentId, percent ->
                onSave(category.id, name, parentId, percent) { editing = null }
            },
            onDismiss = { editing = null }
        )
    }
}

@Composable
private fun CategoryRow(node: CategoryNode, productCount: Int, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (node.depth > 0) Box(Modifier.padding(start = (node.depth.coerceAtMost(3) * 8).dp)
            .width(2.dp).height(48.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Card(onClick = onEdit, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
            colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Folder, null, tint = MaterialTheme.colorScheme.primary)
                Text(node.category.name, style = MaterialTheme.typography.titleMedium)
                if (node.depth > 0) AdminSupporting("Danh mục con · Cấp ${node.depth}")
                AdminSupporting("$productCount sản phẩm")
                AdminBadge("Hoa hồng ${percentText(node.category.commissionRate)}", AdminTone.SUCCESS)
            }
        }
    }
}

@Composable
private fun CategoryDialog(
    category: Category,
    categories: List<Category>,
    onSave: (String, String?, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(category.name) }
    var parentId by remember { mutableStateOf(category.parentId) }
    var percent by remember { mutableStateOf(commissionInputText(category.commissionRate)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        title = { Text(if (category.id.isEmpty()) "Thêm danh mục" else "Sửa danh mục") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { text -> name = text },
                    label = { Text("Tên danh mục") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    singleLine = true
                )
                ParentPicker(category.id, categories, parentId, onSelect = { id -> parentId = id })
                OutlinedTextField(
                    value = percent,
                    onValueChange = { text -> percent = text },
                    label = { Text("Hoa hồng (%)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(name, parentId, percent) }) { Text("Lưu") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
private fun ParentPicker(editingId: String, categories: List<Category>, parentId: String?, onSelect: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val parentName = categories.find { item -> item.id == parentId }?.name ?: "Không có (danh mục gốc)"
    Column {
        Text("Danh mục cha", style = MaterialTheme.typography.bodySmall)
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text(parentName) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("Không có (danh mục gốc)") },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    }
                )
                for (node in parentOptions(editingId, categories)) {
                    DropdownMenuItem(
                        text = { Text("  ".repeat(node.depth) + node.category.name) },
                        onClick = {
                            onSelect(node.category.id)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
