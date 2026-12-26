package com.example.e_commerceapp.ui.feature.address

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.components.*
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

class AddressActions(
    val save: (Address, onSuccess: () -> Unit) -> Unit,
    val delete: (String) -> Unit,
    val setDefault: (String) -> Unit
)

@Composable
fun AddressScreen(addresses: List<Address>, actions: AddressActions) {
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }

    val deleting = addresses.find { address -> address.id == deletingId }
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { deletingId = null },
            title = { Text("Xóa địa chỉ?") },
            text = { Text(deleting.line) },
            confirmButton = {
                TextButton(onClick = {
                    actions.delete(deleting.id)
                    deletingId = null
                }) { Text("Xóa") }
            },
            dismissButton = { TextButton(onClick = { deletingId = null }) { Text("Giữ lại") } }
        )
    }

    LazyColumn(contentPadding = PaddingValues(Space.page), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        item {
            Text("Sổ địa chỉ", style = MaterialTheme.typography.headlineMedium)
        }
        val currentEditingId = editingId
        if (currentEditingId == null) {
            item {
                Button(onClick = { editingId = "" }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = MarketComponentDefaults.primaryButtonColors()) {
                    Text("Thêm địa chỉ mới")
                }
            }
        } else {
            item {
                val original = addresses.find { address -> address.id == currentEditingId }
                AddressForm(
                    original = original,
                    onSave = { address -> actions.save(address) { editingId = null } },
                    onCancel = { editingId = null }
                )
            }
        }
        if (addresses.isEmpty()) {
            item { EmptyState("Chưa có địa chỉ", "Thêm một địa chỉ để đặt hàng nhanh hơn.") }
        }
        items(addresses, key = { address -> address.id }) { address ->
            AddressCard(
                address = address,
                onEdit = { editingId = address.id },
                onDelete = { deletingId = address.id },
                onSetDefault = { actions.setDefault(address.id) }
            )
        }
    }
}

@Composable
private fun AddressCard(address: Address, onEdit: () -> Unit, onDelete: () -> Unit, onSetDefault: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = MarketComponentDefaults.cardColors(),
        border = MarketComponentDefaults.cardBorder(),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(address.line, style = MaterialTheme.typography.titleMedium)
            if (address.isDefault) {
                Text("Mặc định", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                TextButton(onClick = onEdit) { Text("Sửa") }
                TextButton(onClick = onDelete) { Text("Xóa", color = MaterialTheme.colorScheme.error) }
                if (!address.isDefault) {
                    TextButton(onClick = onSetDefault) { Text("Đặt mặc định") }
                }
            }
        }
    }
}

@Composable
private fun AddressForm(original: Address?, onSave: (Address) -> Unit, onCancel: () -> Unit) {
    val key = original?.id ?: "new"
    var line by rememberSaveable(key) { mutableStateOf(original?.line ?: "") }
    var makeDefault by rememberSaveable(key) { mutableStateOf(original?.isDefault ?: false) }
    var error by rememberSaveable(key) { mutableStateOf("") }

    OutlinedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (original == null) "Thêm địa chỉ" else "Sửa địa chỉ", style = MaterialTheme.typography.titleMedium)
            AddressField("Địa chỉ", line) { line = it }
            if (original?.isDefault != true) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(checked = makeDefault, onCheckedChange = { makeDefault = it })
                    Text("Đặt làm địa chỉ mặc định", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (error.isNotEmpty()) {
                Text(error, color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    error = validateAddress(line)
                    if (error.isEmpty()) {
                        val address = Address(
                            id = original?.id ?: "",
                            line = line.trim(),
                            isDefault = original?.isDefault == true || makeDefault
                        )
                        onSave(address)
                    }
                }) { Text("Lưu") }
                OutlinedButton(onClick = onCancel) { Text("Hủy") }
            }
        }
    }
}

@Composable
private fun AddressField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        colors = MarketComponentDefaults.inputColors()
    )
}

fun validateAddress(line: String): String {
    if (line.isBlank()) return "Vui lòng nhập địa chỉ."
    return ""
}
