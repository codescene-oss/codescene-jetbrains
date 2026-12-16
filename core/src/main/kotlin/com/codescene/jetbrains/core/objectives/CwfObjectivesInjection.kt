package com.codescene.jetbrains.core.objectives

import com.codescene.jetbrains.core.auth.jacksonToKotlinx
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

const val IDE_OBJECTIVES_FLAG = "ide-objectives"
const val GOAL_WORK_SESSIONS_FLAG = "goal-work-sessions"

fun withObjectives(
    payload: JsonObject,
    objectives: CwfObjectives,
): JsonObject {
    if (!isHome(payload) || !hasContent(objectives)) return payload

    val result = payload.toMutableMap()
    result["featureFlags"] = withFlags(payload["featureFlags"], objectivesFlags(objectives))
    objectives.snapshot?.let { result["objectives"] = jacksonToKotlinx(it) }
    if (objectives.loading) result["objectivesLoading"] = JsonPrimitive(true)
    return JsonObject(result)
}

private fun isHome(payload: JsonObject): Boolean = (payload["view"] as? JsonPrimitive)?.content == "home"

private fun hasContent(objectives: CwfObjectives): Boolean = objectives.snapshot != null || objectives.loading

private fun objectivesFlags(objectives: CwfObjectives): List<String> =
    listOfNotNull(IDE_OBJECTIVES_FLAG, GOAL_WORK_SESSIONS_FLAG.takeIf { objectives.workSessions })

private fun withFlags(
    existing: JsonElement?,
    wanted: List<String>,
): JsonArray {
    val flags = (existing as? JsonArray)?.toMutableList() ?: mutableListOf()
    wanted
        .filterNot { flag -> flags.any { it is JsonPrimitive && it.content == flag } }
        .forEach { flags.add(JsonPrimitive(it)) }
    return JsonArray(flags)
}
