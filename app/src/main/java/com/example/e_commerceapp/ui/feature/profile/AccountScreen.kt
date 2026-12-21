package com.example.e_commerceapp.ui.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.AccountState
import com.example.e_commerceapp.ui.components.Space
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

@Composable
fun AccountScreen(state: AccountState, go: (String) -> Unit, logout: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.page),
        verticalArrangement = Arrangement.spacedBy(Space.lg)
    ) {
        Text("Tài khoản", style = MaterialTheme.typography.headlineMedium)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary
        ) {
            Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                if (state.signedIn) {
                    val initials = state.profile.name.trim().split(Regex("\\s+"))
                        .filter { it.isNotEmpty() }.takeLast(2)
                        .joinToString("") { it.take(1).uppercase() }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Box(Modifier.sizeIn(minWidth = 56.dp, minHeight = 56.dp).padding(Space.sm), contentAlignment = Alignment.Center) {
                            Text(initials, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    Text("Xin chào,", style = MaterialTheme.typography.bodyMedium)
                    Text(state.profile.name, style = MaterialTheme.typography.headlineSmall)
                } else {
                    Text("Chào mừng đến Mộc Market", style = MaterialTheme.typography.titleLarge)
                }
                Text("Trải nghiệm mua sắm theo cách của bạn.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (!state.signedIn) {
            Button(
                onClick = { go("login") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = MarketComponentDefaults.primaryButtonColors()
            ) { Text("Đăng nhập") }
            OutlinedButton(onClick = { go("register") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Tạo tài khoản")
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text("Thông tin của bạn", style = MaterialTheme.typography.titleMedium)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = MarketComponentDefaults.cardBorder()
                ) {
                    Column {
                        AccountMenuItem("Hồ sơ của tôi", "Tên, số điện thoại và email", Icons.Outlined.Person) { go("profile") }
                        HorizontalDivider(Modifier.padding(horizontal = Space.md), color = MaterialTheme.colorScheme.outlineVariant)
                        AccountMenuItem("Sổ địa chỉ", "Địa chỉ nhận hàng và địa chỉ mặc định", Icons.Outlined.LocationOn) { go("addresses") }
                        HorizontalDivider(Modifier.padding(horizontal = Space.md), color = MaterialTheme.colorScheme.outlineVariant)
                        AccountMenuItem("Đổi mật khẩu", "Bảo vệ tài khoản của bạn", Icons.Outlined.Lock) { go("password") }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text("Quản lý", style = MaterialTheme.typography.titleMedium)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = MarketComponentDefaults.cardBorder()
                ) {
                    Column {
                        AccountMenuItem("Quản lý gian hàng", "Sản phẩm và đơn hàng của shop", Icons.Outlined.Storefront) { go("seller") }
                        if (state.isAdmin) {
                            HorizontalDivider(Modifier.padding(horizontal = Space.md), color = MaterialTheme.colorScheme.outlineVariant)
                            AccountMenuItem("Quản lý toàn sàn", "Tài khoản, gian hàng và báo cáo", Icons.Outlined.AdminPanelSettings) { go("admin") }
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = logout,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(Modifier.width(Space.xs))
                Text("Đăng xuất")
            }
        }
    }
}

@Composable
private fun AccountMenuItem(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            Modifier.padding(Space.md),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
