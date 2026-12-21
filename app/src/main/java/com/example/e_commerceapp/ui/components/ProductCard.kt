package com.example.e_commerceapp.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.e_commerceapp.core.model.Product
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.ui.feature.catalog.displayPrice
import com.example.e_commerceapp.ui.theme.MarketComponentDefaults

@Composable
fun ProductCard(product: Product, onClick: () -> Unit, modifier: Modifier = Modifier, statsText: String = "") {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium,
        colors = MarketComponentDefaults.cardColors(),
        border = MarketComponentDefaults.cardBorder()
    ) {
        Column(
            modifier = Modifier.padding(Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.xxs)
        ) {
            Artwork(product, Modifier.fillMaxWidth().aspectRatio(1f))
            Text(
                product.shop,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                product.name,
                style = MaterialTheme.typography.titleSmall,
                minLines = 2,
            )
            if (product.variants.isNotEmpty()) {
                Text(money(displayPrice(product)), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (statsText.isNotEmpty()) {
                Text(
                    statsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
