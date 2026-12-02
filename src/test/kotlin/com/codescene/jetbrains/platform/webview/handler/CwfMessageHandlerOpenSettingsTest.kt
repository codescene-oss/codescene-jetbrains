package com.codescene.jetbrains.platform.webview.handler

import com.codescene.jetbrains.core.contracts.ITelemetryService
import com.codescene.jetbrains.platform.di.CodeSceneProjectServiceProvider
import com.intellij.openapi.application.Application
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.unmockkAll
import io.mockk.verify
import java.util.concurrent.CompletableFuture
import org.junit.After
import org.junit.Before
import org.junit.Test

class CwfMessageHandlerOpenSettingsTest {
    private val project = mockk<Project>(relaxed = true)
    private val telemetryService = mockk<ITelemetryService>(relaxed = true)
    private val serviceProvider = mockk<CodeSceneProjectServiceProvider>(relaxed = true)
    private val application = mockk<Application>(relaxed = true)
    private val showSettingsUtil = mockk<ShowSettingsUtil>(relaxed = true)

    @Before
    fun setUp() {
        mockkStatic(ApplicationManager::class)
        every { ApplicationManager.getApplication() } returns application
        every { application.executeOnPooledThread(any()) } answers {
            firstArg<Runnable>().run()
            CompletableFuture.completedFuture(null)
        }
        every { application.invokeLater(any<Runnable>()) } answers {
            firstArg<Runnable>().run()
        }

        mockkStatic(ShowSettingsUtil::class)
        every { ShowSettingsUtil.getInstance() } returns showSettingsUtil
        every { showSettingsUtil.showSettingsDialog(any<Project>(), any<String>()) } just runs

        mockkObject(CodeSceneProjectServiceProvider.Companion)
        every { CodeSceneProjectServiceProvider.getInstance(project) } returns serviceProvider
        every { serviceProvider.telemetryService } returns telemetryService
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `handleOpenSettings logs the OPEN_SETTINGS event`() {
        CwfMessageHandler(project).handleOpenSettings()

        verify(exactly = 1) {
            telemetryService.logUsage("code-health-monitor/open-settings", emptyMap())
        }
    }
}
