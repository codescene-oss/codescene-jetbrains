package com.codescene.jetbrains.core.contract

import com.codescene.data.delta.Delta
import com.codescene.data.review.Review
import com.codescene.jetbrains.core.delta.DeltaCacheItem
import com.codescene.jetbrains.core.mapper.CodeHealthMonitorMapper
import com.codescene.jetbrains.core.mapper.MonitorAnalysis
import com.codescene.jetbrains.core.models.shared.Fn
import com.codescene.jetbrains.core.models.shared.Range
import com.codescene.jetbrains.core.models.view.DeltaForFile
import com.codescene.jetbrains.core.util.resolveCodeHealthDescription
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Entity-form fixtures replayed through the protocol's Jackson classes and JetBrains' own kotlinx models and
 * mappers (D10). Results are re-serialized to entity form, validated and compared on declared fields.
 */
class ContractInboundTest {
    private val bundle = ContractBundle.default
    private val jackson = ContractBundle.mapper

    // Entity form omits absent values, so a null in a kotlinx model is re-serialized as an absent key.
    private val entityJson =
        Json {
            encodeDefaults = true
            explicitNulls = false
        }

    private val decoder = Json { ignoreUnknownKeys = true }

    private val monitorMapper = CodeHealthMonitorMapper()

    private fun variants(entity: String): List<String> = bundle.fixtureKind(entity).variants

    private fun fixture(
        entity: String,
        variant: String,
    ): ObjectNode = bundle.fixture(entity, variant) as ObjectNode

    private fun json(text: String): JsonNode = jackson.readTree(text)

    private fun review(fixture: JsonNode): Review = jackson.treeToValue(fixture, Review::class.java)

    private fun delta(fixture: JsonNode): Delta = jackson.treeToValue(fixture, Delta::class.java)

    private fun <T> entityForm(
        serializer: KSerializer<T>,
        value: T,
    ): JsonNode = json(entityJson.encodeToString(serializer, value))

    private fun mappedDelta(delta: Delta): DeltaForFile =
        monitorMapper
            .toCwfData(
                deltaResults = listOf("file.js" to DeltaCacheItem("head", "current", delta)),
                monitorAnalysis = MonitorAnalysis(emptyList(), "idle", null, 0),
                featureFlags = emptyList(),
                devmode = false,
            ).data!!
            .fileDeltaData
            .single()
            .delta

    @Test
    fun `review fixtures keep their fields through the protocol class`() {
        assertEquals(setOf("minimal", "full"), variants("review").toSet())
        variants("review").forEach { variant ->
            val fixture = fixture("review", variant)

            val actual = jackson.valueToTree<JsonNode>(review(fixture))

            bundle.assertValidEntity("review", actual)
            ContractBundle.assertKebabKeys(actual)
            ContractBundle.assertDeclaredFieldsMatch(fixture, actual)
        }
    }

    @Test
    fun `an absent review score stays absent through the protocol class`() {
        val minimal = review(fixture("review", "minimal"))
        val full = review(fixture("review", "full"))

        assertFalse(minimal.score.isPresent)
        assertEquals(8.5, full.score.get(), 0.0)
        assertFalse(jackson.valueToTree<JsonNode>(minimal).has("score"))
        assertFalse(jackson.valueToTree<JsonNode>(minimal).has("code-health-rules-error"))
    }

    @Test
    fun `delta fixtures keep their fields through the protocol class`() {
        assertEquals(setOf("minimal", "full"), variants("delta").toSet())
        variants("delta").forEach { variant ->
            val fixture = fixture("delta", variant)

            val actual = jackson.valueToTree<JsonNode>(delta(fixture))

            bundle.assertValidEntity("delta", actual)
            ContractBundle.assertKebabKeys(actual)
            ContractBundle.assertDeclaredFieldsMatch(fixture, actual)
        }
    }

    @Test
    fun `delta fixtures keep their fields through CodeHealthMonitorMapper`() {
        variants("delta").forEach { variant ->
            val fixture = fixture("delta", variant)

            val actual = entityForm(DeltaForFile.serializer(), mappedDelta(delta(fixture)))

            bundle.assertValidEntity("delta", actual)
            ContractBundle.assertKebabKeys(actual)
            ContractBundle.assertDeclaredFieldsMatch(fixture, actual)
        }
    }

    @Test
    fun `a delta without old-score maps to an absent old score`() {
        val minimal = delta(fixture("delta", "minimal"))
        assertFalse(minimal.oldScore.isPresent)
        assertFalse(minimal.newScore.isPresent)

        val mapped = mappedDelta(minimal)

        assertNull(mapped.oldScore)
        assertNull(mapped.newScore)
        assertEquals(-1.5, mapped.scoreChange, 0.0)
        val entity = entityForm(DeltaForFile.serializer(), mapped)
        assertFalse(entity.has("old-score"))
        assertFalse(entity.has("new-score"))
    }

    @Test
    fun `a file level finding without line and a function without range stay absent through the mapper`() {
        val mapped = mappedDelta(delta(fixture("delta", "minimal")))

        assertNull(mapped.fileLevelFindings.single().line)
        assertNull(
            mapped.functionLevelFindings
                .single()
                .function.range,
        )
        assertNull(
            mapped.functionLevelFindings
                .single()
                .changeDetails
                .single()
                .line,
        )
    }

    @Test
    fun `the code health label follows the delta and falls back to the review`() {
        val reviewFull = review(fixture("review", "full"))
        val reviewMinimal = review(fixture("review", "minimal"))
        val deltaMinimal = delta(fixture("delta", "minimal"))
        val deltaFull = delta(fixture("delta", "full"))
        val noApplicationCode = "No application code detected for scoring"

        assertEquals(noApplicationCode, resolveCodeHealthDescription(deltaMinimal, reviewFull))
        assertEquals("9.5 → 8", resolveCodeHealthDescription(deltaFull, reviewFull))
        assertEquals("8.5/10", resolveCodeHealthDescription(null, reviewFull))
        assertEquals(noApplicationCode, resolveCodeHealthDescription(null, reviewMinimal))
        assertNull(resolveCodeHealthDescription(null, null))
    }

    @Test
    fun `a delta with only new-score shows the current score out of ten`() {
        val withoutOldScore = fixture("delta", "full").also { it.remove("old-score") }
        val delta = delta(withoutOldScore)
        assertFalse(delta.oldScore.isPresent)

        val description = resolveCodeHealthDescription(delta, review(fixture("review", "full")))

        assertEquals("8/10", description)
        assertNull(mappedDelta(delta).oldScore)
    }

    @Test
    fun `a delta with only old-score is a change to n_a`() {
        val withoutNewScore = fixture("delta", "full").also { it.remove("new-score") }
        val delta = delta(withoutNewScore)

        val description = resolveCodeHealthDescription(delta, review(fixture("review", "full")))

        assertEquals("9.5 → n/a", description)
        assertNull(mappedDelta(delta).newScore)
    }

    @Test
    fun `kotlinx Range keeps every declared field of the fixture ranges`() {
        val ranges =
            listOf(
                fixture("delta", "full").at("/function-level-findings/0/function/range"),
                fixture("review", "full").at("/function-level-code-smells/0/range"),
                fixture("review", "full").at("/file-level-code-smells/0/highlight-range"),
            )

        ranges.forEach { fixtureRange ->
            val decoded = decoder.decodeFromString(Range.serializer(), fixtureRange.toString())

            val actual = entityForm(Range.serializer(), decoded)

            ContractBundle.assertDeclaredFieldsMatch(fixtureRange, actual)
            assertEquals(fixtureRange.get("start-line").asInt(), decoded.startLine)
            assertEquals(fixtureRange.get("end-column").asInt(), decoded.endColumn)
        }
    }

    @Test
    fun `kotlinx Fn keeps the function of the wire fixtures and tolerates absent optional fields`() {
        listOf("minimal", "full").forEach { variant ->
            val function =
                bundle
                    .wireFixture(
                        "delta-review-notification",
                        variant,
                    ).at("/result/functionLevelFindings/0/function")

            val decoded = decoder.decodeFromString(Fn.serializer(), function.toString())

            ContractBundle.assertDeclaredFieldsMatch(function, entityForm(Fn.serializer(), decoded))
        }
        val minimal = decoder.decodeFromString(Fn.serializer(), """{"name":"fakeFunction"}""")
        assertEquals("fakeFunction", minimal.name)
        assertNull(minimal.range)
        assertEquals(Fn(), decoder.decodeFromString(Fn.serializer(), "{}"))
        assertTrue(entityForm(Fn.serializer(), Fn()).isEmpty)
    }
}
