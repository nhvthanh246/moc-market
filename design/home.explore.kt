@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import bot.charlies.androiddesign.preview.kit.*

// Bản nháp thiết kế lại trang chủ Mộc Market (không đụng tới code app).
val preview = designBoard(
    name = "Mộc Market — Trang chủ",
    seed = 0xFF146B59L,
    variant = PaletteVariant.TonalSpot,
    brandFont = BundledFont.Fraunces,
) {
    direction("Ảnh dẫn dắt") {
        shell { _, content -> MarketShell(content) }
        screen("home") { HomeScreen() }
    }
}

private data class DemoProduct(val name: String, val shop: String, val price: String, val image: String)

private val products = listOf(
    DemoProduct("Tai nghe không dây Studio", "Sound House", "690.000 ₫", "assets/product_headphones.jpg"),
    DemoProduct("Túi tote Everyday", "Mộc Studio", "189.000 ₫", "assets/product_tote_bag.jpg"),
    DemoProduct("Giày sneaker Urban", "Urban Store", "549.000 ₫", "assets/product_sneakers.jpg"),
    DemoProduct("Đèn bàn Nordic", "Nhà Xinh", "329.000 ₫", "assets/product_desk_lamp.jpg"),
    DemoProduct("Kem dưỡng Daily Care", "Pure Beauty", "259.000 ₫", "assets/product_cream.jpg"),
    DemoProduct("Áo sơ mi Linen", "Mộc Studio", "299.000 ₫", "assets/product_linen_shirt.jpg"),
)

private val categories = listOf("Tất cả", "Thời trang", "Điện tử", "Nhà cửa", "Làm đẹp")

// Thanh điều hướng: điện thoại là thanh dưới, màn rộng tự chuyển thành thanh bên.
@Composable
private fun MarketShell(content: @Composable () -> Unit) {
    val tabs = listOf("home" to "Trang chủ", "category" to "Danh mục", "shopping_cart" to "Giỏ hàng",
        "receipt_long" to "Đơn hàng", "person" to "Tài khoản")
    NavigationSuiteScaffold(
        navigationItems = {
            tabs.forEachIndexed { index, (icon, label) ->
                NavigationSuiteItem(
                    selected = index == 0,
                    onClick = {},
                    icon = { SymbolIcon(icon, filled = index == 0) },
                    label = { Text(label) },
                )
            }
        },
    ) { content() }
}

@Composable
private fun HomeScreen() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Màn rộng hiện thêm cột sản phẩm thay vì kéo giãn thẻ.
        val columns = when {
            maxWidth < 600.dp -> 2
            maxWidth < 840.dp -> 3
            else -> 4
        }
        val margin = if (maxWidth < 600.dp) 16.dp else 24.dp
        var selected by remember { mutableStateOf("Tất cả") }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(margin),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        "Khám phá điều bạn thích",
                        style = MaterialTheme.typography.displaySmall,
                        modifier = Modifier.widthIn(max = 420.dp).semantics { heading() },
                    )
                    // Thao tác chính: tìm sản phẩm.
                    TextField(
                        state = rememberTextFieldState(),
                        placeholder = { Text("Tìm sản phẩm, gian hàng") },
                        leadingIcon = { SymbolIcon("search") },
                        shape = TextFieldDefaults.roundedShape,
                        colors = TextFieldDefaults.tonalColors(),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).testTag("ad:primary"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.take(if (columns == 2) 4 else 5).forEach { name ->
                            FilterChip(
                                selected = selected == name,
                                onClick = { selected = name },
                                label = { Text(name) },
                                shapes = FilterChipDefaults.shapes(),
                            )
                        }
                    }
                    FeaturedCard()
                    Text(
                        "Gợi ý cho bạn",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            items(products) { product -> ProductTile(product) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Đổi trả trong 7 ngày • Gian hàng đã được duyệt",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// Một thẻ nổi bật duy nhất: ảnh lớn, chữ nằm trên lớp nền để luôn đủ tương phản.
@Composable
private fun FeaturedCard() {
    Box(Modifier.fillMaxWidth().height(200.dp).clip(MaterialTheme.shapes.extraLarge)) {
        Image(
            painter = designPainter("assets/product_camera.jpg"),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Máy ảnh Mini Retro", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Sound House • 1.290.000 ₫",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ProductTile(product: DemoProduct) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Image(
            painter = designPainter(product.image),
            contentDescription = product.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.large),
        )
        Text(product.name, style = MaterialTheme.typography.titleSmall, maxLines = 2)
        Text(
            product.shop,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(product.price, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}
