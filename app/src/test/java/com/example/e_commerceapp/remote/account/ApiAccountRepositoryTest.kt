package com.example.e_commerceapp.remote.account

import com.example.e_commerceapp.core.model.Address
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.remote.Session
import com.example.e_commerceapp.data.remote.account.ApiAccountRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ApiAccountRepositoryTest {
    private val backend = FakeBackend()
    private val server = MockWebServer()
    private val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
    private lateinit var session: Session
    private lateinit var client: ApiClient

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        server.dispatcher = backend
        server.start()
        session = Session(null)
        client = ApiClient(server.url("/").toString(), session)
    }

    @After
    fun tearDown() {
        scope.cancel()
        server.close()
        Dispatchers.resetMain()
    }

    @Test
    fun loginSavesTokenAndLoadsProfileAndAddresses() = runTest {
        val repository = ApiAccountRepository(client, scope)
        assertFalse(repository.account.value.signedIn)

        repository.login("minhanh@example.com", "123456")

        assertEquals(FakeBackend.TOKEN, session.token.value)
        val state = repository.account.value
        assertTrue(state.signedIn)
        assertFalse(state.isAdmin)
        assertEquals("Nguyễn Minh Anh", state.profile.name)
        assertEquals("minhanh@example.com", state.profile.email)
        assertEquals("0901234567", state.profile.phone)
        assertEquals("12 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM", state.profile.address)
        val addresses = repository.addresses.value
        assertEquals(
            listOf("12 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM", "227 Nguyễn Văn Cừ, Quận 5, TP.HCM"),
            addresses.map { it.id }
        )
        assertEquals(addresses.map { it.id }, addresses.map { it.line })
    }

    @Test
    fun adminRoleBecomesIsAdmin() = runTest {
        backend.role = "admin"
        val repository = ApiAccountRepository(client, scope)
        repository.login("admin@example.com", "123456")
        assertTrue(repository.account.value.isAdmin)
    }

    @Test
    fun wrongPasswordShowsBackendMessage() = runTest {
        val repository = ApiAccountRepository(client, scope)
        val error = expectError { repository.login("minhanh@example.com", "sai") }
        assertEquals("Email hoặc mật khẩu không đúng", error.message)
        assertNull(session.token.value)
        assertFalse(repository.account.value.signedIn)
    }

    @Test
    fun savedTokenLoadsAccountOnStartAndLogoutClears() = runTest {
        session.save(FakeBackend.TOKEN)
        val repository = ApiAccountRepository(client, scope)
        waitFor { repository.account.value.signedIn }
        assertEquals("Nguyễn Minh Anh", repository.account.value.profile.name)

        repository.logout()
        assertNull(session.token.value)
        assertFalse(repository.account.value.signedIn)
        assertTrue(repository.addresses.value.isEmpty())
    }

    @Test
    fun registerRetriesWithAnotherUsernameWhenTaken() = runTest {
        val repository = ApiAccountRepository(client, scope)
        repository.register("Minh Anh", "minhanh@gmail.com", "0912345678", "123456")
        assertTrue(repository.account.value.signedIn)
        val registers = backend.requests.filter { it.startsWith("POST /auth/register") }
        assertEquals(2, registers.size)
        assertTrue(registers[0].contains("\"username\":\"minhanh\""))
        assertTrue(registers[1].contains("\"username\":\"minhanh_5678\""))
        assertTrue(registers[1].contains("\"fullName\":\"Minh Anh\""))
    }

    @Test
    fun changePasswordMapsError() = runTest {
        val repository = ApiAccountRepository(client, scope)
        repository.login("minhanh@example.com", "123456")
        repository.changePassword("123456", "654321")
        val error = expectError { repository.changePassword("sai", "654321") }
        assertEquals("Mật khẩu cũ không đúng", error.message)
    }

    @Test
    fun addressesKeepExactlyOneDefault() = runTest {
        val repository = ApiAccountRepository(client, scope)
        repository.login("minhanh@example.com", "123456")

        val home = "12 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM"
        val work = "227 Nguyễn Văn Cừ, Quận 5, TP.HCM"
        repository.setDefaultAddress(work)
        assertEquals(listOf(work), repository.addresses.value.filter { it.isDefault }.map { it.id })
        assertEquals(work, repository.account.value.profile.address)
        assertTrue(backend.requests.any { it.startsWith("POST /addresses/227%20Nguy") && it.contains("/default") })

        repository.saveAddress(Address("", "1 Lê Lợi"))
        assertEquals(3, repository.addresses.value.size)
        assertEquals(1, repository.addresses.value.count { it.isDefault })
        assertTrue(backend.requests.any { it == "POST /addresses {\"addressLine\":\"1 Lê Lợi\"}" })

        repository.saveAddress(Address("1 Lê Lợi", "2 Lê Lợi"))
        assertTrue(repository.addresses.value.any { it.id == "2 Lê Lợi" && it.line == "2 Lê Lợi" })
        assertTrue(backend.requests.any { it.startsWith("PUT /addresses/1%20L") })

        repository.deleteAddress(work)
        assertEquals(listOf(home, "2 Lê Lợi"), repository.addresses.value.map { it.id })
        assertEquals(listOf(home), repository.addresses.value.filter { it.isDefault }.map { it.id })
        assertTrue(backend.requests.any { it.startsWith("DELETE /addresses/227%20") })
    }

    @Test
    fun unauthorizedClearsSession() = runTest {
        session.save("token-het-han")
        val repository = ApiAccountRepository(client, scope)
        waitFor { session.token.value == null }
        assertFalse(repository.account.value.signedIn)
    }
}
