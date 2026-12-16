package com.codescene.jetbrains.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorTelemetryTest {
    @Test
    fun `isOriginatingFromCodescene accepts a top frame in the plugin package`() {
        assertTrue(isOriginatingFromCodescene(withTopFrame("com.codescene.jetbrains.core.SomeClass")))
    }

    @Test
    fun `isOriginatingFromCodescene rejects a top frame of another plugin`() {
        assertFalse(isOriginatingFromCodescene(withTopFrame("com.other.plugin.SomeClass")))
    }

    @Test
    fun `isOriginatingFromCodescene rejects a codescene frame below the top one`() {
        val error =
            RuntimeException().apply {
                stackTrace = arrayOf(frame("java.util.HashMap"), frame("com.codescene.jetbrains.core.SomeClass"))
            }

        assertFalse(isOriginatingFromCodescene(error))
    }

    @Test
    fun `isOriginatingFromCodescene rejects an error without a stack`() {
        assertFalse(isOriginatingFromCodescene(RuntimeException().apply { stackTrace = emptyArray() }))
    }

    @Test
    fun `the params carry the error as it is, with its causes, context and repository paths`() {
        val cause = IllegalArgumentException("bad path /home/user/project")
        val error = IllegalStateException("boom in /home/user/project", cause)

        val params = telemetryErrorParams(error, "code-health-monitor", listOf("/home/user/project", "", "/r", "/r"))

        assertEquals("java.lang.IllegalStateException", params.get("name").asText())
        assertEquals("boom in /home/user/project", params.get("message").asText())
        assertEquals(error.stackTraceToString(), params.get("stack").asText())
        assertTrue(params.get("stack").asText().contains("Caused by: java.lang.IllegalArgumentException"))
        assertEquals("code-health-monitor", params.get("context").asText())
        assertEquals(listOf("/home/user/project", "/r"), params.get("repository-paths").map { it.asText() })
    }

    @Test
    fun `the params leave out what the error does not have`() {
        val params = telemetryErrorParams(IllegalStateException())

        assertEquals(setOf("name", "stack"), params.fieldNames().asSequence().toSet())
        assertNull(params.get("message"))
    }

    private fun withTopFrame(className: String) = RuntimeException().apply { stackTrace = arrayOf(frame(className)) }

    private fun frame(className: String) = StackTraceElement(className, "run", "SomeClass.kt", 1)
}
