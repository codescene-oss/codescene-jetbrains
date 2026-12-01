package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.models.CwfMessage
import com.codescene.jetbrains.core.models.message.LifecycleMessages
import com.codescene.jetbrains.core.util.Constants
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

fun authViewMessage(
    snapshot: AuthSnapshot,
    devmode: Boolean,
    featureFlags: List<String>,
): String {
    val authPay = authPayload(snapshot) ?: error("authViewMessage requires active snapshot with status")
    val authFlowPay = authFlowPayload(snapshot) ?: error("authViewMessage requires active snapshot")

    val flags = featureFlags.toMutableList()
    if (!flags.contains(IDE_AUTH_FLAG)) {
        flags.add(IDE_AUTH_FLAG)
    }

    val payload =
        buildJsonObject {
            put("ideType", Constants.IDE_TYPE)
            put("view", "auth")
            put("pro", true)
            put("devmode", devmode)
            put("featureFlags", JsonArray(flags.map { JsonPrimitive(it) }))
        }

    val payloadWithAuth = withAuth(payload, snapshot)

    val message =
        CwfMessage(
            messageType = LifecycleMessages.UPDATE_RENDERER.value,
            payload = payloadWithAuth,
        )

    val json =
        Json {
            encodeDefaults = true
            explicitNulls = false
            prettyPrint = true
        }

    return json.encodeToString(CwfMessage.serializer(), message)
}

fun shouldShowAuthView(snapshot: AuthSnapshot): Boolean =
    snapshot.active && snapshot.surface == AuthSurface.AUTH && snapshot.status != null

fun monitorMessage(
    snapshot: AuthSnapshot,
    homeMessage: String,
    devmode: Boolean,
    featureFlags: List<String>,
): String = if (shouldShowAuthView(snapshot)) authViewMessage(snapshot, devmode, featureFlags) else homeMessage
