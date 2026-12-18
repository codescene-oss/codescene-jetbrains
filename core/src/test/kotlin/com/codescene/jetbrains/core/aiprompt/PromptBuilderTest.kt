package com.codescene.jetbrains.core.aiprompt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {
    private val instructions =
        """
        Instructions:
        - Keep the behaviour unchanged and refactor in small, safe steps.
        - Keep the function's public signature unless a change is required to fix the issue.
        - Prefer extracting well-named, cohesive functions over adding comments.
        - When done, the CodeScene Code Health of the file should improve. If the CodeScene CodeHealth MCP server is available, use its code_health_review tool to verify.
        - If the CodeScene CodeHealth MCP server is available, use its explain_code_health tool for more about a code smell.
        """.trimIndent()

    @Test
    fun `a function prompt matches the VS Code prompt exactly`() {
        val prompt =
            buildPrompt(
                PromptInput(
                    filePath = "src/orders.ts",
                    fn = PromptFunction("calculateTotals", 42, 118),
                    smells =
                        listOf(
                            PromptSmell("Complex Method", "cc = 14", 42, "Use EXTRACT FUNCTION."),
                            PromptSmell("Bumpy Road Ahead", "3 bumps", 50),
                        ),
                    repoInstructions = "Follow CONTRIBUTING.md.\n",
                    personalInstructions = "  Explain each step.",
                ),
            )

        val expected =
            "Fix the CodeScene Code Health issues in #file:src/orders.ts, " +
                "function `calculateTotals` (lines 42-118).\n" +
                "\n" +
                "Code smells:\n" +
                "- Complex Method (line 42): cc = 14\n" +
                "  CodeScene guidance:\n" +
                "    Use EXTRACT FUNCTION.\n" +
                "- Bumpy Road Ahead (line 50): 3 bumps\n" +
                "\n" +
                instructions + "\n" +
                "\n" +
                "Repository instructions:\n" +
                "Follow CONTRIBUTING.md.\n" +
                "\n" +
                "Personal instructions:\n" +
                "Explain each step."
        assertEquals(expected, prompt)
    }

    @Test
    fun `a file prompt without smells has only the headline and the instructions`() {
        val prompt = buildPrompt(PromptInput(filePath = "src/orders.ts", smells = emptyList(), repoInstructions = "  "))

        assertEquals("Fix the CodeScene Code Health issues in #file:src/orders.ts.\n\n$instructions", prompt)
    }

    @Test
    fun `a function with one known line shows that line`() {
        val sameLine = buildPrompt(PromptInput("a.kt", PromptFunction("f", 3, 3), emptyList()))
        val noEnd = buildPrompt(PromptInput("a.kt", PromptFunction("f", 3), emptyList()))
        val noLines = buildPrompt(PromptInput("a.kt", PromptFunction("f"), emptyList()))

        assertTrue(sameLine.startsWith("Fix the CodeScene Code Health issues in #file:a.kt, function `f` (line 3).\n"))
        assertTrue(noEnd.startsWith("Fix the CodeScene Code Health issues in #file:a.kt, function `f` (line 3).\n"))
        assertTrue(noLines.startsWith("Fix the CodeScene Code Health issues in #file:a.kt, function `f`.\n"))
    }

    @Test
    fun `a score goal prints whole numbers without a fraction`() {
        val prompt =
            buildPrompt(
                PromptInput("a.kt", smells = emptyList(), goal = PromptGoal.Score("code-health", ">=", 9.0, 6.1)),
            )

        assertTrue(
            prompt.startsWith(
                "Help me reach a CodeScene Goal in #file:a.kt: code-health must be >= 9 (currently 6.1).\n",
            ),
        )
    }

    @Test
    fun `a finding goal says why it matters`() {
        val prompt =
            buildPrompt(
                PromptInput(
                    "a.kt",
                    PromptFunction("f", 42),
                    listOf(PromptSmell("Deep, Nested Complexity", line = 42)),
                    PromptGoal.Finding("This hotspot changes every week."),
                ),
            )

        assertTrue(
            prompt.startsWith(
                "Help me fix the CodeScene Goal for #file:a.kt, function `f` (line 42).\n\n" +
                    "Why it matters: This hotspot changes every week.\n\n" +
                    "Code smells:\n- Deep, Nested Complexity (line 42)\n\nInstructions:",
            ),
        )
    }

    @Test
    fun `a finding goal without a reason has no why line`() {
        val prompt = buildPrompt(PromptInput("a.kt", smells = emptyList(), goal = PromptGoal.Finding(" ")))

        assertFalse(prompt.contains("Why it matters"))
    }

    @Test
    fun `smells are grouped by category with the guidance once after the group`() {
        val prompt =
            buildPrompt(
                PromptInput(
                    "a.kt",
                    smells =
                        listOf(
                            PromptSmell("Complex Method", "cc = 14", 1),
                            PromptSmell("Large Method", "90 lines", 2),
                            PromptSmell("Complex Method", "cc = 12", 3, "Line one\n\n  Line two\n   "),
                        ),
                ),
            )

        assertTrue(
            prompt.contains(
                "Code smells:\n" +
                    "- Complex Method (line 1): cc = 14\n" +
                    "- Complex Method (line 3): cc = 12\n" +
                    "  CodeScene guidance:\n" +
                    "    Line one\n" +
                    "\n" +
                    "      Line two\n" +
                    "\n" +
                    "- Large Method (line 2): 90 lines\n\nInstructions:",
            ),
        )
    }

    @Test
    fun `duplicate smells are listed once`() {
        val smells = listOf(PromptSmell("A", "d", 1), PromptSmell("A", "d", 1, "g"), PromptSmell("A", "d", 2))

        assertEquals(listOf(PromptSmell("A", "d", 1), PromptSmell("A", "d", 2)), dedupeSmells(smells))
    }

    @Test
    fun `guidance is matched by normalized category and keeps guidance already set`() {
        val smells =
            listOf(
                PromptSmell("Deep, Nested Complexity"),
                PromptSmell("Complex Method", guidance = "own"),
                PromptSmell("Other"),
            )

        val result =
            withGuidance(
                smells,
                listOf(
                    SmellGuidance("deep nested complexity", "Flatten."),
                    SmellGuidance("Complex Method", "Extract."),
                ),
            )

        assertEquals(listOf("Flatten.", "own", null), result.map { it.guidance })
    }

    @Test
    fun `no guidance list leaves the smells unchanged`() {
        val smells = listOf(PromptSmell("A"))

        assertEquals(smells, withGuidance(smells, null))
        assertEquals(smells, withGuidance(smells, emptyList()))
    }
}
