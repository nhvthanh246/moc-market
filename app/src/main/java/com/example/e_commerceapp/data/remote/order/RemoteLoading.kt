package com.example.e_commerceapp.data.remote.order

import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

private const val PAGE_SIZE = 100
private const val MAX_PAGES = 50

internal suspend fun <T> loadAllPages(load: suspend (page: Int, size: Int) -> List<T>): List<T> {
    val result = mutableListOf<T>()
    for (page in 1..MAX_PAGES) {
        val items = load(page, PAGE_SIZE)
        result.addAll(items)
        if (items.size < PAGE_SIZE) break
    }
    return result
}

internal suspend fun <T> nullIfForbidden(block: suspend () -> T): T? {
    return try {
        block()
    } catch (exception: HttpException) {
        if (exception.code() == 401 || exception.code() == 403) null else throw exception
    }
}

internal suspend fun ignoreErrors(block: suspend () -> Unit) {
    try {
        block()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
    }
}
