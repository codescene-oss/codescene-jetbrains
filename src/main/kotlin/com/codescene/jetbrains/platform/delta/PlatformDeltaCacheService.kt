package com.codescene.jetbrains.platform.delta

import com.codescene.data.delta.Delta
import com.codescene.jetbrains.core.contracts.IDeltaCacheService
import com.codescene.jetbrains.core.delta.DeltaCacheEntry
import com.codescene.jetbrains.core.delta.DeltaCacheQuery
import com.codescene.jetbrains.core.delta.DeltaCacheService
import com.codescene.jetbrains.core.git.pathCacheKey
import com.codescene.jetbrains.core.telemetry.monitorMetricsForDelta
import com.codescene.jetbrains.core.telemetry.visibleInCodeHealthMonitor
import com.codescene.jetbrains.core.util.TelemetryEvents
import com.codescene.jetbrains.platform.di.CodeSceneProjectServiceProvider
import com.codescene.jetbrains.platform.telemetry.CodeHealthMonitorTelemetryState
import com.codescene.jetbrains.platform.telemetry.TelemetryRepositoryRoots
import com.codescene.jetbrains.platform.util.Log
import com.codescene.jetbrains.platform.webview.util.updateMonitor
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project

@Service(Service.Level.PROJECT)
class PlatformDeltaCacheService(
    private val project: Project,
) : DeltaCacheService(Log),
    IDeltaCacheService {
    companion object {
        fun getInstance(project: Project): PlatformDeltaCacheService = project.service()
    }

    override fun get(query: DeltaCacheQuery): Pair<Boolean, Delta?> {
        val result = super.get(query)
        val (hit, _) = result
        if (hit) {
            setIncludeInCodeHealthMonitor(query.filePath, true)
        }
        return result
    }

    override fun put(entry: DeltaCacheEntry) {
        Log.info("deltaCachePut entryPath=${entry.filePath}", "PlatformDeltaCacheService")
        val path = pathCacheKey(entry.filePath)
        val previous = cache[path]
        val wasVisible = previous?.visibleInCodeHealthMonitor() == true
        super.put(entry)
        updateMonitor(project)
        val current = cache[path] ?: return
        val delta = current.deltaApiResponse ?: return
        if (!current.visibleInCodeHealthMonitor()) return

        val visible = CodeHealthMonitorTelemetryState.getInstance(project).toolWindowVisible
        val metrics = monitorMetricsForDelta(delta)
        val payload =
            mutableMapOf<String, Any>(
                "visible" to visible,
                "scoreChange" to metrics.scoreChange,
                "nIssues" to metrics.nIssues,
                "nRefactorableFunctions" to metrics.nRefactorable,
            )
        val event =
            if (wasVisible) {
                TelemetryEvents.MONITOR_FILE_UPDATED
            } else {
                TelemetryEvents.MONITOR_FILE_ADDED
            }
        CodeSceneProjectServiceProvider.getInstance(project).telemetryService.logUsage(
            event,
            TelemetryRepositoryRoots.withFile(payload, entry.filePath),
        )
    }

    override fun invalidate(filePath: String) {
        val previous = cache[pathCacheKey(filePath)]
        val wasVisible = previous?.visibleInCodeHealthMonitor() == true
        super.invalidate(filePath)
        updateMonitor(project)
        if (wasVisible) {
            val visible = CodeHealthMonitorTelemetryState.getInstance(project).toolWindowVisible
            CodeSceneProjectServiceProvider.getInstance(project).telemetryService.logUsage(
                TelemetryEvents.MONITOR_FILE_REMOVED,
                TelemetryRepositoryRoots.withFile(mapOf("visible" to visible), filePath),
            )
        }
    }

    override fun setIncludeInCodeHealthMonitor(
        filePath: String,
        include: Boolean,
    ) {
        val cacheKey = pathCacheKey(filePath)
        val existing = cache[cacheKey] ?: return
        if (existing.includeInCodeHealthMonitor == include) return
        super.setIncludeInCodeHealthMonitor(filePath, include)
        updateMonitor(project)
    }
}
