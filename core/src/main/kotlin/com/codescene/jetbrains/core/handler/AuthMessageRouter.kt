package com.codescene.jetbrains.core.handler

import com.codescene.jetbrains.core.models.CwfMessage
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.models.message.AuthMessages
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

fun decodeAuthMessage(
    message: CwfMessage,
    json: Json,
): AuthMessage? {
    val authType =
        AuthMessages.entries.firstOrNull { it.value == message.messageType }
            ?: return null

    return when (authType) {
        AuthMessages.OPEN_AUTH -> {
            AuthMessage.OpenAuth(payloadText(message, "screen"))
        }

        AuthMessages.AUTH_SELECT_ACCOUNT -> {
            payloadText(message, "accountId")?.let(AuthMessage::SelectAccount)
        }

        AuthMessages.AUTH_LINK_PROJECT -> {
            (message.payload as? JsonObject)?.let { AuthMessage.LinkProject(text(it, "projectId")) }
        }

        AuthMessages.AUTH_SET_ACCESS_TOKEN -> {
            payloadText(message, "token")?.let(AuthMessage::SetAccessToken)
        }

        AuthMessages.AUTH_CLOSE -> {
            AuthMessage.AuthClose
        }

        AuthMessages.AUTH_SKIP_PROJECT -> {
            AuthMessage.AuthSkipProject
        }

        AuthMessages.HIDE_SIGN_IN_BANNER -> {
            AuthMessage.HideSignInBanner
        }

        AuthMessages.AUTH_SIGN_IN -> {
            AuthMessage.AuthSignIn
        }

        AuthMessages.AUTH_OPEN_BROWSER_AGAIN -> {
            AuthMessage.AuthOpenBrowserAgain
        }

        AuthMessages.AUTH_SIGN_OUT -> {
            AuthMessage.AuthSignOut
        }

        AuthMessages.AUTH_RETRY -> {
            AuthMessage.AuthRetry
        }

        AuthMessages.AUTH_REMOVE_ACCESS_TOKEN -> {
            AuthMessage.AuthRemoveAccessToken
        }

        AuthMessages.AUTH_OPEN_SERVER_SETTING -> {
            AuthMessage.AuthOpenServerSetting
        }

        AuthMessages.AUTH_OPEN_PAT_PAGE -> {
            AuthMessage.AuthOpenPatPage
        }

        AuthMessages.AUTH_REAUTHORIZE -> {
            AuthMessage.AuthReauthorize
        }
    }
}

private fun payloadText(
    message: CwfMessage,
    key: String,
): String? = (message.payload as? JsonObject)?.let { text(it, key) }

private fun text(
    payload: JsonObject,
    key: String,
): String? = (payload[key] as? JsonPrimitive)?.contentOrNull
