package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AppAuthState
import com.codescene.jetbrains.core.auth.ENV_TOKEN_SIGN_OUT_MESSAGE
import com.codescene.jetbrains.core.auth.INACTIVE_MESSAGE
import com.codescene.jetbrains.core.auth.NOT_SIGNED_IN_MESSAGE
import com.codescene.jetbrains.core.auth.SETTING_TOKEN_SIGN_OUT_MESSAGE
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.appState
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.inactive
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.reauthorizeNeeded
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedInEnvToken
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedInOauth
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedInSettingToken
import com.codescene.jetbrains.platform.auth.AuthStatusFixtures.signedOut
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.Presentation
import com.intellij.openapi.project.Project
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthActionsTest {
    private val project = mockk<Project>(relaxed = true)
    private var current: AppAuthState = inactive
    private val handled = mutableListOf<Pair<Project, AuthMessage>>()
    private val notified = mutableListOf<Pair<String, Project>>()
    private val deps =
        AuthActionDeps(
            appState = { current },
            handle = { target, message -> handled += target to message },
            notify = { message, target -> notified += message to target },
        )

    private fun event(target: Project? = project): AnActionEvent {
        val presentation = Presentation()
        return mockk {
            every { this@mockk.presentation } returns presentation
            every { this@mockk.project } returns target
        }
    }

    private fun AuthAction.updated(): Presentation = event().also { update(it) }.presentation

    private fun allActions(): List<AuthAction> =
        listOf(SignInAction(deps), SignOutAction(deps), OpenAccountAction(deps), ReauthorizeAction(deps))

    @Test
    fun `actions update on the background thread`() {
        allActions().forEach { assertEquals(ActionUpdateThread.BGT, it.actionUpdateThread) }
    }

    @Test
    fun `update hides every action while inactive`() {
        current = inactive

        allActions().forEach {
            val presentation = it.updated()
            assertFalse(presentation.isVisible)
            assertFalse(presentation.isEnabled)
        }
    }

    @Test
    fun `update shows sign in, sign out and open account while active`() {
        current = appState(active = true, status = signedOut)

        listOf(SignInAction(deps), SignOutAction(deps), OpenAccountAction(deps)).forEach {
            val presentation = it.updated()
            assertTrue(presentation.isVisible)
            assertTrue(presentation.isEnabled)
        }
        assertFalse(ReauthorizeAction(deps).updated().isVisible)
    }

    @Test
    fun `update reads the latest app state on every call`() {
        val action = ReauthorizeAction(deps)
        current = appState(active = true, status = signedInOauth)
        assertFalse(action.updated().isVisible)

        current = appState(active = true, status = reauthorizeNeeded)
        val presentation = action.updated()
        assertTrue(presentation.isVisible)
        assertTrue(presentation.isEnabled)
    }

    @Test
    fun `sign in while signed out shows the surface and starts sign-in`() {
        current = appState(active = true, status = signedOut)

        SignInAction(deps).actionPerformed(event())

        assertEquals(listOf(project to AuthMessage.OpenAuth(null), project to AuthMessage.AuthSignIn), handled)
        assertTrue(notified.isEmpty())
    }

    @Test
    fun `sign in while signed in only shows the surface`() {
        current = appState(active = true, status = signedInOauth)

        SignInAction(deps).actionPerformed(event())

        assertEquals(listOf(project to AuthMessage.OpenAuth(null)), handled)
    }

    @Test
    fun `sign in before the first status starts sign-in`() {
        current = appState(active = true, status = null)

        SignInAction(deps).actionPerformed(event())

        assertEquals(listOf(project to AuthMessage.OpenAuth(null), project to AuthMessage.AuthSignIn), handled)
    }

    @Test
    fun `sign out with oauth logs out through the project actions`() {
        current = appState(active = true, status = signedInOauth)

        SignOutAction(deps).actionPerformed(event())

        assertEquals(listOf(project to AuthMessage.AuthSignOut), handled)
        assertTrue(notified.isEmpty())
    }

    @Test
    fun `sign out with a token or signed out shows an info message`() {
        val cases =
            listOf(
                signedInSettingToken to SETTING_TOKEN_SIGN_OUT_MESSAGE,
                signedInEnvToken to ENV_TOKEN_SIGN_OUT_MESSAGE,
                signedOut to NOT_SIGNED_IN_MESSAGE,
            )

        cases.forEach { (status, _) ->
            current = appState(active = true, status = status)
            SignOutAction(deps).actionPerformed(event())
        }

        assertEquals(cases.map { it.second to project }, notified)
        assertTrue(handled.isEmpty())
    }

    @Test
    fun `open account shows the auth surface on summary`() {
        current = appState(active = true, status = signedInOauth)

        OpenAccountAction(deps).actionPerformed(event())

        assertEquals(listOf(project to AuthMessage.OpenAuth(null)), handled)
    }

    @Test
    fun `re-authorize runs reauthorize on the project actions when needed`() {
        current = appState(active = true, status = reauthorizeNeeded)

        ReauthorizeAction(deps).actionPerformed(event())

        assertEquals(listOf(project to AuthMessage.AuthReauthorize), handled)
    }

    @Test
    fun `re-authorize does nothing when not needed or inactive`() {
        current = appState(active = true, status = signedInOauth)
        ReauthorizeAction(deps).actionPerformed(event())
        current = inactive
        ReauthorizeAction(deps).actionPerformed(event())

        assertTrue(handled.isEmpty())
        assertTrue(notified.isEmpty())
    }

    @Test
    fun `sign in, sign out and open account while inactive show the inactive message`() {
        current = inactive

        listOf(SignInAction(deps), SignOutAction(deps), OpenAccountAction(deps)).forEach {
            it.actionPerformed(event())
        }

        assertEquals(List(3) { INACTIVE_MESSAGE to project }, notified)
        assertTrue(handled.isEmpty())
    }

    @Test
    fun `actions without a project do nothing`() {
        current = appState(active = true, status = reauthorizeNeeded)

        allActions().forEach { it.actionPerformed(event(target = null)) }

        assertTrue(handled.isEmpty())
        assertTrue(notified.isEmpty())
    }

    @Test
    fun `actions have a no-arg constructor for plugin xml`() {
        listOf(SignInAction(), SignOutAction(), OpenAccountAction(), ReauthorizeAction()).forEach {
            assertEquals(ActionUpdateThread.BGT, it.actionUpdateThread)
        }
    }
}
