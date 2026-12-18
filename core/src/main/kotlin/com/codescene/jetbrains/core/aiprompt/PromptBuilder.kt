package com.codescene.jetbrains.core.aiprompt

import kotlinx.serialization.Serializable

data class PromptSmell(
    val category: String,
    val details: String? = null,
    val line: Int? = null,
    val guidance: String? = null,
)

data class PromptFunction(
    val name: String,
    val startLine: Int? = null,
    val endLine: Int? = null,
)

sealed interface PromptGoal {
    data class Score(
        val metricId: String,
        val operator: String,
        val target: Double,
        val baseline: Double,
    ) : PromptGoal

    data class Finding(
        val why: String?,
    ) : PromptGoal
}

data class PromptInput(
    val filePath: String,
    val fn: PromptFunction? = null,
    val smells: List<PromptSmell>,
    val goal: PromptGoal? = null,
    val repoInstructions: String? = null,
    val personalInstructions: String? = null,
)

@Serializable
data class SmellGuidance(
    val category: String,
    val guidance: String,
)

private val BASE_INSTRUCTIONS =
    listOf(
        "Keep the behaviour unchanged and refactor in small, safe steps.",
        "Keep the function's public signature unless a change is required to fix the issue.",
        "Prefer extracting well-named, cohesive functions over adding comments.",
        "When done, the CodeScene Code Health of the file should improve. " +
            "If the CodeScene CodeHealth MCP server is available, use its code_health_review tool to verify.",
        "If the CodeScene CodeHealth MCP server is available, use its explain_code_health tool for more about a code smell.",
    )

fun buildPrompt(input: PromptInput): String {
    val goal = input.goal
    val why =
        if (goal is PromptGoal.Finding &&
            !goal.why.isNullOrBlank()
        ) {
            listOf("", "Why it matters: ${goal.why}")
        } else {
            emptyList()
        }
    return (
        listOf(headline(input)) +
            why +
            section("Code smells", byCategory(dedupeSmells(input.smells)).flatMap(::categoryLines)) +
            section("Instructions", BASE_INSTRUCTIONS.map { "- $it" }) +
            optionalSection("Repository instructions", input.repoInstructions) +
            optionalSection("Personal instructions", input.personalInstructions)
    ).joinToString("\n")
}

fun dedupeSmells(smells: List<PromptSmell>): List<PromptSmell> =
    smells.distinctBy {
        "${it.category}|${it.line ?: ""}|${it.details ?: ""}"
    }

fun withGuidance(
    smells: List<PromptSmell>,
    guidance: List<SmellGuidance>?,
): List<PromptSmell> {
    if (guidance.isNullOrEmpty()) return smells
    val byCategory = guidance.associate { normalizeCategory(it.category) to it.guidance }
    return smells.map { it.copy(guidance = it.guidance ?: byCategory[normalizeCategory(it.category)]) }
}

fun hasText(text: String?): Boolean = !text.isNullOrBlank()

private fun normalizeCategory(category: String): String = category.lowercase().replace(Regex("[^a-z0-9]"), "")

private fun headline(input: PromptInput): String {
    val file = "#file:${input.filePath}"
    val where = input.fn?.let { "$file, function `${it.name}`${lineRange(it)}" } ?: file
    return when (val goal = input.goal) {
        is PromptGoal.Score -> {
            "Help me reach a CodeScene Goal in $where: ${goal.metricId} must be ${goal.operator} " +
                "${formatNumber(goal.target)} (currently ${formatNumber(goal.baseline)})."
        }

        is PromptGoal.Finding -> {
            "Help me fix the CodeScene Goal for $where."
        }

        null -> {
            "Fix the CodeScene Code Health issues in $where."
        }
    }
}

private fun lineRange(fn: PromptFunction): String {
    val start = fn.startLine ?: return ""
    return if (fn.endLine == null || fn.endLine == start) " (line $start)" else " (lines $start-${fn.endLine})"
}

private fun formatNumber(value: Double): String =
    if (value % 1.0 == 0.0 && value.isFinite()) value.toLong().toString() else value.toString()

private fun indent(text: String): String = text.split("\n").joinToString("\n") { if (it.isBlank()) "" else "    $it" }

private fun smellLine(smell: PromptSmell): String {
    val at = smell.line?.let { " (line $it)" } ?: ""
    val details = if (smell.details.isNullOrEmpty()) "" else ": ${smell.details}"
    return "- ${smell.category}$at$details"
}

private fun byCategory(smells: List<PromptSmell>): List<List<PromptSmell>> =
    smells
        .groupBy {
            it.category
        }.values
        .toList()

private fun categoryLines(smells: List<PromptSmell>): List<String> {
    val guidance = smells.firstOrNull { !it.guidance.isNullOrEmpty() }?.guidance
    val lines = smells.map(::smellLine)
    return if (guidance != null) lines + "  CodeScene guidance:" + indent(guidance) else lines
}

private fun section(
    title: String,
    lines: List<String>,
): List<String> = if (lines.isEmpty()) emptyList() else listOf("", "$title:") + lines

private fun optionalSection(
    title: String,
    text: String?,
): List<String> {
    val trimmed = text?.trim()
    return if (trimmed.isNullOrEmpty()) emptyList() else section(title, listOf(trimmed))
}
