package com.example.e_commerceapp.ui.feature.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.ShopStatus
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

internal enum class AdminTone { SUCCESS, WARNING, NEUTRAL, ERROR }

@Composable
internal fun adminToneColors(tone: AdminTone) = when (tone) {
    AdminTone.SUCCESS -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    AdminTone.WARNING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    AdminTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    AdminTone.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
}

internal fun shopTone(status: ShopStatus) = when (status) {
    ShopStatus.ACTIVE -> AdminTone.SUCCESS
    ShopStatus.PENDING, ShopStatus.SUSPENDED -> AdminTone.WARNING
    ShopStatus.CLOSED -> AdminTone.NEUTRAL
}

@Composable
internal fun AdminBadge(text: String, tone: AdminTone = AdminTone.NEUTRAL) {
    val (background, foreground) = adminToneColors(tone)
    Surface(shape = MaterialTheme.shapes.small, color = background, contentColor = foreground) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun AdminPanel(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun AdminIcon(icon: ImageVector) {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Icon(icon, null, Modifier.padding(10.dp).size(20.dp))
    }
}

@Composable
internal fun AdminHeading(title: String, subtitle: String? = null) {
    Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        subtitle?.let { AdminSupporting(it) }
    }
}

@Composable
internal fun AdminSupporting(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun AdminPair(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit, wideValue: Boolean = false) {
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth / scale < (if (wideValue) 520.dp else 330.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                first(Modifier.fillMaxWidth()); second(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                first(Modifier.weight(1f)); second(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Outlined.Analytics) {
    Card(modifier, shape = MaterialTheme.shapes.medium,
        colors = MarketComponentDefaults.cardColors(), border = MarketComponentDefaults.cardBorder()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AdminIcon(icon)
            AdminSupporting(label)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
internal fun AdminFeatured(title: String, value: String, description: String) {
    val colors = MaterialTheme.colorScheme
    val darkSurface = colors.surface.luminance() < 0.5f
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = if (darkSurface) colors.onPrimary else colors.secondary,
        contentColor = if (darkSurface) colors.primary else colors.onSecondary) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Dashboard, null, Modifier.size(24.dp))
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun AdminEmpty(title: String, message: String) {
    AdminPanel {
        Icon(Icons.Outlined.Inbox, null, tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium)
        AdminSupporting(message)
    }
}

@Composable
internal fun AdminAction(label: String, tone: AdminTone = AdminTone.SUCCESS, onClick: () -> Unit) {
    val foreground = when (tone) {
        AdminTone.ERROR -> MaterialTheme.colorScheme.error
        AdminTone.WARNING -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.primary
    }
    OutlinedButton(onClick, Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = foreground,
            containerColor = if (tone == AdminTone.WARNING) MaterialTheme.colorScheme.tertiaryContainer
                else androidx.compose.ui.graphics.Color.Transparent),
        border = BorderStroke(1.dp, foreground.copy(alpha = 0.45f))) { Text(label) }
}

@Composable
fun ConfirmDialog(title: String, message: String, confirmText: String,
    onConfirm: () -> Unit, onDismiss: () -> Unit, destructive: Boolean = false) {
    AlertDialog(
        onDismissRequest = onDismiss, shape = MaterialTheme.shapes.large,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(message) } },
        confirmButton = {
            Button(onClick = { onConfirm(); onDismiss() }, colors = ButtonDefaults.buttonColors(
                containerColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                contentColor = if (destructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
            )) { Text(confirmText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
fun LabelValueRow(label: String, value: String) {
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth / scale < 320.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = MaterialTheme.typography.bodyMedium)
                Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
