package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AuthSnapshot
import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.auth.SIGN_IN_NUDGE
import com.codescene.jetbrains.core.contracts.ISettingsProvider
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.activeSnapshot
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedInOauth
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedOut
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedOutEnvToken
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedOutInvalidToken
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedOutNetworkError
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedOutOauthUnsupported
import com.codescene.jetbrains.platform.util.NotificationParams
import com.fasterxml.jackson.databind.JsonNode
import com.intellij.notification.Notification
import com.intellij.openapi.project.Project
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignInNudgeTest {
    private val settings = CodeSceneGlobalSettings()
    private val settingsProvider =
        mockk<ISettingsProvider>(relaxed = true) {
            every { currentState() } answers { settings }
            every { updateSignInNudgeDismissed(any()) } answers { settings.signInNudgeDismissed = firstArg() }
        }
    private val signedInProjects = mutableListOf<Project>()
    private val shown = mutableListOf<NotificationParams>()
    private val nudge = SignInNudge(settingsProvider, { signedInProjects += it }, { shown += it })
    private val first = mockk<Project>(relaxed = true)
    private val second = mockk<Project>(relaxed = true)

    private fun active(status: JsonNode?): AuthSnapshot = activeSnapshot(status)

    private fun runAction(
        params: NotificationParams,
        label: String,
    ): Notification {
        val notification = mockk<Notification>(relaxed = true)
        params.actions.single { it.first == label }.second(mockk(relaxed = true), notification)
        return notification
    }

    @Test
    fun `the first project where the gate passes shows the nudge in the CodeScene group`() {
        nudge.onSnapshot(first, active(signedOut))
        nudge.onSnapshot(second, active(signedOut))
        nudge.onSnapshot(first, active(signedOut))

        val params = shown.single()
        assertEquals(first, params.project)
        assertEquals("CodeScene", params.group)
        assertEquals(SIGN_IN_NUDGE, params.message)
        assertEquals(listOf("Sign in", "Don't show again"), params.actions.map { it.first })
    }

    @Test
    fun `the nudge waits for a snapshot that passes the rules`() {
        nudge.onSnapshot(first, INACTIVE_SNAPSHOT)
        nudge.onSnapshot(first, active(null))
        nudge.onSnapshot(first, active(signedInOauth))
        nudge.onSnapshot(first, active(signedOutEnvToken))
        nudge.onSnapshot(first, active(signedOutOauthUnsupported))
        nudge.onSnapshot(first, active(signedOutNetworkError))
        assertTrue(shown.isEmpty())

        nudge.onSnapshot(second, active(signedOutInvalidToken))
        assertEquals(second, shown.single().project)
    }

    @Test
    fun `the gate reads the persisted dismissed flag`() {
        settings.signInNudgeDismissed = true

        nudge.onSnapshot(first, active(signedOut))

        assertTrue(shown.isEmpty())
        verify { settingsProvider.currentState() }
    }

    @Test
    fun `sign in runs the sign in behaviour in that project and expires the notification`() {
        nudge.onSnapshot(second, active(signedOut))

        val notification = runAction(shown.single(), "Sign in")

        assertEquals(listOf(second), signedInProjects)
        verify { notification.expire() }
        verify(exactly = 0) { settingsProvider.updateSignInNudgeDismissed(any()) }
    }

    @Test
    fun `don't show again persists the flag and expires the notification`() {
        nudge.onSnapshot(first, active(signedOut))

        val notification = runAction(shown.single(), "Don't show again")

        verify { settingsProvider.updateSignInNudgeDismissed(true) }
        verify { notification.expire() }
        assertTrue(signedInProjects.isEmpty())
    }

    @Test
    fun `a fresh nudge never shows after don't show again`() {
        nudge.onSnapshot(first, active(signedOut))
        runAction(shown.single(), "Don't show again")

        val restarted = SignInNudge(settingsProvider, { signedInProjects += it }, { shown += it })
        restarted.onSnapshot(first, active(signedOut))

        assertEquals(1, shown.size)
    }
}
