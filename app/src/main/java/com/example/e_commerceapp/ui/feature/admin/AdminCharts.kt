package com.example.e_commerceapp.ui.feature.admin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.util.money

@Composable
internal fun AdminAmountChart(title: String, rows: List<AmountRow>, ranked: Boolean = false) {
    val maximum = rows.maxOfOrNull { it.amount } ?: 0L
    AdminPanel {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (rows.isEmpty()) AdminSupporting("Chưa có dữ liệu")
        rows.forEachIndexed { index, row ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LabelValueRow(if (ranked) "${index + 1}. ${row.label}" else row.label, money(row.amount))
                val fraction = if (maximum > 0) (row.amount.toDouble() / maximum).toFloat().coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(progress = { fraction },
                    modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer)
            }
        }
    }
}

@Composable
internal fun AdminMonthlyChart(rows: List<AmountRow>) {
    val maximum = rows.maxOfOrNull { it.amount } ?: 0L
    val bar = MaterialTheme.colorScheme.primary
    val axis = MaterialTheme.colorScheme.outline
    AdminPanel {
        Text("Doanh thu theo tháng", style = MaterialTheme.typography.titleMedium)
        if (rows.isEmpty()) {
            AdminSupporting("Chưa có dữ liệu")
        } else {
            AdminSupporting("Đơn vị: đ · Mốc 0 → ${money(maximum)}")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                for (row in rows) {
                    Column(Modifier.widthIn(min = 128.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(money(row.amount), style = MaterialTheme.typography.labelLarge)
                        Canvas(Modifier.width(128.dp).height(140.dp).clearAndSetSemantics {}) {
                            val height = if (maximum > 0) (row.amount.toDouble() / maximum).toFloat().coerceIn(0f, 1f) * (size.height - 2.dp.toPx()) else 0f
                            drawRect(bar, Offset(size.width * .2f, size.height - height), Size(size.width * .6f, height))
                            drawLine(axis, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                        }
                        Text(row.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
