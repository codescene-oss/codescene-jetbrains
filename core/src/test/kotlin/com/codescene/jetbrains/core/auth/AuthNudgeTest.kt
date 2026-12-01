package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthNudgeTest {
    private fun status(variant: String): JsonNode = ContractBundle.default.fixture("auth-status", variant)

    private fun snapshot(
        status: JsonNode?,
        active: Boolean = true,
    ): AuthSnapshot = INACTIVE_SNAPSHOT.copy(active = active, status = status)

    private fun invalidTokenWithoutEnvToken(): JsonNode =
        (status("signed-out-env-token-invalid").deepCopy<JsonNode>() as ObjectNode)
            .put("env-token-present", false)

    @Test
    fun `nudge texts`() {
        assertEquals("Sign in to CodeScene in your browser to connect the extension to your account.", SIGN_IN_NUDGE)
        assertEquals("Sign in", SIGN_IN_NUDGE_SIGN_IN)
        assertEquals("Don't show again", SIGN_IN_NUDGE_DONT_SHOW_AGAIN)
    }

    @Test
    fun `nudges when active and signed out`() {
        assertTrue(shouldNudge(snapshot(status("signed-out"))))
    }

    @Test
    fun `does not nudge while inactive`() {
        assertFalse(shouldNudge(snapshot(status("signed-out"), active = false)))
    }

    @Test
    fun `does not nudge without a status`() {
        assertFalse(shouldNudge(snapshot(null)))
    }

    @Test
    fun `does not nudge when signed in or signing in`() {
        assertFalse(shouldNudge(snapshot(status("signed-in"))))
        assertFalse(shouldNudge(snapshot(status("signing-in"))))
    }

    @Test
    fun `does not nudge when oauth is unsupported`() {
        assertFalse(shouldNudge(snapshot(status("signed-out-oauth-unsupported"))))
    }

    @Test
    fun `does not nudge when an env token is present`() {
        assertFalse(shouldNudge(snapshot(status("signed-out-env-token-invalid"))))
    }

    @Test
    fun `nudges on an invalid token error without an env token`() {
        assertTrue(shouldNudge(snapshot(invalidTokenWithoutEnvToken())))
    }

    @Test
    fun `does not nudge on other errors`() {
        assertFalse(shouldNudge(snapshot(status("signed-out-with-error"))))
    }

    @Test
    fun `gate shows once across two snapshots and two projects`() {
        val gate = SignInNudgeGate { false }
        val firstProject = snapshot(status("signed-out"))
        val secondProject = snapshot(invalidTokenWithoutEnvToken())

        assertTrue(gate.tryShow(firstProject))
        assertFalse(gate.tryShow(firstProject))
        assertFalse(gate.tryShow(secondProject))
    }

    @Test
    fun `gate never shows when dismissed`() {
        val gate = SignInNudgeGate { true }

        assertFalse(gate.tryShow(snapshot(status("signed-out"))))
        assertFalse(gate.tryShow(snapshot(status("signed-out"))))
    }

    @Test
    fun `gate does not use up its show on a snapshot that should not nudge`() {
        val gate = SignInNudgeGate { false }

        assertFalse(gate.tryShow(snapshot(status("signed-in"))))
        assertTrue(gate.tryShow(snapshot(status("signed-out"))))
    }

    @Test
    fun `gate never shows once the flag is set after creation`() {
        var dismissed = false
        val gate = SignInNudgeGate { dismissed }

        assertFalse(gate.tryShow(snapshot(status("signed-in"))))
        dismissed = true
        assertFalse(gate.tryShow(snapshot(status("signed-out"))))
    }
}
