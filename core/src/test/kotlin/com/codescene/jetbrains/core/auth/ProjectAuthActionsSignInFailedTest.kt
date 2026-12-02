package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.util.TelemetryEvents
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthActionsSignInFailedTest {
    private val bundle = ContractBundle.default

    @Test
    fun `login RPC failure after signing-in emits sign-in-failed once`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val login = CompletableFuture<JsonNode>()
            every { client.login() } returns login

            val appUsages = mutableListOf<String>()
            val app = ProjectAuthActionsTestFixture.activeApp(client, this, bundle) { appUsages.add(it) }
            val state = ProjectAuthActionsTestFixture.createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = ProjectAuthActionsTestFixture.createActions(client, app, state, host, bundle)

            actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()

            app.applyExternalStatus(ProjectAuthActionsTestFixture.authStatus("signing-in"))
            login.completeExceptionally(
                com.codescene.jetbrains.core.cli.JsonRpcException(-32803, "x", dataCode = "auth/network"),
            )
            app.applyExternalStatus(ProjectAuthActionsTestFixture.authStatus("signed-out", "auth/network"))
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
            val app = ProjectAuthActionsTestFixture.activeApp(client, this, bundle) { appUsages.add(it) }
            val state = ProjectAuthActionsTestFixture.createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = ProjectAuthActionsTestFixture.createActions(client, app, state, host, bundle)

            actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()
            app.applyExternalStatus(ProjectAuthActionsTestFixture.authStatus("signed-out", "auth/network"))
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
            val app = ProjectAuthActionsTestFixture.activeApp(client, this, bundle) { appUsages.add(it) }
            app.applyExternalStatus(ProjectAuthActionsTestFixture.authStatus("signing-in"))
            val state = ProjectAuthActionsTestFixture.createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = ProjectAuthActionsTestFixture.createActions(client, app, state, host, bundle)

            actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()
            app.applyExternalStatus(ProjectAuthActionsTestFixture.authStatus("signed-out", "auth/network"))
            advanceUntilIdle()

            assertEquals(1, appUsages.count { it == TelemetryEvents.AUTH_SIGN_IN_FAILED })
            verify(exactly = 0) { host.logUsage(TelemetryEvents.AUTH_SIGN_IN_FAILED, any()) }
        }
}
