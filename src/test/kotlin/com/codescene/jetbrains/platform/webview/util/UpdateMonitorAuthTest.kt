package com.codescene.jetbrains.platform.webview.util

import com.codescene.jetbrains.core.auth.AuthSurface
import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.auth.authViewMessage
import com.codescene.jetbrains.core.cli.ReviewProgressNotice
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.flag.RuntimeFlags
import com.codescene.jetbrains.core.models.View
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.util.resolveFeatureFlags
import com.codescene.jetbrains.platform.api.CachedReviewService
import com.codescene.jetbrains.platform.auth.ProjectAuthService
import com.codescene.jetbrains.platform.delta.PlatformDeltaCacheService
import com.codescene.jetbrains.platform.di.CodeSceneProjectServiceProvider
import com.codescene.jetbrains.platform.review.WorkspaceReviewService
import com.codescene.jetbrains.platform.util.UpdateToolWindowIconParams
import com.codescene.jetbrains.platform.util.updateToolWindowIcon
import com.codescene.jetbrains.platform.webview.handler.CwfMessageHandler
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
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

class UpdateMonitorAuthTest {
    private val project = mockk<Project>(relaxed = true)
    private val authService = mockk<ProjectAuthService>()
    private val messageHandler = mockk<CwfMessageHandler>(relaxed = true)
    private val signedIn = RpcJson.mapper.readTree("""{"state":"signed-in"}""")
    private val iconParams = slot<UpdateToolWindowIconParams>()

    @Before
    fun setUp() {
        mockkObject(
            CodeSceneProjectServiceProvider.Companion,
            PlatformDeltaCacheService.Companion,
            CachedReviewService.Companion,
            WorkspaceReviewService.Companion,
            CwfMessageHandler.Companion,
            ProjectAuthService.Companion,
        )
        every { CodeSceneProjectServiceProvider.getInstance(project) } returns
            mockk(relaxed = true) {
                every { settingsProvider.currentState() } returns CodeSceneGlobalSettings()
            }
        every { PlatformDeltaCacheService.getInstance(project) } returns
            mockk { every { getAll() } returns emptyList() }
        every { CachedReviewService.getInstance(project) } returns
            mockk { every { activeReviewCalls } returns emptySet() }
        every { WorkspaceReviewService.getInstance(project) } returns
            mockk { every { reviewProgressSnapshot() } returns ReviewProgressNotice(0, 0, emptyList()) }
        every { CwfMessageHandler.getInstance(project) } returns messageHandler
        every { ProjectAuthService.getInstance(project) } returns authService

        mockkStatic(GitRepositoryManager::class, FileEditorManager::class)
        every { GitRepositoryManager.getInstance(project) } returns
            mockk { every { repositories } returns emptyList() }
        every { FileEditorManager.getInstance(project) } returns
            mockk { every { openFiles } returns emptyArray() }

        mockkStatic("com.codescene.jetbrains.platform.util.UpdateToolWindowIconKt")
        every { updateToolWindowIcon(capture(iconParams)) } just runs
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun postedMessage(): String {
        val message = slot<String>()
        verify(exactly = 1) { messageHandler.postMessage(View.HOME, capture(message), any()) }
        return message.captured
    }

    @Test
    fun `posts the auth view message when the snapshot is on the auth surface`() {
        val snapshot = INACTIVE_SNAPSHOT.copy(active = true, status = signedIn, surface = AuthSurface.AUTH)
        every { authService.snapshot() } returns snapshot

        updateMonitorImpl(project)

        assertEquals(authViewMessage(snapshot, RuntimeFlags.isDevMode, resolveFeatureFlags()), postedMessage())
        assertEquals("CodeScene", iconParams.captured.toolWindowId)
        assertFalse(iconParams.captured.hasNotification)
    }

    @Test
    fun `posts the home message when the snapshot is on the monitor surface`() {
        every { authService.snapshot() } returns INACTIVE_SNAPSHOT.copy(active = true, status = signedIn)

        updateMonitorImpl(project)

        assertEquals(
            "home",
            RpcJson.mapper
                .readTree(postedMessage())
                .get("payload")
                .get("view")
                .asText(),
        )
        verify(exactly = 1) { updateToolWindowIcon(any()) }
    }

    @Test
    fun `posts the home message while inactive even if the surface is auth`() {
        every { authService.snapshot() } returns INACTIVE_SNAPSHOT.copy(surface = AuthSurface.AUTH)

        updateMonitorImpl(project)

        val payload = RpcJson.mapper.readTree(postedMessage()).get("payload")
        assertEquals("home", payload.get("view").asText())
        assertFalse(payload.has("auth"))
    }
}
