package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.util.TelemetryEvents
import com.fasterxml.jackson.databind.JsonNode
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
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthActionsSignInTest {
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
        onUsage: (String) -> Unit = {},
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
                every { logUsage(any(), any()) } answers { onUsage(firstArg()) }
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
    fun `sign-in sends auth-login opens URL and logs started`() =
        runTest {
            val loginStatus =
                RpcJson.objectNode().apply {
                    put("login-id", "login-1")
                    put("authorize-url", "https://example.com/authorize")
                }

            val client = stubbedAuthClient(bundle)
            every { client.login() } returns CompletableFuture.completedFuture(loginStatus)

            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()

            coVerify { client.login() }
            verify { host.openExternal("https://example.com/authorize") }
            verify { host.logUsage(TelemetryEvents.AUTH_SIGN_IN_STARTED, emptyMap()) }
        }

    @Test
    fun `newer sign-in from second project cancels older login without opening`() =
        runTest {
            val loginStatus1 =
                RpcJson.objectNode().apply {
                    put("login-id", "login-1")
                    put("authorize-url", "https://example.com/authorize")
                }

            val loginStatus2 =
                RpcJson.objectNode().apply {
                    put("login-id", "login-2")
                    put("authorize-url", "https://example.com/authorize2")
                }

            val client = stubbedAuthClient(bundle)
            val firstLogin = CompletableFuture<JsonNode>()
            every { client.login() } returnsMany
                listOf(
                    firstLogin,
                    CompletableFuture.completedFuture(loginStatus2),
                )
            every { client.cancelLogin(any()) } returns
                CompletableFuture.completedFuture(bundle.fixture("auth-status", "signed-out"))

            val app = activeApp(client, this)
            val state1 = createState(app, client)
            val state2 = createState(app, client)

            val host1 = mockk<AuthProjectHost>(relaxed = true)
            val host2 = mockk<AuthProjectHost>(relaxed = true)
            val actions1 = createActions(client, app, state1, host1)
            val actions2 = createActions(client, app, state2, host2)

            actions1.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()

            actions2.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()

            firstLogin.complete(loginStatus1)
            advanceUntilIdle()

            coVerify { client.cancelLogin("login-1") }
            verify(exactly = 0) { host1.openExternal("https://example.com/authorize") }
            verify { host2.openExternal("https://example.com/authorize2") }
        }

    @Test
    fun `close during login cancels the login`() =
        runTest {
            val loginStatus =
                RpcJson.objectNode().apply {
                    put("state", "signing-in")
                    putObject("login").apply {
                        put("login-id", "login-1")
                        put("authorize-url", "https://example.com/authorize")
                    }
                }

            val client = stubbedAuthClient(bundle)
            every { client.login() } returns CompletableFuture.completedFuture(loginStatus)
            every { client.cancelLogin("login-1") } returns
                CompletableFuture.completedFuture(bundle.fixture("auth-status", "signed-out"))

            val app = activeApp(client, this)
            val state = createState(app, client)

            val app2 = app
            app2.onNotification("cs-ide/authStatusChanged", loginStatus)
            advanceUntilIdle()

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthClose)
            advanceUntilIdle()

            coVerify { client.cancelLogin("login-1") }
        }

    @Test
    fun `non-http authorize-url is not opened`() =
        runTest {
            val loginStatus =
                RpcJson.objectNode().apply {
                    put("state", "signing-in")
                    putObject("login").apply {
                        put("login-id", "login-1")
                        put("authorize-url", "javascript:alert(1)")
                    }
                }

            val client = stubbedAuthClient(bundle)
            every { client.login() } returns CompletableFuture.completedFuture(loginStatus)

            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()

            verify(exactly = 0) { host.openExternal(any()) }
        }

    @Test
    fun `login failure logs failed with code`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val exception =
                com.codescene.jetbrains.core.cli.JsonRpcException(
                    rpcCode = -32803,
                    message = "Auth failed",
                    dataCode = "auth/network",
                )
            every { client.login() } returns CompletableFuture.failedFuture(exception)

            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            try {
                actions.handle(AuthMessage.AuthSignIn)
                advanceUntilIdle()
            } catch (e: Exception) {
            }

            verify {
                host.logUsage(
                    TelemetryEvents.AUTH_SIGN_IN_FAILED,
                    mapOf("error-code" to "auth/network"),
                )
            }
        }

    private fun authStatus(
        state: String,
        errorCode: String? = null,
    ): JsonNode =
        RpcJson.objectNode().apply {
            put("state", state)
            if (errorCode != null) putObject("error").put("code", errorCode)
        }

    @Test
    fun `login RPC failure after signing-in emits sign-in-failed once`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val login = CompletableFuture<JsonNode>()
            every { client.login() } returns login

            val appUsages = mutableListOf<String>()
            val app = activeApp(client, this) { appUsages.add(it) }
            val state = createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()

            app.applyExternalStatus(authStatus("signing-in"))
            login.completeExceptionally(
                com.codescene.jetbrains.core.cli.JsonRpcException(-32803, "x", dataCode = "auth/network"),
            )
            app.applyExternalStatus(authStatus("signed-out", "auth/network"))
            advanceUntilIdle()

            assertEquals(1, appUsages.count { it == TelemetryEvents.AUTH_SIGN_IN_FAILED })
            verify(exactly = 0) { host.logUsage(TelemetryEvents.AUTH_SIGN_IN_FAILED, any()) }
        }

    @Test
    fun `login RPC failure without signing-in emits sign-in-failed once`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val exception =
                com.codescene.jetbrains.core.cli.JsonRpcException(
                    rpcCode = -32803,
                    message = "Auth failed",
                    dataCode = "auth/network",
                )
            every { client.login() } returns CompletableFuture.failedFuture(exception)

            val appUsages = mutableListOf<String>()
            val app = activeApp(client, this) { appUsages.add(it) }
            val state = createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()
            app.applyExternalStatus(authStatus("signed-out", "auth/network"))
            advanceUntilIdle()

            assertEquals(0, appUsages.count { it == TelemetryEvents.AUTH_SIGN_IN_FAILED })
            verify(exactly = 1) {
                host.logUsage(TelemetryEvents.AUTH_SIGN_IN_FAILED, mapOf("error-code" to "auth/network"))
            }
        }

    @Test
    fun `login RPC failure while reusing a pending login emits sign-in-failed once`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val exception =
                com.codescene.jetbrains.core.cli.JsonRpcException(
                    rpcCode = -32803,
                    message = "Auth failed",
                    dataCode = "auth/network",
                )
            every { client.login() } returns CompletableFuture.failedFuture(exception)

            val appUsages = mutableListOf<String>()
            val app = activeApp(client, this) { appUsages.add(it) }
            app.applyExternalStatus(authStatus("signing-in"))
            val state = createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()
            app.applyExternalStatus(authStatus("signed-out", "auth/network"))
            advanceUntilIdle()

            assertEquals(1, appUsages.count { it == TelemetryEvents.AUTH_SIGN_IN_FAILED })
            verify(exactly = 0) { host.logUsage(TelemetryEvents.AUTH_SIGN_IN_FAILED, any()) }
        }

    @Test
    fun `openBrowserAgain reopens URL`() =
        runTest {
            val status =
                RpcJson.objectNode().apply {
                    put("state", "signing-in")
                    putObject("login").apply {
                        put("login-id", "login-1")
                        put("authorize-url", "https://example.com/authorize")
                    }
                }

            val client = stubbedAuthClient(bundle)
            val app = activeApp(client, this)

            app.onNotification("cs-ide/authStatusChanged", status)
            advanceUntilIdle()

            val state = createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthOpenBrowserAgain)
            advanceUntilIdle()

            verify { host.openExternal("https://example.com/authorize") }
        }
}
