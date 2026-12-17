package com.codescene.jetbrains.core.aiprompt

enum class ChatOpener { TOOL_WINDOW, ACTION }

data class AiChatWindow(
    val id: String,
    val name: String,
    val opener: ChatOpener = ChatOpener.TOOL_WINDOW,
)

private val AIR = AiChatWindow("AgentPrompt.OpenGlobalPalette", "Air", ChatOpener.ACTION)
private val COPILOT = AiChatWindow("GitHub Copilot Chat", "GitHub Copilot Chat")
private val AI_ASSISTANT = AiChatWindow("AIAssistant", "JetBrains AI Assistant")

private fun chatsFor(setting: SendToChat): List<AiChatWindow> =
    when (setting) {
        SendToChat.AUTO -> listOf(AIR, COPILOT, AI_ASSISTANT)
        SendToChat.AIR -> listOf(AIR)
        SendToChat.COPILOT -> listOf(COPILOT)
        SendToChat.AI_ASSISTANT -> listOf(AI_ASSISTANT)
        SendToChat.CLIPBOARD -> emptyList()
    }

fun pickAiChatWindow(
    setting: SendToChat,
    isAvailable: (AiChatWindow) -> Boolean,
): AiChatWindow? = chatsFor(setting).firstOrNull(isAvailable)
