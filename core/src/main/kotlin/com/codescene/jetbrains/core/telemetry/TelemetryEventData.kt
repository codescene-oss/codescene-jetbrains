package com.codescene.jetbrains.core.telemetry

const val TELEMETRY_EDITOR_TYPE = "jetbrains"

const val REPOSITORY_PATHS_KEY = "repository-paths"

data class TelemetryEventData(
    val eventName: String,
    val userId: String,
    val editorType: String,
    val ideInfo: String,
    val editorVersion: String,
    val pluginVersion: String,
    val isDevMode: Boolean,
    val deviceId: String,
    val additionalProperties: Map<String, Any>,
    val sessionId: String? = null,
    val repositoryPaths: List<String> = emptyList(),
)

fun buildTelemetryEventData(
    editorType: String,
    eventName: String,
    data: Map<String, Any>,
    ideInfo: String,
    editorVersion: String,
    pluginVersion: String,
    deviceId: String,
    isDevMode: Boolean = false,
    userId: String = "",
    sessionId: String? = null,
): TelemetryEventData {
    val extendedName = "$editorType/$eventName"
    return TelemetryEventData(
        eventName = extendedName,
        userId = userId,
        editorType = editorType,
        ideInfo = ideInfo,
        editorVersion = editorVersion,
        pluginVersion = pluginVersion,
        isDevMode = isDevMode,
        deviceId = deviceId,
        additionalProperties = data - REPOSITORY_PATHS_KEY,
        sessionId = sessionId,
        repositoryPaths = repositoryPathsIn(data),
    )
}

private fun repositoryPathsIn(data: Map<String, Any>): List<String> =
    (data[REPOSITORY_PATHS_KEY] as? Iterable<*>)
        ?.filterIsInstance<String>()
        ?.filter { it.isNotBlank() }
        .orEmpty()

fun normalizeIdeName(productName: String): String = productName.lowercase().split(" ").joinToString(separator = "_")
