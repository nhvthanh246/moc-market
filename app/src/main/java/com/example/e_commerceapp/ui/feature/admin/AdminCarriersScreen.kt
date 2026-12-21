package com.example.e_commerceapp.ui.feature.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Add
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.e_commerceapp.core.model.ShippingCarrier
import com.example.e_commerceapp.ui.components.Space

@Composable
fun AdminCarriersScreen(
    carriers: List<ShippingCarrier>,
    onSave: (String, String, Boolean, () -> Unit) -> Unit,
    onSetActive: (String, Boolean) -> Unit
) {
    var editing by remember { mutableStateOf<ShippingCarrier?>(null) }

    Column(Modifier.fillMaxSize().padding(horizontal = Space.page)) {
        FlowRow(Modifier.fillMaxWidth().padding(vertical = Space.gap), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Đơn vị vận chuyển", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth())
            Button(onClick = { editing = ShippingCarrier(id = "", name = "") }) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(8.dp)); Text("Thêm") }
        }
        if (carriers.isEmpty()) AdminEmpty("Chưa có đơn vị vận chuyển", "Bấm Thêm để tạo đơn vị vận chuyển.")
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Space.gap)) {
            items(carriers, key = { carrier -> carrier.id }) { carrier ->
                CarrierRow(
                    carrier = carrier,
                    onRename = { editing = carrier },
                    onSetActive = { active -> onSetActive(carrier.id, active) }
                )
            }
        }
    }

    val carrier = editing
    if (carrier != null) {
        CarrierDialog(
            carrier = carrier,
            onSave = { name -> onSave(carrier.id, name, carrier.active) { editing = null } },
            onDismiss = { editing = null }
        )
    }
}

@Composable
private fun CarrierRow(carrier: ShippingCarrier, onRename: () -> Unit, onSetActive: (Boolean) -> Unit) {
    AdminPanel {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AdminIcon(Icons.Outlined.LocalShipping)
            Text(carrier.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        }
        AdminBadge(if (carrier.active) "Đang hoạt động" else "Ngừng hoạt động",
            if (carrier.active) AdminTone.SUCCESS else AdminTone.NEUTRAL)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { AdminAction("Đổi tên", onClick = onRename) }
            Switch(checked = carrier.active, onCheckedChange = onSetActive,
                modifier = Modifier.semantics { contentDescription = "Bật/tắt ${carrier.name}" })
        }
    }
}

@Composable
private fun CarrierDialog(carrier: ShippingCarrier, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(carrier.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        title = { Text(if (carrier.id.isEmpty()) "Thêm đơn vị vận chuyển" else "Đổi tên đơn vị") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
            OutlinedTextField(
                value = name,
                onValueChange = { text -> name = text },
                label = { Text("Tên đơn vị") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                singleLine = true
            )
            }
        },
        confirmButton = { Button(onClick = { onSave(name) }) { Text("Lưu") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}
