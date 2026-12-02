package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle

@OptIn(ExperimentalCoroutinesApi::class)
internal object ProjectAuthActionsTestFixture {
    fun createActions(
        client: AuthClient,
        app: AppAuthService,
        state: ProjectAuthState,
        host: AuthProjectHost = mockk(relaxed = true),
        bundle: ContractBundle = ContractBundle.default,
    ): ProjectAuthActions = ProjectAuthActions(state, app, client, host, mockk(relaxed = true))

    fun createApp(
        client: AuthClient,
        host: AuthHost,
        testScope: TestScope,
    ): AppAuthService {
        val dispatcher = StandardTestDispatcher(testScope.testScheduler)
        val scope = TestScope(dispatcher)
        return AppAuthService(client, host, scope)
    }

    fun createState(
        app: AppAuthService,
        client: AuthClient,
    ): ProjectAuthState = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = {})

    fun activeApp(
        client: AuthClient,
        testScope: TestScope,
        bundle: ContractBundle = ContractBundle.default,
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

    fun authStatus(
        state: String,
        errorCode: String? = null,
    ): JsonNode =
        RpcJson.objectNode().apply {
            put("state", state)
            if (errorCode != null) putObject("error").put("code", errorCode)
        }
}
