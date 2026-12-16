package com.codescene.jetbrains.core.handler

import com.codescene.jetbrains.core.aiprompt.AiPromptAction
import com.codescene.jetbrains.core.aiprompt.AiPromptPayload
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.models.message.GotoFunctionLocation
import com.codescene.jetbrains.core.models.message.OpenDocsForFunction

interface ICwfActionHandler {
    fun handleInit(payload: String?)

    fun handleOpenUrl(url: String)

    fun handleOpenSettings()

    fun handleGotoFunctionLocation(location: GotoFunctionLocation)

    fun handleOpenDocs(docsForFunction: OpenDocsForFunction)

    fun handleAuthMessage(message: AuthMessage)

    fun handleGoalWorkSessionStart(goalId: Long)

    fun handleAiPrompt(
        action: AiPromptAction,
        payload: AiPromptPayload,
    )

    fun handleUnsupportedMessage(messageType: String)
}
