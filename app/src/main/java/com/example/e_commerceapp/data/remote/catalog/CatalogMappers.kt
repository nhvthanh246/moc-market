package com.example.e_commerceapp.data.remote.catalog

import com.example.e_commerceapp.R
import com.example.e_commerceapp.core.model.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val DEFAULT_LABEL = "Mặc định"

fun idToLong(id: String?, what: String): Long =
    id?.toLongOrNull() ?: throw IllegalStateException("Mã $what không hợp lệ.")

fun flattenCategories(tree: List<CategoryDto>): List<Category> {
    val result = mutableListOf<Category>()
    fun add(node: CategoryDto) {
        result += Category(node.id.toString(), node.name, node.parentId?.toString(), node.commissionRate)
        node.children.forEach { child -> add(child) }
    }
    tree.forEach { root -> add(root) }
    return result
}

fun shopStatusOf(code: String): ShopStatus = when (code) {
    "pending" -> ShopStatus.PENDING
    "suspended" -> ShopStatus.SUSPENDED
    "closed" -> ShopStatus.CLOSED
    else -> ShopStatus.ACTIVE
}

fun ShopDto.toShop(): Shop = Shop(
    id = id.toString(),
    name = name,
    ownerEmail = ownerEmail ?: "",
    description = description ?: "",
    status = shopStatusOf(status)
)

fun productStatusOf(code: String): ProductStatus = when (code) {
    "hidden" -> ProductStatus.HIDDEN
    "discontinued" -> ProductStatus.DISCONTINUED
    else -> ProductStatus.ACTIVE
}

fun productStatusAction(status: ProductStatus): String = when (status) {
    ProductStatus.ACTIVE -> "show"
    ProductStatus.HIDDEN -> "hide"
    ProductStatus.DISCONTINUED -> "discontinue"
}

fun VariantDto.toVariant(): Variant {
    val hasColor = !color.isNullOrBlank()
    return Variant(
        id = id.toString(),
        label = if (hasColor) label else size ?: label.ifBlank { DEFAULT_LABEL },
        price = price,
        stock = stockQuantity,
        sku = sku,
        color = color ?: "",
        size = if (hasColor) size ?: "" else ""
    )
}

fun Variant.toBody(sku: String): VariantBody {
    val colorText = color.trim().ifBlank { null }
    var sizeText = size.trim().ifBlank { null }
    val labelText = label.trim()
    if (colorText == null && sizeText == null && labelText.isNotEmpty() && labelText != DEFAULT_LABEL) {
        sizeText = labelText
    }
    return VariantBody(sku, colorText, sizeText, price, stock, true)
}

fun ProductDto.toProduct(imageUrl: (String?) -> String?): Product = Product(
    id = id.toString(),
    name = name,
    category = categoryName ?: "",
    shop = shopName ?: "",
    imageRes = R.drawable.app_logo,
    description = description ?: "",
    rating = avgRating?.let { value -> String.format(Locale.US, "%.1f", value) } ?: "",
    variants = variants.filter { variant -> variant.isActive }.map { variant -> variant.toVariant() },
    categoryId = categoryId.toString(),
    shopId = shopId.toString(),
    status = productStatusOf(status),
    imageUrl = imageUrl(this.imageUrl)
)

private val vietnamTime: TimeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")

private fun utcFormat(): SimpleDateFormat =
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

fun isoToMillis(iso: String): Long = utcFormat().parse(iso.take(19))?.time ?: 0L

fun millisToIso(millis: Long): String = utcFormat().format(Date(millis)) + "Z"

fun isoToDate(iso: String): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = vietnamTime }.format(Date(isoToMillis(iso)))

fun startOfDayIso(date: String): String = "${date}T00:00:00+07:00"
fun endOfDayIso(date: String): String = "${date}T23:59:59+07:00"

fun VoucherDto.toVoucher(): Voucher = Voucher(
    id = id.toString(),
    code = code,
    shopId = shopId?.toString(),
    type = if (discountType == "percent") DiscountType.PERCENT else DiscountType.FIXED,
    value = discountValue,
    maxDiscount = maxDiscount,
    minOrderValue = minOrderValue,
    startDate = isoToDate(startAt),
    endDate = isoToDate(endAt),
    usageLimit = usageLimit,
    usedCount = usedCount,
    active = isActive
)

fun Voucher.toBody(refundUsageOnCancel: Boolean = true): VoucherBody = VoucherBody(
    code = code.trim().uppercase(),
    discountType = if (type == DiscountType.PERCENT) "percent" else "fixed",
    discountValue = value,
    maxDiscount = maxDiscount,
    minOrderValue = minOrderValue,
    startAt = startOfDayIso(startDate.trim()),
    endAt = endOfDayIso(endDate.trim()),
    usageLimit = usageLimit,
    refundUsageOnCancel = refundUsageOnCancel,
    isActive = active
)

fun VoucherDto.toBody(active: Boolean): VoucherBody = VoucherBody(
    code, discountType, discountValue, maxDiscount, minOrderValue, startAt, endAt, usageLimit, refundUsageOnCancel, active
)
