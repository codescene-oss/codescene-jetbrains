package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.TestLogger
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CsIdeServerRestartTest {
    private val factory = FakeCsIdeProcessFactory { peer -> sendStart(peer) }
    private val clock = AtomicLong(0)
    private val backoff = CsIdeBackoff(initialMs = 100, maxMs = 10_000)
    private val server =
        CsIdeServer(
            processFactory = factory,
            logger = TestLogger,
            startupTimeoutMs = 5_000,
            shutdownGraceMs = 50,
            backoff = backoff,
            clock = { clock.get() },
        )

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `restart destroys the live child and fires session-lost listeners once and leaves cooldown at 0`() {
        val lostSessions = CopyOnWriteArrayList<String>()
        server.addSessionListener { lostSessions.add("lost") }

        server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode())
        factory.currentPeer().readClientMessage()
        val firstProcess = factory.currentProcess()

        assertTrue(server.restart())

        awaitCondition { !firstProcess.isAlive() }
        assertEquals(listOf("lost"), lostSessions.toList())
        assertEquals(0, server.cooldownRemainingMs())
        assertEquals(0, server.liveSession())
    }

    @Test
    fun `the next request after restart spawns session 2 and fires the start listener with 2`() {
        val startSessions = CopyOnWriteArrayList<Long>()
        server.addSessionStartListener { id -> startSessions.add(id) }

        server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode())
        factory.currentPeer().readClientMessage()

        server.restart()
        awaitCondition { factory.currentProcess().let { !it.isAlive() } }

        assertEquals(2, server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode()))
        factory.currentPeer().readClientMessage()

        assertEquals(listOf(1L, 2L), startSessions.toList())
        assertEquals(2, factory.starts.get())
    }

    @Test
    fun `restart with nothing running returns false and spawns nothing`() {
        assertFalse(server.restart())
        assertEquals(0, factory.starts.get())
    }

    @Test
    fun `restart after close returns false`() {
        server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode())
        factory.currentPeer().readClientMessage()

        server.close()
        assertFalse(server.restart())
    }

    @Test
    fun `restart while a request is pending fails that request and the following request succeeds`() {
        server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode())
        factory.currentPeer().readClientMessage()

        val pendingRequest =
            server.request(
                "cs-ide/reviewFiles",
                RpcJson.objectNode().put("repo-root", "/repo"),
            )

        Thread.sleep(10)
        server.restart()

        val error = runCatching { pendingRequest.get(100, TimeUnit.MILLISECONDS) }.exceptionOrNull()
        assertTrue(error != null && CsIdeErrors.unwrap(error) is CsIdeUnavailableException)

        awaitCondition { factory.starts.get() == 1 }

        val followingRequest =
            server.request(
                "cs-ide/reviewFiles",
                RpcJson.objectNode().put("repo-root", "/repo"),
            )

        awaitCondition { factory.starts.get() == 2 }

        val newPeer = factory.currentPeer()
        newPeer.readClientMessage()
        newPeer.writeToClient(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to 1,
                "result" to mapOf("files" to emptyList<String>()),
            ),
        )

        val result = runCatching { followingRequest.get(1000, TimeUnit.MILLISECONDS) }.getOrNull()
        assertTrue(result != null)
    }

    @Test
    fun `ensureSession starts a child without writing any frame and returns the session id`() {
        val sessionId = server.ensureSession()

        assertEquals(1, sessionId)
        assertEquals(1, factory.starts.get())
        server.notifyInSession("cs-ide/probe", RpcJson.objectNode())
        assertEquals(
            "cs-ide/probe",
            factory
                .currentPeer()
                .readClientMessage()
                ?.get("method")
                ?.asText(),
        )
    }

    @Test
    fun `ensureSession returns the same id on a second call`() {
        val firstSessionId = server.ensureSession()
        val secondSessionId = server.ensureSession()

        assertEquals(1, firstSessionId)
        assertEquals(1, secondSessionId)
        assertEquals(1, factory.starts.get())
    }

    @Test
    fun `ensureSession throws during cooldown`() {
        backoff.recordFailure(clock.get())

        val error = runCatching { server.ensureSession() }.exceptionOrNull()

        assertTrue(error is CsIdeUnavailableException)
        assertEquals(0, factory.starts.get())
    }

    @Test
    fun `restart interacts correctly with an in-progress ensureStarted`() {
        server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode())
        factory.currentPeer().readClientMessage()
        val firstProcess = factory.currentProcess()

        val ensureThread =
            Thread({
                clock.set(101)
                runCatching { server.ensureSession() }
            }, "session-1")

        server.restart()
        awaitCondition { !firstProcess.isAlive() }

        ensureThread.start()
        ensureThread.join(1000)

        awaitCondition { server.liveSession() == 2L }
        assertEquals(2, server.liveSession())
    }

    @Test
    fun `restart does not record a backoff failure`() {
        server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode())
        factory.currentPeer().readClientMessage()

        server.restart()

        assertEquals(0, server.cooldownRemainingMs())
    }

    @Test
    fun `detached process exit does not record a backoff failure`() {
        server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode())
        factory.currentPeer().readClientMessage()
        val firstProcess = factory.currentProcess()

        server.restart()

        clock.set(1)
        firstProcess.completeExit(0)
        Thread.sleep(50)

        assertEquals(0, server.cooldownRemainingMs())
    }

    @Test
    fun `detached transport closed does not record a backoff failure`() {
        server.notifyInSession("cs-ide/reviewFiles", RpcJson.objectNode())
        factory.currentPeer().readClientMessage()
        val firstPeer = factory.currentPeer()

        server.restart()

        clock.set(1)
        firstPeer.closeClientInput()
        Thread.sleep(50)

        assertEquals(0, server.cooldownRemainingMs())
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

    private fun awaitCondition(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!condition() && System.nanoTime() < deadline) Thread.sleep(5)
        assertTrue(condition())
    }
}
