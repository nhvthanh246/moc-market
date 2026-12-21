package com.example.e_commerceapp.ui.feature.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.Profile
import com.example.e_commerceapp.ui.components.Space
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

@Composable
fun ProfileScreen(profile: Profile, save: (Profile, () -> Unit) -> Unit) {
    var name by rememberSaveable(profile.email) { mutableStateOf(profile.name) }
    var phone by rememberSaveable(profile.email) { mutableStateOf(profile.phone) }
    var message by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.page),
        verticalArrangement = Arrangement.spacedBy(Space.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text("Hồ sơ của tôi", style = MaterialTheme.typography.headlineMedium)
            Text(profile.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            OutlinedTextField(
                value = name, onValueChange = { name = it }, label = { Text("Họ tên") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                shape = MaterialTheme.shapes.small, colors = MarketComponentDefaults.inputColors()
            )
            OutlinedTextField(
                value = phone, onValueChange = { phone = it }, label = { Text("Số điện thoại") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = MaterialTheme.shapes.small, colors = MarketComponentDefaults.inputColors()
            )
        }
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                Text("Địa chỉ mặc định", style = MaterialTheme.typography.titleSmall)
                Text(profile.address.ifBlank { "Chưa có" }, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Button(
            onClick = {
                if (name.isBlank() || !phone.matches(Regex("0[0-9]{9}"))) message = "Nhập đủ họ tên và số điện thoại 10 chữ số."
                else {
                    save(profile.copy(name = name.trim(), phone = phone)) { message = "Đã lưu hồ sơ." }
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = MarketComponentDefaults.primaryButtonColors()
        ) { Text("Lưu thay đổi") }
        if (message.isNotEmpty()) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (message == "Đã lưu hồ sơ.") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
    }
}
