package com.example.e_commerceapp.remote.account

import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest

class FakeBackend : Dispatcher() {
    val requests = mutableListOf<String>()
    var role = "customer"
    val addresses = mutableListOf(
        Addr("12 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM", true),
        Addr("227 Nguyễn Văn Cừ, Quận 5, TP.HCM", false)
    )
    var cartQuantity = 0
    var stock = 2

    data class Addr(val name: String, val isDefault: Boolean)

    override fun dispatch(request: RecordedRequest): MockResponse {
        val path = request.url.encodedPath
        val segments = request.url.pathSegments
        val body = request.body?.utf8().orEmpty()
        synchronized(requests) { requests += "${request.method} $path $body".trim() }
        val signedIn = request.headers["Authorization"] == "Bearer $TOKEN"
        synchronized(this) {
            return when {
                request.method == "POST" && path == "/auth/login" ->
                    if (body.contains("\"password\":\"123456\"")) ok("""{"token":"$TOKEN","user":${userJson()}}""")
                    else error(401, "UNAUTHORIZED", "Email hoặc mật khẩu không đúng")
                request.method == "POST" && path == "/auth/register" ->
                    if (body.contains("\"username\":\"minhanh\"")) error(409, "DUPLICATE", "Tên đăng nhập đã được sử dụng")
                    else ok("""{"token":"$TOKEN","user":${userJson()}}""", 201)
                !signedIn -> error(401, "UNAUTHORIZED", "Bạn cần đăng nhập")
                path == "/me" && request.method == "GET" -> ok(userJson())
                path == "/me" && request.method == "PUT" -> ok(userJson())
                path == "/auth/change-password" ->
                    if (body.contains("\"oldPassword\":\"123456\"")) ok("""{"message":"Đổi mật khẩu thành công"}""")
                    else error(400, "BAD_REQUEST", "Mật khẩu cũ không đúng")
                path == "/addresses" && request.method == "GET" -> ok(addressesJson())
                path == "/addresses" && request.method == "POST" -> {
                    val name = Regex("\"addressLine\":\"([^\"]*)\"").find(body)!!.groupValues[1]
                    if (addresses.any { it.name == name }) return error(400, "BUSINESS_RULE", "Địa chỉ đã tồn tại")
                    val makeDefault = addresses.isEmpty() || body.contains("\"isDefault\":true")
                    if (makeDefault) replaceAll { it.copy(isDefault = false) }
                    val added = Addr(name, makeDefault)
                    addresses += added
                    ok(addrJson(added), 201)
                }
                segments.size == 3 && segments[0] == "addresses" && segments[2] == "default" -> {
                    val name = segments[1]
                    if (addresses.none { it.name == name }) return error(404, "NOT_FOUND", "Không tìm thấy địa chỉ")
                    replaceAll { it.copy(isDefault = it.name == name) }
                    ok(addrJson(addresses.first { it.name == name }))
                }
                segments.size == 2 && segments[0] == "addresses" && request.method == "PUT" -> {
                    val name = segments[1]
                    val old = addresses.firstOrNull { it.name == name } ?: return error(404, "NOT_FOUND", "Không tìm thấy địa chỉ")
                    val newName = Regex("\"addressLine\":\"([^\"]*)\"").find(body)!!.groupValues[1]
                    val updated = old.copy(name = newName)
                    replaceAll { if (it.name == name) updated else it }
                    ok(addrJson(updated))
                }
                segments.size == 2 && segments[0] == "addresses" && request.method == "DELETE" -> {
                    val name = segments[1]
                    val removed = addresses.first { it.name == name }
                    addresses.remove(removed)
                    if (removed.isDefault && addresses.isNotEmpty()) {
                        val first = addresses.minOf { it.name }
                        replaceAll { it.copy(isDefault = it.name == first) }
                    }
                    MockResponse.Builder().code(204).build()
                }
                path == "/cart" -> ok(cartJson())
                path == "/cart/items/1" && request.method == "PUT" -> {
                    val quantity = Regex("\"quantity\":(\\d+)").find(body)!!.groupValues[1].toInt()
                    if (quantity > stock) return error(400, "BAD_REQUEST", "Chỉ còn $stock sản phẩm trong kho")
                    cartQuantity = quantity
                    ok("""{"variantId":1,"quantity":$quantity}""")
                }
                path == "/cart/items/1" && request.method == "DELETE" -> {
                    cartQuantity = 0
                    MockResponse.Builder().code(204).build()
                }
                else -> error(404, "NOT_FOUND", "Không tìm thấy")
            }
        }
    }

    private fun replaceAll(change: (Addr) -> Addr) {
        val updated = addresses.map(change)
        addresses.clear()
        addresses += updated
    }

    private fun userJson(): String =
        """{"id":1,"username":"minhanh","email":"minhanh@example.com","phone":"0901234567","fullName":"Nguyễn Minh Anh","role":"$role","isSeller":true,"status":"active","shop":{"id":2,"name":"Mộc Studio","status":"active"},"createdAt":"2026-12-13T06:36:34.537Z"}"""

    private fun addrJson(a: Addr): String =
        """{"id":"${a.name}","addressLine":"${a.name}","isDefault":${a.isDefault}}"""

    private fun addressesJson(): String =
        addresses.sortedWith(compareBy({ !it.isDefault }, { it.name })).joinToString(",", "[", "]") { addrJson(it) }

    private fun cartJson(): String {
        if (cartQuantity == 0) return """{"shops":[],"total":0}"""
        val total = 690000L * cartQuantity
        return """{"shops":[{"shopId":1,"shopName":"Sound House","items":[{"variantId":1,"productId":1,"productName":"Tai nghe không dây Studio","imageUrl":"/images/product_headphones.jpg","sku":"P01-TC","label":"Tiêu chuẩn","color":null,"size":null,"price":690000,"categoryId":7,"categoryName":"Âm thanh","quantity":$cartQuantity,"stockQuantity":$stock,"lineTotal":$total,"available":true}],"subtotal":$total}],"total":$total}"""
    }

    private fun ok(json: String, code: Int = 200): MockResponse =
        MockResponse.Builder().code(code).addHeader("Content-Type", "application/json; charset=utf-8").body(json).build()

    private fun error(code: Int, errorCode: String, message: String): MockResponse =
        ok("""{"error":{"code":"$errorCode","message":"$message"}}""", code)

    companion object {
        const val TOKEN = "test-token"
    }
}
