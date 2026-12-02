package com.codescene.jetbrains.core.telemetry

import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class TelemetrySession {
    val id: String = UUID.randomUUID().toString()
    private val started = AtomicBoolean(false)
    private val ended = AtomicBoolean(false)

    fun markStarted(): Boolean = started.compareAndSet(false, true)

    fun markEnded(): Boolean = started.get() && ended.compareAndSet(false, true)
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
