package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AppAuthService
import com.codescene.jetbrains.core.auth.AppAuthState
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contracts.ISettingsChangeListener
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test

class CodeSceneAuthServiceTest {
    private val server = mockk<CsIdeServerService>()
    private val store = mockk<CodeSceneGlobalSettingsStore>(relaxed = true)
    private val core = mockk<AppAuthService>(relaxed = true)
    private val sessionRegistration = mockk<AutoCloseable>(relaxed = true)
    private val notificationRegistration = mockk<AutoCloseable>(relaxed = true)
    private val sessionListener = slot<(Long) -> Unit>()
    private val notificationHandler = slot<(String, JsonNode) -> Unit>()
    private val settingsListener = slot<ISettingsChangeListener>()
    private val authStateListener = slot<(AppAuthState) -> Unit>()
    private val authStateRegistration = mockk<AutoCloseable>(relaxed = true)
    private var authResolvedCalls = 0
    private val scope = CoroutineScope(Job())
    private var factoryScope: CoroutineScope? = null
    private lateinit var service: CodeSceneAuthService

    @Before
    fun setUp() {
        every { server.addSessionStartListener(capture(sessionListener)) } returns sessionRegistration
        every { server.addNotificationHandler(capture(notificationHandler)) } returns notificationRegistration
        every { store.addSettingsChangeListener(capture(settingsListener)) } returns Unit
        every { core.addListener(capture(authStateListener)) } returns authStateRegistration
        service =
            CodeSceneAuthService(server, store, scope, onAuthResolved = { authResolvedCalls++ }) { s ->
                factoryScope = s
                core
            }
    }

    @Test
    fun `creates the core service on the service scope`() {
        assertSame(scope, factoryScope)
        assertSame(core, service.core())
    }

    @Test
    fun `registers session-start and notification listeners that hand off to the core`() {
        val params = RpcJson.mapper.readTree("""{"state":"signed-in"}""")

        sessionListener.captured(7L)
        notificationHandler.captured("cs-ide/auth-status-changed", params)

        verify { core.onSessionStarted(7L) }
        verify { core.onNotification("cs-ide/auth-status-changed", params) }
    }

    @Test
    fun `delegates onSettingsChanged to the core service`() {
        val old = CodeSceneGlobalSettings(signInEnabled = false)
        val new = CodeSceneGlobalSettings(signInEnabled = true)

        settingsListener.captured.onSettingsChanged(old, new, true)

        verify { core.onSettingsChanged(old, new, true) }
    }

    @Test
    fun `start is called once`() {
        verify(exactly = 1) { core.start() }
    }

    @Test
    fun `tells telemetry once the auth state is published`() {
        assertEquals(0, authResolvedCalls)

        authStateListener.captured(mockk(relaxed = true))

        assertEquals(1, authResolvedCalls)
    }

    @Test
    fun `listens for the auth state before starting the core service`() {
        verifyOrder {
            core.addListener(any())
            core.start()
        }
    }

    @Test
    fun `telemetryUserId delegates to the core service`() {
        every { core.telemetryUserId() } returns "user-42"

        assertEquals("user-42", service.telemetryUserId())
    }

    @Test
    fun `dispose closes registrations and cancels the scope`() {
        service.dispose()

        verify { sessionRegistration.close() }
        verify { notificationRegistration.close() }
        verify { authStateRegistration.close() }
        verify { store.removeSettingsChangeListener(settingsListener.captured) }
        assertFalse(scope.isActive)
    }

    @Test
    fun `dispose keeps closing when one registration fails`() {
        every { sessionRegistration.close() } throws IllegalStateException("boom")

        service.dispose()

        verify { notificationRegistration.close() }
        verify { store.removeSettingsChangeListener(settingsListener.captured) }
        assertFalse(scope.isActive)
    }
}
