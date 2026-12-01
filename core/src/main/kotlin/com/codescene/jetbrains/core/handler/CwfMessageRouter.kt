package com.codescene.jetbrains.core.handler

import com.codescene.jetbrains.core.flag.AceAvailability
import com.codescene.jetbrains.core.models.CwfMessage
import com.codescene.jetbrains.core.models.message.AceAcknowledgedPayload
import com.codescene.jetbrains.core.models.message.AuthMessages
import com.codescene.jetbrains.core.models.message.CopyCodePayload
import com.codescene.jetbrains.core.models.message.EditorMessages
import com.codescene.jetbrains.core.models.message.GotoFunctionLocation
import com.codescene.jetbrains.core.models.message.LifecycleMessages
import com.codescene.jetbrains.core.models.message.OpenDocsForFunction
import com.codescene.jetbrains.core.models.message.PanelMessages
import com.codescene.jetbrains.core.models.message.RequestAndPresentRefactoring
import com.codescene.jetbrains.core.models.message.UnsupportedMessages
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private val unsupportedMessageTypes: Set<String> = UnsupportedMessages.entries.map { it.value }.toSet()

private val aceOnlyMessageTypes: Set<String> =
    setOf(PanelMessages.ACKNOWLEDGED.value, PanelMessages.REQUEST_AND_PRESENT_REFACTORING.value)

fun routeCwfMessage(
    message: CwfMessage,
    handler: ICwfActionHandler,
    json: Json,
    aceEnabled: Boolean = AceAvailability.ENABLED,
): Boolean {
    if (!aceEnabled && message.messageType in aceOnlyMessageTypes) {
        handler.handleUnsupportedMessage(message.messageType)
        return true
    }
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

        EditorMessages.SHOW_DIFF.value -> {
            handler.handleShowDiff()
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

        PanelMessages.CLOSE.value -> {
            handler.handleClose()
        }

        PanelMessages.CANCEL.value -> {
            handler.handleCancel()
        }

        PanelMessages.RETRY.value -> {
            handler.handleRetry()
        }

        PanelMessages.COPY_CODE.value -> {
            val payload =
                message.payload?.let {
                    json.decodeFromJsonElement(CopyCodePayload.serializer(), it)
                }
            handler.handleCopy(payload?.code)
        }

        PanelMessages.APPLY.value -> {
            handler.handleApply()
        }

        PanelMessages.REJECT.value -> {
            handler.handleReject()
        }

        PanelMessages.ACKNOWLEDGED.value -> {
            val ackPayload =
                when (val p = message.payload) {
                    null -> null
                    else ->
                        try {
                            json.decodeFromJsonElement(AceAcknowledgedPayload.serializer(), p)
                        } catch (_: SerializationException) {
                            return false
                        }
                }
            handler.handleAcknowledged(ackPayload)
        }

        PanelMessages.OPEN_DOCS_FOR_FUNCTION.value -> {
            val docs =
                message.payload?.let {
                    json.decodeFromJsonElement(OpenDocsForFunction.serializer(), it)
                } ?: return false
            handler.handleOpenDocs(docs)
        }

        PanelMessages.REQUEST_AND_PRESENT_REFACTORING.value -> {
            val request =
                message.payload?.let {
                    json.decodeFromJsonElement(RequestAndPresentRefactoring.serializer(), it)
                } ?: return false
            handler.handleRequestAndPresentRefactoring(request)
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
