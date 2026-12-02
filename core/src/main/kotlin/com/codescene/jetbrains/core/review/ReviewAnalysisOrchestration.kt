package com.codescene.jetbrains.core.review

import com.codescene.data.review.Review
import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.contracts.IReviewCacheService

fun completeReviewAnalysis(
    path: String,
    fileName: String,
    code: String,
    result: Review,
    reviewCacheService: IReviewCacheService,
    logger: ILogger,
    serviceName: String,
) {
    reviewCacheService.put(ReviewCacheEntry(fileContents = code, filePath = path, response = result))
    logger.debug("Review response cached for file $fileName with path $path", serviceName)
}
