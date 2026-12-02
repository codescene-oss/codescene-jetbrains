package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.util.TelemetryEvents
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthTelemetryTest {
    private val mapper = ObjectMapper()

    private fun authStatus(
        state: String,
        errorCode: String? = null,
        userId: String? = null,
    ): ObjectNode {
        val status = mapper.createObjectNode()
        status.put("state", state)
        status.putNull("credential-source")
        status.put("env-token-present", false)

        val server = mapper.createObjectNode()
        server.put("url", "https://codescene.io")
        server.put("onprem", false)
        server.put("source", "default")
        server.put("pat-url", "https://codescene.io/users/me/pat")
        status.set<ObjectNode>("server", server)

        status.putNull("oauth-supported")
        status.putNull("account")
        status.putNull("license")
        status.putNull("expires-at")
        status.putNull("login")

        if (userId != null) {
            val user = mapper.createObjectNode()
            user.put("id", userId)
            user.put("name", "Ada Lovelace")
            status.set<ObjectNode>("user", user)
        } else {
            status.putNull("user")
        }

        if (errorCode != null) {
            val error = mapper.createObjectNode()
            error.put("code", errorCode)
            error.put("message", "Error message")
            status.set<ObjectNode>("error", error)
        } else {
            status.putNull("error")
        }

        return status
    }

    @Test
    fun `signInFailed returns event with error code`() {
        val event = signInFailed("auth/timeout")

        assertEquals(TelemetryEvents.AUTH_SIGN_IN_FAILED, event.name)
        assertEquals(mapOf("error-code" to "auth/timeout"), event.data)
    }

    @Test
    fun `signInFailed with null code returns unknown`() {
        val event = signInFailed(null)

        assertEquals(TelemetryEvents.AUTH_SIGN_IN_FAILED, event.name)
        assertEquals(mapOf("error-code" to "unknown"), event.data)
    }

    @Test
    fun `reauthorizeFailed returns event with error code`() {
        val event = reauthorizeFailed("auth/reauthorization-failed")

        assertEquals(TelemetryEvents.AUTH_REAUTHORIZE_FAILED, event.name)
        assertEquals(mapOf("error-code" to "auth/reauthorization-failed"), event.data)
    }

    @Test
    fun `reauthorizeFailed with null code returns unknown`() {
        val event = reauthorizeFailed(null)

        assertEquals(TelemetryEvents.AUTH_REAUTHORIZE_FAILED, event.name)
        assertEquals(mapOf("error-code" to "unknown"), event.data)
    }

    @Test
    fun `signInRpcFailed is suppressed once signing-in was reached`() {
        assertNull(signInRpcFailed("auth/network", true))
    }

    @Test
    fun `signInRpcFailed reports the code when signing-in was never reached`() {
        assertEquals(signInFailed("auth/network"), signInRpcFailed("auth/network", false))
        assertEquals(signInFailed(null), signInRpcFailed(null, false))
    }

    @Test
    fun `signInOutcome returns null when previous is null`() {
        val next = authStatus("signed-in", userId = "1234")

        val event = signInOutcome(null, next)

        assertNull(event)
    }

    @Test
    fun `signInOutcome returns null when previous was not signing-in`() {
        val previous = authStatus("signed-out")
        val next = authStatus("signed-in", userId = "1234")

        val event = signInOutcome(previous, next)

        assertNull(event)
    }

    @Test
    fun `signInOutcome returns null when still signing in`() {
        val previous = authStatus("signing-in")
        val next = authStatus("signing-in")

        val event = signInOutcome(previous, next)

        assertNull(event)
    }

    @Test
    fun `signInOutcome returns completed when successfully signed in`() {
        val previous = authStatus("signing-in")
        val next = authStatus("signed-in", userId = "1234")

        val event = signInOutcome(previous, next)

        assertEquals(TelemetryEvents.AUTH_SIGN_IN_COMPLETED, event?.name)
        assertEquals(emptyMap<String, Any>(), event?.data)
    }

    @Test
    fun `signInOutcome returns cancelled for auth cancelled error`() {
        val previous = authStatus("signing-in")
        val next = authStatus("signed-out", errorCode = "auth/cancelled")

        val event = signInOutcome(previous, next)

        assertEquals(TelemetryEvents.AUTH_SIGN_IN_CANCELLED, event?.name)
        assertEquals(emptyMap<String, Any>(), event?.data)
    }

    @Test
    fun `signInOutcome returns failed with error code`() {
        val previous = authStatus("signing-in")
        val next = authStatus("signed-out", errorCode = "auth/timeout")

        val event = signInOutcome(previous, next)

        assertEquals(TelemetryEvents.AUTH_SIGN_IN_FAILED, event?.name)
        assertEquals(mapOf("error-code" to "auth/timeout"), event?.data)
    }

    @Test
    fun `signInOutcome returns failed with unknown when signed-out without error`() {
        val previous = authStatus("signing-in")
        val next = authStatus("signed-out")

        val event = signInOutcome(previous, next)

        assertEquals(TelemetryEvents.AUTH_SIGN_IN_FAILED, event?.name)
        assertEquals(mapOf("error-code" to "unknown"), event?.data)
    }

    @Test
    fun `telemetryUserId returns empty string when not active`() {
        val status = authStatus("signed-in", userId = "1234")

        val userId = telemetryUserId(active = false, status = status)

        assertEquals("", userId)
    }

    @Test
    fun `telemetryUserId returns empty string when signed-out`() {
        val status = authStatus("signed-out")

        val userId = telemetryUserId(active = true, status = status)

        assertEquals("", userId)
    }

    @Test
    fun `telemetryUserId returns empty string when signing-in`() {
        val status = authStatus("signing-in")

        val userId = telemetryUserId(active = true, status = status)

        assertEquals("", userId)
    }

    @Test
    fun `telemetryUserId returns user id when signed in`() {
        val status = authStatus("signed-in", userId = "1234")

        val userId = telemetryUserId(active = true, status = status)

        assertEquals("1234", userId)
    }

    @Test
    fun `telemetryUserId returns empty string when status is null`() {
        val userId = telemetryUserId(active = true, status = null)

        assertEquals("", userId)
    }
}
