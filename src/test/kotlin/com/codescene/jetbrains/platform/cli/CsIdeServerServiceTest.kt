package com.codescene.jetbrains.platform.cli

import com.codescene.jetbrains.core.cli.CsIdeServer
import com.codescene.jetbrains.core.cli.CsIdeServerMetadata
import com.codescene.jetbrains.core.cli.CsIdeTransport
import com.codescene.jetbrains.core.cli.RpcJson
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test

class CsIdeServerServiceTest {
    private val server = mockk<CsIdeServer>(relaxed = true)
    private lateinit var service: CsIdeServerService

    @Before
    fun setup() {
        service = CsIdeServerService()
        CsIdeServerService::class.java.getDeclaredField("server").apply {
            isAccessible = true
            set(service, server)
        }
    }

    @Test
    fun `metadata delegates to the server`() {
        val expected = CsIdeServerMetadata("test-sha", "1.2.3", setOf("auth-v1"))
        every { server.metadata() } returns expected

        assertEquals(expected, service.metadata())
    }

    @Test
    fun `restart delegates to the server`() {
        every { server.restart() } returns true

        assertEquals(true, service.restart())
        verify(exactly = 1) { server.restart() }
    }

    @Test
    fun `ensureSession delegates to the server`() {
        every { server.ensureSession() } returns 42L

        assertEquals(42L, service.ensureSession())
    }

    @Test
    fun `addStartHook delegates to the server`() {
        val hook: (CsIdeTransport) -> Unit = {}
        val registration = AutoCloseable {}
        every { server.addStartHook(hook) } returns registration

        assertSame(registration, service.addStartHook(hook))
    }

    @Test
    fun `liveTransport requests only through a running server`() {
        val params = RpcJson.objectNode()
        every { server.requestIfRunning("cs-ide/telemetry-context", params) } returns null

        assertNull(service.liveTransport().requestIfRunning("cs-ide/telemetry-context", params))
        verify(exactly = 1) { server.requestIfRunning("cs-ide/telemetry-context", params) }
    }

    @Test
    fun `authClient is created once and reused`() {
        val first = service.authClient()

        assertNotNull(first)
        assertSame(first, service.authClient())
    }
}
