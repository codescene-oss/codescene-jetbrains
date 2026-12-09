package com.codescene.jetbrains.core.telemetry

import com.codescene.data.telemetry.TelemetryEvent
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings

data class TelemetryRequest(
    val editorType: String,
    val eventName: String,
    val data: Map<String, Any>,
    val ideInfo: String,
    val editorVersion: String,
    val pluginVersion: String,
    val userId: String = "",
    val sessionId: String? = null,
    val defaultRepositoryPaths: List<String> = emptyList(),
)

fun telemetryAllowed(settings: CodeSceneGlobalSettings): Boolean =
    settings.telemetryConsentGiven && settings.telemetryNoticeShown

fun resolveTelemetryEventData(
    consentGiven: Boolean,
    noticeDisplayed: Boolean,
    request: TelemetryRequest,
): TelemetryEventData? {
    if (!consentGiven || !noticeDisplayed) return null

    return buildTelemetryEventData(
        editorType = request.editorType,
        eventName = request.eventName,
        data = request.data,
        ideInfo = request.ideInfo,
        editorVersion = request.editorVersion,
        pluginVersion = request.pluginVersion,
        userId = request.userId,
        sessionId = request.sessionId,
        defaultRepositoryPaths = request.defaultRepositoryPaths,
    )
}

data class TelemetryRuntimeInfo(
    val eventTime: String,
    val processPlatform: String,
    val processArch: String,
    val internal: Boolean,
)

/**
 * Builds the event handed to the in-process API. The event carries the schema-declared fields plus free-form
 * additional properties; `internal` is a declared field, so it is set once on the field and never as an additional
 * property (that would serialize the key twice).
 */
fun buildTelemetryEvent(
    eventData: TelemetryEventData,
    runtime: TelemetryRuntimeInfo,
): TelemetryEvent {
    val telemetryEvent =
        TelemetryEvent(
            eventData.eventName,
            eventData.userId.ifBlank { null },
            eventData.editorType,
            eventData.editorVersion,
            eventData.pluginVersion,
            runtime.processPlatform,
            runtime.processArch,
            eventData.isDevMode || runtime.internal,
            eventData.sessionId,
            eventData.ideInfo,
            eventData.repositoryPaths.ifEmpty { null },
        )

    telemetryEvent.setAdditionalProperty("event-time", runtime.eventTime)
    (kebabKeys(eventData.additionalProperties) as Map<*, *>).forEach {
        telemetryEvent.setAdditionalProperty(it.key as String, it.value)
    }

    return telemetryEvent
}

private val nodePlatformMarkers =
    listOf(
        "windows" to "win32",
        "mac" to "darwin",
        "darwin" to "darwin",
        "linux" to "linux",
        "freebsd" to "freebsd",
        "openbsd" to "openbsd",
        "aix" to "aix",
        "sunos" to "sunos",
        "solaris" to "sunos",
    )

private val nodeArchByJvmArch =
    mapOf(
        "amd64" to "x64",
        "x86_64" to "x64",
        "x64" to "x64",
        "aarch64" to "arm64",
        "arm64" to "arm64",
        "x86" to "ia32",
        "i386" to "ia32",
        "i486" to "ia32",
        "i586" to "ia32",
        "i686" to "ia32",
        "ia32" to "ia32",
        "arm" to "arm",
        "arm32" to "arm",
        "armv7" to "arm",
        "armv7l" to "arm",
        "aarch32" to "arm",
    )

fun nodeProcessPlatform(osName: String): String {
    val os = osName.lowercase()
    return nodePlatformMarkers.firstOrNull { (marker, _) -> os.contains(marker) }?.second
        ?: os.replace(" ", "_").ifEmpty { "unknown" }
}

fun nodeProcessArch(osArch: String): String {
    val arch = osArch.lowercase()
    return nodeArchByJvmArch[arch] ?: arch.ifEmpty { "unknown" }
}
