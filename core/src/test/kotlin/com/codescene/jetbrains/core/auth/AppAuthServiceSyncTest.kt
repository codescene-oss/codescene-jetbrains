package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.JsonRpcException
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contracts.ILogger
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppAuthServiceSyncTest {
    private fun createStatus(
        state: String,
        accountId: String = "acc-1",
    ): JsonNode =
        RpcJson.objectNode().apply {
            put("state", state)
            if (state == "signed-in") {
                putObject("server").put("url", "https://codescene.io")
                putObject("user").put("id", "user-1")
                putObject("account").put("id", accountId)
                put("credential-source", "oauth")
            }
        }

    private fun createTestService(
        client: AuthClient = mockk(relaxed = true),
        host: AuthHost = mockk(relaxed = true),
        testScope: TestScope,
    ): AppAuthService {
        val dispatcher = StandardTestDispatcher(testScope.testScheduler)
        val scope = TestScope(dispatcher)
        return AppAuthService(client, host, scope)
    }

    @Test
    fun `sync applies the status and reports an account switch`() =
        runTest {
            val client = mockk<AuthClient>()
            val configResult = CompletableFuture.completedFuture(createStatus("signed-in", "acc-1"))
            val syncResult = CompletableFuture.completedFuture(createStatus("signed-in", "acc-2"))
            coEvery { client.configure(any(), any()) } returns configResult
            coEvery { client.listAccounts() } returns CompletableFuture.completedFuture(RpcJson.objectNode())
            coEvery { client.listProjects() } returns CompletableFuture.completedFuture(RpcJson.objectNode())
            coEvery { client.syncAccount(any()) } returns syncResult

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
                    every { logUsage(any(), any()) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            val repo = AuthRepoRef("/repo", "repo")
            val switched = service.syncAccount(repo)
            advanceUntilIdle()

            assertTrue(switched)
            coVerify { client.syncAccount("/repo") }
        }

    @Test
    fun `method not found disables sync, second call sends nothing, new session enables it again`() =
        runTest {
            val client = mockk<AuthClient>()
            val configResult = CompletableFuture.completedFuture(createStatus("signed-in"))
            coEvery { client.configure(any(), any()) } returns configResult
            coEvery { client.listAccounts() } returns CompletableFuture.completedFuture(RpcJson.objectNode())
            coEvery { client.listProjects() } returns CompletableFuture.completedFuture(RpcJson.objectNode())
            coEvery { client.syncAccount(any()) } returns
                CompletableFuture.failedFuture(
                    JsonRpcException(-32601, "Method not found", null),
                )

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
                    every { logUsage(any(), any()) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            val repo = AuthRepoRef("/repo", "repo")
            val switched1 = service.syncAccount(repo)
            advanceUntilIdle()

            assertFalse(switched1)
            coVerify(exactly = 1) { client.syncAccount(any()) }

            val switched2 = service.syncAccount(repo)
            advanceUntilIdle()

            assertFalse(switched2)
            coVerify(exactly = 1) { client.syncAccount(any()) }

            service.onSessionStarted(2)
            advanceUntilIdle()

            val syncResult = CompletableFuture.completedFuture(createStatus("signed-in"))
            coEvery { client.syncAccount(any()) } returns syncResult

            val switched3 = service.syncAccount(repo)
            advanceUntilIdle()

            assertFalse(switched3)
            coVerify(exactly = 2) { client.syncAccount(any()) }
        }

    @Test
    fun `a generic failure is logged with its code and keeps sync on`() =
        runTest {
            val client = mockk<AuthClient>()
            val configResult = CompletableFuture.completedFuture(createStatus("signed-in"))
            coEvery { client.configure(any(), any()) } returns configResult
            coEvery { client.listAccounts() } returns CompletableFuture.completedFuture(RpcJson.objectNode())
            coEvery { client.listProjects() } returns CompletableFuture.completedFuture(RpcJson.objectNode())
            coEvery { client.syncAccount(any()) } returns
                CompletableFuture.failedFuture(
                    JsonRpcException(-32803, "RPC error", null, "auth/network"),
                )

            val logger = mockk<ILogger>(relaxed = true)
            val host =
                mockk<AuthHost> {
                    every { readSettings() } returns
                        AuthSettingsSnapshot(
                            signInEnabled = true,
                            serverUrl = "",
                            accessToken = "",
                        )
                    every { capabilities() } returns setOf("auth-v1")
                    every { this@mockk.logger } returns logger
                    every { logUsage(any(), any()) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            val repo = AuthRepoRef("/repo", "repo")
            val switched = service.syncAccount(repo)
            advanceUntilIdle()

            assertFalse(switched)
            val errorSlot = slot<String>()
            io.mockk.verify { logger.warn(capture(errorSlot)) }
            assertTrue(errorSlot.captured.contains("auth-sync-account failed code=auth/network"))

            coEvery { client.syncAccount(any()) } returns CompletableFuture.completedFuture(createStatus("signed-in"))
            val switched2 = service.syncAccount(repo)
            advanceUntilIdle()

            assertFalse(switched2)
            coVerify(exactly = 2) { client.syncAccount(any()) }
        }

    @Test
    fun `a project registered after the key loaded still gets its link loaded`() =
        runTest {
            val client = mockk<AuthClient>()
            val configResult = CompletableFuture.completedFuture(createStatus("signed-in"))
            coEvery { client.configure(any(), any()) } returns configResult
            coEvery { client.listAccounts() } returns CompletableFuture.completedFuture(RpcJson.objectNode())
            coEvery { client.listProjects() } returns CompletableFuture.completedFuture(RpcJson.objectNode())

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
                    every { logUsage(any(), any()) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            var appStateChangedCount = 0
            var loadLinkForKey: String? = null
            val project =
                object : ProjectAuthPort {
                    override fun onAppStateChanged() {
                        appStateChangedCount++
                    }

                    override fun armSignInSync() {}

                    override fun repo(): AuthRepoRef = AuthRepoRef("/repo", "repo")

                    override suspend fun loadLinkFor(key: String) {
                        loadLinkForKey = key
                    }
                }

            service.register(project)
            advanceUntilIdle()

            assertTrue(appStateChangedCount > 0)
            assertTrue(loadLinkForKey != null)
        }
}
