package com.codescene.jetbrains.core.aiprompt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiChatWindowTest {
    private fun installed(vararg ids: String): (AiChatWindow) -> Boolean = { it.id in ids }

    private val all = installed("AgentPrompt.OpenGlobalPalette", "GitHub Copilot Chat", "AIAssistant")

    @Test
    fun `auto prefers Air over the other chats`() {
        assertEquals(
            AiChatWindow("AgentPrompt.OpenGlobalPalette", "Air", ChatOpener.ACTION),
            pickAiChatWindow(SendToChat.AUTO, all),
        )
    }

    @Test
    fun `auto prefers Copilot over the bundled AI Assistant`() {
        assertEquals(
            AiChatWindow("GitHub Copilot Chat", "GitHub Copilot Chat"),
            pickAiChatWindow(SendToChat.AUTO, installed("GitHub Copilot Chat", "AIAssistant")),
        )
    }

    @Test
    fun `auto uses AI Assistant when nothing else is there`() {
        assertEquals(
            AiChatWindow("AIAssistant", "JetBrains AI Assistant"),
            pickAiChatWindow(SendToChat.AUTO, installed("AIAssistant")),
        )
    }

    @Test
    fun `a chosen chat is used even when the others are there`() {
        assertEquals("Air", pickAiChatWindow(SendToChat.AIR, all)?.name)
        assertEquals("JetBrains AI Assistant", pickAiChatWindow(SendToChat.AI_ASSISTANT, all)?.name)
        assertEquals("GitHub Copilot Chat", pickAiChatWindow(SendToChat.COPILOT, all)?.name)
    }

    @Test
    fun `a chosen chat that is not there gives none`() {
        assertNull(pickAiChatWindow(SendToChat.COPILOT, installed("AIAssistant")))
        assertNull(pickAiChatWindow(SendToChat.AI_ASSISTANT, installed("GitHub Copilot Chat")))
        assertNull(pickAiChatWindow(SendToChat.AIR, installed("GitHub Copilot Chat")))
    }

    @Test
    fun `clipboard gives no chat`() {
        assertNull(pickAiChatWindow(SendToChat.CLIPBOARD, all))
    }

    @Test
    fun `other Copilot tool windows are not taken for the chat`() {
        assertNull(
            pickAiChatWindow(SendToChat.COPILOT, installed("github.copilotToolWindow", "GitHub Copilot MCP Log")),
        )
    }

    @Test
    fun `no chat installed gives none`() {
        assertNull(pickAiChatWindow(SendToChat.AUTO, installed("Project", "Terminal", "CodeScene")))
    }

    @Test
    fun `the send to chat setting falls back to auto`() {
        assertEquals(SendToChat.CLIPBOARD, SendToChat.fromValue("clipboard"))
        assertEquals(SendToChat.COPILOT, SendToChat.fromValue("copilot"))
        assertEquals(SendToChat.AI_ASSISTANT, SendToChat.fromValue("ai-assistant"))
        assertEquals(SendToChat.AIR, SendToChat.fromValue("air"))
        assertEquals(SendToChat.AUTO, SendToChat.fromValue("other"))
        assertEquals(SendToChat.AUTO, SendToChat.fromValue(null))
    }
}
