package com.example.e_commerceapp.ui.feature.admin

import com.example.e_commerceapp.core.model.*

fun roleOf(user: UserAccount, shops: List<Shop>): String {
    if (user.isAdmin) return "Admin"
    val ownsShop = shops.any { shop -> shop.ownerEmail.equals(user.email, ignoreCase = true) }
    return if (ownsShop) "Người bán" else "Khách hàng"
}

fun searchUsers(users: List<UserAccount>, query: String): List<UserAccount> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return users
    return users.filter { user ->
        user.name.contains(keyword, ignoreCase = true) ||
            user.email.contains(keyword, ignoreCase = true) ||
            user.phone.contains(keyword)
    }
}

data class CategoryNode(val category: Category, val depth: Int)

fun categoryTree(categories: List<Category>): List<CategoryNode> {
    val ids = categories.map { category -> category.id }.toSet()
    val result = mutableListOf<CategoryNode>()
    val roots = categories.filter { category -> category.parentId == null || category.parentId !in ids }
    for (root in roots) {
        addWithChildren(root, 0, categories, result)
    }
    return result
}

private fun addWithChildren(category: Category, depth: Int, all: List<Category>, result: MutableList<CategoryNode>) {
    if (result.any { node -> node.category.id == category.id }) return
    result.add(CategoryNode(category, depth))
    for (child in all.filter { item -> item.parentId == category.id }) {
        addWithChildren(child, depth + 1, all, result)
    }
}

fun parseCommissionPercent(text: String): Double {
    val percent = text.trim().replace(',', '.').toDoubleOrNull()
    checkNotNull(percent) { "Tỉ lệ hoa hồng phải là số." }
    check(percent in 0.0..100.0) { "Tỉ lệ hoa hồng phải từ 0 đến 100%." }
    return percent / 100
}

fun commissionInputText(rate: Double): String = percentText(rate).removeSuffix("%")

fun isIsoDate(text: String): Boolean {
    if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(text)) return false
    val month = text.substring(5, 7).toInt()
    val day = text.substring(8, 10).toInt()
    return month in 1..12 && day in 1..31
}

data class VoucherForm(
    val id: String = "",
    val code: String = "",
    val type: DiscountType = DiscountType.FIXED,
    val value: String = "",
    val maxDiscount: String = "",
    val minOrderValue: String = "0",
    val startDate: String = "",
    val endDate: String = "",
    val usageLimit: String = "",
    val usedCount: Int = 0,
    val active: Boolean = true
)

fun voucherFormOf(voucher: Voucher) = VoucherForm(
    id = voucher.id,
    code = voucher.code,
    type = voucher.type,
    value = voucher.value.toString(),
    maxDiscount = voucher.maxDiscount?.toString() ?: "",
    minOrderValue = voucher.minOrderValue.toString(),
    startDate = voucher.startDate,
    endDate = voucher.endDate,
    usageLimit = voucher.usageLimit.toString(),
    usedCount = voucher.usedCount,
    active = voucher.active
)

fun voucherFromForm(form: VoucherForm): Voucher {
    val value = form.value.trim().toLongOrNull()
    checkNotNull(value) { "Giá trị giảm phải là số nguyên." }
    val maxText = form.maxDiscount.trim()
    var maxDiscount: Long? = null
    if (maxText.isNotEmpty()) {
        maxDiscount = maxText.toLongOrNull()
        checkNotNull(maxDiscount) { "Giảm tối đa phải là số nguyên." }
        check(maxDiscount > 0) { "Giảm tối đa phải lớn hơn 0." }
    }
    val minOrder = form.minOrderValue.trim().ifEmpty { "0" }.toLongOrNull()
    checkNotNull(minOrder) { "Đơn tối thiểu phải là số nguyên." }
    check(minOrder >= 0) { "Đơn tối thiểu không được âm." }
    val usageLimit = form.usageLimit.trim().toIntOrNull()
    checkNotNull(usageLimit) { "Số lượt sử dụng phải là số nguyên." }
    check(usageLimit >= form.usedCount) { "Số lượt không được nhỏ hơn số lượt đã dùng (${form.usedCount})." }
    val startDate = form.startDate.trim()
    val endDate = form.endDate.trim()
    check(isIsoDate(startDate)) { "Ngày bắt đầu phải có dạng yyyy-MM-dd." }
    check(isIsoDate(endDate)) { "Ngày kết thúc phải có dạng yyyy-MM-dd." }
    return Voucher(
        id = form.id,
        code = form.code.trim().uppercase(),
        shopId = null,
        type = form.type,
        value = value,
        maxDiscount = if (form.type == DiscountType.PERCENT) maxDiscount else null,
        minOrderValue = minOrder,
        startDate = startDate,
        endDate = endDate,
        usageLimit = usageLimit,
        usedCount = form.usedCount,
        active = form.active
    )
}

data class ShopAction(val label: String, val target: ShopStatus)

fun shopActions(status: ShopStatus): List<ShopAction> {
    val approve = ShopAction("Duyệt", ShopStatus.ACTIVE)
    val suspend = ShopAction("Tạm ngưng", ShopStatus.SUSPENDED)
    val reopen = ShopAction("Mở lại", ShopStatus.ACTIVE)
    val close = ShopAction("Đóng", ShopStatus.CLOSED)
    return when (status) {
        ShopStatus.PENDING -> listOf(approve, close)
        ShopStatus.ACTIVE -> listOf(suspend, close)
        ShopStatus.SUSPENDED -> listOf(reopen, close)
        ShopStatus.CLOSED -> listOf(reopen)
    }
}

fun parentOptions(editingId: String, categories: List<Category>): List<CategoryNode> {
    if (editingId.isEmpty()) return categoryTree(categories)
    val blocked = mutableSetOf(editingId)
    var changed = true
    while (changed) {
        changed = false
        for (category in categories) {
            if (category.parentId in blocked && category.id !in blocked) {
                blocked.add(category.id)
                changed = true
            }
        }
    }
    return categoryTree(categories).filter { node -> node.category.id !in blocked }
}
