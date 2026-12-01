package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppAuthServiceRegistrationTest {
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
    fun `a closed registration receives no more changes`() =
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
            val project =
                object : ProjectAuthPort {
                    override fun onAppStateChanged() {
                        appStateChangedCount++
                    }

                    override fun armSignInSync() {}

                    override fun repo(): AuthRepoRef? = null

                    override suspend fun loadLinkFor(key: String) {}
                }

            val registration = service.register(project)
            advanceUntilIdle()
            val countAfterRegistration = appStateChangedCount

            registration.close()

            val old = CodeSceneGlobalSettings(signInEnabled = true)
            val new = CodeSceneGlobalSettings(signInEnabled = true)
            service.onSettingsChanged(old, new, tokenChanged = true)
            advanceUntilIdle()

            assertEquals(countAfterRegistration, appStateChangedCount)
        }

    @Test
    fun `retry calls auth-status and applies it with reload`() =
        runTest {
            val client = mockk<AuthClient>()
            val configResult = CompletableFuture.completedFuture(createStatus("signed-in"))
            val retryResult = CompletableFuture.completedFuture(createStatus("signed-in", "acc-2"))
            coEvery { client.configure(any(), any()) } returns configResult
            coEvery { client.status() } returns retryResult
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

            service.retry()
            advanceUntilIdle()

            coVerify { client.status() }
            coVerify(atLeast = 1) { client.listAccounts() }
        }
}
