package com.iptvmaster.app.core.common

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppResultTest {

    @Test
    fun mapAndHelpers_transformSuccessAndPreserveError() {
        val success: AppResult<Int> = AppResult.Success(10)
        val mapped = success.map { it * 2 }
        assertEquals(AppResult.Success(20), mapped)
        assertEquals(20, mapped.getOrNull())

        var seenSuccess = 0
        var seenError = false
        mapped.onSuccess { seenSuccess = it }.onError { seenError = true }
        assertEquals(20, seenSuccess)
        assertEquals(false, seenError)

        val error: AppResult<Int> = AppResult.Error("boom")
        assertEquals(error, error.map { it * 2 })
        assertNull(error.getOrNull())
        var errorMessage: String? = null
        error.onError { errorMessage = it.message }
        assertEquals("boom", errorMessage)
    }

    @Test
    fun runCatchingAppResult_wrapsExceptionsIntoError() = runTest {
        val result = runCatchingAppResult<String> {
            throw IllegalStateException("network down")
        }
        assertTrue(result is AppResult.Error)
        val err = result as AppResult.Error
        assertEquals("network down", err.message)
        assertTrue(err.cause is IllegalStateException)
    }

    @Test(expected = CancellationException::class)
    fun runCatchingAppResult_rethrowsCancellationException() = runTest {
        runCatchingAppResult<String> {
            throw CancellationException("cancelled")
        }
    }
}
