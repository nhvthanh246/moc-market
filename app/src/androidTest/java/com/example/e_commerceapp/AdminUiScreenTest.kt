package com.example.e_commerceapp

import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.core.util.money
import com.example.e_commerceapp.data.mock.MockData
import com.example.e_commerceapp.ui.feature.admin.*
import com.example.e_commerceapp.ui.navigation.AdminRoutes
import com.example.e_commerceapp.ui.theme.EcommerceAppTheme
import org.junit.Assert.*
import org.junit.Test

class AdminUiScreenTest {
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private fun find(node: AccessibilityNodeInfo?, predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (node == null) return null
        if (predicate(node)) return node
        for (i in 0 until node.childCount) find(node.getChild(i), predicate)?.let { return it }
        return null
    }
    private fun node(text: String): AccessibilityNodeInfo {
        SystemClock.sleep(500)
        repeat(25) {
            inst.waitForIdleSync()
            val root = inst.uiAutomation.rootInActiveWindow
            find(root) { it.text?.toString()?.lines()?.contains(text) == true || it.contentDescription?.toString() == text }?.let { return it }
            find(root) { it.isScrollable }?.performAction(if (it < 3) AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD else AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            SystemClock.sleep(200)
        }
        throw AssertionError("Missing: $text")
    }
    private fun click(text: String) {
        fun clickableParent(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            var current: AccessibilityNodeInfo? = node
            while (current != null) {
                if (current.isClickable) return current
                current = current.parent
            }
            return null
        }
        repeat(25) {
            inst.waitForIdleSync()
            val root = inst.uiAutomation.rootInActiveWindow
            val match = find(root) {
                (it.text?.toString()?.lines()?.contains(text) == true || it.contentDescription?.toString() == text) && clickableParent(it) != null
            }
            if (match != null) {
                assertTrue(clickableParent(match)!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                inst.waitForIdleSync()
                SystemClock.sleep(500)
                return
            }
            find(root) { it.isScrollable }?.performAction(if (it < 3) AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD else AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            SystemClock.sleep(200)
        }
        throw AssertionError("Missing clickable element: $text")
    }
    private fun edit(text: String) {
        val field = find(inst.uiAutomation.rootInActiveWindow) { it.isEditable } ?: error("No field")
        assertTrue(field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }))
        inst.waitForIdleSync()
    }

    @Test fun dashboardRoutesAndAllScreensRenderWithLargeTextAndEmptyData() {
        val screen = mutableIntStateOf(0)
        val empty = mutableStateOf(false)
        val large = mutableStateOf(false)
        val opened = mutableListOf<String>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, if (large.value) 1.6f else 1f)) {
                    EcommerceAppTheme(darkTheme = large.value) {
                        Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).width(if (large.value) 320.dp else 400.dp).fillMaxHeight()) {
                            key(screen.intValue, empty.value, large.value) {
                                val users = if (empty.value) emptyList() else MockData.users().map { if (large.value) it.copy(name = it.name + " · Tài khoản kiểm thử tên dài", email = "diachi.email.dai.de.kiem.tra.bo.cuc." + it.email) else it }
                                val shops = if (empty.value) emptyList() else MockData.shops.map { if (large.value) it.copy(name = it.name + " · Gian hàng kiểm thử tên dài", description = it.description.repeat(3)) else it }
                                val products = if (empty.value) emptyList() else MockData.products()
                                val orders = if (empty.value) emptyList() else MockData.orders()
                                when (screen.intValue) {
                                    0 -> AdminScreen(users, shops, products, orders, AdminRoutes.menu, opened::add)
                                    1 -> AdminUsersScreen(users, shops) { _, _ -> }
                                    2 -> AdminShopsScreen(shops, products) { _, _ -> }
                                    3 -> AdminCategoriesScreen(if (empty.value) emptyList() else MockData.categories, products) { _, _, _, _, _ -> }
                                    4 -> AdminVouchersScreen(if (empty.value) emptyList() else MockData.vouchers(), { _, _ -> }, { _, _ -> })
                                    5 -> AdminCarriersScreen(if (empty.value) emptyList() else MockData.carriers(), { _, _, _, _ -> }, { _, _ -> })
                                    else -> AdminReportsScreen(orders, shops, products, if (empty.value) emptyList() else MockData.categories)
                                }
                            }
                        }
                    }
                }
            } }
            node("Quản lý toàn sàn")
            node("1 gian hàng đang chờ duyệt")
            AdminRoutes.menu.forEach { item ->
                scenario.onActivity { screen.intValue = 1 }
                node("7 tài khoản toàn sàn")
                scenario.onActivity { screen.intValue = 0 }
                node("Quản lý toàn sàn")
                node("Quản lý hệ thống")
                click(item.title)
                scenario.onActivity { assertEquals(item.route, opened.last()) }
            }
            for (isLarge in listOf(false, true)) {
                scenario.onActivity { large.value = isLarge }
                for (isEmpty in listOf(false, true)) {
                    scenario.onActivity { empty.value = isEmpty }
                    for (s in 0..6) {
                        scenario.onActivity { screen.intValue = s }
                        node(listOf("Quản lý toàn sàn", "Tài khoản", "Gian hàng", if (isEmpty) "Chưa có danh mục" else "Danh mục (7)",
                            if (isEmpty) "Chưa có voucher" else "Voucher toàn sàn", if (isEmpty) "Chưa có đơn vị vận chuyển" else "Đơn vị vận chuyển", "Báo cáo")[s])
                        if (s == 6 && !isEmpty) node(money(totalRevenue(MockData.orders())))
                        if (!isEmpty) {
                            val bitmap = inst.uiAutomation.takeScreenshot()
                            val directory = inst.targetContext.getExternalFilesDir("admin-ui-review")!!
                            directory.mkdirs()
                            java.io.File(directory, "screen-$s-large-$isLarge.png").outputStream().use {
                                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                            }
                            bitmap.recycle()
                        }
                    }
                }
            }
        }
    }

    @Test fun accountSearchAndConfirmationPreserveLockUnlockCallbacks() {
        val user = mutableStateOf(MockData.users().first())
        val calls = mutableListOf<Pair<String, Boolean>>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { EcommerceAppTheme {
                AdminUsersScreen(listOf(user.value), MockData.shops) { email, locked ->
                    calls += email to locked
                    user.value = user.value.copy(locked = locked)
                }
            } } }
            edit("no-match")
            node("Không tìm thấy")
            edit("")
            click("Khóa")
            node("Khóa tài khoản?")
            scenario.onActivity { assertTrue(calls.isEmpty()) }
            click("Hủy")
            scenario.onActivity { assertTrue(calls.isEmpty()) }
            click("Khóa"); click("Khóa")
            node("Đã khóa")
            click("Mở khóa"); click("Mở khóa")
            node("Hoạt động")
            scenario.onActivity { assertEquals(listOf(user.value.email to true, user.value.email to false), calls) }
        }
    }

    @Test fun categoryVoucherAndCarrierFormsPreservePayloadsAndSwitches() {
        val screen = mutableIntStateOf(0)
        val categoryCalls = mutableListOf<List<String?>>()
        val voucherCalls = mutableListOf<VoucherForm>()
        val carrierCalls = mutableListOf<List<String>>()
        val switches = mutableListOf<Pair<String, Boolean>>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { EcommerceAppTheme {
                key(screen.intValue) {
                    when (screen.intValue) {
                        0 -> AdminCategoriesScreen(MockData.categories, MockData.products()) { id, name, parent, rate, done ->
                            categoryCalls += listOf(id, name, parent, rate); done()
                        }
                        1 -> AdminVouchersScreen(MockData.vouchers(), { form, done -> voucherCalls += form; done() },
                            { id, active -> switches += id to active })
                        else -> AdminCarriersScreen(MockData.carriers(), { id, name, active, done ->
                            carrierCalls += listOf(id, name, active.toString()); done()
                        }, { id, active -> switches += id to active })
                    }
                }
            } } }
            click("Thời trang"); node("Sửa danh mục"); click("Lưu")
            scenario.onActivity { assertEquals(listOf("fashion", "Thời trang", null, "6"), categoryCalls.single()) }
            click("Thêm"); node("Thêm danh mục"); edit("Danh mục kiểm thử"); click("Lưu")
            scenario.onActivity { assertEquals("", categoryCalls.last()[0]); assertEquals("Danh mục kiểm thử", categoryCalls.last()[1]) }
            scenario.onActivity { screen.intValue = 1 }
            click("Sửa"); node("Sửa voucher"); click("Lưu")
            scenario.onActivity { assertEquals(voucherFormOf(MockData.vouchers().first { it.shopId == null }), voucherCalls.single()) }
            click("Bật/tắt voucher FREESHIP30")
            scenario.onActivity { assertEquals("v-3" to false, switches.last()) }
            click("Thêm"); node("Tạo voucher toàn sàn"); click("Hủy")
            scenario.onActivity { assertEquals(1, voucherCalls.size); screen.intValue = 2 }
            click("Đổi tên"); node("Đổi tên đơn vị"); edit("Vận chuyển kiểm thử"); click("Lưu")
            scenario.onActivity { assertEquals(listOf("ghn", "Vận chuyển kiểm thử", "true"), carrierCalls.single()) }
            click("Bật/tắt Giao Hàng Nhanh")
            scenario.onActivity { assertEquals("ghn" to false, switches.last()) }
            click("Thêm"); node("Thêm đơn vị vận chuyển"); edit("Đơn vị kiểm thử"); click("Lưu")
            scenario.onActivity { assertEquals(listOf("", "Đơn vị kiểm thử", "true"), carrierCalls.last()) }
        }
    }

    @Test fun shopActionsAndFiltersKeepExistingTransitions() {
        val shop = mutableStateOf(MockData.shops.last())
        val calls = mutableListOf<ShopStatus>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { EcommerceAppTheme {
                AdminShopsScreen(listOf(shop.value), emptyList()) { id, status ->
                    assertEquals(shop.value.id, id); calls += status; shop.value = shop.value.copy(status = status)
                }
            } } }
            click("Đang hoạt động (0)"); node("Không có gian hàng")
            click("Tất cả")
            for (action in listOf("Duyệt", "Tạm ngưng", "Mở lại", "Đóng", "Mở lại")) {
                click(action); node("$action gian hàng?"); click(action)
            }
            scenario.onActivity { assertEquals(listOf(ShopStatus.ACTIVE, ShopStatus.SUSPENDED, ShopStatus.ACTIVE,
                ShopStatus.CLOSED, ShopStatus.ACTIVE), calls) }
        }
    }
}
