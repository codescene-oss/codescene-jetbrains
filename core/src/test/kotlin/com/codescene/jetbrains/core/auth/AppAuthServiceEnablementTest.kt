package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.JsonRpcException
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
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
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppAuthServiceEnablementTest {
    private fun createStatus(state: String): JsonNode =
        RpcJson.objectNode().apply {
            put("state", state)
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
    fun `option off with auth-v1 sends no request on session start`() =
        runTest {
            val client = mockk<AuthClient>()
            val host =
                mockk<AuthHost> {
                    every { readSettings() } returns
                        AuthSettingsSnapshot(
                            signInEnabled = false,
                            serverUrl = "",
                            accessToken = "",
                        )
                    every { capabilities() } returns setOf("auth-v1")
                    every { logger } returns mockk(relaxed = true)
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            coVerify(exactly = 0) { client.configure(any(), any()) }
        }

    @Test
    fun `option off with auth-v1 sends no request on settings change`() =
        runTest {
            val client = mockk<AuthClient>()
            val host =
                mockk<AuthHost> {
                    every { readSettings() } returns
                        AuthSettingsSnapshot(
                            signInEnabled = false,
                            serverUrl = "",
                            accessToken = "",
                        )
                    every { capabilities() } returns setOf("auth-v1")
                    every { logger } returns mockk(relaxed = true)
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            val old = CodeSceneGlobalSettings(signInEnabled = false)
            val new = CodeSceneGlobalSettings(signInEnabled = false, signInServerUrl = "https://example.com")
            service.onSettingsChanged(old, new, tokenChanged = false)
            advanceTimeBy(600)
            advanceUntilIdle()

            coVerify(exactly = 0) { client.configure(any(), any()) }
        }

    @Test
    fun `option on without auth-v1 sends no request and publishes inactive`() =
        runTest {
            val client = mockk<AuthClient>()
            val host =
                mockk<AuthHost> {
                    every { readSettings() } returns
                        AuthSettingsSnapshot(
                            signInEnabled = true,
                            serverUrl = "",
                            accessToken = "",
                        )
                    every { capabilities() } returns emptySet()
                    every { logger } returns mockk(relaxed = true)
                }

            val service = createTestService(client, host, this)
            val states = mutableListOf<AppAuthState>()
            service.addListener { states.add(it) }

            service.onSessionStarted(1)
            advanceUntilIdle()

            coVerify(exactly = 0) { client.configure(any(), any()) }
            assertTrue(states.any { !it.active })
            coVerify(exactly = 0) { host.restartServer() }
        }

    @Test
    fun `option on with auth-v1 sends auth-configure with blank values converted to nulls`() =
        runTest {
            val client = mockk<AuthClient>()
            val configureResult = CompletableFuture.completedFuture(createStatus("signed-out"))
            coEvery { client.configure(null, null) } returns configureResult

            val host =
                mockk<AuthHost> {
                    every { readSettings() } returns
                        AuthSettingsSnapshot(
                            signInEnabled = true,
                            serverUrl = "  ",
                            accessToken = "",
                        )
                    every { capabilities() } returns setOf("auth-v1")
                    every { logger } returns mockk(relaxed = true)
                    every { logUsage(any(), any()) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            coVerify(exactly = 1) { client.configure(null, null) }
        }

    @Test
    fun `option on with auth-v1 applies the status after configure`() =
        runTest {
            val client = mockk<AuthClient>()
            val configureResult = CompletableFuture.completedFuture(createStatus("signed-out"))
            coEvery { client.configure(any(), any()) } returns configureResult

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

            val state = service.current()
            assertTrue(state.active)
            assertEquals("signed-out", state.status?.get("state")?.asText())
        }

    @Test
    fun `a new session sends auth-configure again`() =
        runTest {
            val client = mockk<AuthClient>()
            val configureResult = CompletableFuture.completedFuture(createStatus("signed-out"))
            coEvery { client.configure(any(), any()) } returns configureResult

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
            service.onSessionStarted(2)
            advanceUntilIdle()

            coVerify(exactly = 2) { client.configure(any(), any()) }
        }

    @Test
    fun `a failing auth-configure keeps the last status and logs only the code`() =
        runTest {
            val client = mockk<AuthClient>()
            val logger = mockk<ILogger>(relaxed = true)
            val host =
                mockk<AuthHost>(relaxed = true) {
                    every { readSettings() } returns
                        AuthSettingsSnapshot(signInEnabled = true, serverUrl = "", accessToken = "")
                    every { capabilities() } returns setOf("auth-v1")
                    every { this@mockk.logger } returns logger
                }
            coEvery {
                client.configure(
                    any(),
                    any(),
                )
            } returns CompletableFuture.completedFuture(createStatus("signed-out"))
            coEvery { client.listAccounts() } returns
                CompletableFuture.completedFuture(
                    RpcJson.mapper.createArrayNode(),
                )
            coEvery { client.listProjects() } returns
                CompletableFuture.completedFuture(
                    RpcJson.mapper.createArrayNode(),
                )

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            val failure =
                JsonRpcException(
                    -32803,
                    "cannot reach https://codescene.example.com?token=secret",
                    dataCode = "auth/network",
                )
            coEvery { client.configure(any(), any()) } returns CompletableFuture.failedFuture(failure)
            service.onSessionStarted(2)
            advanceUntilIdle()

            assertEquals(
                "signed-out",
                service
                    .current()
                    .status
                    ?.get("state")
                    ?.asText(),
            )
            verify { logger.warn("[auth] auth-configure failed code=auth/network") }
            verify(exactly = 0) { logger.warn(match { it.contains("http") }) }
            verify(exactly = 0) { logger.error(any()) }
        }
}
