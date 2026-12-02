package com.codescene.jetbrains.core.delta

import com.codescene.data.delta.Delta
import com.codescene.jetbrains.core.contracts.IDeltaCacheService
import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.contracts.ITelemetryService
import com.codescene.jetbrains.core.models.TelemetryInfo
import com.codescene.jetbrains.core.telemetry.withRepositoryPaths
import com.codescene.jetbrains.core.util.Constants.CODESCENE
import com.codescene.jetbrains.core.util.Constants.DELTA
import com.codescene.jetbrains.core.util.TelemetryEvents

fun completeDeltaAnalysis(
    path: String,
    oldCode: String,
    currentCode: String,
    delta: Delta?,
    telemetryInfo: TelemetryInfo,
    elapsedMs: Long,
    telemetryService: ITelemetryService,
    deltaCacheService: IDeltaCacheService,
    logger: ILogger,
    serviceName: String,
    repositoryPaths: List<String> = emptyList(),
): DeltaAnalysisResult {
    telemetryService.logUsage(
        TelemetryEvents.ANALYSIS_PERFORMANCE,
        withRepositoryPaths(
            mutableMapOf(
                Pair("type", DELTA),
                Pair("elapsedMs", elapsedMs),
                Pair("loc", telemetryInfo.loc),
                Pair("language", telemetryInfo.language),
            ),
            repositoryPaths,
        ),
    )

    if (delta == null) {
        logger.info("Received null response from $CODESCENE delta API.", serviceName)
        deltaCacheService.put(DeltaCacheEntry(path, oldCode, currentCode, null))
        return DeltaAnalysisResult(delta = null, shouldRefreshUi = false)
    }

    deltaCacheService.put(DeltaCacheEntry(path, oldCode, currentCode, delta))
    return DeltaAnalysisResult(delta = delta, shouldRefreshUi = true)
}
