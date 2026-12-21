package com.example.e_commerceapp.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import com.example.e_commerceapp.ui.theme.EcommerceAppTheme

@Composable
fun StarDisplay(stars: Int) {
    val rating = stars.coerceIn(0, 5)
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "$rating trên 5 sao" }) {
        repeat(5) { index ->
            Icon(
                if (index < rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
fun StarPicker(selected: Int, onSelect: (Int) -> Unit) {
    Row {
        for (index in 1..5) {
            IconButton(
                onClick = { onSelect(index) },
                modifier = Modifier.semantics { stateDescription = if (index == selected) "Đã chọn" else "Chưa chọn" }
            ) {
                Icon(
                    if (index <= selected) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = "$index sao",
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StarRatingPreview() {
    EcommerceAppTheme { StarDisplay(4) }
}
