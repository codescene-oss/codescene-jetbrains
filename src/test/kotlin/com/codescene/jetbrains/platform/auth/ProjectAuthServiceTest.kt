package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AppAuthService
import com.codescene.jetbrains.core.auth.AuthHost
import com.codescene.jetbrains.core.auth.AuthProjectHost
import com.codescene.jetbrains.core.auth.AuthSettingsSnapshot
import com.codescene.jetbrains.core.auth.AuthSnapshot
import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.objectives.NO_OBJECTIVES
import com.codescene.jetbrains.platform.objectives.ObjectivesProjectService
import com.codescene.jetbrains.platform.webview.util.updateDocs
import com.codescene.jetbrains.platform.webview.util.updateMonitor
import com.fasterxml.jackson.databind.JsonNode
import com.intellij.openapi.application.Application
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowManager
import git4idea.repo.GitRepositoryManager
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.unmockkAll
import io.mockk.verify
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ProjectAuthServiceTest {
    private val project = mockk<Project>(relaxed = true)
    private val application = mockk<Application>(relaxed = true)
    private val toolWindow = mockk<ToolWindow>(relaxed = true)
    private val projectHost = mockk<AuthProjectHost>(relaxed = true)
    private val signedOut: JsonNode = RpcJson.mapper.readTree("""{"state":"signed-out"}""")
    private var signInEnabled = false

    private val objectives = mockk<ObjectivesProjectService>(relaxed = true) { every { view() } returns NO_OBJECTIVES }

    @Before
    fun setUp() {
        mockkStatic(ApplicationManager::class)
        every { ApplicationManager.getApplication() } returns application
        every { application.invokeLater(any()) } answers { firstArg<Runnable>().run() }

        mockkStatic(GitRepositoryManager::class)
        every { GitRepositoryManager.getInstance(project) } returns
            mockk(relaxed = true) { every { repositories } returns emptyList() }

        mockkStatic(FileEditorManager::class)
        every { FileEditorManager.getInstance(project) } returns
            mockk(relaxed = true) { every { selectedEditor } returns null }

        val toolWindowManager = mockk<ToolWindowManager>()
        mockkStatic(ToolWindowManager::class)
        every { ToolWindowManager.getInstance(project) } returns toolWindowManager
        every { toolWindowManager.getToolWindow("CodeScene") } returns toolWindow

        mockkStatic("com.codescene.jetbrains.platform.webview.util.UpdateMonitorKt")
        mockkStatic("com.codescene.jetbrains.platform.webview.util.UpdateDocsKt")
        every { updateMonitor(any()) } just runs
        every { updateDocs(any()) } just runs
        every { project.isDisposed } returns false
        mockkObject(ObjectivesProjectService.Companion)
        every { ObjectivesProjectService.getInstance(any()) } returns objectives
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun TestScope.appService(enabled: Boolean): Pair<AppAuthService, CoroutineScope> {
        signInEnabled = enabled
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val client =
            mockk<AuthClient> {
                every { configure(any(), any()) } returns CompletableFuture.completedFuture(signedOut)
            }
        val host =
            mockk<AuthHost>(relaxed = true) {
                every { readSettings() } answers { AuthSettingsSnapshot(signInEnabled, "", "") }
                every { capabilities() } returns if (enabled) setOf("auth-v1") else emptySet()
            }
        val app = AppAuthService(client, host, scope)
        app.start()
        return app to scope
    }

    private val nudged = mutableListOf<AuthSnapshot>()

    private fun service(app: AppAuthService) =
        ProjectAuthService(project, app, mockk(), projectHost) { _, snapshot -> nudged += snapshot }

    @Test
    fun `registers with the app service and publishes an inactive snapshot`() =
        runTest {
            val (app, scope) = appService(enabled = false)
            val service = service(app)
            advanceUntilIdle()

            assertEquals(INACTIVE_SNAPSHOT, service.snapshot())
            verify(exactly = 1) { updateMonitor(project) }
            scope.cancel()
        }

    @Test
    fun `onSnapshot calls updateMonitor and updateDocs`() =
        runTest {
            val (app, scope) = appService(enabled = true)
            val service = service(app)
            advanceUntilIdle()

            assertTrue(service.snapshot().active)
            verify(atLeast = 1) { updateMonitor(project) }
            verify(atLeast = 1) { updateDocs(project) }
            scope.cancel()
        }

    @Test
    fun `onSnapshot feeds objectives with the latest snapshot`() =
        runTest {
            val (app, scope) = appService(enabled = true)
            val service = service(app)
            advanceUntilIdle()

            verify { objectives.onAuthSnapshot(service.snapshot()) }
            scope.cancel()
        }

    @Test
    fun `onSnapshot feeds the sign-in nudge with the latest snapshot`() =
        runTest {
            val (app, scope) = appService(enabled = true)
            val service = service(app)
            advanceUntilIdle()

            assertEquals(service.snapshot(), nudged.last())
            scope.cancel()
        }

    @Test
    fun `onSnapshot does not feed the nudge when the project is disposed`() =
        runTest {
            every { project.isDisposed } returns true
            val (app, scope) = appService(enabled = true)
            service(app)
            advanceUntilIdle()

            assertTrue(nudged.isEmpty())
            scope.cancel()
        }

    @Test
    fun `onSnapshot skips the webview refresh when the project is disposed`() =
        runTest {
            every { project.isDisposed } returns true
            val (app, scope) = appService(enabled = true)
            val service = service(app)
            advanceUntilIdle()

            assertTrue(service.snapshot().active)
            verify(exactly = 0) { updateMonitor(any()) }
            verify(exactly = 0) { updateDocs(any()) }
            scope.cancel()
        }

    @Test
    fun `handle delegates to the project actions and snapshot reflects the result`() =
        runTest {
            val (app, scope) = appService(enabled = true)
            val service = service(app)
            advanceUntilIdle()
            assertFalse(service.snapshot().signInBannerHidden)

            service.handle(AuthMessage.HideSignInBanner)
            service.handle(AuthMessage.AuthOpenServerSetting)
            advanceUntilIdle()

            assertTrue(service.snapshot().signInBannerHidden)
            verify { projectHost.openServerSettings() }
            scope.cancel()
        }

    @Test
    fun `handle is a no-op while inactive`() =
        runTest {
            val (app, scope) = appService(enabled = false)
            val service = service(app)
            advanceUntilIdle()

            service.handle(AuthMessage.AuthOpenServerSetting)
            advanceUntilIdle()

            verify(exactly = 0) { projectHost.openServerSettings() }
            scope.cancel()
        }

    @Test
    fun `onAuthRequested activates the tool window on the EDT`() =
        runTest {
            val (app, scope) = appService(enabled = true)
            val service = service(app)
            advanceUntilIdle()

            service.handle(AuthMessage.OpenAuth("account"))
            advanceUntilIdle()

            verify { application.invokeLater(any()) }
            verify { toolWindow.activate(null) }
            scope.cancel()
        }

    @Test
    fun `onAuthRequested does nothing once the project is disposed`() =
        runTest {
            val (app, scope) = appService(enabled = true)
            val service = service(app)
            advanceUntilIdle()
            every { project.isDisposed } returns true

            service.handle(AuthMessage.OpenAuth("account"))
            advanceUntilIdle()

            verify(exactly = 0) { toolWindow.activate(any()) }
            scope.cancel()
        }

    @Test
    fun `dispose closes the registration`() =
        runTest {
            val (app, scope) = appService(enabled = true)
            val service = service(app)
            advanceUntilIdle()
            val before = service.snapshot()

            service.dispose()
            signInEnabled = false
            app.onSettingsChanged(
                CodeSceneGlobalSettings(signInEnabled = true),
                CodeSceneGlobalSettings(signInEnabled = false),
                false,
            )
            advanceUntilIdle()

            assertFalse(app.current().active)
            assertTrue(before.active)
            assertEquals(before, service.snapshot())
            scope.cancel()
        }
}
