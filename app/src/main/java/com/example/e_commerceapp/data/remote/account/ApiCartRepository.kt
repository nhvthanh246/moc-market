package com.example.e_commerceapp.data.remote.account

import com.example.e_commerceapp.core.model.*
import com.example.e_commerceapp.data.remote.ApiClient
import com.example.e_commerceapp.data.repository.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ApiCartRepository(private val client: ApiClient, private val scope: CoroutineScope) : CartRepository {
    private val api = client.create<CartApi>()
    private val mutableCart = MutableStateFlow<List<CartItem>>(emptyList())
    override val cart: StateFlow<List<CartItem>> = mutableCart.asStateFlow()

    private val loadLock = Mutex()

    init {
        scope.launch {
            client.session.token.collectLatest { token ->
                if (token == null) {
                    mutableCart.value = emptyList()
                } else {
                    try {
                        load(token)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (ignored: Exception) {
                    }
                }
            }
        }
    }

    override suspend fun add(product: Product, variant: Variant): Boolean {
        requireSignedIn()
        refresh()
        val existing = mutableCart.value.find { item -> item.variant.id == variant.id }
        val currentQuantity = existing?.quantity ?: 0
        val stock = existing?.variant?.stock ?: variant.stock
        if (currentQuantity + 1 > stock) return false
        try {
            client.call { api.setQuantity(variant.id, QuantityRequest(currentQuantity + 1)) }
        } catch (exception: IllegalStateException) {
            if (exception.message?.startsWith("Chỉ còn") != true) throw exception
            refresh()
            return false
        }
        refresh()
        return true
    }

    override suspend fun changeQuantity(variantId: String, delta: Int) {
        requireSignedIn()
        refresh()
        val item = mutableCart.value.find { cartItem -> cartItem.variant.id == variantId } ?: return
        val newQuantity = (item.quantity + delta).coerceAtMost(item.variant.stock)
        when {
            newQuantity <= 0 -> client.call { api.removeItem(variantId) }
            newQuantity == item.quantity -> return
            else -> client.call { api.setQuantity(variantId, QuantityRequest(newQuantity)) }
        }
        refresh()
    }

    override suspend fun remove(variantId: String) {
        if (client.session.token.value == null) {
            mutableCart.value = mutableCart.value.filterNot { item -> item.variant.id == variantId }
            return
        }
        client.call { api.removeItem(variantId) }
        refresh()
    }

    override suspend fun refresh() {
        val token = client.session.token.value
        if (token == null) {
            mutableCart.value = emptyList()
        } else {
            load(token)
        }
    }

    private suspend fun load(token: String) = loadLock.withLock {
        val items = client.call { api.cart() }.toCartItems(client::absoluteUrl)
        if (client.session.token.value == token) mutableCart.value = items
    }

    private fun requireSignedIn() {
        check(client.session.token.value != null) { "Vui lòng đăng nhập để thêm vào giỏ hàng." }
    }
}
