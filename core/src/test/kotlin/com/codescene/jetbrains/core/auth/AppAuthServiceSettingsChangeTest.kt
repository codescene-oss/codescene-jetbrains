package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppAuthServiceSettingsChangeTest {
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
    fun `a URL or token change sends configure again after 500 ms`() =
        runTest {
            val client = mockk<AuthClient>()
            val configureResult = CompletableFuture.completedFuture(createStatus("signed-out"))
            coEvery { client.configure(any(), any()) } returns configureResult

            var currentUrl = ""
            val host =
                mockk<AuthHost> {
                    every { readSettings() } answers {
                        AuthSettingsSnapshot(
                            signInEnabled = true,
                            serverUrl = currentUrl,
                            accessToken = "",
                        )
                    }
                    every { capabilities() } returns setOf("auth-v1")
                    every { logger } returns mockk(relaxed = true)
                    every { logUsage(any(), any()) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            currentUrl = "https://example.com"
            val old = CodeSceneGlobalSettings(signInEnabled = true)
            val new = CodeSceneGlobalSettings(signInEnabled = true, signInServerUrl = "https://example.com")
            service.onSettingsChanged(old, new, tokenChanged = false)
            advanceTimeBy(500)
            advanceUntilIdle()

            coVerify(exactly = 2) { client.configure(any(), any()) }
        }

    @Test
    fun `two URL changes 100 ms apart send exactly one configure`() =
        runTest {
            val client = mockk<AuthClient>()
            val configureResult = CompletableFuture.completedFuture(createStatus("signed-out"))
            coEvery { client.configure(any(), any()) } returns configureResult

            var currentUrl = ""
            val host =
                mockk<AuthHost> {
                    every { readSettings() } answers {
                        AuthSettingsSnapshot(
                            signInEnabled = true,
                            serverUrl = currentUrl,
                            accessToken = "",
                        )
                    }
                    every { capabilities() } returns setOf("auth-v1")
                    every { logger } returns mockk(relaxed = true)
                    every { logUsage(any(), any()) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            currentUrl = "https://example1.com"
            val settings1 = CodeSceneGlobalSettings(signInEnabled = true, signInServerUrl = "https://example1.com")
            service.onSettingsChanged(CodeSceneGlobalSettings(signInEnabled = true), settings1, tokenChanged = false)
            advanceTimeBy(100)

            currentUrl = "https://example2.com"
            val settings2 = CodeSceneGlobalSettings(signInEnabled = true, signInServerUrl = "https://example2.com")
            service.onSettingsChanged(settings1, settings2, tokenChanged = false)
            advanceTimeBy(500)
            advanceUntilIdle()

            coVerify(exactly = 2) { client.configure(any(), any()) }
        }

    @Test
    fun `off after on publishes inactive and calls restartServer once`() =
        runTest {
            val client = mockk<AuthClient>()
            val configureResult = CompletableFuture.completedFuture(createStatus("signed-out"))
            coEvery { client.configure(any(), any()) } returns configureResult

            var enabled = true
            val host =
                mockk<AuthHost> {
                    every { readSettings() } answers {
                        AuthSettingsSnapshot(
                            signInEnabled = enabled,
                            serverUrl = "",
                            accessToken = "",
                        )
                    }
                    every { capabilities() } returns setOf("auth-v1")
                    every { logger } returns mockk(relaxed = true)
                    every { logUsage(any(), any()) } returns Unit
                    coEvery { restartServer() } returns Unit
                }

            val service = createTestService(client, host, this)
            val states = mutableListOf<AppAuthState>()
            service.addListener { states.add(it) }

            service.onSessionStarted(1)
            advanceUntilIdle()

            enabled = false
            val old = CodeSceneGlobalSettings(signInEnabled = true)
            val new = CodeSceneGlobalSettings(signInEnabled = false)
            service.onSettingsChanged(old, new, tokenChanged = false)
            advanceTimeBy(500)
            advanceUntilIdle()

            coVerify(exactly = 1) { host.restartServer() }
            assertTrue(states.any { !it.active })
        }

    @Test
    fun `a failing restart is logged and not thrown`() =
        runTest {
            val client = mockk<AuthClient>()
            val configureResult = CompletableFuture.completedFuture(createStatus("signed-out"))
            coEvery { client.configure(any(), any()) } returns configureResult

            var enabled = true
            val logger = mockk<ILogger>(relaxed = true)
            val host = mockk<AuthHost>()
            every { host.readSettings() } answers {
                AuthSettingsSnapshot(
                    signInEnabled = enabled,
                    serverUrl = "",
                    accessToken = "",
                )
            }
            every { host.capabilities() } returns setOf("auth-v1")
            every { host.logger } returns logger
            every { host.logUsage(any(), any()) } returns Unit
            coEvery { host.restartServer() } throws RuntimeException("restart failed")

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            enabled = false
            val old = CodeSceneGlobalSettings(signInEnabled = true)
            val new = CodeSceneGlobalSettings(signInEnabled = false)
            service.onSettingsChanged(old, new, tokenChanged = false)
            advanceTimeBy(500)
            advanceUntilIdle()

            verify { logger.warn(match { it.contains("restart failed") }) }
        }

    @Test
    fun `off without a prior opt-in makes no restart call`() =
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
                    coEvery { restartServer() } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            coVerify(exactly = 0) { host.restartServer() }
        }

    @Test
    fun `a stale configure result is dropped`() =
        runTest {
            val client = mockk<AuthClient>()
            val firstResult = CompletableFuture<JsonNode>()
            val secondResult = CompletableFuture.completedFuture(createStatus("signed-out"))
            var callCount = 0
            coEvery { client.configure(any(), any()) } answers {
                if (++callCount == 1) firstResult else secondResult
            }

            var currentUrl = ""
            val host =
                mockk<AuthHost> {
                    every { readSettings() } answers {
                        AuthSettingsSnapshot(
                            signInEnabled = true,
                            serverUrl = currentUrl,
                            accessToken = "",
                        )
                    }
                    every { capabilities() } returns setOf("auth-v1")
                    every { logger } returns mockk(relaxed = true)
                    every { logUsage(any(), any()) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            currentUrl = "https://example.com"
            val old = CodeSceneGlobalSettings(signInEnabled = true)
            val new = CodeSceneGlobalSettings(signInEnabled = true, signInServerUrl = "https://example.com")
            service.onSettingsChanged(old, new, tokenChanged = false)
            advanceTimeBy(500)
            advanceUntilIdle()

            firstResult.complete(createStatus("signing-in"))
            advanceUntilIdle()

            val state = service.current()
            assertEquals("signed-out", state.status?.get("state")?.asText())
        }

    @Test
    fun `authStatusChanged while inactive is ignored`() =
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
                    every { capabilities() } returns emptySet()
                    every { logger } returns mockk(relaxed = true)
                }

            val service = createTestService(client, host, this)
            val states = mutableListOf<AppAuthState>()
            service.addListener { states.add(it) }

            service.onSessionStarted(1)
            advanceUntilIdle()

            val sizeBefore = states.size
            service.onNotification("cs-ide/authStatusChanged", createStatus("signed-in"))
            advanceUntilIdle()

            assertEquals(sizeBefore, states.size)
            assertFalse(service.current().signedIn)
        }
}
