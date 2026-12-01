package com.codescene.jetbrains.platform.webview.handler

import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.models.View
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.platform.auth.ProjectAuthService
import com.codescene.jetbrains.platform.webview.CwfWebviewLifecycle
import com.codescene.jetbrains.platform.webview.WebViewInitializer
import com.codescene.jetbrains.platform.webview.util.updateMonitor
import com.intellij.openapi.project.Project
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.unmockkAll
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.After
import org.junit.Before
import org.junit.Test

class CwfMessageHandlerAuthTest {
    private val project = mockk<Project>(relaxed = true)
    private val authService = mockk<ProjectAuthService>(relaxed = true)
    private val lifecycle = mockk<CwfWebviewLifecycle>(relaxed = true)
    private val webViews = mockk<WebViewInitializer>(relaxed = true)
    private val homeMessage = """{"messageType":"update-renderer","payload":{"view":"home"}}"""

    @Before
    fun setUp() {
        mockkObject(ProjectAuthService.Companion, CwfWebviewLifecycle.Companion, WebViewInitializer.Companion)
        every { ProjectAuthService.getInstance(project) } returns authService
        every { CwfWebviewLifecycle.getInstance(project) } returns lifecycle
        every { WebViewInitializer.getInstance(project) } returns webViews
        every { authService.snapshot() } returns INACTIVE_SNAPSHOT
        mockkStatic("com.codescene.jetbrains.platform.webview.util.UpdateMonitorKt")
        every { updateMonitor(any()) } just runs
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `postMessageDirect does nothing without a browser`() {
        every { webViews.getBrowser(View.HOME) } returns null

        CwfMessageHandler(project).postMessageDirect(View.HOME, homeMessage, null)

        verify(exactly = 0) { authService.snapshot() }
    }

    @Test
    fun `handleAuthMessage delegates to the project auth service`() {
        val message = AuthMessage.OpenAuth("account")

        CwfMessageHandler(project).handleAuthMessage(message)

        verify(exactly = 1) { authService.handle(message) }
    }

    @Test
    fun `handleInit auth marks HOME initialized and refreshes the monitor`() {
        CwfMessageHandler(project).handleInit("auth")

        verifyOrder {
            lifecycle.setInitialized(View.HOME, true)
            lifecycle.takePendingHome()
            updateMonitor(project)
        }
    }
}
