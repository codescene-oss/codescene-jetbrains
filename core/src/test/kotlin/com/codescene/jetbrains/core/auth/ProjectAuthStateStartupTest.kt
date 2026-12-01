package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthStateStartupTest {
    private val bundle = ContractBundle.default

    private fun done(
        entity: String,
        variant: String,
    ): CompletableFuture<JsonNode> = CompletableFuture.completedFuture(bundle.fixture(entity, variant))

    private fun signedInClient(): AuthClient =
        stubbedAuthClient(bundle).apply {
            every { configure(any(), any()) } answers { done("auth-status", "signed-in") }
            every { listProjects() } answers { done("project-list", "full") }
            every { getProjectLink(any()) } answers { done("project-link", "remote") }
        }

    private fun TestScope.app(client: AuthClient): AppAuthService {
        val host =
            mockk<AuthHost>(relaxed = true) {
                every { readSettings() } returns AuthSettingsSnapshot(true, "", "")
                every { capabilities() } returns setOf("auth-v1")
                every { logger } returns mockk(relaxed = true)
            }
        return AppAuthService(client, host, TestScope(StandardTestDispatcher(testScheduler)))
    }

    private fun assertLinked(state: ProjectAuthState) {
        val snapshot = state.current()
        assertEquals("signed-in", snapshot.status?.get("state")?.asText())
        assertNotNull("projects", snapshot.projects)
        assertNotNull("linked project", snapshot.linkedProject)
    }

    @Test
    fun `project registered with a repo before the session starts gets account data and its link`() =
        runTest {
            val client = signedInClient()
            val app = app(client)
            val state = ProjectAuthState(app, client, {}, {})
            app.register(state)
            app.launchOnScope { state.setRepo(AuthRepoRef("/repo", "repo")) }
            advanceUntilIdle()

            app.onSessionStarted(1)
            advanceUntilIdle()

            assertLinked(state)
        }

    @Test
    fun `project registered after the restored session gets account data and its link`() =
        runTest {
            val client = signedInClient()
            val app = app(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val state = ProjectAuthState(app, client, {}, {})
            app.register(state)
            app.launchOnScope { state.setRepo(AuthRepoRef("/repo", "repo")) }
            advanceUntilIdle()

            assertLinked(state)
        }

    @Test
    fun `project registered before the session whose repo arrives after it gets its link`() =
        runTest {
            val client = signedInClient()
            val app = app(client)
            val state = ProjectAuthState(app, client, {}, {})
            app.register(state)
            advanceUntilIdle()
            app.onSessionStarted(1)
            advanceUntilIdle()

            app.launchOnScope { state.setRepo(AuthRepoRef("/repo", "repo")) }
            advanceUntilIdle()

            assertLinked(state)
        }

    @Test
    fun `a restored signed-in session without an active account still loads account data and the link`() =
        runTest {
            val client = signedInClient()
            every { client.configure(any(), any()) } answers { done("auth-status", "signed-in-setting-token-onprem") }
            val app = app(client)
            val state = ProjectAuthState(app, client, {}, {})
            app.register(state)
            app.launchOnScope { state.setRepo(AuthRepoRef("/repo", "repo")) }
            advanceUntilIdle()

            app.onSessionStarted(1)
            advanceUntilIdle()

            assertLinked(state)
        }

    @Test
    fun `a restored session never presents an unsynced repo while account data or the link is still loading`() =
        runTest {
            val client = signedInClient()
            every { client.configure(any(), any()) } answers { done("auth-status", "signed-in-setting-token-onprem") }
            val app = app(client)
            val snapshots = mutableListOf<AuthSnapshot>()
            val state = ProjectAuthState(app, client, { snapshots.add(it) }, {})
            app.register(state)
            app.launchOnScope { state.setRepo(AuthRepoRef("/repo", "repo")) }
            advanceUntilIdle()

            app.onSessionStarted(1)
            advanceUntilIdle()

            val flashes =
                snapshots.filter {
                    it.status?.get("state")?.asText() == "signed-in" && it.repo != null &&
                        !it.syncing && it.linkedProject == null
                }
            assertEquals(emptyList<AuthSnapshot>(), flashes.map { it.copy(status = null) })
            assertLinked(state)
        }
}
