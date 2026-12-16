package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.telemetry.TelemetryContext
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TelemetryContextSyncTest {
    private val warnings = CopyOnWriteArrayList<String>()
    private val logger =
        object : ILogger {
            override fun info(
                message: String,
                service: String?,
            ) {}

            override fun warn(
                message: String,
                service: String?,
            ) {
                warnings.add(message)
            }

            override fun debug(
                message: String,
                service: String?,
            ) {}

            override fun error(
                message: String,
                service: String?,
            ) {}
        }

    @Volatile
    private var context = context(telemetryEnabled = true)
    private val sent = CopyOnWriteArrayList<Pair<String, JsonNode>>()
    private var reply: () -> CompletableFuture<JsonNode> = { accepted(true) }
    private var running = true
    private val sync = TelemetryContextSync({ context }, logger, timeoutMs = 50)

    private val transport = CsIdeTransport { method, params -> record(method, params) }
    private val live = CsIdeLiveTransport { method, params -> if (running) record(method, params) else null }

    private fun record(
        method: String,
        params: JsonNode,
    ): CompletableFuture<JsonNode> {
        sent.add(method to params)
        return reply()
    }

    private fun context(telemetryEnabled: Boolean) =
        TelemetryContext("jetbrains", "2024.3", "0.7.0", "intellij_idea", "session-1", false, telemetryEnabled)

    private fun accepted(value: Boolean): CompletableFuture<JsonNode> =
        CompletableFuture.completedFuture(RpcJson.objectNode().put("accepted", value))

    @Test
    fun `start sends the current context to cs-ide`() {
        sync.onStart(transport)

        assertEquals(listOf(TelemetryContextSync.METHOD), sent.map { it.first })
        assertTrue(
            sent
                .single()
                .second
                .get("telemetry-enabled")
                .asBoolean(),
        )
        assertEquals(
            "session-1",
            sent
                .single()
                .second
                .get("session-id")
                .asText(),
        )
    }

    @Test
    fun `every start sends the context again, even when it is unchanged`() {
        sync.onStart(transport)
        sync.onStart(transport)

        assertEquals(2, sent.size)
    }

    @Test
    fun `an update with the context cs-ide already has sends nothing`() {
        sync.onStart(transport)
        sync.update(live)

        assertEquals(1, sent.size)
    }

    @Test
    fun `an update after consent changes sends the new context`() {
        sync.onStart(transport)
        context = context(telemetryEnabled = false)

        sync.update(live)
        sync.update(live)

        assertEquals(listOf(true, false), sent.map { it.second.get("telemetry-enabled").asBoolean() })
    }

    @Test
    fun `an update while cs-ide is not running does nothing and the next start sends the context`() {
        running = false
        context = context(telemetryEnabled = false)

        sync.update(live)
        sync.onStart(transport)

        assertEquals(listOf(false), sent.map { it.second.get("telemetry-enabled").asBoolean() })
    }

    @Test
    fun `a rejected context is logged and the next update retries`() {
        reply = { accepted(false) }
        sync.onStart(transport)
        reply = { accepted(true) }
        sync.update(live)
        sync.update(live)

        assertEquals(2, sent.size)
        assertTrue(warnings.single().contains("did not accept"))
    }

    @Test
    fun `a failed request is logged without throwing and the next update retries`() {
        reply = { CompletableFuture.failedFuture(JsonRpcException(-32601, "Method not found")) }
        sync.onStart(transport)
        reply = { accepted(true) }
        sync.update(live)

        assertEquals(2, sent.size)
        assertTrue(warnings.single().contains("Method not found"))
    }

    @Test
    fun `a request without an answer times out, is cancelled and logged`() {
        val pending = CompletableFuture<JsonNode>()
        reply = { pending }

        sync.onStart(transport)

        assertTrue(pending.isCancelled)
        assertTrue(warnings.single().contains("no answer within 50ms"))
    }

    @Test
    fun `a context that cannot be built is logged and nothing is sent`() {
        val failing = TelemetryContextSync({ error("disposed") }, logger)

        failing.onStart(transport)
        failing.update(live)

        assertEquals(emptyList<Pair<String, JsonNode>>(), sent.toList())
        assertEquals(2, warnings.count { it.contains("disposed") })
    }

    @Test
    fun `an interrupted wait keeps the interrupt flag`() {
        reply = { CompletableFuture() }
        Thread.currentThread().interrupt()

        sync.onStart(transport)

        assertTrue(Thread.interrupted())
        assertEquals(1, warnings.size)
    }
}
