package com.example.e_commerceapp.app

import android.content.Context
import com.example.e_commerceapp.BuildConfig
import com.example.e_commerceapp.data.mock.*
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.remote.Session
import com.example.e_commerceapp.data.remote.account.*
import com.example.e_commerceapp.data.remote.catalog.*
import com.example.e_commerceapp.data.remote.order.*
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class AppContainer(context: Context? = null, baseUrl: String = "") {
    val usesBackend: Boolean = baseUrl.isNotBlank()

    val products: ProductRepository
    val cart: CartRepository
    val vouchers: VoucherRepository
    val orders: OrderRepository
    val account: AccountRepository
    val management: ManagementRepository

    val offline: StateFlow<Boolean>

    init {
        if (usesBackend) {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            val client = ApiClient(baseUrl, Session(context))
            offline = client.offline
            products = ApiProductRepository(client, scope)
            cart = ApiCartRepository(client, scope)
            vouchers = ApiVoucherRepository(client, scope)
            orders = ApiOrderRepository(client, scope)
            account = ApiAccountRepository(client, scope)
            management = ApiManagementRepository(client, scope)
        } else {
            val store = MockStore()
            offline = MutableStateFlow(false)
            products = MockProductRepository(store)
            cart = MockCartRepository(store)
            vouchers = MockVoucherRepository(store)
            orders = MockOrderRepository(store, vouchers)
            account = MockAccountRepository(store)
            management = MockManagementRepository(store)
        }
    }

    suspend fun refreshAll() {
        val loads: List<suspend () -> Unit> = listOf(
            { account.refresh() },
            { products.refresh() },
            { vouchers.refresh() },
            { cart.refresh() },
            { orders.refresh() },
            { management.refresh() }
        )
        for (load in loads) {
            try {
                load()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (ignored: Exception) {
            }
        }
    }

    companion object {
        fun create(context: Context): AppContainer = AppContainer(context.applicationContext, BuildConfig.API_BASE_URL)
    }
}
