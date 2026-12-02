package com.codescene.jetbrains.core.telemetry

import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.util.TelemetryEvents
import java.util.UUID

data class TelemetryAdmission(
    val names: List<String>,
    val settings: CodeSceneGlobalSettings,
)

class TelemetrySession {
    val id: String = UUID.randomUUID().toString()
    private var started = false
    private var ended = false

    @Synchronized
    fun admit(
        eventName: String,
        allowed: Boolean,
    ): List<String> {
        if (!allowed) return emptyList()
        return when (eventName) {
            TelemetryEvents.SESSION_STARTED -> listOfNotNull(startIfNeeded())
            TelemetryEvents.SESSION_ENDED -> listOfNotNull(endIfNeeded())
            else -> listOfNotNull(startIfNeeded(), eventName)
        }
    }

    @Synchronized
    fun admit(
        eventName: String,
        settings: CodeSceneGlobalSettings,
    ): TelemetryAdmission {
        val snapshot = settings.copy()
        return TelemetryAdmission(admit(eventName, telemetryAllowed(snapshot)), snapshot)
    }

    private fun startIfNeeded(): String? {
        if (started) return null
        started = true
        return TelemetryEvents.SESSION_STARTED
    }

    private fun endIfNeeded(): String? {
        if (!started || ended) return null
        ended = true
        return TelemetryEvents.SESSION_ENDED
    }
}

fun withRepositoryPaths(
    data: Map<String, Any>,
    repositoryPaths: List<String>,
): Map<String, Any> = if (repositoryPaths.isEmpty()) data else data + (REPOSITORY_PATHS_KEY to repositoryPaths)

fun repositoryPathsForFile(
    filePath: String?,
    repositoryRoots: List<String>,
): List<String> {
    if (filePath.isNullOrBlank()) return emptyList()
    val file = normalizeSeparators(filePath)
    return repositoryRoots
        .filter { file.startsWith(normalizeSeparators(it).trimEnd('/') + "/") }
        .maxByOrNull { it.length }
        ?.let { listOf(it) }
        .orEmpty()
}

private fun normalizeSeparators(path: String): String = path.replace('\\', '/')
