package com.codescene.jetbrains.core.delta

import com.codescene.data.delta.Delta
import com.codescene.jetbrains.core.TestLogger
import com.codescene.jetbrains.core.testdoubles.InMemoryDeltaCacheService
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class DeltaAnalysisOrchestrationTest {
    @Test
    fun `completeDeltaAnalysis caches null delta and does not refresh ui for null delta`() {
        val cache = InMemoryDeltaCacheService()
        val warm = mockk<Delta>(relaxed = true)
        cache.put(DeltaCacheEntry("a.kt", "old", "new", warm))

        val result =
            completeDeltaAnalysis(
                path = "a.kt",
                oldCode = "old",
                currentCode = "new",
                delta = null,
                deltaCacheService = cache,
                logger = TestLogger,
                serviceName = "svc",
            )

        assertEquals(false, result.shouldRefreshUi)
        assertNull(result.delta)
        val cached = cache.get(DeltaCacheQuery("a.kt", "old", "new"))
        assertEquals(true, cached.first)
        assertNull(cached.second)
    }

    @Test
    fun `completeDeltaAnalysis caches delta and refreshes ui for non null delta`() {
        val cache = InMemoryDeltaCacheService()
        val delta = mockk<Delta>(relaxed = true)

        val result =
            completeDeltaAnalysis(
                path = "a.kt",
                oldCode = "old",
                currentCode = "new",
                delta = delta,
                deltaCacheService = cache,
                logger = TestLogger,
                serviceName = "svc",
            )

        assertEquals(true, result.shouldRefreshUi)
        assertSame(delta, result.delta)
        val cached = cache.get(DeltaCacheQuery("a.kt", "old", "new"))
        assertEquals(true, cached.first)
        assertSame(delta, cached.second)
    }
}
