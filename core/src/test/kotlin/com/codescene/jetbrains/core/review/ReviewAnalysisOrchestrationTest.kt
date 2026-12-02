package com.codescene.jetbrains.core.review

import com.codescene.data.review.Review
import com.codescene.jetbrains.core.TestLogger
import com.codescene.jetbrains.core.testdoubles.InMemoryReviewCacheService
import io.mockk.mockk
import org.junit.Assert.assertSame
import org.junit.Test

class ReviewAnalysisOrchestrationTest {
    @Test
    fun `completeReviewAnalysis stores review in cache`() {
        val cache = InMemoryReviewCacheService()
        val review = mockk<Review>(relaxed = true)

        completeReviewAnalysis(
            path = "a.kt",
            fileName = "a.kt",
            code = "content",
            result = review,
            reviewCacheService = cache,
            logger = TestLogger,
            serviceName = "svc",
        )

        assertSame(review, cache.get(ReviewCacheQuery(fileContents = "content", filePath = "a.kt")))
    }
}
