package com.codescene.jetbrains.core.aiprompt

data class AiChatWindow(
    val id: String,
    val name: String,
)

private val COPILOT = AiChatWindow("GitHub Copilot Chat", "GitHub Copilot Chat")
private val AI_ASSISTANT = AiChatWindow("AIAssistant", "JetBrains AI Assistant")

private fun chatsFor(setting: SendToChat): List<AiChatWindow> =
    when (setting) {
        SendToChat.AUTO -> listOf(COPILOT, AI_ASSISTANT)
        SendToChat.COPILOT -> listOf(COPILOT)
        SendToChat.AI_ASSISTANT -> listOf(AI_ASSISTANT)
        SendToChat.CLIPBOARD -> emptyList()
    }

fun pickAiChatWindow(
    toolWindowIds: List<String>,
    setting: SendToChat,
    isAvailable: (String) -> Boolean = { true },
): AiChatWindow? = chatsFor(setting).firstOrNull { it.id in toolWindowIds && isAvailable(it.id) }
