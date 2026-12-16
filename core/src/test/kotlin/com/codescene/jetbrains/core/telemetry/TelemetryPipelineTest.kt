package com.codescene.jetbrains.core.telemetry

import com.codescene.data.telemetry.TelemetryEvent
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.util.TelemetryEvents
import io.mockk.mockk
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TelemetryPipelineTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val ports = FakePorts()
    private val pipeline = TelemetryPipeline(scope, ports, mockk(relaxed = true))

    @After
    fun tearDown() {
        ports.rpcLatch.countDown()
        scope.cancel()
    }

    private class FakePorts : TelemetryPorts {
        @Volatile
        var userId = ""

        @Volatile
        var roots = listOf("/repo")
        val rootLookups = CopyOnWriteArrayList<String>()
        val sent = CopyOnWriteArrayList<TelemetryEvent>()

        @Volatile
        var rpcLatch = CountDownLatch(0)

        override fun settings() = CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = true)

        override fun userId() = userId

        override fun repositoryRoots(): List<String> {
            rootLookups.add(Thread.currentThread().name)
            return roots
        }

        override fun product() = TelemetryProduct(ideInfo = "idea", editorVersion = "2024.3", pluginVersion = "1.0")

        override fun runtime() = TelemetryRuntimeInfo("2026-12-02T00:00:00Z", "win32", "x64", internal = false)

        override fun send(event: TelemetryEvent) {
            rpcLatch.await(5, TimeUnit.SECONDS)
            sent.add(event)
        }
    }

    private fun sentNames() = ports.sent.map { it.eventName }

    private fun awaitSent(count: Int) {
        val deadline = System.currentTimeMillis() + 5_000
        while (ports.sent.size < count && System.currentTimeMillis() < deadline) Thread.sleep(5)
    }

    @Test
    fun `the context carries the session id, product and consent of the events`() {
        pipeline.authResolved()
        pipeline.log("a", emptyMap())
        awaitSent(2)

        val context = pipeline.context()

        assertEquals(
            ports.sent
                .first()
                .sessionId
                .orElse(null),
            context.sessionId,
        )
        assertEquals(TelemetryContext("jetbrains", "2024.3", "1.0", "idea", context.sessionId, false, true), context)
    }

    @Test
    fun `events before auth resolves are held, then sent with session start first and the user id known at release`() {
        pipeline.log("a", emptyMap())
        pipeline.log("b", emptyMap())
        Thread.sleep(100)
        assertEquals(emptyList<String>(), sentNames())

        ports.userId = "user-1"
        pipeline.authResolved()
        awaitSent(3)

        assertEquals(listOf(TelemetryEvents.SESSION_STARTED, "a", "b"), sentNames())
        assertEquals(listOf("user-1", "user-1", "user-1"), ports.sent.map { it.userId.orElse(null) })
    }

    @Test
    fun `the hold bound starts when cs-ide starts, not when the pipeline is created`() {
        val shortBound = TelemetryPipeline(scope, ports, mockk(relaxed = true), holdBoundMs = 50)
        shortBound.log("a", emptyMap())
        Thread.sleep(200)
        assertEquals(emptyList<String>(), sentNames())

        shortBound.serverStarted()
        awaitSent(2)

        assertEquals(listOf(TelemetryEvents.SESSION_STARTED, "a"), sentNames())
    }

    @Test
    fun `endSession releases held events and sends session end last`() {
        pipeline.log("a", emptyMap())

        pipeline.endSession(timeoutMs = 3_000)

        assertEquals(listOf(TelemetryEvents.SESSION_STARTED, "a", TelemetryEvents.SESSION_ENDED), sentNames())
    }

    @Test
    fun `a delivered event completes only after the RPC returned`() {
        pipeline.authResolved()
        ports.rpcLatch = CountDownLatch(1)

        val delivered = pipeline.logDelivered(TelemetryEvents.AUTH_SIGN_OUT, emptyMap())
        Thread.sleep(100)
        assertFalse(delivered.isDone)

        ports.rpcLatch.countDown()
        delivered.get(5, TimeUnit.SECONDS)

        assertTrue(TelemetryEvents.AUTH_SIGN_OUT in sentNames())
    }

    @Test
    fun `repository roots are looked up on the calling thread`() {
        pipeline.authResolved()

        pipeline.log("a", emptyMap())
        pipeline.endSession(timeoutMs = 3_000)

        assertEquals(setOf(Thread.currentThread().name), ports.rootLookups.toSet())
        assertTrue(ports.sent.all { it.repositoryPaths.orElse(null) == listOf("/repo") })
    }

    @Test
    fun `caller-supplied repository paths win over the open roots`() {
        pipeline.authResolved()

        pipeline.log("a", mapOf(REPOSITORY_PATHS_KEY to listOf("/own")))
        awaitSent(2)

        assertEquals(
            listOf("/own"),
            ports.sent
                .last()
                .repositoryPaths
                .orElse(null),
        )
    }
}
