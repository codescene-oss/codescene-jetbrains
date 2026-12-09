package com.codescene.jetbrains.core.mapper

import com.codescene.data.delta.Delta
import com.codescene.jetbrains.core.delta.DeltaCacheItem
import io.mockk.every
import io.mockk.mockk
import java.util.Optional
import org.junit.Assert.assertEquals
import org.junit.Test

class CodeHealthMonitorMapperPathTest {
    private val defaultFeatureFlags = listOf("jobs", "ace-status-indicator")
    private val idleAnalysis = MonitorAnalysis(emptyList(), "idle", null, 0)

    private fun createDelta(): Delta {
        val delta = mockk<Delta>(relaxed = true)
        every { delta.scoreChange } returns 0.0
        every { delta.newScore } returns Optional.empty()
        every { delta.oldScore } returns Optional.empty()
        every { delta.fileLevelFindings } returns null
        every { delta.functionLevelFindings } returns null
        return delta
    }

    private fun createCacheItem(delta: Delta) =
        DeltaCacheItem(headHash = "head", currentHash = "current", deltaApiResponse = delta)

    @Test
    fun `toCwfData normalizes mixed path to backslashes for monitor display`() {
        val mixedPath = "C:/repo\\src/File.kt"
        val fileDelta =
            CodeHealthMonitorMapper(pathSeparator = '\\')
                .toCwfData(
                    deltaResults = listOf(mixedPath to createCacheItem(createDelta())),
                    monitorAnalysis = idleAnalysis,
                    featureFlags = defaultFeatureFlags,
                    devmode = false,
                )
                .data!!
                .fileDeltaData[0]

        assertEquals("C:\\repo\\src\\File.kt", fileDelta.file.fileName)
    }

    @Test
    fun `toCwfData normalizes mixed path to forward slashes for monitor display`() {
        val mixedPath = "/repo\\src/File.kt"
        val fileDelta =
            CodeHealthMonitorMapper(pathSeparator = '/')
                .toCwfData(
                    deltaResults = listOf(mixedPath to createCacheItem(createDelta())),
                    monitorAnalysis = idleAnalysis,
                    featureFlags = defaultFeatureFlags,
                    devmode = false,
                )
                .data!!
                .fileDeltaData[0]

        assertEquals("/repo/src/File.kt", fileDelta.file.fileName)
    }
}
