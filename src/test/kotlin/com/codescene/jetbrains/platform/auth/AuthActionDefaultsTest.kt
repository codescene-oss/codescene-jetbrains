package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AppAuthService
import com.codescene.jetbrains.core.auth.INACTIVE_MESSAGE
import com.codescene.jetbrains.core.auth.SIGN_IN_NUDGE
import com.codescene.jetbrains.core.contracts.ISettingsProvider
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.activeSnapshot
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.appState
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.inactive
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedOut
import com.codescene.jetbrains.platform.di.CodeSceneApplicationServiceProvider
import com.codescene.jetbrains.platform.util.NotificationParams
import com.codescene.jetbrains.platform.util.showInfoNotification
import com.codescene.jetbrains.platform.util.showNotification
import com.intellij.notification.Notification
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.Project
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
import org.junit.Before
import org.junit.Test

class AuthActionDefaultsTest {
    private val project = mockk<Project>(relaxed = true)
    private val core = mockk<AppAuthService>()
    private val projectService = mockk<ProjectAuthService>(relaxed = true)
    private val settingsProvider = mockk<ISettingsProvider>(relaxed = true)

    @Before
    fun setUp() {
        val authService = mockk<CodeSceneAuthService> { every { core() } returns core }
        mockkObject(CodeSceneAuthService.Companion)
        every { CodeSceneAuthService.getInstance() } returns authService
        mockkObject(ProjectAuthService.Companion)
        every { ProjectAuthService.getInstance(project) } returns projectService
        mockkObject(CodeSceneApplicationServiceProvider.Companion)
        every { CodeSceneApplicationServiceProvider.getInstance() } returns
            mockk { every { this@mockk.settingsProvider } returns this@AuthActionDefaultsTest.settingsProvider }
        every { settingsProvider.currentState() } returns CodeSceneGlobalSettings()
        mockkStatic("com.codescene.jetbrains.platform.util.NotificationUtilsKt")
        every { showInfoNotification(any(), any()) } just runs
        every { showNotification(any(), any()) } just runs
    }

    private fun event(): AnActionEvent {
        val target = project
        return mockk { every { this@mockk.project } returns target }
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `default deps read the app service and notify through the info group`() {
        every { core.current() } returns inactive

        SignInAction().actionPerformed(event())

        verify { showInfoNotification(INACTIVE_MESSAGE, project) }
    }

    @Test
    fun `default deps hand messages to the project auth service`() {
        every { core.current() } returns appState(active = true, status = signedOut)

        OpenAccountAction().actionPerformed(event())

        verify { projectService.handle(AuthMessage.OpenAuth(null)) }
    }

    @Test
    fun `default nudge shows a notification whose sign in runs the sign in action`() {
        every { core.current() } returns appState(active = true, status = signedOut)
        val params = slot<NotificationParams>()
        every { showNotification(capture(params), any()) } just runs

        SignInNudge().onSnapshot(project, activeSnapshot(signedOut))
        params.captured.actions
            .first()
            .second(mockk(relaxed = true), mockk<Notification>(relaxed = true))

        assertEquals(SIGN_IN_NUDGE, params.captured.message)
        verify { projectService.handle(AuthMessage.OpenAuth(null)) }
        verify { projectService.handle(AuthMessage.AuthSignIn) }
    }
}
