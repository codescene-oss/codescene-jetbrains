package com.codescene.jetbrains.core.aiprompt

enum class ChatInsert { INSERTED, NOT_EMPTY, NOT_FOUND }

fun <T> pickChatInput(
    inputs: List<T>,
    isFocused: (T) -> Boolean,
): T? = inputs.singleOrNull() ?: inputs.singleOrNull(isFocused)

fun insertWithRetry(
    attempts: Int,
    pause: () -> Unit,
    attempt: () -> ChatInsert,
): Boolean {
    repeat(attempts) { index ->
        when (attempt()) {
            ChatInsert.INSERTED -> return true
            ChatInsert.NOT_EMPTY -> return false
            ChatInsert.NOT_FOUND -> if (index < attempts - 1) pause()
        }
    }
    return false
}

fun holdsPrompt(
    current: String,
    prompt: String,
): Boolean = current.isNotBlank() && lines(current) == lines(prompt)

private fun lines(text: String): String = text.replace("\r\n", "\n").trim()
