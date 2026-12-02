package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.contracts.IBrowserService
import com.codescene.jetbrains.core.contracts.ITelemetryService
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.intellij.openapi.application.Application
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import io.mockk.verifyOrder
import java.util.concurrent.Callable
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(DelicateCoroutinesApi::class)
class PlatformAuthProjectHostTest {
    private val project = mockk<Project>(relaxed = true)
    private val application = mockk<Application>(relaxed = true)
    private val store = mockk<CodeSceneGlobalSettingsStore>(relaxed = true)
    private val browser = mockk<IBrowserService>(relaxed = true)
    private val telemetry = mockk<ITelemetryService>(relaxed = true)
    private val settingsUtil = mockk<ShowSettingsUtil>(relaxed = true)
    private val state = CodeSceneGlobalSettings(signInEnabled = true)
    private val pending = mutableListOf<Runnable>()
    private lateinit var host: PlatformAuthProjectHost

    @Before
    fun setUp() {
        mockkStatic(ApplicationManager::class)
        every { ApplicationManager.getApplication() } returns application
        every { application.invokeLater(any()) } answers { pending.add(firstArg()) }
        every { application.executeOnPooledThread(any<Callable<Boolean>>()) } answers {
            CompletableFuture.completedFuture(firstArg<Callable<Boolean>>().call())
        }
        mockkStatic(ShowSettingsUtil::class)
        every { ShowSettingsUtil.getInstance() } returns settingsUtil
        every { store.currentState() } returns state
        every { project.isDisposed } returns false
        host = PlatformAuthProjectHost(project, store, browser) { telemetry }
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `writeAccessToken writes through the store on a pooled thread and signals the change`() {
        every { store.getAceAuthToken() } returns "old-token"
        val previous = slot<CodeSceneGlobalSettings>()
        every { store.notifyIfStateChanged(capture(previous), any()) } just runs

        val changed = host.writeAccessToken("new-token")

        assertTrue(changed)
        verify { application.executeOnPooledThread(any<Callable<Boolean>>()) }
        verifyOrder {
            store.getAceAuthToken()
            store.setAceAuthToken("new-token")
            store.notifyIfStateChanged(any(), "old-token")
        }
        assertEquals(state, previous.captured)
        assertNotSame(state, previous.captured)
    }

    @Test
    fun `writeAccessToken with null clears the token`() {
        every { store.getAceAuthToken() } returns "old-token"

        val changed = host.writeAccessToken(null)

        assertTrue(changed)
        verify { store.setAceAuthToken("") }
        verify { store.notifyIfStateChanged(any(), "old-token") }
    }

    @Test
    fun `writeAccessToken reports no change when the token is the same`() {
        every { store.getAceAuthToken() } returns "same"

        assertFalse(host.writeAccessToken("same"))
    }

    @Test
    fun `openServerSettings opens the settings dialog on the EDT`() {
        host.openServerSettings()
        verify(exactly = 0) { settingsUtil.showSettingsDialog(any<Project>(), any<String>()) }

        pending.single().run()

        verify { settingsUtil.showSettingsDialog(project, "CodeScene") }
    }

    @Test
    fun `openServerSettings does nothing once the project is disposed`() {
        host.openServerSettings()
        every { project.isDisposed } returns true

        pending.single().run()

        verify(exactly = 0) { settingsUtil.showSettingsDialog(any<Project>(), any<String>()) }
    }

    @Test
    fun `openExternal opens the browser on the EDT`() {
        host.openExternal("https://codescene.io/login")
        verify(exactly = 0) { browser.openUrl(any()) }

        pending.single().run()

        verify { browser.openUrl("https://codescene.io/login") }
    }

    @Test
    fun `logUsageDelivered waits for telemetry to deliver the event`() {
        val delivered = CompletableFuture<Unit>()
        every { telemetry.logUsageDelivered("auth/sign-out", emptyMap()) } returns delivered

        val waiting = GlobalScope.async(Dispatchers.Unconfined) { host.logUsageDelivered("auth/sign-out", emptyMap()) }
        assertFalse(waiting.isCompleted)

        delivered.complete(Unit)
        runBlocking { waiting.await() }
        assertTrue(waiting.isCompleted)
    }

    @Test
    fun `logUsage delegates to telemetry`() {
        host.logUsage("auth/pat-set", mapOf("a" to 1))

        verify { telemetry.logUsage("auth/pat-set", mapOf("a" to 1)) }
    }
}
