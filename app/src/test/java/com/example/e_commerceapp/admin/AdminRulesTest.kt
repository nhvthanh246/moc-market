package com.example.e_commerceapp.admin

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.ui.feature.admin.*
import org.junit.Assert.*
import org.junit.Test

class AdminRulesTest {
    private val shops = listOf(Shop("s1", "Shop", ownerEmail = "seller@example.com"))
    private val users = listOf(
        UserAccount("admin@example.com", "Quản trị", "0900", isAdmin = true),
        UserAccount("SELLER@example.com", "Người Bán", "0901"),
        UserAccount("buyer@example.com", "Khách Mua", "0902")
    )

    @Test
    fun roleDependsOnAdminFlagAndShopOwnership() {
        assertEquals("Admin", roleOf(users[0], shops))
        assertEquals("Người bán", roleOf(users[1], shops))
        assertEquals("Khách hàng", roleOf(users[2], shops))
    }

    @Test
    fun searchMatchesNameEmailAndPhone() {
        assertEquals(3, searchUsers(users, "  ").size)
        assertEquals("buyer@example.com", searchUsers(users, "khách").single().email)
        assertEquals("SELLER@example.com", searchUsers(users, "seller@").single().email)
        assertEquals("admin@example.com", searchUsers(users, "0900").single().email)
        assertTrue(searchUsers(users, "không có").isEmpty())
    }

    @Test
    fun categoryTreePutsChildrenRightAfterParent() {
        val categories = listOf(
            Category("a", "A"),
            Category("b", "B"),
            Category("a1", "A1", parentId = "a"),
            Category("a1x", "A1X", parentId = "a1"),
            Category("b1", "B1", parentId = "b"),
            Category("lost", "Mồ côi", parentId = "missing")
        )
        val tree = categoryTree(categories)
        assertEquals(listOf("a", "a1", "a1x", "b", "b1", "lost"), tree.map { node -> node.category.id })
        assertEquals(listOf(0, 1, 2, 0, 1, 0), tree.map { node -> node.depth })
    }

    @Test
    fun parentOptionsExcludeSelfAndDescendants() {
        val categories = listOf(
            Category("a", "A"),
            Category("a1", "A1", parentId = "a"),
            Category("a1x", "A1X", parentId = "a1"),
            Category("b", "B")
        )
        assertEquals(listOf("a", "b"), parentOptions("a1", categories).map { node -> node.category.id })
        assertEquals(4, parentOptions("", categories).size)
    }

    @Test
    fun commissionPercentIsParsedAndValidated() {
        assertEquals(0.05, parseCommissionPercent("5"), 1e-9)
        assertEquals(0.055, parseCommissionPercent(" 5,5 "), 1e-9)
        assertThrows(IllegalStateException::class.java) { parseCommissionPercent("abc") }
        assertThrows(IllegalStateException::class.java) { parseCommissionPercent("101") }
        assertThrows(IllegalStateException::class.java) { parseCommissionPercent("-1") }
        assertEquals("6", commissionInputText(0.06))
    }

    @Test
    fun shopActionsFollowStatus() {
        assertEquals(listOf(ShopStatus.ACTIVE, ShopStatus.CLOSED), shopActions(ShopStatus.PENDING).map { it.target })
        assertEquals("Duyệt", shopActions(ShopStatus.PENDING).first().label)
        assertEquals(listOf(ShopStatus.SUSPENDED, ShopStatus.CLOSED), shopActions(ShopStatus.ACTIVE).map { it.target })
        assertEquals(listOf("Mở lại", "Đóng"), shopActions(ShopStatus.SUSPENDED).map { it.label })
        assertEquals(listOf(ShopStatus.ACTIVE), shopActions(ShopStatus.CLOSED).map { it.target })
    }

    @Test
    fun isoDateCheck() {
        assertTrue(isIsoDate("2026-12-31"))
        assertFalse(isIsoDate("31/12/2026"))
        assertFalse(isIsoDate("2026-13-01"))
        assertFalse(isIsoDate("2026-1-01"))
    }

    @Test
    fun voucherFormBecomesPlatformVoucher() {
        val form = VoucherForm(
            code = " sale20 ", type = DiscountType.PERCENT, value = "20", maxDiscount = "50000",
            minOrderValue = "", startDate = "2026-12-01", endDate = "2026-12-31", usageLimit = "100"
        )
        val voucher = voucherFromForm(form)
        assertNull(voucher.shopId)
        assertEquals("SALE20", voucher.code)
        assertEquals(20L, voucher.value)
        assertEquals(50_000L, voucher.maxDiscount)
        assertEquals(0L, voucher.minOrderValue)
        assertEquals(100, voucher.usageLimit)
        assertNull(voucherFromForm(form.copy(type = DiscountType.FIXED, value = "30000")).maxDiscount)
    }

    @Test
    fun voucherFormRejectsBadInput() {
        val good = VoucherForm(code = "A", value = "1000", startDate = "2026-12-01", endDate = "2026-12-31", usageLimit = "5")
        voucherFromForm(good)
        assertThrows(IllegalStateException::class.java) { voucherFromForm(good.copy(value = "abc")) }
        assertThrows(IllegalStateException::class.java) { voucherFromForm(good.copy(usageLimit = "")) }
        assertThrows(IllegalStateException::class.java) { voucherFromForm(good.copy(startDate = "01/12/2026")) }
        assertThrows(IllegalStateException::class.java) {
            voucherFromForm(good.copy(type = DiscountType.PERCENT, maxDiscount = "x"))
        }
        assertThrows(IllegalStateException::class.java) { voucherFromForm(good.copy(usedCount = 10)) }
    }

    @Test
    fun editingVoucherKeepsIdAndUsage() {
        val voucher = Voucher("v-9", "OLD", null, DiscountType.FIXED, 10_000, startDate = "2026-01-01",
            endDate = "2026-02-01", usageLimit = 10, usedCount = 3, active = false)
        assertEquals(voucher, voucherFromForm(voucherFormOf(voucher)))
    }
}
