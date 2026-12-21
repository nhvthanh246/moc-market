package com.example.e_commerceapp.customer

import com.example.e_commerceapp.app.AppContainer
import com.example.e_commerceapp.core.model.Address
import com.example.e_commerceapp.core.model.Profile
import com.example.e_commerceapp.data.mock.MockData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ProfileAddressTest {
    @Test fun loginUsesDefaultAddressFromAddressBook() = runBlocking {
        val account = AppContainer().account
        assertEquals("", account.account.value.profile.address)
        account.login(MockData.DEMO_EMAIL, MockData.DEMO_PASSWORD)
        assertEquals(account.addresses.value.first { it.isDefault }.line, account.account.value.profile.address)
    }

    @Test fun changingAndEditingDefaultKeepsProfileInSync() = runBlocking {
        val account = AppContainer().account
        account.login(MockData.DEMO_EMAIL, MockData.DEMO_PASSWORD)
        val other = account.addresses.value.first { !it.isDefault }
        account.setDefaultAddress(other.id)
        assertEquals(other.line, account.account.value.profile.address)
        account.saveAddress(other.copy(line = "Địa chỉ mới", isDefault = false))
        assertTrue(account.addresses.value.first { it.id == other.id }.isDefault)
        assertEquals("Địa chỉ mới", account.account.value.profile.address)
        val nonDefault = account.addresses.value.first { !it.isDefault }
        account.saveAddress(nonDefault.copy(line = "Địa chỉ phụ"))
        assertEquals("Địa chỉ mới", account.account.value.profile.address)
    }

    @Test fun deletionPromotesRemainingAddressThenClearsProfileWhenEmpty() = runBlocking {
        val account = AppContainer().account
        account.login(MockData.DEMO_EMAIL, MockData.DEMO_PASSWORD)
        account.deleteAddress(account.addresses.value.first { it.isDefault }.id)
        assertEquals(account.addresses.value.first { it.isDefault }.line, account.account.value.profile.address)
        account.deleteAddress(account.addresses.value.single().id)
        assertEquals("", account.account.value.profile.address)
        account.logout()
        account.login(MockData.DEMO_EMAIL, MockData.DEMO_PASSWORD)
        assertEquals("", account.account.value.profile.address)
    }

    @Test fun addingFirstAndNewDefaultUpdatesProfileWithoutChangingNonDefaultBehavior() = runBlocking {
        val account = AppContainer().account
        account.login(MockData.DEMO_EMAIL, MockData.DEMO_PASSWORD)
        account.addresses.value.toList().forEach { account.deleteAddress(it.id) }
        val address = Address("", "Nhà", "Người nhận", "0901234567", "Địa chỉ đầu")
        account.saveAddress(address)
        assertEquals("Địa chỉ đầu", account.account.value.profile.address)
        account.saveAddress(address.copy(line = "Địa chỉ phụ"))
        assertEquals("Địa chỉ đầu", account.account.value.profile.address)
        account.saveAddress(address.copy(line = "Mặc định mới", isDefault = true))
        assertEquals("Mặc định mới", account.account.value.profile.address)
        assertEquals(1, account.addresses.value.count { it.isDefault })
    }

    @Test fun savingProfileCannotOverwriteAddressBookDefaultWithStaleAddress() = runBlocking {
        val account = AppContainer().account
        account.login(MockData.DEMO_EMAIL, MockData.DEMO_PASSWORD)
        val expected = account.addresses.value.first { it.isDefault }.line
        account.updateProfile(account.account.value.profile.copy(name = "Tên mới", address = "Địa chỉ cũ"))
        assertEquals("Tên mới", account.account.value.profile.name)
        assertEquals(expected, account.account.value.profile.address)
    }

    @Test fun everySeedAccountKeepsItsOwnSampleAddresses() = runBlocking {
        val account = AppContainer().account
        for (user in MockData.users()) {
            account.login(user.email, MockData.DEMO_PASSWORD)
            assertEquals(MockData.addresses(), account.addresses.value)
            assertEquals(MockData.addresses().first { it.isDefault }.line, account.account.value.profile.address)
            account.logout()
            assertTrue(account.addresses.value.isEmpty())
            assertEquals("", account.account.value.profile.address)
        }
    }

    @Test fun newAccountsStartEmptyAndRestoreOnlyTheirOwnAddresses() = runBlocking {
        val container = AppContainer()
        val account = container.account
        account.login(MockData.DEMO_EMAIL, MockData.DEMO_PASSWORD)
        val demoAddresses = account.addresses.value
        account.register("Người mới", "new@example.com", "0900000091", "123456")
        assertTrue(account.addresses.value.isEmpty())
        assertEquals("", account.account.value.profile.address)
        val mine = Address("", "Nhà mới", "Người mới", "0900000091", "Địa chỉ riêng")
        account.saveAddress(mine)
        val saved = account.addresses.value.single()
        assertTrue(saved.isDefault)
        assertEquals(mine.line, account.account.value.profile.address)
        account.register("Người khác", "other@example.com", "0900000092", "123456")
        assertTrue(account.addresses.value.isEmpty())
        assertEquals("", account.account.value.profile.address)
        account.deleteAddress(saved.id)
        account.logout()
        account.login("NEW@example.com", "123456")
        assertEquals(listOf(saved), account.addresses.value)
        account.saveAddress(saved.copy(line = "Đã sửa địa chỉ riêng"))
        account.logout()
        account.login(MockData.DEMO_EMAIL, MockData.DEMO_PASSWORD)
        assertEquals(demoAddresses, account.addresses.value)
        account.setDefaultAddress(demoAddresses.last().id)
        account.logout()
        account.login("new@example.com", "123456")
        assertEquals("Đã sửa địa chỉ riêng", account.account.value.profile.address)
        assertEquals(1, account.addresses.value.size)
        account.deleteAddress(saved.id)
        account.logout()
        account.login("new@example.com", "123456")
        assertTrue(account.addresses.value.isEmpty())
        assertEquals("", account.account.value.profile.address)
    }

    @Test fun checkoutAfterSwitchUsesNewAccountsAddress() = runBlocking {
        val container = AppContainer()
        val account = container.account
        account.login(MockData.DEMO_EMAIL, MockData.DEMO_PASSWORD)
        account.register("Người mới", "new@example.com", "0900000091", "123456")
        val address = Address("", "Nhà", "Người mới", "0900000091", "Địa chỉ riêng")
        account.saveAddress(address)
        val product = container.products.products.value.first()
        container.cart.add(product, product.variants.first())
        container.orders.checkout(com.example.e_commerceapp.data.repository.CheckoutOptions())
        val order = container.orders.orders.value.first()
        assertEquals("new@example.com", order.customerEmail)
        assertEquals(address.fullText, order.address)
    }

    @Test fun modelDefaultsContainNoDemoIdentity() {
        assertEquals(Profile("", "", "", ""), Profile())
    }
}
