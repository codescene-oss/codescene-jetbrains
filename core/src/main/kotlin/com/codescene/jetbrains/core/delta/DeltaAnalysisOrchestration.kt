package com.codescene.jetbrains.core.delta

import com.codescene.data.delta.Delta
import com.codescene.jetbrains.core.contracts.IDeltaCacheService
import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.util.Constants.CODESCENE

fun completeDeltaAnalysis(
    path: String,
    oldCode: String,
    currentCode: String,
    delta: Delta?,
    deltaCacheService: IDeltaCacheService,
    logger: ILogger,
    serviceName: String,
): DeltaAnalysisResult {
    if (delta == null) {
        logger.info("Received null response from $CODESCENE delta API.", serviceName)
        deltaCacheService.put(DeltaCacheEntry(path, oldCode, currentCode, null))
        return DeltaAnalysisResult(delta = null, shouldRefreshUi = false)
    }

    deltaCacheService.put(DeltaCacheEntry(path, oldCode, currentCode, delta))
    return DeltaAnalysisResult(delta = delta, shouldRefreshUi = true)
}
