package com.example.e_commerceapp.ui.feature.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.ui.components.Space
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

fun validateNewPassword(current: String, newPassword: String, confirm: String): String {
    if (current.isEmpty()) return "Vui lòng nhập mật khẩu hiện tại."
    if (newPassword.length < 6) return "Mật khẩu mới cần ít nhất 6 ký tự."
    if (newPassword != confirm) return "Mật khẩu nhập lại không khớp."
    if (newPassword == current) return "Mật khẩu mới phải khác mật khẩu hiện tại."
    return ""
}

@Composable
fun ChangePasswordScreen(change: (current: String, newPassword: String, onSuccess: () -> Unit) -> Unit) {
    var current by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.page),
        verticalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        Text("Đổi mật khẩu", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Tài khoản demo có mật khẩu ban đầu là 123456.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PasswordField("Mật khẩu hiện tại", current, false) { current = it }
        PasswordField("Mật khẩu mới", newPassword, false) { newPassword = it }
        PasswordField("Nhập lại mật khẩu mới", confirm, true) { confirm = it }
        Button(
            onClick = {
                val error = validateNewPassword(current, newPassword, confirm)
                if (error.isNotEmpty()) {
                    message = error
                    isError = true
                } else {
                    change(current, newPassword) {
                        current = ""
                        newPassword = ""
                        confirm = ""
                        message = "Đã đổi mật khẩu."
                        isError = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = MarketComponentDefaults.primaryButtonColors()
        ) { Text("Đổi mật khẩu") }
        if (message.isNotEmpty()) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun PasswordField(label: String, value: String, last: Boolean, onChange: (String) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) "Ẩn $label" else "Hiện $label"
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = if (last) ImeAction.Done else ImeAction.Next
        ),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        colors = MarketComponentDefaults.inputColors()
    )
}
