package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.TestLogger
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorTelemetrySenderTest {
    private val sent = CopyOnWriteArrayList<Pair<String, JsonNode>>()
    private var allowed = true
    private var transport =
        CsIdeLiveTransport { method, params ->
            sent.add(method to params)
            CompletableFuture.completedFuture(RpcJson.objectNode().put("accepted", true))
        }
    private var paths = listOf("/repo")
    private val sender = ErrorTelemetrySender(TestLogger, { allowed }, { transport }, { paths })

    @Test
    fun `an allowed error is sent to cs-ide with the open repository paths`() {
        sender.report(IllegalStateException("boom"), "context")

        val (method, params) = sent.single()
        assertEquals("cs-ide/telemetry-error", method)
        assertEquals("java.lang.IllegalStateException", params.get("name").asText())
        assertEquals("boom", params.get("message").asText())
        assertEquals("context", params.get("context").asText())
        assertEquals(listOf("/repo"), params.get("repository-paths").map { it.asText() })
    }

    @Test
    fun `nothing is sent without telemetry consent`() {
        allowed = false

        sender.report(IllegalStateException("boom"))

        assertTrue(sent.isEmpty())
    }

    @Test
    fun `the error is dropped when cs-ide is not running`() {
        transport = CsIdeLiveTransport { _, _ -> null }

        sender.report(IllegalStateException("boom"))
    }

    @Test
    fun `a failing transport or reply never reaches the caller`() {
        transport = CsIdeLiveTransport { _, _ -> throw IllegalStateException("closed") }
        sender.report(IllegalStateException("boom"))

        transport = CsIdeLiveTransport { _, _ -> CompletableFuture.failedFuture(IllegalStateException("rpc")) }
        sender.report(IllegalStateException("boom"))

        paths = emptyList()
        allowed = true
        val failingPaths = ErrorTelemetrySender(TestLogger, { true }, { transport }, { error("no projects") })
        failingPaths.report(IllegalStateException("boom"))
    }

    @Test
    fun `an error raised while reporting is not reported again`() {
        lateinit var reentrant: ErrorTelemetrySender
        val calls = CopyOnWriteArrayList<JsonNode>()
        reentrant =
            ErrorTelemetrySender(TestLogger, { true }, {
                CsIdeLiveTransport { _, params ->
                    calls.add(params)
                    reentrant.report(IllegalStateException("while reporting"))
                    null
                }
            }, { emptyList() })

        reentrant.report(IllegalStateException("first"))

        assertEquals(listOf("first"), calls.map { it.get("message").asText() })
    }
}
