package com.codescene.jetbrains.core.aiprompt

import com.codescene.data.review.CodeSmell
import com.codescene.data.review.Function
import com.codescene.data.review.Range
import com.codescene.data.review.Review
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.models.shared.Fn
import com.codescene.jetbrains.core.models.shared.RangeCamelCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PromptInputsTest {
    private fun range(
        start: Int,
        end: Int = start + 10,
    ) = Range(start, 1, end, 1)

    private val review =
        Review(
            6.1,
            listOf(CodeSmell("Low Cohesion", range(1), "4 groups")),
            listOf(
                Function(
                    "calculateTotals",
                    range(42, 118),
                    listOf(
                        CodeSmell("Complex Method", range(42), "cc = 14"),
                        CodeSmell("Bumpy Road Ahead", range(50), "3 bumps"),
                    ),
                ),
                Function("parseOrder", range(130), listOf(CodeSmell("Large Method", range(130), "120 lines"))),
            ),
            "",
            null,
        )

    private val calculateTotals = PromptFunction("calculateTotals", 42, 118)

    @Test
    fun `the smells of a function are those of the function with that name and start line`() {
        val smells = smellsOfReview(review, calculateTotals)

        assertEquals(
            listOf(PromptSmell("Complex Method", "cc = 14", 42), PromptSmell("Bumpy Road Ahead", "3 bumps", 50)),
            smells,
        )
    }

    @Test
    fun `a function with another start line has no smells`() {
        assertEquals(emptyList<PromptSmell>(), smellsOfReview(review, PromptFunction("calculateTotals", 41)))
    }

    @Test
    fun `the smells of a file are the function smells followed by the file smells`() {
        assertEquals(
            listOf("Complex Method", "Bumpy Road Ahead", "Large Method", "Low Cohesion"),
            smellsOfReview(review, null).map { it.category },
        )
    }

    @Test
    fun `no review has no smells`() {
        assertEquals(emptyList<PromptSmell>(), smellsOfReview(null, null))
    }

    @Test
    fun `given smells with details are used as they are`() {
        val given = listOf(PayloadSmell("Complex Method", "cc = 99", 1, "g"))

        assertEquals(
            listOf(PromptSmell("Complex Method", "cc = 99", 1, "g")),
            smellsFor(given, review, calculateTotals),
        )
    }

    @Test
    fun `given smells without details are filled in from the review with their guidance`() {
        val given = listOf(PayloadSmell("Complex Method", guidance = "Use EXTRACT FUNCTION."))

        assertEquals(
            listOf(PromptSmell("Complex Method", "cc = 14", 42, "Use EXTRACT FUNCTION.")),
            smellsFor(given, review, calculateTotals),
        )
    }

    @Test
    fun `given categories the review does not have take all smells of the review`() {
        val given = listOf(PayloadSmell("Unknown"))

        assertEquals(
            listOf("Complex Method", "Bumpy Road Ahead"),
            smellsFor(given, review, calculateTotals).map {
                it.category
            },
        )
    }

    @Test
    fun `no given smells take all smells of the review`() {
        assertEquals(4, smellsFor(emptyList(), review, null).size)
    }

    @Test
    fun `an empty review keeps the given smells`() {
        val given = listOf(PayloadSmell("Complex Method"))

        assertEquals(listOf(PromptSmell("Complex Method")), smellsFor(given, null, null))
    }

    @Test
    fun `the function comes from fn and falls back to fnToRefactor`() {
        val fn = AiPromptTarget.Function("a.kt", fn = Fn("f", RangeCamelCase(9, 1, 3, 1)))
        val fallback =
            AiPromptTarget.Function(
                "a.kt",
                fnToRefactor = FnToRefactor("g", FnToRefactorRange(startLine = 4, endLine = 8)),
            )
        val both =
            AiPromptTarget.Function(
                "a.kt",
                fn = Fn("f"),
                fnToRefactor = FnToRefactor("g", FnToRefactorRange(4, 8)),
            )

        assertEquals(PromptFunction("f", 3, 9), promptFunction(fn))
        assertEquals(PromptFunction("g", 4, 8), promptFunction(fallback))
        assertEquals(PromptFunction("f", 4, 8), promptFunction(both))
    }

    @Test
    fun `a function without a name gives no function`() {
        assertNull(promptFunction(AiPromptTarget.Function("a.kt", fn = Fn(range = RangeCamelCase(9, 1, 3, 1)))))
    }

    private fun snapshot(vararg objectives: String) =
        RpcJson.mapper.readTree("""{"repo-root":"/repo","objectives":[${objectives.joinToString(",")}]}""")

    private fun scoreGoal(file: String) =
        """{"kind":"goal","id":8,"metric-id":"code-health","threshold":{"operator":">="},
           "subject":{"type":"metric"},"local":{"files":[$file]}}"""

    private fun findingGoal(
        file: String,
        recommendation: String,
    ) = """{"kind":"goal","id":7,"subject":{"type":"recommendation","recommendation":$recommendation},
           "local":{"files":[$file]}}"""

    private val recommendation =
        """{"scope":"function","target":"calculateTotals:42","text":"This hotspot changes every week.",
           "evidence":{"code-health-issues":["Deep, Nested Complexity"]}}"""

    @Test
    fun `a score goal resolves to its target and baseline`() {
        val resolved =
            resolveGoal(
                snapshot(scoreGoal("""{"path":"src/a.kt","result":"violated","value":6.1,"comparison-value":9}""")),
                8,
                "src/a.kt",
            )

        assertEquals(GoalResolution.Score("/repo", "src/a.kt", null, "code-health", ">=", 9.0, 6.1), resolved)
    }

    @Test
    fun `a finding goal resolves to the function, issues and line`() {
        val resolved =
            resolveGoal(
                snapshot(findingGoal("""{"path":"src/a.kt","result":"violated","line":42}""", recommendation)),
                7,
                "src/a.kt",
            )

        assertEquals(
            GoalResolution.Finding(
                "/repo",
                "src/a.kt",
                "This hotspot changes every week.",
                "calculateTotals",
                listOf("Deep, Nested Complexity"),
                42,
            ),
            resolved,
        )
    }

    @Test
    fun `a file scoped finding has no function`() {
        val fileScoped = recommendation.replace("\"function\"", "\"file\"")
        val resolved =
            resolveGoal(
                snapshot(findingGoal("""{"path":"a.kt","result":"violated","line":1}""", fileScoped)),
                7,
                "a.kt",
            )

        assertNull((resolved as GoalResolution.Finding).function)
    }

    @Test
    fun `goals that cannot be resolved give the reason`() {
        val violated = """{"path":"a.kt","result":"violated","line":1}"""
        val cases =
            listOf(
                Triple(null, 8L, "goal-not-found"),
                Triple(snapshot(), 8L, "goal-not-found"),
                Triple(snapshot("""{"kind":"policy","id":8}"""), 8L, "goal-not-found"),
                Triple(snapshot(scoreGoal("""{"path":"b.kt","result":"violated"}""")), 8L, "file-not-in-goal"),
                Triple(
                    snapshot(scoreGoal("""{"path":"a.kt","result":"passed","value":1,"comparison-value":2}""")),
                    8L,
                    "not-violated",
                ),
                Triple(snapshot(scoreGoal("""{"path":"a.kt","result":"violated","value":1}""")), 8L, "no-scores"),
                Triple(
                    snapshot(findingGoal("""{"path":"a.kt","result":"violated"}""", recommendation)),
                    7L,
                    "no-finding",
                ),
                Triple(
                    snapshot(findingGoal(violated, recommendation.replace("\"Deep, Nested Complexity\"", ""))),
                    7L,
                    "no-finding",
                ),
            )

        cases.forEach { (snapshot, goalId, reason) ->
            assertEquals(reason, GoalResolution.Failed(reason), resolveGoal(snapshot, goalId, "a.kt"))
        }
    }
}
