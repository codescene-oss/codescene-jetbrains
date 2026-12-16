package com.codescene.jetbrains.core.aiprompt

import com.codescene.data.review.CodeSmell
import com.codescene.data.review.Review
import com.fasterxml.jackson.databind.JsonNode

sealed interface GoalResolution {
    data class Score(
        val repoRoot: String,
        val path: String,
        val why: String?,
        val metricId: String,
        val operator: String,
        val target: Double,
        val baseline: Double,
    ) : GoalResolution

    data class Finding(
        val repoRoot: String,
        val path: String,
        val why: String?,
        val function: String?,
        val issues: List<String>,
        val line: Int,
    ) : GoalResolution

    data class Failed(
        val reason: String,
    ) : GoalResolution
}

fun smellsOfReview(
    review: Review?,
    fn: PromptFunction?,
): List<PromptSmell> {
    if (review == null) return emptyList()
    val functionSmells =
        review.functionLevelCodeSmells
            .filter {
                fn == null ||
                    (it.function == fn.name && (fn.startLine == null || it.range?.startLine == fn.startLine))
            }.flatMap { it.codeSmells }
    val fileSmells = if (fn == null) review.fileLevelCodeSmells else emptyList()
    return (functionSmells + fileSmells).map(::toPromptSmell)
}

fun smellsFor(
    given: List<PayloadSmell>,
    review: Review?,
    fn: PromptFunction?,
): List<PromptSmell> {
    val givenSmells = given.map { PromptSmell(it.category, it.details, it.line, it.guidance) }
    if (given.any { !it.details.isNullOrEmpty() }) return givenSmells
    val fromReview = matchingCategories(smellsOfReview(review, fn), given)
    if (fromReview.isEmpty()) return givenSmells
    val guidance =
        given.mapNotNull { smell ->
            smell.guidance?.takeIf { it.isNotEmpty() }?.let { SmellGuidance(smell.category, it) }
        }
    return withGuidance(fromReview, guidance)
}

fun promptFunction(target: AiPromptTarget.Function): PromptFunction? {
    val name = target.fn?.name ?: target.fnToRefactor?.name ?: return null
    val range = target.fn?.range
    return if (range != null) {
        PromptFunction(name, range.startLine, range.endLine)
    } else {
        PromptFunction(name, target.fnToRefactor?.range?.startLine, target.fnToRefactor?.range?.endLine)
    }
}

fun resolveGoal(
    snapshot: JsonNode?,
    goalId: Long,
    path: String,
): GoalResolution {
    val objective =
        snapshot
            ?.path("objectives")
            ?.firstOrNull { it.path("kind").asText() == "goal" && it.path("id").asLong(-1) == goalId }
            ?: return GoalResolution.Failed("goal-not-found")
    val repoRoot = snapshot.path("repo-root").asText()
    val file =
        objective.path("local").path("files").firstOrNull { it.path("path").asText() == path }
            ?: return GoalResolution.Failed("file-not-in-goal")
    if (file.path("result").asText() != "violated") return GoalResolution.Failed("not-violated")
    val recommendation = objective.path("subject").path("recommendation")
    val why = recommendation.path("text").textOrNull()
    if (objective.path("subject").path("type").asText() == "recommendation") {
        return findingOf(recommendation, file, repoRoot, path, why)
    }
    val value = file.path("value").takeIf { it.isNumber } ?: return GoalResolution.Failed("no-scores")
    val comparison = file.path("comparison-value").takeIf { it.isNumber } ?: return GoalResolution.Failed("no-scores")
    return GoalResolution.Score(
        repoRoot,
        path,
        why,
        objective.path("metric-id").asText(),
        objective.path("threshold").path("operator").asText(),
        comparison.asDouble(),
        value.asDouble(),
    )
}

private fun findingOf(
    recommendation: JsonNode,
    file: JsonNode,
    repoRoot: String,
    path: String,
    why: String?,
): GoalResolution {
    val issues = recommendation.path("evidence").path("code-health-issues").map { it.asText() }
    val line = file.path("line").takeIf { it.isNumber }?.asInt()
    if (issues.isEmpty() || line == null) return GoalResolution.Failed("no-finding")
    val function =
        if (recommendation.path("scope").asText() == "function") {
            recommendation.path("target").asText().replace(Regex(":\\d+$"), "")
        } else {
            null
        }
    return GoalResolution.Finding(repoRoot, path, why, function, issues, line)
}

private fun JsonNode.textOrNull(): String? = if (isTextual) asText() else null

private fun matchingCategories(
    smells: List<PromptSmell>,
    given: List<PayloadSmell>,
): List<PromptSmell> {
    val categories = given.map { it.category }.toSet()
    return smells.filter { it.category in categories }.ifEmpty { smells }
}

private fun toPromptSmell(smell: CodeSmell): PromptSmell =
    PromptSmell(smell.category, smell.details, smell.highlightRange?.startLine)
