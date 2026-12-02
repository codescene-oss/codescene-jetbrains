package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.util.TelemetryEvents
import com.fasterxml.jackson.databind.JsonNode

data class AuthTelemetryEvent(
    val name: String,
    val data: Map<String, Any> = emptyMap(),
)

fun signInFailed(code: String?): AuthTelemetryEvent =
    AuthTelemetryEvent(
        name = TelemetryEvents.AUTH_SIGN_IN_FAILED,
        data = mapOf("error-code" to (code ?: "unknown")),
    )

fun signInRpcFailed(
    code: String?,
    signingInReached: Boolean,
): AuthTelemetryEvent? = if (signingInReached) null else signInFailed(code)

fun reauthorizeFailed(code: String?): AuthTelemetryEvent =
    AuthTelemetryEvent(
        name = TelemetryEvents.AUTH_REAUTHORIZE_FAILED,
        data = mapOf("error-code" to (code ?: "unknown")),
    )

fun signInOutcome(
    previous: JsonNode?,
    next: JsonNode,
): AuthTelemetryEvent? {
    val previousState = previous?.get("state")?.asText()
    val nextState = next.get("state")?.asText()

    if (previousState != "signing-in" || nextState == "signing-in") return null

    val errorCode = next.get("error")?.get("code")?.asText()
    if (errorCode == "auth/cancelled") {
        return AuthTelemetryEvent(name = TelemetryEvents.AUTH_SIGN_IN_CANCELLED)
    }

    if (errorCode != null || nextState != "signed-in") {
        return signInFailed(errorCode)
    }

    return AuthTelemetryEvent(name = TelemetryEvents.AUTH_SIGN_IN_COMPLETED)
}

fun telemetryUserId(
    active: Boolean,
    status: JsonNode?,
): String {
    if (!active) return ""
    val state = status?.get("state")?.asText()
    if (state != "signed-in") return ""
    return status.get("user")?.get("id")?.asText() ?: ""
}
