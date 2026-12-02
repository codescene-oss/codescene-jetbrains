package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.contract.ContractBundle
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppAuthServiceResolutionTest {
    private val bundle = ContractBundle.default

    private fun host(signInEnabled: Boolean): AuthHost =
        mockk {
            every { readSettings() } returns AuthSettingsSnapshot(signInEnabled, "", "")
            every { capabilities() } returns setOf("auth-v1")
            every { logger } returns mockk(relaxed = true)
            coEvery { ensureSession() } returns Unit
            coEvery { restartServer() } returns Unit
            every { logUsage(any(), any()) } returns Unit
        }

    private fun TestScope.userIdsSeenByListeners(signInEnabled: Boolean): List<String> {
        val client = stubbedAuthClient(bundle)
        every { client.configure(any(), any()) } returns
            CompletableFuture.completedFuture(bundle.fixture("auth-status", "signed-in"))
        val app = ProjectAuthActionsTestFixture.createApp(client, host(signInEnabled), this)
        val seen = mutableListOf<String>()
        app.addListener { seen.add(app.telemetryUserId()) }

        app.start()
        advanceUntilIdle()
        return seen
    }

    @Test
    fun `listeners first hear from the service once the signed-in user is known`() =
        runTest {
            val seen = userIdsSeenByListeners(signInEnabled = true)

            assertTrue(seen.isNotEmpty())
            assertTrue(seen.first().isNotEmpty())
        }

    @Test
    fun `listeners hear from the service when sign-in is off`() =
        runTest {
            val seen = userIdsSeenByListeners(signInEnabled = false)

            assertEquals(listOf(""), seen.take(1))
        }
}
