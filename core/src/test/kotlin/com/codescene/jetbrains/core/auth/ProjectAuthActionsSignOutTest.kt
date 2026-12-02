package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.auth.ProjectAuthActionsTestFixture.activeApp
import com.codescene.jetbrains.core.auth.ProjectAuthActionsTestFixture.createActions
import com.codescene.jetbrains.core.auth.ProjectAuthActionsTestFixture.createState
import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.util.TelemetryEvents
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthActionsSignOutTest {
    private val bundle = ContractBundle.default

    private class QueuedTelemetryHost(
        private val scope: CoroutineScope,
        private val deliver: suspend () -> Unit = { delay(100) },
    ) : AuthProjectHost by mockk(relaxed = true) {
        val delivered = mutableListOf<String>()

        override fun logUsage(
            name: String,
            data: Map<String, Any>,
        ) {
            queue(name)
        }

        override suspend fun logUsageDelivered(
            name: String,
            data: Map<String, Any>,
        ) {
            queue(name).await()
        }

        private fun queue(name: String): CompletableDeferred<Unit> {
            val done = CompletableDeferred<Unit>()
            scope.launch {
                try {
                    deliver()
                    delivered.add(name)
                    done.complete(Unit)
                } catch (e: IllegalStateException) {
                    done.completeExceptionally(e)
                }
            }
            return done
        }
    }

    private var deliveredAtLogout: List<String>? = null
    private var logoutAt: Long? = null

    private fun TestScope.signOutWith(host: QueuedTelemetryHost) {
        val client = stubbedAuthClient(bundle)
        every { client.logout() } answers {
            deliveredAtLogout = host.delivered.toList()
            logoutAt = currentTime
            CompletableFuture.completedFuture(bundle.fixture("auth-status", "signed-out"))
        }
        val app = activeApp(client, this)
        val actions = createActions(client, app, createState(app, client), host)
        val start = currentTime

        actions.handle(AuthMessage.AuthSignOut)
        advanceUntilIdle()
        logoutAt = logoutAt?.minus(start)
    }

    @Test
    fun `the sign-out event reaches cs-ide before the logout call`() =
        runTest {
            signOutWith(QueuedTelemetryHost(backgroundScope))

            assertEquals(listOf(TelemetryEvents.AUTH_SIGN_OUT), deliveredAtLogout)
        }

    @Test
    fun `logout waits at most two seconds for the sign-out event`() =
        runTest {
            signOutWith(QueuedTelemetryHost(backgroundScope) { awaitCancellation() })

            assertEquals(emptyList<String>(), deliveredAtLogout)
            assertEquals(2_000L, logoutAt)
        }

    @Test
    fun `a failed sign-out event does not block logout`() =
        runTest {
            signOutWith(QueuedTelemetryHost(backgroundScope) { throw IllegalStateException("cs-ide gone") })

            assertNotNull(logoutAt)
            assertTrue(logoutAt!! < 2_000L)
        }
}
