package com.codescene.jetbrains.platform.settings

import com.codescene.jetbrains.platform.UiLabelsBundle
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsLabelsTest {
    @Test
    fun `signInServerUrl resolves correctly`() {
        assertEquals("Server URL", UiLabelsBundle.message("signInServerUrl"))
    }

    @Test
    fun `signInServerUrlComment resolves correctly`() {
        val expected =
            "CodeScene server for browser sign-in, for example https://codescene.example.com. " +
                "Leave empty to use CS_ONPREM_URL, then CodeScene Cloud. Used when Browser sign-in is on."
        assertEquals(expected, UiLabelsBundle.message("signInServerUrlComment"))
    }

    @Test
    fun `the AI prompt labels resolve`() {
        assertEquals("AI Prompt", UiLabelsBundle.message("aiPrompt"))
        assertEquals("Show AI prompt buttons", UiLabelsBundle.message("aiPromptEnabled"))
        assertEquals("Personal Instructions", UiLabelsBundle.message("aiPromptPersonalInstructions"))
        assertEquals("Send To Chat", UiLabelsBundle.message("aiPromptSendToChat"))
    }

    @Test
    fun `experimental resolves correctly`() {
        assertEquals("Experimental", UiLabelsBundle.message("experimental"))
    }

    @Test
    fun `browserSignIn resolves correctly`() {
        assertEquals("Browser sign-in (experimental)", UiLabelsBundle.message("browserSignIn"))
    }

    @Test
    fun `browserSignInComment resolves correctly`() {
        val expected = "Sign in to CodeScene in the browser. Requires a CodeScene IDE server with sign-in support."
        assertEquals(expected, UiLabelsBundle.message("browserSignInComment"))
    }

    @Test
    fun `authToken text unchanged`() {
        assertEquals("Auth Token", UiLabelsBundle.message("authToken"))
    }

    @Test
    fun `authTokenComment text unchanged`() {
        assertEquals("Authentication token for CodeScene.", UiLabelsBundle.message("authTokenComment"))
    }
}
