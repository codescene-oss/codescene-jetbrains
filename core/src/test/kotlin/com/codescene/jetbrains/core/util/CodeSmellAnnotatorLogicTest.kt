package com.codescene.jetbrains.core.util

import com.codescene.data.review.Review
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

class CodeSmellAnnotatorLogicTest {
    @Test
    fun `shouldAnnotateCodeSmells returns false without a review`() {
        assertEquals(false, shouldAnnotateCodeSmells(review = null))
    }

    @Test
    fun `shouldAnnotateCodeSmells returns true when review exists`() {
        assertEquals(true, shouldAnnotateCodeSmells(review = mockk<Review>()))
    }
}
