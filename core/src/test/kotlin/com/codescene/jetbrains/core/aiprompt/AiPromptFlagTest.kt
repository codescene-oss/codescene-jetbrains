package com.codescene.jetbrains.core.aiprompt

import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.auth.injectIntoContext
import com.codescene.jetbrains.core.auth.injectIntoMessage
import com.codescene.jetbrains.core.cli.RpcJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiPromptFlagTest {
    private fun snapshot(state: String) =
        INACTIVE_SNAPSHOT.copy(active = true, status = RpcJson.mapper.readTree("""{"state":"$state"}"""))

    private val homeMessage = """{"messageType":"update-renderer","payload":{"view":"home","featureFlags":[]}}"""

    private fun flags(message: String): List<String> =
        RpcJson.mapper
            .readTree(message)
            .path("payload")
            .path("featureFlags")
            .map { it.asText() }

    @Test
    fun `with the sign-in flow active only a signed in user is authenticated`() {
        assertTrue(isAiPromptAuthenticated(snapshot("signed-in"), tokenConfigured = false))
        assertFalse(isAiPromptAuthenticated(snapshot("signed-out"), tokenConfigured = true))
    }

    @Test
    fun `with the sign-in flow inactive an auth token authenticates`() {
        assertTrue(isAiPromptAuthenticated(INACTIVE_SNAPSHOT, tokenConfigured = true))
        assertFalse(isAiPromptAuthenticated(INACTIVE_SNAPSHOT, tokenConfigured = false))
    }

    @Test
    fun `the setting turns the AI prompt off even for a signed in user`() {
        assertTrue(isAiPromptEnabled(settingEnabled = true, snapshot("signed-in"), tokenConfigured = false))
        assertFalse(isAiPromptEnabled(settingEnabled = false, snapshot("signed-in"), tokenConfigured = false))
        assertFalse(isAiPromptEnabled(settingEnabled = false, INACTIVE_SNAPSHOT, tokenConfigured = true))
    }

    @Test
    fun `with the setting on the AI prompt still needs authentication`() {
        assertTrue(isAiPromptEnabled(settingEnabled = true, INACTIVE_SNAPSHOT, tokenConfigured = true))
        assertFalse(isAiPromptEnabled(settingEnabled = true, snapshot("signed-out"), tokenConfigured = true))
    }

    @Test
    fun `the flag is added once after the existing flags`() {
        val payload = JsonObject(mapOf("featureFlags" to JsonArray(listOf(JsonPrimitive("ide-auth")))))

        val once = withAiPrompt(payload, enabled = true)

        assertEquals(JsonArray(listOf(JsonPrimitive("ide-auth"), JsonPrimitive(AI_PROMPT_FLAG))), once["featureFlags"])
        assertEquals(once, withAiPrompt(once, enabled = true))
        assertEquals(payload, withAiPrompt(payload, enabled = false))
    }

    @Test
    fun `a signed in user gets the flag after the auth flag`() {
        assertEquals(
            listOf("ide-auth", "ai-prompt"),
            flags(injectIntoMessage(homeMessage, snapshot("signed-in"), aiPrompt = true)),
        )
    }

    @Test
    fun `the flag is injected without an active sign-in flow`() {
        assertEquals(listOf("ai-prompt"), flags(injectIntoMessage(homeMessage, INACTIVE_SNAPSHOT, aiPrompt = true)))

        val context = injectIntoContext("""{"view":"docs","featureFlags":[]}""", INACTIVE_SNAPSHOT, aiPrompt = true)
        assertEquals(
            listOf("ai-prompt"),
            RpcJson.mapper
                .readTree(context)
                .path("featureFlags")
                .map { it.asText() },
        )
    }

    @Test
    fun `without the flag an inactive snapshot leaves the message unchanged`() {
        assertEquals(homeMessage, injectIntoMessage(homeMessage, INACTIVE_SNAPSHOT, aiPrompt = false))
    }
}
