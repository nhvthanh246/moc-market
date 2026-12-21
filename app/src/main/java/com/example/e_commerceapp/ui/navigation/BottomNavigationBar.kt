package com.example.e_commerceapp.ui.navigation

import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.e_commerceapp.ui.theme.EcommerceAppTheme

@Composable
fun BottomNavigationBar(route: String, cartQuantity: Int, onSelect: (String) -> Unit) {
    val labels = listOf("Trang chủ", "Danh mục", "Giỏ hàng", "Đơn hàng", "Tài khoản")
    val icons = listOf(Icons.Outlined.Home, Icons.Outlined.Category, Icons.Outlined.ShoppingCart, Icons.AutoMirrored.Outlined.ReceiptLong, Icons.Outlined.Person)

    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
        AppDestination.tabs.forEachIndexed { index, destination ->
            NavigationBarItem(
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                selected = route == destination,
                onClick = { onSelect(destination) },
                icon = {
                    if (destination == AppDestination.CART && cartQuantity > 0) {
                        BadgedBox(badge = { Badge { Text(if (cartQuantity > 99) "99+" else cartQuantity.toString(), modifier = androidx.compose.ui.Modifier.animateContentSize()) } }) {
                            Icon(icons[index], contentDescription = null, modifier = Modifier.size(24.dp))
                        }
                    } else {
                        Icon(icons[index], contentDescription = null, modifier = Modifier.size(24.dp))
                    }
                },
                label = {
                    Text(
                        labels[index],
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (route == destination) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center
                    )
                }
            )
        }
    }
    }
}

@Preview(showBackground = true)
@Composable
private fun BottomNavigationPreview() {
    EcommerceAppTheme { BottomNavigationBar(AppDestination.HOME, 3, {}) }
}
