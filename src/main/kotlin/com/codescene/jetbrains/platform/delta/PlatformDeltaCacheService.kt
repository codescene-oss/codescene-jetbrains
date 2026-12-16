package com.codescene.jetbrains.platform.delta

import com.codescene.data.delta.Delta
import com.codescene.jetbrains.core.contracts.IDeltaCacheService
import com.codescene.jetbrains.core.delta.DeltaCacheEntry
import com.codescene.jetbrains.core.delta.DeltaCacheQuery
import com.codescene.jetbrains.core.delta.DeltaCacheService
import com.codescene.jetbrains.core.git.pathCacheKey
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
        super.put(entry)
        updateMonitor(project)
    }

    override fun invalidate(filePath: String) {
        super.invalidate(filePath)
        updateMonitor(project)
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
