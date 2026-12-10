package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.TestLogger
import com.codescene.jetbrains.core.telemetry.TelemetryContext
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CsIdeServerStartHookTest {
    private val factory = FakeCsIdeProcessFactory { peer -> sendStart(peer) }
    private val server =
        CsIdeServer(
            processFactory = factory,
            logger = TestLogger,
            startupTimeoutMs = 5_000,
            shutdownGraceMs = 50,
        )
    private val context =
        TelemetryContext("jetbrains", "2024.3", "0.7.0", "intellij_idea", "session-1", false, true)

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `the telemetry context is sent and answered before the first call after a start`() {
        server.addStartHook(TelemetryContextSync({ context }, TestLogger)::onStart)

        val first = CompletableFuture.supplyAsync { server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode()) }
        val peer = factory.currentPeerWhenStarted()
        val contextRequest = peer.readClientMessage()!!
        assertEquals(TelemetryContextSync.METHOD, contextRequest.path("method").asText())
        answer(peer, contextRequest, accepted = true)

        assertEquals("cs-ide/reviewFiles", peer.readClientMessage()!!.path("method").asText())
        assertEquals(1L, first.get(5, TimeUnit.SECONDS))
    }

    @Test
    fun `every start runs the start hooks again`() {
        val runs = AtomicInteger(0)
        server.addStartHook { runs.incrementAndGet() }

        startAndDrain()
        server.restart()
        startAndDrain()

        assertEquals(2, runs.get())
    }

    @Test
    fun `a throwing start hook does not fail the start or the other hooks`() {
        val runs = AtomicInteger(0)
        server.addStartHook { error("hook failed") }
        server.addStartHook { runs.incrementAndGet() }

        assertEquals(1L, startAndDrain())
        assertEquals(1, runs.get())
    }

    @Test
    fun `a closed start hook registration is not run`() {
        val runs = AtomicInteger(0)
        server.addStartHook { runs.incrementAndGet() }.close()

        startAndDrain()

        assertEquals(0, runs.get())
    }

    @Test
    fun `requestIfRunning sends nothing while cs-ide is not running`() {
        assertNull(server.requestIfRunning("cs-ide/telemetry-context", RpcJson.objectNode()))
        assertEquals(0, factory.starts.get())

        startAndDrain()
        server.close()

        assertNull(server.requestIfRunning("cs-ide/telemetry-context", RpcJson.objectNode()))
    }

    @Test
    fun `requestIfRunning uses the live connection`() {
        startAndDrain()

        val future = server.requestIfRunning("cs-ide/telemetry-context", RpcJson.objectNode())
        val peer = factory.currentPeer()
        answer(peer, peer.readClientMessage()!!, accepted = true)

        assertNotNull(future)
        assertEquals(true, future!!.get(5, TimeUnit.SECONDS).path("accepted").asBoolean())
    }

    private fun startAndDrain(): Long {
        val session = server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode())
        factory.currentPeer().readClientMessage()
        return session
    }

    private fun FakeCsIdeProcessFactory.currentPeerWhenStarted(): FakeCsIdePeer {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (starts.get() == 0 && System.nanoTime() < deadline) Thread.sleep(5)
        return currentPeer()
    }

    private fun answer(
        peer: FakeCsIdePeer,
        request: JsonNode,
        accepted: Boolean,
    ) {
        peer.writeToClient(
            mapOf("jsonrpc" to "2.0", "id" to request.path("id").asLong(), "result" to mapOf("accepted" to accepted)),
        )
    }

    private fun sendStart(peer: FakeCsIdePeer) {
        Thread({
            peer.writeToClient(
                mapOf(
                    "jsonrpc" to "2.0",
                    "method" to "cs-ide/start",
                    "params" to mapOf("sha" to "abc-sha", "version" to "1.2.3"),
                ),
            )
        }, "fake-start").apply {
            isDaemon = true
            start()
        }
    }
}
