package com.codescene.jetbrains.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UncaughtErrorHandlerTest {
    private val reported = mutableListOf<Pair<Throwable, String>>()
    private val delegated = mutableListOf<Throwable>()
    private val previous = Thread.UncaughtExceptionHandler { _, e -> delegated.add(e) }

    @Test
    fun `an error from codescene is reported and passed on`() {
        val error = withTopFrame("com.codescene.jetbrains.platform.Something")

        UncaughtErrorHandler(previous) { e, context -> reported.add(e to context) }
            .uncaughtException(Thread.currentThread(), error)

        assertEquals(listOf(error to UNCAUGHT_ERROR_CONTEXT), reported)
        assertEquals(listOf<Throwable>(error), delegated)
    }

    @Test
    fun `an error from elsewhere is only passed on`() {
        val error = withTopFrame("com.other.plugin.Something")

        UncaughtErrorHandler(previous) { e, context -> reported.add(e to context) }
            .uncaughtException(Thread.currentThread(), error)

        assertTrue(reported.isEmpty())
        assertEquals(listOf<Throwable>(error), delegated)
    }

    @Test
    fun `a failing report does not throw and still passes the error on`() {
        val error = withTopFrame("com.codescene.jetbrains.core.Something")

        UncaughtErrorHandler(previous) { _, _ -> throw IllegalStateException("telemetry broke") }
            .uncaughtException(Thread.currentThread(), error)

        assertEquals(listOf<Throwable>(error), delegated)
    }

    @Test
    fun `without a previous handler the error is only reported`() {
        val error = withTopFrame("com.codescene.jetbrains.core.Something")

        UncaughtErrorHandler(null) { e, context -> reported.add(e to context) }
            .uncaughtException(Thread.currentThread(), error)

        assertEquals(1, reported.size)
    }

    private fun withTopFrame(className: String) =
        RuntimeException().apply { stackTrace = arrayOf(StackTraceElement(className, "run", "Some.kt", 1)) }
}
