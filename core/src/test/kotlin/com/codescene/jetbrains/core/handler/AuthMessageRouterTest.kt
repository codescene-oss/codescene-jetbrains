package com.codescene.jetbrains.core.handler

import com.codescene.jetbrains.core.models.CwfMessage
import com.codescene.jetbrains.core.models.message.AuthMessage
import io.mockk.mockk
import io.mockk.verify
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthMessageRouterTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val handler = mockk<ICwfActionHandler>(relaxed = true)

    @Test
    fun `decodes open-auth without payload`() {
        val message = CwfMessage("open-auth", null)
        val decoded = decodeAuthMessage(message, json)
        assertNotNull(decoded)
        assertEquals(AuthMessage.OpenAuth(null), decoded)
    }

    @Test
    fun `decodes open-auth with screen payload`() {
        val payload = buildJsonObject { put("screen", "project") }
        val message = CwfMessage("open-auth", payload)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.OpenAuth("project"), decoded)
    }

    @Test
    fun `decodes auth-close`() {
        val message = CwfMessage("auth-close", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.AuthClose, decoded)
    }

    @Test
    fun `decodes auth-skip-project`() {
        val message = CwfMessage("auth-skip-project", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.AuthSkipProject, decoded)
    }

    @Test
    fun `decodes hide-sign-in-banner`() {
        val message = CwfMessage("hide-sign-in-banner", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.HideSignInBanner, decoded)
    }

    @Test
    fun `decodes auth-sign-in`() {
        val message = CwfMessage("auth-sign-in", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.AuthSignIn, decoded)
    }

    @Test
    fun `decodes auth-open-browser-again`() {
        val message = CwfMessage("auth-open-browser-again", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.AuthOpenBrowserAgain, decoded)
    }

    @Test
    fun `decodes auth-sign-out`() {
        val message = CwfMessage("auth-sign-out", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.AuthSignOut, decoded)
    }

    @Test
    fun `decodes auth-retry`() {
        val message = CwfMessage("auth-retry", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.AuthRetry, decoded)
    }

    @Test
    fun `decodes auth-select-account with accountId`() {
        val payload = buildJsonObject { put("accountId", "account-1") }
        val message = CwfMessage("auth-select-account", payload)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.SelectAccount("account-1"), decoded)
    }

    @Test
    fun `returns null for auth-select-account without accountId`() {
        val payload = buildJsonObject { put("other", "field") }
        val message = CwfMessage("auth-select-account", payload)
        val decoded = decodeAuthMessage(message, json)
        assertNull(decoded)
    }

    @Test
    fun `returns null for auth-select-account with a non-primitive accountId`() {
        val payload = buildJsonObject { put("accountId", buildJsonObject { put("id", "account-1") }) }
        val message = CwfMessage("auth-select-account", payload)
        assertNull(decodeAuthMessage(message, json))
    }

    @Test
    fun `returns null for auth-select-account without payload`() {
        val message = CwfMessage("auth-select-account", null)
        val decoded = decodeAuthMessage(message, json)
        assertNull(decoded)
    }

    @Test
    fun `decodes auth-link-project with projectId`() {
        val payload = buildJsonObject { put("projectId", "7") }
        val message = CwfMessage("auth-link-project", payload)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.LinkProject("7"), decoded)
    }

    @Test
    fun `decodes auth-link-project with null projectId`() {
        val payload = json.parseToJsonElement("""{"projectId":null}""")
        val message = CwfMessage("auth-link-project", payload)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.LinkProject(null), decoded)
    }

    @Test
    fun `returns null for auth-link-project without payload`() {
        val message = CwfMessage("auth-link-project", null)
        val decoded = decodeAuthMessage(message, json)
        assertNull(decoded)
    }

    @Test
    fun `decodes auth-set-access-token with token`() {
        val payload = buildJsonObject { put("token", "fake-token") }
        val message = CwfMessage("auth-set-access-token", payload)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.SetAccessToken("fake-token"), decoded)
    }

    @Test
    fun `returns null for auth-set-access-token without token`() {
        val payload = buildJsonObject { put("other", "field") }
        val message = CwfMessage("auth-set-access-token", payload)
        val decoded = decodeAuthMessage(message, json)
        assertNull(decoded)
    }

    @Test
    fun `returns null for auth-set-access-token without payload`() {
        val message = CwfMessage("auth-set-access-token", null)
        val decoded = decodeAuthMessage(message, json)
        assertNull(decoded)
    }

    @Test
    fun `decodes auth-remove-access-token`() {
        val message = CwfMessage("auth-remove-access-token", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.AuthRemoveAccessToken, decoded)
    }

    @Test
    fun `decodes auth-open-server-setting`() {
        val message = CwfMessage("auth-open-server-setting", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.AuthOpenServerSetting, decoded)
    }

    @Test
    fun `decodes auth-open-pat-page`() {
        val message = CwfMessage("auth-open-pat-page", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.AuthOpenPatPage, decoded)
    }

    @Test
    fun `decodes auth-reauthorize`() {
        val message = CwfMessage("auth-reauthorize", null)
        val decoded = decodeAuthMessage(message, json)
        assertEquals(AuthMessage.AuthReauthorize, decoded)
    }

    @Test
    fun `returns null for non-auth message types`() {
        listOf("init", "close", "showDiff", "unknown").forEach { type ->
            val decoded = decodeAuthMessage(CwfMessage(type, null), json)
            assertNull(decoded)
        }
    }

    @Test
    fun `missing accountId does not reach handler`() {
        val payload = buildJsonObject { put("other", "field") }
        val message = CwfMessage("auth-select-account", payload)
        val routed = routeCwfMessage(message, handler, json)
        assertFalse(routed)
        verify(exactly = 0) { handler.handleAuthMessage(any()) }
    }

    @Test
    fun `missing token does not reach handler`() {
        val payload = buildJsonObject { put("other", "field") }
        val message = CwfMessage("auth-set-access-token", payload)
        val routed = routeCwfMessage(message, handler, json)
        assertFalse(routed)
        verify(exactly = 0) { handler.handleAuthMessage(any()) }
    }

    @Test
    fun `non-auth types still reach their existing handlers`() {
        val initMessage = CwfMessage("init", JsonPrimitive("home"))
        val initRouted = routeCwfMessage(initMessage, handler, json)
        assertTrue(initRouted)
        verify(exactly = 1) { handler.handleInit("home") }
    }

    @Test
    fun `auth messages route to handleAuthMessage`() {
        val message = CwfMessage("auth-close", null)
        val routed = routeCwfMessage(message, handler, json)
        assertTrue(routed)
        verify(exactly = 1) { handler.handleAuthMessage(AuthMessage.AuthClose) }
    }
}
