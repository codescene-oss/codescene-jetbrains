package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.util.TelemetryEvents
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppAuthServiceStatusTest {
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
    fun `signing-in to signed-in notification emits auth sign-in-completed once`() =
        runTest {
            val client = mockk<AuthClient>()
            val signingInStatus = createStatus("signing-in")
            val signedInStatus = createSignedInStatus()
            val configureResult = CompletableFuture.completedFuture(signingInStatus)
            coEvery { client.configure(any(), any()) } returns configureResult

            val usageSlot = slot<String>()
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
                    every { logUsage(capture(usageSlot), any()) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            service.onNotification("cs-ide/authStatusChanged", signedInStatus)
            advanceUntilIdle()

            assertEquals(TelemetryEvents.AUTH_SIGN_IN_COMPLETED, usageSlot.captured)
            verify(exactly = 1) { host.logUsage(TelemetryEvents.AUTH_SIGN_IN_COMPLETED, any()) }
        }

    @Test
    fun `auth cancelled emits auth sign-in-cancelled`() =
        runTest {
            val client = mockk<AuthClient>()
            val signingInStatus = createStatus("signing-in")
            val cancelledStatus = createStatus("signed-out", errorCode = "auth/cancelled")
            val configureResult = CompletableFuture.completedFuture(signingInStatus)
            coEvery { client.configure(any(), any()) } returns configureResult

            val usageSlot = slot<String>()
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
                    every { logUsage(capture(usageSlot), any()) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            service.onNotification("cs-ide/authStatusChanged", cancelledStatus)
            advanceUntilIdle()

            assertEquals(TelemetryEvents.AUTH_SIGN_IN_CANCELLED, usageSlot.captured)
        }

    @Test
    fun `signed-out-with-error emits failed with its code`() =
        runTest {
            val client = mockk<AuthClient>()
            val signingInStatus = createStatus("signing-in")
            val failedStatus = createStatus("signed-out", errorCode = "auth/token-invalid")
            val configureResult = CompletableFuture.completedFuture(signingInStatus)
            coEvery { client.configure(any(), any()) } returns configureResult

            val usageSlot = slot<String>()
            val dataSlot = slot<Map<String, Any>>()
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
                    every { logUsage(capture(usageSlot), capture(dataSlot)) } returns Unit
                }

            val service = createTestService(client, host, this)
            service.onSessionStarted(1)
            advanceUntilIdle()

            service.onNotification("cs-ide/authStatusChanged", failedStatus)
            advanceUntilIdle()

            assertEquals(TelemetryEvents.AUTH_SIGN_IN_FAILED, usageSlot.captured)
            assertEquals("auth/token-invalid", dataSlot.captured["error-code"])
        }

    @Test
    fun `the listener receives each distinct state`() =
        runTest {
            val client = mockk<AuthClient>()
            val signedOutStatus = createStatus("signed-out")
            val signingInStatus = createStatus("signing-in")
            val signedInStatus = createSignedInStatus()
            val configureResult = CompletableFuture.completedFuture(signedOutStatus)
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
            service.addListener { states.add(it) }

            service.onSessionStarted(1)
            advanceUntilIdle()

            service.onNotification("cs-ide/authStatusChanged", signingInStatus)
            advanceUntilIdle()

            service.onNotification("cs-ide/authStatusChanged", signedInStatus)
            advanceUntilIdle()

            assertTrue(states.size >= 3)
            assertEquals("signed-out", states[0].status?.get("state")?.asText())
            assertEquals("signing-in", states[1].status?.get("state")?.asText())
            assertEquals("signed-in", states[2].status?.get("state")?.asText())
        }

    @Test
    fun `telemetryUserId follows the status`() =
        runTest {
            val client = mockk<AuthClient>()
            val signedOutStatus = createStatus("signed-out")
            val signedInStatus = createSignedInStatus()
            val configureResult = CompletableFuture.completedFuture(signedOutStatus)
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

            assertEquals("", service.telemetryUserId())

            service.onNotification("cs-ide/authStatusChanged", signedInStatus)
            advanceUntilIdle()

            assertEquals("user-123", service.telemetryUserId())
        }

    private fun activeSignedOutService(testScope: TestScope): AppAuthService {
        val client = mockk<AuthClient>()
        coEvery { client.configure(any(), any()) } returns
            CompletableFuture.completedFuture(createStatus("signed-out"))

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

        val service = createTestService(client, host, testScope)
        service.onSessionStarted(1)
        testScope.advanceUntilIdle()
        return service
    }

    @Test
    fun `signingInReachedSince follows signing-in statuses of this attempt`() =
        runTest {
            val service = activeSignedOutService(this)

            assertFalse(service.signingInReachedSince(service.currentLoginEpoch()))

            service.onNotification("cs-ide/authStatusChanged", createStatus("signing-in"))
            advanceUntilIdle()

            assertTrue(service.signingInReachedSince(service.currentLoginEpoch()))
        }

    @Test
    fun `signingInReachedSince ignores signing-in from an earlier attempt`() =
        runTest {
            val service = activeSignedOutService(this)

            service.onNotification("cs-ide/authStatusChanged", createStatus("signing-in"))
            advanceUntilIdle()
            service.onNotification("cs-ide/authStatusChanged", createStatus("signed-out", errorCode = "auth/timeout"))
            advanceUntilIdle()
            service.bumpLoginEpoch()

            assertFalse(service.signingInReachedSince(service.currentLoginEpoch()))
        }

    @Test
    fun `signingInReachedSince counts a signing-in status still pending when the attempt starts`() =
        runTest {
            val service = activeSignedOutService(this)

            service.onNotification("cs-ide/authStatusChanged", createStatus("signing-in"))
            advanceUntilIdle()
            service.bumpLoginEpoch()

            assertTrue(service.signingInReachedSince(service.currentLoginEpoch()))
        }
}
