package com.codescene.jetbrains.core.aiprompt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiChatWindowTest {
    @Test
    fun `AI Assistant is preferred over Copilot`() {
        assertEquals(
            AiChatWindow("AIAssistant", "JetBrains AI Assistant"),
            pickAiChatWindow(listOf("Project", "GitHub Copilot Chat", "AIAssistant")),
        )
    }

    @Test
    fun `Copilot is used when AI Assistant is not there`() {
        assertEquals(
            AiChatWindow("GitHub Copilot Chat", "GitHub Copilot Chat"),
            pickAiChatWindow(listOf("Project", "GitHub Copilot Chat")),
        )
    }

    @Test
    fun `tool windows are matched by name when the id differs`() {
        assertEquals("JetBrains AI Assistant", pickAiChatWindow(listOf("ai-assistant"))?.name)
        assertEquals(AiChatWindow("Copilot", "GitHub Copilot Chat"), pickAiChatWindow(listOf("Copilot")))
    }

    @Test
    fun `an unavailable AI Assistant falls back to Copilot`() {
        assertEquals(
            AiChatWindow("GitHub Copilot Chat", "GitHub Copilot Chat"),
            pickAiChatWindow(listOf("AIAssistant", "GitHub Copilot Chat")) { it != "AIAssistant" },
        )
    }

    @Test
    fun `no AI chat tool window gives none`() {
        assertNull(pickAiChatWindow(listOf("Project", "Terminal", "CodeScene")))
    }
}
