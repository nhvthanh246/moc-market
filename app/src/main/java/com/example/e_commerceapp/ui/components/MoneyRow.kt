package com.example.e_commerceapp.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.example.e_commerceapp.ui.theme.EcommerceAppTheme

@Composable
fun MoneyRow(label: String, value: String, bold: Boolean = false) {
    val style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 320.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                Text(label, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = style, color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                Text(label, modifier = Modifier.weight(1f), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = style, color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MoneyRowPreview() {
    EcommerceAppTheme { MoneyRow("Thành tiền", "250.000 đ", bold = true) }
}
