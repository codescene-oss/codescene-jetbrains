package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.util.TelemetryEvents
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
class ProjectAuthActionsSelectAccountTest {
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

    @Test
    fun `selectAccount returning login opens it and logs started`() =
        runTest {
            val resultWithLogin =
                RpcJson.objectNode().apply {
                    put("state", "signing-in")
                    putObject("login").apply {
                        put("login-id", "login-1")
                        put("authorize-url", "https://example.com/authorize")
                    }
                }

            val client = stubbedAuthClient(bundle)
            every { client.selectAccount("account-1") } returns
                CompletableFuture.completedFuture(resultWithLogin)

            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.SelectAccount("account-1"))
            advanceUntilIdle()

            verify { host.openExternal("https://example.com/authorize") }
            verify { host.logUsage(TelemetryEvents.AUTH_SIGN_IN_STARTED, emptyMap()) }
        }

    @Test
    fun `selectAccount during manual-account ends at done`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            every { client.selectAccount("account-1") } returns
                CompletableFuture.completedFuture(bundle.fixture("auth-status", "signed-in"))

            val app = activeApp(client, this)
            val state = createState(app, client)
            state.startFlow(FlowKind.MANUAL_ACCOUNT)

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.SelectAccount("account-1"))
            advanceUntilIdle()

            val snapshot = state.current()
            assert(snapshot.step == "summary")
        }
}
