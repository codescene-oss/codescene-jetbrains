package com.codescene.jetbrains.core.auth

import com.fasterxml.jackson.databind.JsonNode

const val INACTIVE_MESSAGE =
    "Browser sign-in is experimental. Turn on Settings › Tools › CodeScene › Browser sign-in to use it."

const val SETTING_TOKEN_SIGN_OUT_MESSAGE =
    "You are signed in with a personal access token. Remove the Auth Token in Settings › Tools › CodeScene to sign out."

const val ENV_TOKEN_SIGN_OUT_MESSAGE =
    "You are signed in with the CS_ACCESS_TOKEN environment variable. Unset it and restart the IDE to sign out."

const val NOT_SIGNED_IN_MESSAGE = "Not signed in to CodeScene."

sealed class SignOutResult {
    data object Logout : SignOutResult()

    data class Message(
        val text: String,
    ) : SignOutResult()
}

fun signOutResult(
    active: Boolean,
    status: JsonNode?,
): SignOutResult {
    if (!active) return SignOutResult.Message(INACTIVE_MESSAGE)
    return when (credentialSource(status)) {
        "oauth" -> SignOutResult.Logout
        "setting-token" -> SignOutResult.Message(SETTING_TOKEN_SIGN_OUT_MESSAGE)
        "env-token" -> SignOutResult.Message(ENV_TOKEN_SIGN_OUT_MESSAGE)
        else -> SignOutResult.Message(NOT_SIGNED_IN_MESSAGE)
    }
}

fun isSignInActionVisible(active: Boolean): Boolean = active

fun isReauthorizeVisible(
    active: Boolean,
    status: JsonNode?,
): Boolean = active && reauthorizeNeeded(status)

fun signInActionBehavior(
    active: Boolean,
    status: JsonNode?,
): Pair<Boolean, Boolean> {
    if (!active) return Pair(false, false)
    return Pair(true, !isSignedIn(status))
}
