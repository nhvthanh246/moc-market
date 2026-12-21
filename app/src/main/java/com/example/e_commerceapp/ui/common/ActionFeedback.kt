package com.example.e_commerceapp.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun ActionLoadingIndicator(modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.primaryContainer
    )
}

@Composable
fun ActionErrorDialog(error: String, onDismissError: () -> Unit, onRetry: (() -> Unit)? = null) {
    AlertDialog(
        onDismissRequest = onDismissError,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(if (onRetry != null) "Mất kết nối" else "Không thể hoàn tất") },
        text = { Text(error) },
        confirmButton = {
            if (onRetry != null) {
                TextButton(onClick = onRetry) { Text("Thử lại") }
            } else {
                TextButton(onClick = onDismissError) { Text("Đóng") }
            }
        },
        dismissButton = if (onRetry != null) {
            { TextButton(onClick = onDismissError) { Text("Đóng") } }
        } else {
            null
        }
    )
}

@Composable
fun ActionFeedback(state: ActionState, onDismissError: () -> Unit, onRetry: () -> Unit = {}) {
    if (state.isLoading) ActionLoadingIndicator()
    state.error?.let { error ->
        ActionErrorDialog(error, onDismissError, if (state.canRetry) onRetry else null)
    }
}

@Composable
fun ConnectionErrorBanner(retrying: Boolean, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Không kết nối được máy chủ", style = MaterialTheme.typography.titleSmall)
                Text("Kiểm tra mạng rồi thử lại.", style = MaterialTheme.typography.bodySmall)
            }
            if (retrying) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            } else {
                TextButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer)
                ) { Text("Thử lại") }
            }
        }
    }
}
