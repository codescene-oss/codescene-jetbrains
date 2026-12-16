package com.codescene.jetbrains.core.aiprompt

data class AiChatWindow(
    val id: String,
    val name: String,
)

private data class KnownChat(
    val name: String,
    val key: String,
)

private val KNOWN_CHATS =
    listOf(
        KnownChat("JetBrains AI Assistant", "aiassistant"),
        KnownChat("GitHub Copilot Chat", "copilot"),
    )

fun pickAiChatWindow(
    toolWindowIds: List<String>,
    isAvailable: (String) -> Boolean = { true },
): AiChatWindow? =
    KNOWN_CHATS.firstNotNullOfOrNull { chat ->
        toolWindowIds.firstOrNull { chat.key in normalize(it) && isAvailable(it) }?.let { AiChatWindow(it, chat.name) }
    }

private fun normalize(id: String): String = id.lowercase().replace(Regex("[^a-z0-9]"), "")
