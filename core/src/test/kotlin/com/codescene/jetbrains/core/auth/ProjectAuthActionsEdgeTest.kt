package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.JsonRpcException
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.util.TelemetryEvents
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.TextNode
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthActionsEdgeTest {
    private val bundle = ContractBundle.default
    private val client: AuthClient = stubbedAuthClient(bundle)
    private val projectHost = mockk<AuthProjectHost>(relaxed = true)
    private val actionsLogger = mockk<ILogger>(relaxed = true)
    private val appLogger = mockk<ILogger>(relaxed = true)
    private val networkError = JsonRpcException(rpcCode = -32803, message = "x", dataCode = "auth/network")
    private val cancelFailure = CompletableFuture.failedFuture<JsonNode>(networkError)

    private val loginStatus: JsonNode =
        RpcJson.objectNode().apply {
            put("state", "signing-in")
            putObject("login").apply {
                put("login-id", "login-1")
                put("authorize-url", "https://example.com/authorize")
            }
        }

    private val loginPending: JsonNode =
        RpcJson.objectNode().apply {
            put("login-id", "login-1")
            put("authorize-url", "https://example.com/authorize")
        }

    private class Fixture(
        val app: AppAuthService,
        val state: ProjectAuthState,
        val actions: ProjectAuthActions,
    )

    private fun TestScope.activeFixture(): Fixture {
        val host =
            mockk<AuthHost>(relaxed = true) {
                every { readSettings() } returns
                    AuthSettingsSnapshot(
                        signInEnabled = true,
                        serverUrl = "",
                        accessToken = "",
                    )
                every { capabilities() } returns setOf("auth-v1")
                every { logger } returns appLogger
                coEvery { ensureSession() } returns Unit
                coEvery { restartServer() } returns Unit
            }
        val app = AppAuthService(client, host, TestScope(StandardTestDispatcher(testScheduler)))
        app.onSessionStarted(1)
        advanceUntilIdle()
        val state = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = {})
        return Fixture(app, state, ProjectAuthActions(state, app, client, projectHost, actionsLogger))
    }

    @Test
    fun `closeAuth swallows a failing cancel of the pending login`() =
        runTest {
            val fixture = activeFixture()
            fixture.app.applyExternalStatus(loginStatus)
            fixture.state.startFlow(FlowKind.SIGN_IN)
            every { client.cancelLogin("login-1") } returns cancelFailure

            fixture.actions.handle(AuthMessage.AuthClose)
            advanceUntilIdle()

            verify(exactly = 1) { client.cancelLogin("login-1") }
            verify(exactly = 0) { actionsLogger.warn(any(), any()) }
            assertEquals(AuthSurface.MONITOR, fixture.state.current().surface)
        }

    @Test
    fun `signIn cancels a login that completes after the epoch moved and ignores cancel failure`() =
        runTest {
            val fixture = activeFixture()
            val pending = CompletableFuture<JsonNode>()
            every { client.login() } returns pending
            every { client.cancelLogin("login-1") } returns cancelFailure

            fixture.actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()
            fixture.app.bumpLoginEpoch()
            pending.complete(loginPending)
            advanceUntilIdle()

            verify(exactly = 1) { client.cancelLogin("login-1") }
            verify(exactly = 0) { projectHost.openExternal(any()) }
            verify(exactly = 0) { actionsLogger.warn(any(), any()) }
        }

    @Test
    fun `selectAccount cancels a stale login and ignores cancel failure`() =
        runTest {
            val fixture = activeFixture()
            val pending = CompletableFuture<JsonNode>()
            every { client.selectAccount("account-1") } returns pending
            every { client.cancelLogin("login-1") } returns cancelFailure

            fixture.actions.handle(AuthMessage.SelectAccount("account-1"))
            advanceUntilIdle()
            fixture.app.bumpLoginEpoch()
            pending.complete(loginStatus)
            advanceUntilIdle()

            verify(exactly = 1) { client.cancelLogin("login-1") }
            verify(exactly = 0) { projectHost.openExternal(any()) }
            verify(exactly = 0) { projectHost.logUsage(TelemetryEvents.AUTH_SIGN_IN_STARTED, any()) }
        }

    @Test
    fun `retry asks the server for the current status`() =
        runTest {
            val fixture = activeFixture()

            fixture.actions.handle(AuthMessage.AuthRetry)
            advanceUntilIdle()

            verify(exactly = 1) { client.status() }
        }

    @Test
    fun `retry logs the error code when the status request fails`() =
        runTest {
            val fixture = activeFixture()
            every { client.status() } returns cancelFailure

            fixture.actions.handle(AuthMessage.AuthRetry)
            advanceUntilIdle()

            verify(exactly = 1) { appLogger.warn("[auth] auth-status failed code=auth/network", any()) }
            verify(exactly = 0) { actionsLogger.warn(any(), any()) }
        }

    @Test
    fun `linkProject with a non-object result clears the link and ends manual-project`() =
        runTest {
            val fixture = activeFixture()
            every { client.setProjectLink("/repo", "7") } returns CompletableFuture.completedFuture(TextNode("ok"))
            fixture.state.setRepo(AuthRepoRef("/repo", "repo"))
            advanceUntilIdle()
            fixture.state.startFlow(FlowKind.MANUAL_PROJECT)

            fixture.actions.handle(AuthMessage.LinkProject("7"))
            advanceUntilIdle()

            val snapshot = fixture.state.current()
            assertNull(snapshot.linkedProject)
            assertEquals("summary", snapshot.step)
            verify(exactly = 1) { client.setProjectLink("/repo", "7") }
        }
}
