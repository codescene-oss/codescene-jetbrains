package com.codescene.jetbrains.core.aiprompt

import com.codescene.data.review.Review
import com.codescene.jetbrains.core.util.TelemetryEvents
import com.fasterxml.jackson.databind.JsonNode

const val MAX_INSTRUCTIONS_LENGTH = 4000
const val PERSONAL_INSTRUCTIONS_SOURCE = "AI Prompt: Personal Instructions"

enum class AiPromptAction { OPEN_CHAT, COPY }

enum class SendToChat(
    val value: String,
) {
    AUTO("auto"),
    AIR("air"),
    COPILOT("copilot"),
    AI_ASSISTANT("ai-assistant"),
    CLIPBOARD("clipboard"),
    ;

    companion object {
        fun fromValue(value: String?): SendToChat = entries.firstOrNull { it.value == value } ?: AUTO
    }
}

enum class CopyReason(
    val value: String,
) {
    REQUESTED("requested"),
    NO_CHAT("no-chat"),
    SETTING("setting"),
}

interface AiPromptDeps {
    fun review(fsPath: String): Review?

    fun goalSnapshot(goalId: Long): JsonNode?

    fun relativePath(fsPath: String): String

    fun repoInstructions(fsPath: String): Pair<String, String>?

    fun personalInstructions(): String

    fun sendToChat(): SendToChat

    fun openChat(setting: SendToChat): AiChatWindow?

    fun insertIntoChat(
        chat: AiChatWindow,
        text: String,
    ): Boolean

    fun copy(text: String)

    fun notify(message: String)

    fun logUsage(
        event: String,
        data: Map<String, Any>,
    )

    fun warn(message: String)
}

data class AiPromptStats(
    val target: String,
    val smellCount: Int,
    val hasRepoInstructions: Boolean,
    val hasPersonalInstructions: Boolean,
)

fun sentToChatData(stats: AiPromptStats): Map<String, Any> =
    mapOf(
        "target" to stats.target,
        "smell-count" to stats.smellCount,
        "has-repo-instructions" to stats.hasRepoInstructions,
        "has-personal-instructions" to stats.hasPersonalInstructions,
    )

fun copiedData(
    stats: AiPromptStats,
    reason: CopyReason,
): Map<String, Any> = sentToChatData(stats) + ("reason" to reason.value)

fun failedData(
    target: String,
    reason: String,
): Map<String, Any> = mapOf("target" to target, "reason" to reason)

fun capInstructions(
    text: String,
    source: String,
    warn: (String) -> Unit,
): String {
    if (text.length <= MAX_INSTRUCTIONS_LENGTH) return text
    warn("[ai-prompt] $source is longer than $MAX_INSTRUCTIONS_LENGTH characters and was cut off.")
    return text.take(MAX_INSTRUCTIONS_LENGTH)
}

fun handleAiPromptMessage(
    action: AiPromptAction,
    payload: AiPromptPayload,
    deps: AiPromptDeps,
) {
    val target = payload.target.kind
    val built =
        when (val result = buildAiPrompt(payload, deps)) {
            is BuildResult.Failed -> {
                deps.logUsage(TelemetryEvents.AI_PROMPT_FAILED, failedData(target, result.reason))
                deps.notify("CodeScene could not build an AI prompt for this item.")
                return
            }

            is BuildResult.Built -> {
                result
            }
        }
    deps.copy(built.text)
    val setting = deps.sendToChat()
    val useChat = action == AiPromptAction.OPEN_CHAT && setting != SendToChat.CLIPBOARD
    val chat = if (useChat) deps.openChat(setting) else null
    if (chat != null) {
        val inserted = deps.insertIntoChat(chat, built.text)
        deps.logUsage(TelemetryEvents.AI_PROMPT_SENT_TO_CHAT, sentToChatData(built.stats))
        deps.notify(
            if (inserted) {
                "CodeScene prompt added to ${chat.name}. Review it and send it."
            } else {
                "CodeScene prompt copied. Paste it into ${chat.name} and send it."
            },
        )
        return
    }
    val reason =
        when {
            action == AiPromptAction.COPY -> CopyReason.REQUESTED
            useChat -> CopyReason.NO_CHAT
            else -> CopyReason.SETTING
        }
    deps.logUsage(TelemetryEvents.AI_PROMPT_COPIED, copiedData(built.stats, reason))
    deps.notify(
        if (reason == CopyReason.NO_CHAT) {
            "No AI chat is available. The CodeScene prompt was copied to the clipboard instead."
        } else {
            "CodeScene prompt copied to the clipboard. Paste it into your AI assistant."
        },
    )
}

private sealed interface BuildResult {
    data class Built(
        val text: String,
        val stats: AiPromptStats,
    ) : BuildResult

    data class Failed(
        val reason: String,
    ) : BuildResult
}

private data class Resolved(
    val fsPath: String,
    val fn: PromptFunction?,
    val smells: List<PromptSmell>,
    val goal: PromptGoal?,
)

private fun buildAiPrompt(
    payload: AiPromptPayload,
    deps: AiPromptDeps,
): BuildResult {
    val resolved =
        when (val target = payload.target) {
            is AiPromptTarget.Goal -> {
                when (val goal = resolveGoal(deps.goalSnapshot(target.goalId), target.goalId, target.path)) {
                    is GoalResolution.Failed -> return BuildResult.Failed(goal.reason)
                    else -> goalInput(goal, payload.smellGuidance, deps)
                }
            }

            is AiPromptTarget.Function -> {
                codeInput(target.fileName, promptFunction(target), payload, deps)
            }

            is AiPromptTarget.File -> {
                codeInput(target.fileName, null, payload, deps)
            }
        }
    val repo =
        deps.repoInstructions(resolved.fsPath)?.let { (source, text) ->
            capInstructions(text, source, deps::warn)
        }
    val personal = capInstructions(deps.personalInstructions(), PERSONAL_INSTRUCTIONS_SOURCE, deps::warn)
    val input =
        PromptInput(
            filePath = deps.relativePath(resolved.fsPath),
            fn = resolved.fn,
            smells = resolved.smells,
            goal = resolved.goal,
            repoInstructions = repo,
            personalInstructions = personal,
        )
    val stats = AiPromptStats(payload.target.kind, dedupeSmells(input.smells).size, hasText(repo), hasText(personal))
    return BuildResult.Built(buildPrompt(input), stats)
}

private fun codeInput(
    fsPath: String,
    fn: PromptFunction?,
    payload: AiPromptPayload,
    deps: AiPromptDeps,
): Resolved {
    val given = payload.smells.orEmpty()
    val review = if (given.any { !it.details.isNullOrEmpty() }) null else deps.review(fsPath)
    return Resolved(fsPath, fn, smellsFor(given, review, fn), null)
}

private fun goalInput(
    goal: GoalResolution,
    guidance: List<SmellGuidance>?,
    deps: AiPromptDeps,
): Resolved =
    when (goal) {
        is GoalResolution.Score -> {
            val fsPath = joinPath(goal.repoRoot, goal.path)
            val smells = withGuidance(smellsOfReview(deps.review(fsPath), null), guidance)
            Resolved(fsPath, null, smells, PromptGoal.Score(goal.metricId, goal.operator, goal.target, goal.baseline))
        }

        is GoalResolution.Finding -> {
            val fn = goal.function?.let { PromptFunction(it, goal.line) }
            val smells = withGuidance(goal.issues.map { PromptSmell(it, line = goal.line) }, guidance)
            Resolved(joinPath(goal.repoRoot, goal.path), fn, smells, PromptGoal.Finding(goal.why))
        }

        is GoalResolution.Failed -> {
            error("unresolved goal")
        }
    }

private fun joinPath(
    root: String,
    path: String,
): String = root.trimEnd('/', '\\') + "/" + path.trimStart('/', '\\')
