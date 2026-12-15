package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AppAuthService
import com.codescene.jetbrains.core.auth.AppAuthState
import com.codescene.jetbrains.core.auth.AuthSnapshot
import com.codescene.jetbrains.core.auth.ProjectAuthPort
import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.objectives.NO_OBJECTIVES
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.codescene.jetbrains.platform.di.CodeSceneApplicationServiceProvider
import com.codescene.jetbrains.platform.objectives.ObjectivesProjectService
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.codescene.jetbrains.platform.webview.util.updateDocs
import com.codescene.jetbrains.platform.webview.util.updateMonitor
import com.intellij.openapi.application.Application
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import git4idea.repo.GitRepositoryManager
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.unmockkObject
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthServiceWiringTest {
    private val application = mockk<Application>(relaxed = true)
    private val project = mockk<Project>(relaxed = true)
    private val authClient = mockk<AuthClient>(relaxed = true)
    private val server =
        mockk<CsIdeServerService>(relaxed = true) {
            every { authClient() } returns authClient
            every { metadata() } returns null
            every { addSessionStartListener(any()) } returns mockk(relaxed = true)
            every { addNotificationHandler(any()) } returns mockk(relaxed = true)
        }
    private val store =
        mockk<CodeSceneGlobalSettingsStore>(relaxed = true) {
            every { currentState() } returns CodeSceneGlobalSettings()
            every { getAuthToken() } returns ""
        }
    private val nudge = mockk<SignInNudge>(relaxed = true)
    private val activeAppState =
        AppAuthState(
            active = true,
            capabilities = setOf("auth-v1"),
            status = RpcJson.mapper.readTree("""{"state":"signed-out"}"""),
            signedIn = false,
            accounts = null,
            projects = null,
            accountDataKey = null,
        )

    private val objectives = mockk<ObjectivesProjectService>(relaxed = true) { every { view() } returns NO_OBJECTIVES }

    @Before
    fun setUp() {
        mockkStatic(ApplicationManager::class)
        every { ApplicationManager.getApplication() } returns application
        mockkObject(
            CsIdeServerService.Companion,
            CodeSceneGlobalSettingsStore.Companion,
            CodeSceneApplicationServiceProvider.Companion,
            SignInNudge.Companion,
        )
        every { CsIdeServerService.getInstance() } returns server
        every { CodeSceneGlobalSettingsStore.getInstance() } returns store
        every { CodeSceneApplicationServiceProvider.getInstance() } returns mockk(relaxed = true)
        every { SignInNudge.getInstance() } returns nudge
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `the default app service wires the cs-ide server and settings store`() {
        val service = CodeSceneAuthService()

        verify(exactly = 1) { server.addSessionStartListener(any()) }
        verify(exactly = 1) { server.addNotificationHandler(any()) }
        verify(exactly = 1) { store.addSettingsChangeListener(any()) }
        assertFalse(service.core().current().active)
        service.dispose()
    }

    @Test
    fun `getInstance resolves the app service from the application`() {
        val service = mockk<CodeSceneAuthService>()
        every { application.getService(CodeSceneAuthService::class.java) } returns service

        assertSame(service, CodeSceneAuthService.getInstance())
    }

    @Test
    fun `the default project service uses the shared core and feeds the sign-in nudge`() {
        stubProjectEnvironment()
        val core = mockk<AppAuthService>(relaxed = true)
        val appService = mockk<CodeSceneAuthService> { every { core() } returns core }
        mockkObject(CodeSceneAuthService.Companion)
        every { CodeSceneAuthService.getInstance() } returns appService
        val port = slot<ProjectAuthPort>()
        every { core.register(capture(port)) } returns mockk(relaxed = true)
        every { core.current() } returns activeAppState
        val nudged = mutableListOf<AuthSnapshot>()
        every { nudge.onSnapshot(project, any()) } answers { nudged += secondArg<AuthSnapshot>() }

        val service = ProjectAuthService(project)
        port.captured.onAppStateChanged()

        assertTrue(service.snapshot().active)
        assertEquals(listOf(service.snapshot()), nudged)
        verify(exactly = 1) { server.authClient() }
        service.dispose()
    }

    @Test
    fun `getInstance resolves the sign-in nudge from the application`() {
        unmockkObject(SignInNudge.Companion)
        every { application.getService(SignInNudge::class.java) } returns nudge

        assertSame(nudge, SignInNudge.getInstance())
    }

    @Test
    fun `getInstance resolves the project service from the project`() {
        val service = mockk<ProjectAuthService>()
        every { project.getService(ProjectAuthService::class.java) } returns service

        assertSame(service, ProjectAuthService.getInstance(project))
    }

    private fun stubProjectEnvironment() {
        mockkObject(ObjectivesProjectService.Companion)
        every { ObjectivesProjectService.getInstance(any()) } returns objectives
        mockkStatic(GitRepositoryManager::class)
        every { GitRepositoryManager.getInstance(project) } returns
            mockk(relaxed = true) { every { repositories } returns emptyList() }
        mockkStatic(FileEditorManager::class)
        every { FileEditorManager.getInstance(project) } returns
            mockk(relaxed = true) { every { selectedEditor } returns null }
        mockkStatic("com.codescene.jetbrains.platform.webview.util.UpdateMonitorKt")
        mockkStatic("com.codescene.jetbrains.platform.webview.util.UpdateDocsKt")
        every { updateMonitor(any()) } just runs
        every { updateDocs(any()) } just runs
        every { project.isDisposed } returns false
    }
}
