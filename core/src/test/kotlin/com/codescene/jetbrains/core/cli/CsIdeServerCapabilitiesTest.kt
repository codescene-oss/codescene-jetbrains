package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.TestLogger
import com.codescene.jetbrains.core.contract.ContractBundle
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CsIdeServerCapabilitiesTest {
    private val bundle = ContractBundle.default

    @Test
    fun `full start-notification fixture yields four capabilities`() {
        val params = bundle.wireFixture("start-notification", "full")
        val factory =
            FakeCsIdeProcessFactory { peer ->
                Thread({
                    peer.writeToClient(
                        mapOf(
                            "jsonrpc" to "2.0",
                            "method" to "cs-ide/start",
                            "params" to RpcJson.mapper.treeToValue(params, Map::class.java),
                        ),
                    )
                }, "fake-start").apply {
                    isDaemon = true
                    start()
                }
            }
        val server = server(factory)

        val future = server.request("cs-ide/device-id", RpcJson.objectNode())
        val peer = factory.currentPeer()
        val request = readRequest(peer)
        peer.writeToClient(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to request.path("id").asLong(),
                "result" to mapOf("deviceId" to "test"),
            ),
        )
        future.get(5, TimeUnit.SECONDS)

        val metadata = server.metadata()
        assertEquals(
            setOf("auth-v1", "features-v1", "objectives-v1", "goal-work-sessions-v1"),
            metadata?.capabilities,
        )
        server.close()
    }

    @Test
    fun `minimal start-notification fixture yields auth-v1 capability`() {
        val params = bundle.wireFixture("start-notification", "minimal")
        val factory =
            FakeCsIdeProcessFactory { peer ->
                Thread({
                    peer.writeToClient(
                        mapOf(
                            "jsonrpc" to "2.0",
                            "method" to "cs-ide/start",
                            "params" to RpcJson.mapper.treeToValue(params, Map::class.java),
                        ),
                    )
                }, "fake-start").apply {
                    isDaemon = true
                    start()
                }
            }
        val server = server(factory)

        val future = server.request("cs-ide/device-id", RpcJson.objectNode())
        val peer = factory.currentPeer()
        val request = readRequest(peer)
        peer.writeToClient(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to request.path("id").asLong(),
                "result" to mapOf("deviceId" to "test"),
            ),
        )
        future.get(5, TimeUnit.SECONDS)

        val metadata = server.metadata()
        assertEquals(setOf("auth-v1"), metadata?.capabilities)
        server.close()
    }

    @Test
    fun `start without capabilities yields empty set`() {
        val factory =
            FakeCsIdeProcessFactory { peer ->
                Thread({
                    peer.writeToClient(
                        mapOf(
                            "jsonrpc" to "2.0",
                            "method" to "cs-ide/start",
                            "params" to mapOf("sha" to "test-sha", "version" to "1.0.0"),
                        ),
                    )
                }, "fake-start").apply {
                    isDaemon = true
                    start()
                }
            }
        val server = server(factory)

        val future = server.request("cs-ide/device-id", RpcJson.objectNode())
        val peer = factory.currentPeer()
        val request = readRequest(peer)
        peer.writeToClient(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to request.path("id").asLong(),
                "result" to mapOf("deviceId" to "test"),
            ),
        )
        future.get(5, TimeUnit.SECONDS)

        val metadata = server.metadata()
        assertEquals(emptySet<String>(), metadata?.capabilities)
        server.close()
    }

    @Test
    fun `start listener reads capabilities of its own session`() {
        val capturedCapabilities = AtomicReference<Set<String>?>()
        val factory =
            FakeCsIdeProcessFactory { peer ->
                Thread({
                    peer.writeToClient(
                        mapOf(
                            "jsonrpc" to "2.0",
                            "method" to "cs-ide/start",
                            "params" to
                                mapOf(
                                    "sha" to "test-sha",
                                    "version" to "1.0.0",
                                    "capabilities" to listOf("auth-v1"),
                                ),
                        ),
                    )
                }, "fake-start").apply {
                    isDaemon = true
                    start()
                }
            }
        val server = server(factory)
        server.addSessionStartListener {
            capturedCapabilities.set(server.metadata()?.capabilities)
        }

        val future = server.request("cs-ide/device-id", RpcJson.objectNode())
        val peer = factory.currentPeer()
        val request = readRequest(peer)
        peer.writeToClient(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to request.path("id").asLong(),
                "result" to mapOf("deviceId" to "test"),
            ),
        )
        future.get(5, TimeUnit.SECONDS)

        assertEquals(setOf("auth-v1"), capturedCapabilities.get())
        server.close()
    }

    @Test
    fun `after respawn capabilities are those of the new session`() {
        val clock =
            java.util.concurrent.atomic
                .AtomicLong(0)
        val backoff = CsIdeBackoff(initialMs = 50, maxMs = 50)
        var spawnCount = 0
        val factory =
            FakeCsIdeProcessFactory { peer ->
                spawnCount++
                val caps = if (spawnCount == 1) listOf("auth-v1") else listOf("auth-v1", "features-v1")
                Thread({
                    peer.writeToClient(
                        mapOf(
                            "jsonrpc" to "2.0",
                            "method" to "cs-ide/start",
                            "params" to mapOf("sha" to "test-sha", "version" to "1.0.0", "capabilities" to caps),
                        ),
                    )
                }, "fake-start").apply {
                    isDaemon = true
                    start()
                }
            }
        val server =
            CsIdeServer(
                processFactory = factory,
                logger = TestLogger,
                startupTimeoutMs = 5_000,
                shutdownGraceMs = 50,
                backoff = backoff,
                clock = { clock.get() },
            )

        server.request("cs-ide/device-id", RpcJson.objectNode()).let { ready ->
            val peer = factory.currentPeer()
            val id = readRequest(peer).path("id").asLong()
            peer.writeToClient(mapOf("jsonrpc" to "2.0", "id" to id, "result" to mapOf("deviceId" to "first")))
            ready.get(5, TimeUnit.SECONDS)
        }
        assertEquals(setOf("auth-v1"), server.metadata()?.capabilities)

        factory.killCurrentProcess()
        Thread.sleep(100)

        clock.set(60)
        server.request("cs-ide/device-id", RpcJson.objectNode()).let { ready ->
            val peer2 = factory.currentPeer()
            val id = readRequest(peer2).path("id").asLong()
            peer2.writeToClient(mapOf("jsonrpc" to "2.0", "id" to id, "result" to mapOf("deviceId" to "second")))
            ready.get(5, TimeUnit.SECONDS)
        }
        assertEquals(setOf("auth-v1", "features-v1"), server.metadata()?.capabilities)
        server.close()
    }

    @Test
    fun `default constructor gives empty capabilities set`() {
        val metadata = CsIdeServerMetadata(sha = "test-sha", version = "1.0.0")
        assertEquals(emptySet<String>(), metadata.capabilities)
    }

    @Test
    fun `metadata is null between sessions`() {
        val factory = FakeCsIdeProcessFactory()
        val server = server(factory)
        assertNull(server.metadata())
        server.close()
    }

    private fun server(
        factory: FakeCsIdeProcessFactory,
        startupTimeoutMs: Long = 5_000,
    ): CsIdeServer =
        CsIdeServer(
            processFactory = factory,
            logger = TestLogger,
            startupTimeoutMs = startupTimeoutMs,
            shutdownGraceMs = 50,
        )
}
