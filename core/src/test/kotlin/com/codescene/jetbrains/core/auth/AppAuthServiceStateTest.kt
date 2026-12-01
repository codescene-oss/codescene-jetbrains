package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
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
class AppAuthServiceStateTest {
    private fun createStatus(
        state: String,
        errorCode: String? = null,
    ): JsonNode =
        RpcJson.objectNode().apply {
            put("state", state)
            if (errorCode != null) {
                set<JsonNode>(
                    "error",
                    RpcJson.objectNode().apply {
                        put("code", errorCode)
                    },
                )
            }
        }

    private fun createSignedInStatus(): JsonNode =
        RpcJson.objectNode().apply {
            put("state", "signed-in")
            set<JsonNode>(
                "user",
                RpcJson.objectNode().apply {
                    put("id", "user-123")
                },
            )
            set<JsonNode>(
                "account",
                RpcJson.objectNode().apply {
                    put("id", "account-456")
                },
            )
            set<JsonNode>(
                "server",
                RpcJson.objectNode().apply {
                    put("url", "https://example.com")
                },
            )
            put("credential-source", "oauth")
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
    fun `listener can be removed via AutoCloseable`() =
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
            val states = mutableListOf<AppAuthState>()
            val closeable = service.addListener { states.add(it) }

            service.onSessionStarted(1)
            advanceUntilIdle()

            val sizeAfterFirstSession = states.size
            closeable.close()

            service.onSessionStarted(2)
            advanceUntilIdle()

            assertEquals(sizeAfterFirstSession, states.size)
        }

    @Test
    fun `telemetryUserId returns empty string when inactive`() =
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
            service.onSessionStarted(1)
            advanceUntilIdle()

            assertEquals("", service.telemetryUserId())
        }

    @Test
    fun `signedIn is false when status is not signed-in`() =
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
            assertEquals(false, state.signedIn)
        }

    @Test
    fun `signedIn is true when status is signed-in`() =
        runTest {
            val client = mockk<AuthClient>()
            val signedInStatus = createSignedInStatus()
            val configureResult = CompletableFuture.completedFuture(signedInStatus)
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
            assertEquals(true, state.signedIn)
        }
}
