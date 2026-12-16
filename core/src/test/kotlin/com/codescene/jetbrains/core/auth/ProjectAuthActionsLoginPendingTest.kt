package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthActionsLoginPendingTest {
    private val bundle = ContractBundle.default

    private fun createActions(
        client: AuthClient = stubbedAuthClient(bundle),
        app: AppAuthService,
        state: ProjectAuthState,
        host: AuthProjectHost = mockk(relaxed = true),
    ): ProjectAuthActions = ProjectAuthActions(state, app, client, host, mockk(relaxed = true))

    private fun createApp(
        client: AuthClient = stubbedAuthClient(bundle),
        host: AuthHost,
        testScope: TestScope,
    ): AppAuthService {
        val dispatcher = StandardTestDispatcher(testScope.testScheduler)
        val scope = TestScope(dispatcher)
        return AppAuthService(client, host, scope)
    }

    private fun createState(
        app: AppAuthService,
        client: AuthClient = stubbedAuthClient(bundle),
    ): ProjectAuthState = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = {})

    private fun activeApp(
        client: AuthClient,
        testScope: TestScope,
    ): AppAuthService {
        val host =
            mockk<AuthHost> {
                every { readSettings() } returns
                    AuthSettingsSnapshot(
                        signInEnabled = true,
                        serverUrl = "",
                        accessToken = "",
                    )
                every { capabilities() } returns setOf("auth-v1")
                every { logger } returns mockk(relaxed = true)
                coEvery { ensureSession() } returns Unit
                coEvery { restartServer() } returns Unit
                every { openExternal(any()) } returns Unit
                every { logUsage(any(), any()) } returns Unit
            }

        val app = createApp(client, host, testScope)
        app.start()
        testScope.advanceUntilIdle()

        every { client.configure(any(), any()) } returns
            CompletableFuture.completedFuture(bundle.fixture("auth-status", "signed-in"))

        app.onSessionStarted(1)
        testScope.advanceUntilIdle()

        return app
    }

    private fun pending(): JsonNode = bundle.fixture("login-pending", "full")

    private fun pendingUrl(): String = pending().get("authorize-url").asText()

    @Test
    fun `sign-in opens the authorize-url of the auth-login result`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            every { client.login() } returns CompletableFuture.completedFuture(pending())
            val app = activeApp(client, this)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, createState(app, client), host)

            actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()

            verify(exactly = 1) { host.openExternal(pendingUrl()) }
        }

    @Test
    fun `a superseded sign-in cancels the login-id of the auth-login result`() =
        runTest {
            val first = CompletableFuture<JsonNode>()
            val client = stubbedAuthClient(bundle)
            every { client.login() } returnsMany listOf(first, CompletableFuture.completedFuture(pending()))
            val app = activeApp(client, this)
            val host1 = mockk<AuthProjectHost>(relaxed = true)
            val actions1 = createActions(client, app, createState(app, client), host1)
            val actions2 = createActions(client, app, createState(app, client), mockk(relaxed = true))

            actions1.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()
            actions2.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()
            first.complete(pending())
            advanceUntilIdle()

            verify(exactly = 1) { client.cancelLogin(pending().get("login-id").asText()) }
            verify(exactly = 0) { host1.openExternal(any()) }
        }

    @Test
    fun `re-authorize opens the authorize-url of the auth-reauthorize result`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            every { client.reauthorize() } returns CompletableFuture.completedFuture(pending())
            val app = activeApp(client, this)
            app.onNotification(
                "cs-ide/authStatusChanged",
                bundle.fixture("auth-status", "signed-in-reauthorize-needed"),
            )
            advanceUntilIdle()
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, createState(app, client), host)

            actions.handle(AuthMessage.AuthReauthorize)
            advanceUntilIdle()

            verify(exactly = 1) { host.openExternal(pendingUrl()) }
        }
}
