package com.example.e_commerceapp.ui.feature.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.e_commerceapp.ui.components.Space

@Composable
internal fun CatalogProductPlaceholder(modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Spacer(Modifier.fillMaxWidth().aspectRatio(1f).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small))
            Spacer(Modifier.fillMaxWidth(0.7f).height(Space.sm).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.extraSmall))
            Spacer(Modifier.fillMaxWidth().height(Space.md).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.extraSmall))
            Spacer(Modifier.fillMaxWidth(0.5f).height(Space.md).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.extraSmall))
        }
    }
}
