package com.example.e_commerceapp.remote.account

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.Assert.assertTrue
import org.junit.Assert.fail

suspend fun expectError(block: suspend () -> Unit): IllegalStateException {
    try {
        block()
    } catch (exception: IllegalStateException) {
        return exception
    }
    fail("Mong đợi IllegalStateException")
    throw AssertionError()
}

suspend fun waitFor(condition: () -> Boolean) = withContext(Dispatchers.Default) {
    val end = System.currentTimeMillis() + 5_000
    while (!condition() && System.currentTimeMillis() < end) Thread.sleep(10)
    assertTrue("Hết thời gian chờ", condition())
}
