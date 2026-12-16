package com.codescene.jetbrains.core.handler

import com.codescene.jetbrains.core.aiprompt.AiPromptAction
import com.codescene.jetbrains.core.aiprompt.AiPromptPayload
import com.codescene.jetbrains.core.models.CwfMessage
import com.codescene.jetbrains.core.models.message.AiPromptMessages
import com.codescene.jetbrains.core.models.message.AuthMessages
import com.codescene.jetbrains.core.models.message.EditorMessages
import com.codescene.jetbrains.core.models.message.GoalWorkSessionStart
import com.codescene.jetbrains.core.models.message.GotoFunctionLocation
import com.codescene.jetbrains.core.models.message.LifecycleMessages
import com.codescene.jetbrains.core.models.message.ObjectivesMessages
import com.codescene.jetbrains.core.models.message.OpenDocsForFunction
import com.codescene.jetbrains.core.models.message.PanelMessages
import com.codescene.jetbrains.core.models.message.UnsupportedMessages
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private val unsupportedMessageTypes: Set<String> = UnsupportedMessages.entries.map { it.value }.toSet()

fun routeCwfMessage(
    message: CwfMessage,
    handler: ICwfActionHandler,
    json: Json,
): Boolean {
    val authMessage = decodeAuthMessage(message, json)
    if (authMessage != null) {
        handler.handleAuthMessage(authMessage)
        return true
    }
    if (message.messageType in AuthMessages.entries.map { it.value }) {
        return false
    }
    return routeSupportedCwfMessage(message, handler, json)
}

private fun routeSupportedCwfMessage(
    message: CwfMessage,
    handler: ICwfActionHandler,
    json: Json,
): Boolean {
    when (message.messageType) {
        LifecycleMessages.INIT.value -> {
            handler.handleInit(message.payload?.jsonPrimitive?.contentOrNull)
        }

        EditorMessages.OPEN_LINK.value -> {
            val url = message.payload?.jsonPrimitive?.contentOrNull ?: return false
            handler.handleOpenUrl(url)
        }

        EditorMessages.OPEN_SETTINGS.value -> {
            handler.handleOpenSettings()
        }

        EditorMessages.GOTO_FUNCTION_LOCATION.value -> {
            val location =
                message.payload?.let {
                    json.decodeFromJsonElement(GotoFunctionLocation.serializer(), it)
                } ?: return false
            handler.handleGotoFunctionLocation(location)
        }

        PanelMessages.OPEN_DOCS_FOR_FUNCTION.value -> {
            val docs =
                message.payload?.let {
                    json.decodeFromJsonElement(OpenDocsForFunction.serializer(), it)
                } ?: return false
            handler.handleOpenDocs(docs)
        }

        ObjectivesMessages.GOAL_WORK_SESSION_START.value -> {
            val start =
                message.payload?.let {
                    json.decodeFromJsonElement(GoalWorkSessionStart.serializer(), it)
                } ?: return false
            handler.handleGoalWorkSessionStart(start.goalId)
        }

        AiPromptMessages.OPEN_AI_CHAT.value -> {
            handler.handleAiPrompt(AiPromptAction.OPEN_CHAT, decodeAiPrompt(message, json) ?: return false)
        }

        AiPromptMessages.COPY_AI_PROMPT.value -> {
            handler.handleAiPrompt(AiPromptAction.COPY, decodeAiPrompt(message, json) ?: return false)
        }

        in unsupportedMessageTypes -> {
            handler.handleUnsupportedMessage(message.messageType)
        }

        else -> {
            return false
        }
    }

    return true
}

private fun decodeAiPrompt(
    message: CwfMessage,
    json: Json,
): AiPromptPayload? = message.payload?.let { json.decodeFromJsonElement(AiPromptPayload.serializer(), it) }
