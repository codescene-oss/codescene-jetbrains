package com.codescene.jetbrains.core.contract

import com.codescene.jetbrains.core.cli.CsIdeTransport
import com.codescene.jetbrains.core.objectives.ObjectivesClient
import com.codescene.jetbrains.core.objectives.WorkSessionStartResult
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractObjectivesOutboundTest {
    private val bundle = ContractBundle.default
    private val jackson = ContractBundle.mapper
    private var capturedMethod: String? = null
    private var capturedParams: JsonNode? = null
    private var answer: JsonNode = jackson.createObjectNode()

    private val client =
        ObjectivesClient(
            CsIdeTransport { method, params ->
                capturedMethod = method
                capturedParams = params
                CompletableFuture.completedFuture(answer)
            },
        )

    @Test
    fun `snapshot sends repo-path only and validates`() {
        client.snapshot("/work/fake-repo")

        assertEquals("cs-ide/objectives", capturedMethod)
        ContractBundle.assertKebabKeys(capturedParams!!)
        bundle.assertValid("objectives.json", "ObjectivesParams", capturedParams!!)
        assertEquals(jackson.readTree("""{"repo-path":"/work/fake-repo"}"""), capturedParams)
    }

    @Test
    fun `snapshot answers the server result`() {
        answer = bundle.fixture("objectives-snapshot", "full")

        assertEquals(answer, client.snapshot("/work/fake-repo").get())
    }

    @Test
    fun `startWorkSession sends repo-path and goal-id and validates`() {
        answer = bundle.fixture("goal-work-session-start-result", "minimal")

        client.startWorkSession("/work/fake-repo", 2)

        assertEquals("cs-ide/goalWorkSessionStart", capturedMethod)
        ContractBundle.assertKebabKeys(capturedParams!!)
        bundle.assertValid("objectives.json", "GoalWorkSessionStartParams", capturedParams!!)
        assertTrue(capturedParams!!.get("goal-id").isIntegralNumber)
        assertEquals(2L, capturedParams!!.get("goal-id").asLong())
        assertEquals("/work/fake-repo", capturedParams!!.get("repo-path").asText())
    }

    @Test
    fun `each result fixture maps to its enum`() {
        bundle.fixtureKind("goal-work-session-start-result").variants.forEach { variant ->
            answer = bundle.fixture("goal-work-session-start-result", variant)

            val result = client.startWorkSession("/work/fake-repo", 2).get()

            assertEquals(variant, answer.get("result").asText(), result.wire)
        }
    }

    @Test
    fun `every result the schema declares has an enum entry`() {
        val declared =
            bundle
                .schemaFile("objectives.json")
                .at("/definitions/GoalWorkSessionStartResult/properties/result/enum")
                .map { it.asText() }
                .toSet()

        assertEquals(declared, WorkSessionStartResult.entries.map { it.wire }.toSet())
    }

    @Test
    fun `unknown result maps to unavailable`() {
        answer = jackson.readTree("""{"result":"something-new"}""")

        assertEquals(WorkSessionStartResult.UNAVAILABLE, client.startWorkSession("/work/fake-repo", 2).get())
    }

    @Test
    fun `missing result maps to unavailable`() {
        answer = jackson.createObjectNode()

        assertEquals(WorkSessionStartResult.UNAVAILABLE, client.startWorkSession("/work/fake-repo", 2).get())
    }
}
