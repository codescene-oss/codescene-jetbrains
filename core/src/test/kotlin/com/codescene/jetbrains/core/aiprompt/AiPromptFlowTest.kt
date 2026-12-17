package com.codescene.jetbrains.core.aiprompt

import com.codescene.data.review.CodeSmell
import com.codescene.data.review.Function
import com.codescene.data.review.Range
import com.codescene.data.review.Review
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.models.shared.Fn
import com.codescene.jetbrains.core.models.shared.RangeCamelCase
import com.fasterxml.jackson.databind.JsonNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiPromptFlowTest {
    private class FakeDeps : AiPromptDeps {
        var reviewResult: Review? = null
        var snapshot: JsonNode? = null
        var repo: Pair<String, String>? = "/repo/.codescene/ai-prompt.md" to "Follow CONTRIBUTING.md."
        var personal = "Explain each step."
        var setting = SendToChat.AUTO
        var chat: AiChatWindow? = AiChatWindow("AIAssistant", "AI Assistant")
        var insertWorks = false
        val inserted = mutableListOf<Pair<String, String>>()
        val reviewed = mutableListOf<String>()
        val instructionsFor = mutableListOf<String>()
        val opened = mutableListOf<String>()
        val chatSettings = mutableListOf<SendToChat>()
        val copies = mutableListOf<String>()
        val notices = mutableListOf<String>()
        val usage = mutableListOf<Pair<String, Map<String, Any>>>()
        val warnings = mutableListOf<String>()

        override fun review(fsPath: String): Review? = reviewResult.also { reviewed.add(fsPath) }

        override fun goalSnapshot(goalId: Long): JsonNode? = snapshot

        override fun relativePath(fsPath: String): String = fsPath.removePrefix("/repo/")

        override fun repoInstructions(fsPath: String): Pair<String, String>? = repo.also { instructionsFor.add(fsPath) }

        override fun personalInstructions(): String = personal

        override fun sendToChat(): SendToChat = setting

        override fun openChat(setting: SendToChat): AiChatWindow? {
            chatSettings.add(setting)
            return chat?.also { opened.add(it.name) }
        }

        override fun insertIntoChat(
            chat: AiChatWindow,
            text: String,
        ): Boolean {
            inserted.add(chat.id to text)
            return insertWorks
        }

        override fun copy(text: String) {
            copies.add(text)
        }

        override fun notify(message: String) {
            notices.add(message)
        }

        override fun logUsage(
            event: String,
            data: Map<String, Any>,
        ) {
            usage.add(event to data)
        }

        override fun warn(message: String) {
            warnings.add(message)
        }
    }

    private val deps = FakeDeps()

    private val review =
        Review(
            6.1,
            emptyList(),
            listOf(
                Function(
                    "calculateTotals",
                    Range(42, 1, 118, 1),
                    listOf(
                        CodeSmell("Complex Method", Range(42, 1, 42, 1), "cc = 14"),
                        CodeSmell("Bumpy Road Ahead", Range(50, 1, 50, 1), "3 bumps"),
                    ),
                ),
            ),
            "",
            null,
        )

    private val fnPayload =
        AiPromptPayload(
            AiPromptTarget.Function("/repo/src/orders.ts", fn = Fn("calculateTotals", RangeCamelCase(118, 1, 42, 1))),
        )

    private val sent =
        mapOf(
            "target" to "function",
            "smell-count" to 2,
            "has-repo-instructions" to true,
            "has-personal-instructions" to true,
        )

    private fun run(action: AiPromptAction) {
        deps.reviewResult = review
        handleAiPromptMessage(action, fnPayload, deps)
    }

    @Test
    fun `send to chat copies the prompt, opens the chat and names it`() {
        run(AiPromptAction.OPEN_CHAT)

        assertEquals(listOf("AI Assistant"), deps.opened)
        assertEquals(1, deps.copies.size)
        assertTrue(
            deps.copies[0].startsWith(
                "Fix the CodeScene Code Health issues in #file:src/orders.ts, function `calculateTotals`",
            ),
        )
        assertEquals(listOf("CodeScene prompt copied. Paste it into AI Assistant and send it."), deps.notices)
        assertEquals(listOf("ai-prompt-sent-to-chat" to sent), deps.usage)
    }

    @Test
    fun `send to chat puts the prompt into the chat input when it can`() {
        deps.insertWorks = true

        run(AiPromptAction.OPEN_CHAT)

        assertEquals(listOf("AIAssistant" to deps.copies.single()), deps.inserted)
        assertEquals(listOf("CodeScene prompt added to AI Assistant. Review it and send it."), deps.notices)
        assertEquals(listOf("ai-prompt-sent-to-chat" to sent), deps.usage)
    }

    @Test
    fun `send to chat without a chat copies the prompt and says so`() {
        deps.chat = null

        run(AiPromptAction.OPEN_CHAT)

        assertEquals(1, deps.copies.size)
        assertEquals(
            listOf("No AI chat is available. The CodeScene prompt was copied to the clipboard instead."),
            deps.notices,
        )
        assertEquals(listOf("ai-prompt-copied" to sent + ("reason" to "no-chat")), deps.usage)
    }

    @Test
    fun `send to chat set to clipboard only copies`() {
        deps.setting = SendToChat.CLIPBOARD

        run(AiPromptAction.OPEN_CHAT)

        assertEquals(emptyList<String>(), deps.opened)
        assertEquals(listOf("CodeScene prompt copied to the clipboard. Paste it into your AI assistant."), deps.notices)
        assertEquals(listOf("ai-prompt-copied" to sent + ("reason" to "setting")), deps.usage)
    }

    @Test
    fun `send to chat set to a specific chat opens that chat`() {
        deps.setting = SendToChat.COPILOT

        run(AiPromptAction.OPEN_CHAT)

        assertEquals(listOf(SendToChat.COPILOT), deps.chatSettings)
        assertEquals(listOf("ai-prompt-sent-to-chat" to sent), deps.usage)
    }

    @Test
    fun `copy prompt only copies`() {
        run(AiPromptAction.COPY)

        assertEquals(emptyList<String>(), deps.opened)
        assertEquals(emptyList<Pair<String, String>>(), deps.inserted)
        assertEquals(listOf("CodeScene prompt copied to the clipboard. Paste it into your AI assistant."), deps.notices)
        assertEquals(listOf("ai-prompt-copied" to sent + ("reason" to "requested")), deps.usage)
    }

    @Test
    fun `the instructions are looked up for the file of the prompt and added`() {
        run(AiPromptAction.COPY)

        assertEquals(listOf("/repo/src/orders.ts"), deps.instructionsFor)
        assertTrue(
            deps.copies[0].endsWith(
                "Repository instructions:\nFollow CONTRIBUTING.md.\n\nPersonal instructions:\nExplain each step.",
            ),
        )
    }

    @Test
    fun `missing and blank instructions add no section`() {
        deps.repo = null
        deps.personal = "   "

        run(AiPromptAction.COPY)

        assertFalse(deps.copies[0].contains("instructions:"))
        assertEquals(false, deps.usage[0].second["has-repo-instructions"])
        assertEquals(false, deps.usage[0].second["has-personal-instructions"])
    }

    @Test
    fun `long instructions are cut off with a warning naming the source`() {
        deps.repo = "/repo/.codescene/ai-prompt.md" to "r".repeat(MAX_INSTRUCTIONS_LENGTH + 10)
        deps.personal = "p".repeat(MAX_INSTRUCTIONS_LENGTH + 1)

        run(AiPromptAction.COPY)

        assertTrue(deps.copies[0].contains("\n" + "r".repeat(MAX_INSTRUCTIONS_LENGTH) + "\n"))
        assertFalse(deps.copies[0].contains("r".repeat(MAX_INSTRUCTIONS_LENGTH + 1)))
        assertTrue(deps.copies[0].endsWith("\n" + "p".repeat(MAX_INSTRUCTIONS_LENGTH)))
        assertEquals(
            listOf(
                "[ai-prompt] /repo/.codescene/ai-prompt.md is longer than 4000 characters and was cut off.",
                "[ai-prompt] AI Prompt: Personal Instructions is longer than 4000 characters and was cut off.",
            ),
            deps.warnings,
        )
    }

    @Test
    fun `an unresolvable goal gives no prompt and tells the user`() {
        handleAiPromptMessage(AiPromptAction.COPY, AiPromptPayload(AiPromptTarget.Goal(1, "x.ts")), deps)

        assertEquals(emptyList<String>(), deps.copies)
        assertEquals(listOf("CodeScene could not build an AI prompt for this item."), deps.notices)
        assertEquals(listOf("ai-prompt-failed" to mapOf("target" to "goal", "reason" to "goal-not-found")), deps.usage)
    }

    @Test
    fun `a score goal prompt uses the smells of the whole file with their guidance`() {
        deps.reviewResult = review
        deps.snapshot =
            RpcJson.mapper.readTree(
                """{"repo-root":"/repo","objectives":[{"kind":"goal","id":8,"metric-id":"code-health",
                   "threshold":{"operator":">="},"subject":{"type":"metric"},
                   "local":{"files":[{"path":"src/orders.ts","result":"violated","value":6.1,"comparison-value":9}]}}]}""",
            )
        val payload =
            AiPromptPayload(
                AiPromptTarget.Goal(8, "src/orders.ts"),
                smells = listOf(PayloadSmell("Ignored", "x")),
                smellGuidance = listOf(SmellGuidance("Complex Method", "Use EXTRACT FUNCTION.")),
            )

        handleAiPromptMessage(AiPromptAction.COPY, payload, deps)

        val prompt = deps.copies.single()
        assertEquals(listOf("/repo/src/orders.ts"), deps.reviewed)
        assertTrue(
            prompt.startsWith(
                "Help me reach a CodeScene Goal in #file:src/orders.ts: code-health must be >= 9 (currently 6.1).",
            ),
        )
        assertTrue(
            prompt.contains("- Complex Method (line 42): cc = 14\n  CodeScene guidance:\n    Use EXTRACT FUNCTION."),
        )
        assertFalse(prompt.contains("Ignored"))
        assertEquals("goal", deps.usage.single().second["target"])
    }

    @Test
    fun `a finding goal prompt names the issues and does not read the review`() {
        deps.snapshot =
            RpcJson.mapper.readTree(
                """{"repo-root":"/repo","objectives":[{"kind":"goal","id":7,
                   "subject":{"type":"recommendation","recommendation":{"scope":"function","target":"calculateTotals:42",
                   "text":"This hotspot changes every week.","evidence":{"code-health-issues":["Deep, Nested Complexity"]}}},
                   "local":{"files":[{"path":"src/orders.ts","result":"violated","line":42}]}}]}""",
            )
        val payload =
            AiPromptPayload(
                AiPromptTarget.Goal(7, "src/orders.ts"),
                smellGuidance = listOf(SmellGuidance("Deep, Nested Complexity", "Flatten the nesting.")),
            )

        handleAiPromptMessage(AiPromptAction.COPY, payload, deps)

        val prompt = deps.copies.single()
        assertEquals(emptyList<String>(), deps.reviewed)
        assertTrue(
            prompt.startsWith(
                "Help me fix the CodeScene Goal for #file:src/orders.ts, function `calculateTotals` (line 42).\n\n" +
                    "Why it matters: This hotspot changes every week.\n\n" +
                    "Code smells:\n- Deep, Nested Complexity (line 42)\n" +
                    "  CodeScene guidance:\n    Flatten the nesting.",
            ),
        )
        assertEquals(1, deps.usage.single().second["smell-count"])
    }

    @Test
    fun `a function target without a name reads like a file prompt but reports a function`() {
        deps.reviewResult = review

        handleAiPromptMessage(
            AiPromptAction.COPY,
            AiPromptPayload(AiPromptTarget.Function("/repo/src/orders.ts")),
            deps,
        )

        assertTrue(deps.copies.single().startsWith("Fix the CodeScene Code Health issues in #file:src/orders.ts.\n"))
        assertEquals("function", deps.usage.single().second["target"])
    }

    @Test
    fun `the send to chat setting falls back to auto`() {
        assertEquals(SendToChat.CLIPBOARD, SendToChat.fromValue("clipboard"))
        assertEquals(SendToChat.COPILOT, SendToChat.fromValue("copilot"))
        assertEquals(SendToChat.AI_ASSISTANT, SendToChat.fromValue("ai-assistant"))
        assertEquals(SendToChat.AUTO, SendToChat.fromValue("other"))
        assertEquals(SendToChat.AUTO, SendToChat.fromValue(null))
    }
}
