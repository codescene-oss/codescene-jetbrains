package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AuthSettingsSnapshot
import com.codescene.jetbrains.core.cli.CsIdeServerMetadata
import com.codescene.jetbrains.core.contracts.IBrowserService
import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.contracts.ISettingsProvider
import com.codescene.jetbrains.core.contracts.ITelemetryService
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.intellij.openapi.application.Application
import com.intellij.openapi.application.ApplicationManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PlatformAuthHostTest {
    private val server = mockk<CsIdeServerService>(relaxed = true)
    private val settings = mockk<ISettingsProvider>(relaxed = true)
    private val browser = mockk<IBrowserService>(relaxed = true)
    private val telemetry = mockk<ITelemetryService>(relaxed = true)
    private val logger = mockk<ILogger>(relaxed = true)
    private val application = mockk<Application>(relaxed = true)
    private val pending = mutableListOf<Runnable>()
    private val host = PlatformAuthHost(server, settings, browser, { telemetry }, logger)

    @Before
    fun setUp() {
        mockkStatic(ApplicationManager::class)
        every { ApplicationManager.getApplication() } returns application
        every { application.invokeLater(any()) } answers { pending.add(firstArg()) }
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `capabilities is empty when metadata is null`() {
        every { server.metadata() } returns null

        assertTrue(host.capabilities().isEmpty())
    }

    @Test
    fun `capabilities returns the advertised set`() {
        every { server.metadata() } returns CsIdeServerMetadata("sha", "1.0", setOf("auth-v1", "features-v1"))

        assertEquals(setOf("auth-v1", "features-v1"), host.capabilities())
    }

    @Test
    fun `readSettings reads the settings store and the stored token`() {
        every { settings.currentState() } returns
            CodeSceneGlobalSettings(signInEnabled = true, signInServerUrl = "https://onprem.example")
        every { settings.getAceAuthToken() } returns "pat"

        assertEquals(AuthSettingsSnapshot(true, "https://onprem.example", "pat"), host.readSettings())
    }

    @Test
    fun `readSettings reflects the defaults when nothing is configured`() {
        every { settings.currentState() } returns CodeSceneGlobalSettings()
        every { settings.getAceAuthToken() } returns ""

        assertEquals(AuthSettingsSnapshot(false, "", ""), host.readSettings())
    }

    @Test
    fun `ensureSession delegates to CsIdeServerService`() {
        host.ensureSession()

        verify(exactly = 1) { server.ensureSession() }
    }

    @Test
    fun `restartServer delegates to CsIdeServerService`() {
        host.restartServer()

        verify(exactly = 1) { server.restart() }
    }

    @Test
    fun `openExternal switches to the EDT and opens the url`() {
        host.openExternal("https://codescene.io/authorize")
        verify(exactly = 0) { browser.openUrl(any()) }

        pending.single().run()

        verify { browser.openUrl("https://codescene.io/authorize") }
    }

    @Test
    fun `logUsage delegates to TelemetryService`() {
        host.logUsage("auth/sign-out", emptyMap())

        verify { telemetry.logUsage("auth/sign-out", emptyMap()) }
    }

    @Test
    fun `logger is the one supplied`() {
        assertSame(logger, host.logger)
    }
}
