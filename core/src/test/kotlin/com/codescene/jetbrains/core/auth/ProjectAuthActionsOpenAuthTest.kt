package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.models.message.AuthMessage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthActionsOpenAuthTest {
    private val bundle = ContractBundle.default

    private fun TestScope.app(
        client: AuthClient,
        signInEnabled: Boolean,
    ): AppAuthService {
        val host =
            mockk<AuthHost> {
                every { readSettings() } returns
                    AuthSettingsSnapshot(signInEnabled = signInEnabled, serverUrl = "", accessToken = "")
                every { capabilities() } returns setOf("auth-v1")
                every { logger } returns mockk(relaxed = true)
                coEvery { ensureSession() } returns Unit
                coEvery { restartServer() } returns Unit
                every { openExternal(any()) } returns Unit
                every { logUsage(any(), any()) } returns Unit
            }
        val app = AppAuthService(client, host, TestScope(StandardTestDispatcher(testScheduler)))
        app.start()
        advanceUntilIdle()
        app.onSessionStarted(1)
        advanceUntilIdle()
        return app
    }

    @Test
    fun `open-auth without screen shows the auth surface on summary`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = app(client, signInEnabled = true)
            var requested = 0
            val state = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = { requested++ })
            val actions = ProjectAuthActions(state, app, client, mockk(relaxed = true), mockk(relaxed = true))

            actions.handle(AuthMessage.OpenAuth(null))
            advanceUntilIdle()

            val snapshot = state.current()
            assertEquals(AuthSurface.AUTH, snapshot.surface)
            assertEquals("summary", snapshot.step)
            assertEquals("manual", snapshot.context)
            assertEquals(1, requested)
        }

    @Test
    fun `auth-close after open-auth without screen returns to the monitor`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = app(client, signInEnabled = true)
            val state = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = {})
            val actions = ProjectAuthActions(state, app, client, mockk(relaxed = true), mockk(relaxed = true))

            actions.handle(AuthMessage.OpenAuth(null))
            actions.handle(AuthMessage.AuthClose)
            advanceUntilIdle()

            assertEquals(AuthSurface.MONITOR, state.current().surface)
        }

    @Test
    fun `open-auth without screen while inactive keeps the monitor`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = app(client, signInEnabled = false)
            var requested = 0
            val state = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = { requested++ })
            val actions = ProjectAuthActions(state, app, client, mockk(relaxed = true), mockk(relaxed = true))

            actions.handle(AuthMessage.OpenAuth(null))
            advanceUntilIdle()

            assertEquals(AuthSurface.MONITOR, state.current().surface)
            assertEquals(0, requested)
        }
}
