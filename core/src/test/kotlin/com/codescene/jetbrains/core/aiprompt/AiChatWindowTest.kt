package com.codescene.jetbrains.core.aiprompt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiChatWindowTest {
    private val both = listOf("Project", "AIAssistant", "GitHub Copilot Chat")

    @Test
    fun `auto prefers Copilot over the bundled AI Assistant`() {
        assertEquals(
            AiChatWindow("GitHub Copilot Chat", "GitHub Copilot Chat"),
            pickAiChatWindow(both, SendToChat.AUTO),
        )
    }

    @Test
    fun `auto uses AI Assistant when Copilot is not there`() {
        assertEquals(
            AiChatWindow("AIAssistant", "JetBrains AI Assistant"),
            pickAiChatWindow(listOf("Project", "AIAssistant"), SendToChat.AUTO),
        )
    }

    @Test
    fun `a chosen chat is used even when the other one is there`() {
        assertEquals("JetBrains AI Assistant", pickAiChatWindow(both, SendToChat.AI_ASSISTANT)?.name)
        assertEquals("GitHub Copilot Chat", pickAiChatWindow(both, SendToChat.COPILOT)?.name)
    }

    @Test
    fun `a chosen chat that is not there gives none`() {
        assertNull(pickAiChatWindow(listOf("AIAssistant"), SendToChat.COPILOT))
        assertNull(pickAiChatWindow(listOf("GitHub Copilot Chat"), SendToChat.AI_ASSISTANT))
    }

    @Test
    fun `clipboard gives no chat`() {
        assertNull(pickAiChatWindow(both, SendToChat.CLIPBOARD))
    }

    @Test
    fun `other Copilot tool windows are not taken for the chat`() {
        assertNull(
            pickAiChatWindow(listOf("github.copilotToolWindow", "GitHub Copilot MCP Log"), SendToChat.COPILOT),
        )
        assertEquals(
            "JetBrains AI Assistant",
            pickAiChatWindow(listOf("github.copilotToolWindow", "AIAssistant"), SendToChat.AUTO)?.name,
        )
    }

    @Test
    fun `an unavailable Copilot falls back to AI Assistant`() {
        assertEquals(
            AiChatWindow("AIAssistant", "JetBrains AI Assistant"),
            pickAiChatWindow(both, SendToChat.AUTO) { it != "GitHub Copilot Chat" },
        )
    }

    @Test
    fun `no AI chat tool window gives none`() {
        assertNull(pickAiChatWindow(listOf("Project", "Terminal", "CodeScene"), SendToChat.AUTO))
    }
}
