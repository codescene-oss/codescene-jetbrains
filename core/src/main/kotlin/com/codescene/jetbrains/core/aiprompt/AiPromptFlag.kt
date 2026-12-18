package com.codescene.jetbrains.core.aiprompt

import com.codescene.jetbrains.core.auth.AuthSnapshot
import com.codescene.jetbrains.core.auth.isSignedIn
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

const val AI_PROMPT_FLAG = "ai-prompt"

fun isAiPromptAuthenticated(
    snapshot: AuthSnapshot,
    tokenConfigured: Boolean,
): Boolean = if (snapshot.active) isSignedIn(snapshot.status) else tokenConfigured

fun isAiPromptEnabled(
    settingEnabled: Boolean,
    snapshot: AuthSnapshot,
    tokenConfigured: Boolean,
): Boolean = settingEnabled && isAiPromptAuthenticated(snapshot, tokenConfigured)

fun withAiPrompt(
    payload: JsonObject,
    enabled: Boolean,
): JsonObject {
    if (!enabled) return payload
    val flags = (payload["featureFlags"] as? JsonArray).orEmpty()
    if (flags.any { it is JsonPrimitive && it.content == AI_PROMPT_FLAG }) return payload
    return JsonObject(payload + ("featureFlags" to JsonArray(flags + JsonPrimitive(AI_PROMPT_FLAG))))
}
