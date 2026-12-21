package com.example.e_commerceapp.ui.feature.auth

import android.util.Patterns
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.ui.components.Space
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

@Composable
fun AuthScreen(register: Boolean, submit: (String, String, String, String) -> Unit, switch: () -> Unit) {
    var phone by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf("") }

    Column(
            modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = Space.page, vertical = Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.md)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text(if (register) "Tạo tài khoản" else "Chào bạn trở lại", style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (register) "Điền thông tin để bắt đầu mua sắm." else "Đăng nhập để tiếp tục mua sắm.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!register) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium) {
                    Text(
                        "Tài khoản demo (mật khẩu 123456):\n• minhanh@example.com — khách hàng, chủ shop Mộc Studio\n• admin@example.com — quản trị viên",
                        modifier = Modifier.padding(Space.md),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            if (register) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, label = { Text("Họ và tên") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    shape = MaterialTheme.shapes.small, colors = MarketComponentDefaults.inputColors()
                )
            }
            OutlinedTextField(
                value = email, onValueChange = { email = it }, label = { Text("Email") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                shape = MaterialTheme.shapes.small, colors = MarketComponentDefaults.inputColors()
            )
            if (register) {
                OutlinedTextField(
                    value = phone, onValueChange = { phone = it }, label = { Text("Số điện thoại") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                    shape = MaterialTheme.shapes.small, colors = MarketComponentDefaults.inputColors()
                )
            }
            OutlinedTextField(
                value = password, onValueChange = { password = it }, label = { Text("Mật khẩu") },
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (visible) "Ẩn mật khẩu" else "Hiện mật khẩu"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                shape = MaterialTheme.shapes.small, colors = MarketComponentDefaults.inputColors()
            )
            if (error.isNotEmpty()) {
                Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = {
                    error = when {
                        register && name.isBlank() -> "Vui lòng nhập họ tên."
                        !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "Email chưa hợp lệ."
                        register && !phone.trim().matches(Regex("^\\+?[0-9]{9,15}$")) -> "Số điện thoại chưa hợp lệ."
                        password.length < 6 -> "Mật khẩu cần ít nhất 6 ký tự."
                        else -> ""
                    }
                    if (error.isEmpty()) submit(name.trim(), email.trim(), phone.trim(), password)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
                colors = MarketComponentDefaults.primaryButtonColors()
            ) { Text(if (register) "Đăng ký" else "Đăng nhập") }
            TextButton(onClick = switch, modifier = Modifier.fillMaxWidth()) {
                Text(if (register) "Đã có tài khoản? Đăng nhập" else "Chưa có tài khoản? Đăng ký")
            }
    }
}
