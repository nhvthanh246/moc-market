package com.example.e_commerceapp.ui.feature.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults
import com.example.e_commerceapp.ui.components.Space

@Composable
fun AdminUsersScreen(
    users: List<UserAccount>,
    shops: List<Shop>,
    onSetLocked: (String, Boolean) -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    var query by rememberSaveable { mutableStateOf("") }
    var pendingUser by remember { mutableStateOf<UserAccount?>(null) }
    val visibleUsers = searchUsers(users, query)

    Column(Modifier.fillMaxSize().padding(horizontal = Space.page)) {
        AdminHeading("Tài khoản", "${users.size} tài khoản toàn sàn")
        OutlinedTextField(
            value = query,
            onValueChange = { text -> query = text },
            label = { Text("Tìm theo tên, email, số điện thoại") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = Space.gap)
        )
        if (visibleUsers.isEmpty()) {
            AdminEmpty("Không tìm thấy", "Thử từ khóa khác.")
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Space.gap)) {
            items(visibleUsers, key = { user -> user.email }) { user ->
                UserRow(user, roleOf(user, shops), onToggle = { pendingUser = user })
            }
        }
    }

    val user = pendingUser
    if (user != null) {
        val willLock = !user.locked
        ConfirmDialog(
            title = if (willLock) "Khóa tài khoản?" else "Mở khóa tài khoản?",
            message = if (willLock) {
                "${user.name} (${user.email}) sẽ không thể đăng nhập cho đến khi được mở khóa."
            } else {
                "${user.name} (${user.email}) sẽ đăng nhập lại được."
            },
            confirmText = if (willLock) "Khóa" else "Mở khóa",
            destructive = willLock,
            onConfirm = { onSetLocked(user.email, willLock) },
            onDismiss = { pendingUser = null }
        )
    }
}

@Composable
private fun UserRow(user: UserAccount, role: String, onToggle: () -> Unit) {
    AdminPanel {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                val initials = user.name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.takeLast(2)
                    .joinToString("") { it.take(1) }.uppercase()
                Text(initials, Modifier.padding(12.dp), style = MaterialTheme.typography.titleMedium)
            }
            Text(user.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        }
        AdminSupporting(user.email)
        AdminSupporting(user.phone)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AdminBadge("Vai trò: $role")
            AdminBadge(if (user.locked) "Đã khóa" else "Hoạt động",
                if (user.locked) AdminTone.ERROR else AdminTone.SUCCESS)
        }
        if (!user.isAdmin) {
            AdminAction(if (user.locked) "Mở khóa" else "Khóa",
                if (user.locked) AdminTone.SUCCESS else AdminTone.ERROR, onToggle)
        }
    }
}
