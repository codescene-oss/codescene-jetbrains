package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.util.TelemetryEvents
import io.mockk.coEvery
import io.mockk.coVerify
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
class ProjectAuthActionsBrowserTest {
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

    private fun inactiveApp(testScope: TestScope): AppAuthService {
        val client = stubbedAuthClient(bundle)
        val host =
            mockk<AuthHost> {
                every { readSettings() } returns
                    AuthSettingsSnapshot(
                        signInEnabled = false,
                        serverUrl = "",
                        accessToken = "",
                    )
                every { capabilities() } returns emptySet()
                every { logger } returns mockk(relaxed = true)
            }
        return createApp(client, host, testScope)
    }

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
    fun `removeAccessToken writes null and logs`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthRemoveAccessToken)
            advanceUntilIdle()

            verify { host.writeAccessToken(null) }
            verify { host.logUsage(TelemetryEvents.AUTH_PAT_REMOVED, emptyMap()) }
        }

    @Test
    fun `openPatPage uses server pat-url`() =
        runTest {
            val status =
                RpcJson.objectNode().apply {
                    put("state", "signed-in")
                    putObject("server").apply {
                        put("pat-url", "https://example.com/pat")
                    }
                }

            val client = stubbedAuthClient(bundle)
            val app = activeApp(client, this)
            app.onNotification("cs-ide/authStatusChanged", status)
            advanceUntilIdle()

            val state = createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthOpenPatPage)
            advanceUntilIdle()

            verify { host.openExternal("https://example.com/pat") }
        }

    @Test
    fun `reauthorize without reauthorize-needed is no-op`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthReauthorize)
            advanceUntilIdle()

            coVerify(exactly = 0) { client.reauthorize() }
        }

    @Test
    fun `reauthorize with reauthorize-needed logs started and opens URL`() =
        runTest {
            val statusWithReauth =
                RpcJson.objectNode().apply {
                    put("state", "signed-in")
                    put("reauthorize-needed", true)
                }

            val reauthorizeResult =
                RpcJson.objectNode().apply {
                    put("state", "signing-in")
                    put("reauthorize-needed", true)
                    putObject("login").apply {
                        put("login-id", "reauth-1")
                        put("authorize-url", "https://example.com/reauthorize")
                    }
                }

            val client = stubbedAuthClient(bundle)
            every { client.reauthorize() } returns CompletableFuture.completedFuture(reauthorizeResult)

            val app = activeApp(client, this)
            app.onNotification("cs-ide/authStatusChanged", statusWithReauth)
            advanceUntilIdle()

            val state = createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthReauthorize)
            advanceUntilIdle()

            verify { host.logUsage(TelemetryEvents.AUTH_REAUTHORIZE_STARTED, emptyMap()) }
            verify { host.openExternal("https://example.com/reauthorize") }
        }

    @Test
    fun `reauthorize failure logs failed`() =
        runTest {
            val statusWithReauth =
                RpcJson.objectNode().apply {
                    put("state", "signed-in")
                    put("reauthorize-needed", true)
                }

            val client = stubbedAuthClient(bundle)
            val exception =
                com.codescene.jetbrains.core.cli.JsonRpcException(
                    rpcCode = -32803,
                    message = "Reauth failed",
                    dataCode = "auth/expired",
                )
            every { client.reauthorize() } returns CompletableFuture.failedFuture(exception)

            val app = activeApp(client, this)
            app.onNotification("cs-ide/authStatusChanged", statusWithReauth)
            advanceUntilIdle()

            val state = createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            try {
                actions.handle(AuthMessage.AuthReauthorize)
                advanceUntilIdle()
            } catch (e: Exception) {
            }

            verify {
                host.logUsage(
                    TelemetryEvents.AUTH_REAUTHORIZE_FAILED,
                    mapOf("error-code" to "auth/expired"),
                )
            }
        }

    @Test
    fun `sign-out logs auth-sign-out`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            every { client.logout() } returns
                CompletableFuture.completedFuture(bundle.fixture("auth-status", "signed-out"))

            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthSignOut)
            advanceUntilIdle()

            verify { host.logUsage(TelemetryEvents.AUTH_SIGN_OUT, emptyMap()) }
        }
}
