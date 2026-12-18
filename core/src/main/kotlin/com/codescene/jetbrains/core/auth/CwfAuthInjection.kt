package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.aiprompt.withAiPrompt
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.objectives.CwfObjectives
import com.codescene.jetbrains.core.objectives.NO_OBJECTIVES
import com.codescene.jetbrains.core.objectives.withObjectives
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

fun withAuth(
    payload: JsonObject,
    snapshot: AuthSnapshot,
): JsonObject {
    val authPay = authPayload(snapshot) ?: return payload
    val authFlowPay = authFlowPayload(snapshot) ?: return payload

    val mutablePayload = payload.toMutableMap()

    val existingFlags = payload["featureFlags"]
    val flags =
        if (existingFlags is JsonArray) {
            existingFlags.toMutableList()
        } else {
            mutableListOf<JsonElement>()
        }

    if (!flags.any { it is JsonPrimitive && it.content == IDE_AUTH_FLAG }) {
        flags.add(JsonPrimitive(IDE_AUTH_FLAG))
    }
    mutablePayload["featureFlags"] = JsonArray(flags)

    mutablePayload["auth"] = jacksonToKotlinx(authPay)
    mutablePayload["authFlow"] = jacksonToKotlinx(authFlowPay)

    if (snapshot.signInBannerHidden) {
        mutablePayload["signInBannerHidden"] = JsonPrimitive(true)
    }

    return JsonObject(mutablePayload)
}

fun injectIntoMessage(
    message: String,
    snapshot: AuthSnapshot,
    objectives: CwfObjectives = NO_OBJECTIVES,
    aiPrompt: Boolean = false,
): String {
    if (authPayload(snapshot) == null && !aiPrompt) return message

    val envelope = RpcJson.mapper.readTree(message)
    if (!envelope.isObject) return message

    val messageType = envelope.get("messageType")?.asText()
    if (messageType != "update-renderer") return message

    val payloadField = envelope.get("payload")
    if (payloadField == null || !payloadField.isObject) return message

    val kotlinxPayload = jacksonToKotlinx(payloadField)
    if (kotlinxPayload !is JsonObject) return message

    val updatedPayload = withObjectives(withAiPrompt(withAuth(kotlinxPayload, snapshot), aiPrompt), objectives)

    (envelope as ObjectNode).set<ObjectNode>("payload", kotlinxToJackson(updatedPayload))

    val json =
        Json {
            encodeDefaults = true
            explicitNulls = false
            prettyPrint = true
        }

    return json.encodeToString(
        com.codescene.jetbrains.core.models.CwfMessage
            .serializer(),
        com.codescene.jetbrains.core.models.CwfMessage(
            messageType = messageType,
            payload = updatedPayload,
        ),
    )
}

fun postMessageScript(
    message: String,
    snapshot: AuthSnapshot,
    objectives: CwfObjectives = NO_OBJECTIVES,
    aiPrompt: Boolean = false,
): String =
    "window.postMessage(JSON.parse(${Json.encodeToString(
        injectIntoMessage(message, snapshot, objectives, aiPrompt),
    )}));"

fun injectIntoContext(
    context: String,
    snapshot: AuthSnapshot,
    objectives: CwfObjectives = NO_OBJECTIVES,
    aiPrompt: Boolean = false,
): String {
    if (context == "{}") return context

    if (authPayload(snapshot) == null && !aiPrompt) return context

    val contextObj = RpcJson.mapper.readTree(context)
    if (!contextObj.isObject) return context

    val kotlinxContext = jacksonToKotlinx(contextObj)
    if (kotlinxContext !is JsonObject) return context

    val updated = withObjectives(withAiPrompt(withAuth(kotlinxContext, snapshot), aiPrompt), objectives)

    val json =
        Json {
            encodeDefaults = true
            prettyPrint = true
        }

    return json.encodeToString(
        kotlinx.serialization.json.JsonObject
            .serializer(),
        updated,
    )
}

internal fun jacksonToKotlinx(node: JsonNode): JsonElement =
    when {
        node.isNull -> {
            JsonNull
        }

        node.isBoolean -> {
            JsonPrimitive(node.asBoolean())
        }

        node.isTextual -> {
            JsonPrimitive(node.asText())
        }

        node.isInt -> {
            JsonPrimitive(node.asInt())
        }

        node.isLong -> {
            JsonPrimitive(node.asLong())
        }

        node.isDouble -> {
            JsonPrimitive(node.asDouble())
        }

        node.isArray -> {
            val elements = mutableListOf<JsonElement>()
            node.forEach { elements.add(jacksonToKotlinx(it)) }
            JsonArray(elements)
        }

        node.isObject -> {
            val map = mutableMapOf<String, JsonElement>()
            node.fields().forEachRemaining { (key, value) ->
                map[key] = jacksonToKotlinx(value)
            }
            JsonObject(map)
        }

        else -> {
            JsonNull
        }
    }

private fun kotlinxToJackson(element: JsonElement): JsonNode =
    when (element) {
        is JsonNull -> {
            RpcJson.mapper.nullNode()
        }

        is JsonPrimitive -> {
            when {
                element.isString -> {
                    RpcJson.mapper.valueToTree(element.content)
                }

                else -> {
                    val content = element.content
                    when {
                        content == "true" -> RpcJson.mapper.valueToTree(true)
                        content == "false" -> RpcJson.mapper.valueToTree(false)
                        content.toLongOrNull() != null -> RpcJson.mapper.valueToTree(content.toLong())
                        content.toDoubleOrNull() != null -> RpcJson.mapper.valueToTree(content.toDouble())
                        else -> RpcJson.mapper.valueToTree(content)
                    }
                }
            }
        }

        is JsonArray -> {
            val array = RpcJson.mapper.createArrayNode()
            element.forEach { array.add(kotlinxToJackson(it)) }
            array
        }

        is JsonObject -> {
            val obj = RpcJson.mapper.createObjectNode()
            element.forEach { (key, value) ->
                obj.set<ObjectNode>(key, kotlinxToJackson(value))
            }
            obj
        }
    }
