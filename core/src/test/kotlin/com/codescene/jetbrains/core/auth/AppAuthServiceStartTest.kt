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
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppAuthServiceStartTest {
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
    fun `start calls ensureSession only when the option is on`() =
        runTest {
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
                    coEvery { ensureSession() } returns Unit
                }

            val service = createTestService(host = host, testScope = this)
            service.start()
            advanceUntilIdle()

            coVerify(exactly = 1) { host.ensureSession() }
        }

    @Test
    fun `start does not call ensureSession when the option is off`() =
        runTest {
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
                    coEvery { ensureSession() } returns Unit
                }

            val service = createTestService(host = host, testScope = this)
            service.start()
            advanceUntilIdle()

            coVerify(exactly = 0) { host.ensureSession() }
        }

    @Test
    fun `session already live before start sends exactly one auth-configure`() =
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
                    coEvery { ensureSession() } returns Unit
                }

            val service = createTestService(client, host, this)
            service.start()
            advanceUntilIdle()

            coVerify(exactly = 1) { client.configure(any(), any()) }
        }

    @Test
    fun `option turned on with a live session sends auth-configure`() =
        runTest {
            val client = mockk<AuthClient>()
            val configureResult = CompletableFuture.completedFuture(createStatus("signed-out"))
            coEvery { client.configure(any(), any()) } returns configureResult

            var enabled = false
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
                    coEvery { ensureSession() } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            enabled = true
            val old = CodeSceneGlobalSettings(signInEnabled = false)
            val new = CodeSceneGlobalSettings(signInEnabled = true)
            service.onSettingsChanged(old, new, tokenChanged = false)
            advanceTimeBy(500)
            advanceUntilIdle()

            coVerify(exactly = 1) { client.configure(any(), any()) }
        }

    @Test
    fun `option turned on with no live session calls ensureSession then configures`() =
        runTest {
            val client = mockk<AuthClient>()
            val configureResult = CompletableFuture.completedFuture(createStatus("signed-out"))
            coEvery { client.configure(any(), any()) } returns configureResult

            var enabled = false
            val host =
                mockk<AuthHost> {
                    every { readSettings() } answers {
                        AuthSettingsSnapshot(
                            signInEnabled = enabled,
                            serverUrl = "",
                            accessToken = "",
                        )
                    }
                    every { capabilities() } returns emptySet()
                    every { logger } returns mockk(relaxed = true)
                    every { logUsage(any(), any()) } returns Unit
                    coEvery { ensureSession() } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            enabled = true
            every { host.capabilities() } returns setOf("auth-v1")
            val old = CodeSceneGlobalSettings(signInEnabled = false)
            val new = CodeSceneGlobalSettings(signInEnabled = true)
            service.onSettingsChanged(old, new, tokenChanged = false)
            advanceTimeBy(500)
            advanceUntilIdle()

            coVerify { host.ensureSession() }
            coVerify { client.configure(any(), any()) }
        }

    @Test
    fun `a settings change while metadata is null does not trigger a restart`() =
        runTest {
            val client = mockk<AuthClient>()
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
                    coEvery { restartServer() } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            enabled = false
            val old = CodeSceneGlobalSettings(signInEnabled = true)
            val new = CodeSceneGlobalSettings(signInEnabled = false)
            service.onSettingsChanged(old, new, tokenChanged = false)
            advanceTimeBy(500)
            advanceUntilIdle()

            enabled = true
            val old2 = CodeSceneGlobalSettings(signInEnabled = false)
            val new2 = CodeSceneGlobalSettings(signInEnabled = true)
            service.onSettingsChanged(old2, new2, tokenChanged = false)
            advanceTimeBy(500)
            advanceUntilIdle()

            coVerify(exactly = 1) { host.restartServer() }
        }
}
