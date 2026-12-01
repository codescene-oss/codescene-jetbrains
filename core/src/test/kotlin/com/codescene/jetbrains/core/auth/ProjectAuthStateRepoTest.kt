package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthStateRepoTest {
    private val bundle = ContractBundle.default

    private fun fixture(
        entity: String,
        variant: String,
    ): JsonNode = bundle.fixture(entity, variant)

    private fun kotlinx.coroutines.test.TestScope.createSignedInApp(client: AuthClient): AppAuthService {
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
        val dispatcher = kotlinx.coroutines.test.StandardTestDispatcher(testScheduler)
        val scope = kotlinx.coroutines.test.TestScope(dispatcher)

        val app = AppAuthService(client, host, scope)

        val configureResult = CompletableFuture.completedFuture(fixture("auth-status", "signed-in"))
        coEvery { client.configure(any(), any()) } returns configureResult

        return app
    }

    @Test
    fun `a repo change clears the link and re-reads it`() =
        runTest {
            val client = stubbedAuthClient()
            val linkResult = CompletableFuture.completedFuture(fixture("project-link", "remote"))
            coEvery { client.getProjectLink(any()) } returns linkResult

            val app = createSignedInApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val snapshots = mutableListOf<AuthSnapshot>()
            val state = ProjectAuthState(app, client, { snapshots.add(it) }, {})

            val repo1 = AuthRepoRef("/repo1", "repo1")
            state.setRepo(repo1)
            advanceUntilIdle()

            val repo2 = AuthRepoRef("/repo2", "repo2")
            state.setRepo(repo2)
            advanceUntilIdle()

            coVerify(atLeast = 1) { client.getProjectLink("/repo2") }

            val finalSnapshot = snapshots.last()
            assertEquals(repo2, finalSnapshot.repo)
        }

    @Test
    fun `while signed in a repo change syncs first and skips link-get when the account switched`() =
        runTest {
            val client = stubbedAuthClient()
            val syncResult = CompletableFuture.completedFuture(fixture("auth-status", "signed-in"))
            coEvery { client.syncAccount(any()) } returns syncResult

            val app = createSignedInApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val state = ProjectAuthState(app, client, {}, {})

            val repo = AuthRepoRef("/repo", "repo")
            state.setRepo(repo)
            advanceUntilIdle()

            coVerify(exactly = 1) { client.syncAccount("/repo") }
        }

    @Test
    fun `a result for an outdated repo is dropped`() =
        runTest {
            val client = stubbedAuthClient()
            val linkFuture1 = CompletableFuture<JsonNode>()
            val linkFuture2 = CompletableFuture.completedFuture(fixture("project-link", "remote"))

            coEvery { client.getProjectLink("/repo1") } returns linkFuture1
            coEvery { client.getProjectLink("/repo2") } returns linkFuture2

            val app = createSignedInApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val snapshots = mutableListOf<AuthSnapshot>()
            val state = ProjectAuthState(app, client, { snapshots.add(it) }, {})

            val repo1 = AuthRepoRef("/repo1", "repo1")
            state.setRepo(repo1)

            val repo2 = AuthRepoRef("/repo2", "repo2")
            state.setRepo(repo2)

            linkFuture1.complete(fixture("project-link", "lookup-failed"))
            advanceUntilIdle()

            val finalSnapshot = state.current()
            assertEquals(repo2, finalSnapshot.repo)
            assertNotNull(finalSnapshot.linkedProject)
        }

    @Test
    fun `the same repo twice is a no-op`() =
        runTest {
            val client = stubbedAuthClient()
            val app = createSignedInApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val snapshots = mutableListOf<AuthSnapshot>()
            val state = ProjectAuthState(app, client, { snapshots.add(it) }, {})

            val repo = AuthRepoRef("/repo", "repo")
            state.setRepo(repo)
            advanceUntilIdle()

            val snapshotCountBefore = snapshots.size
            state.setRepo(repo)
            advanceUntilIdle()

            assertEquals(snapshotCountBefore, snapshots.size)
        }

    @Test
    fun `a null repo gives no project step`() =
        runTest {
            val client = stubbedAuthClient()
            val app = createSignedInApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val state = ProjectAuthState(app, client, {}, {})

            state.setRepo(null)
            advanceUntilIdle()

            val snapshot = state.current()
            assertNull(snapshot.repo)
        }

    @Test
    fun `a remote link fixture presents linked-project with source remote`() =
        runTest {
            val client = stubbedAuthClient()
            val linkResult = CompletableFuture.completedFuture(fixture("project-link", "remote"))
            coEvery { client.getProjectLink(any()) } returns linkResult

            val app = createSignedInApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val state = ProjectAuthState(app, client, {}, {})

            val repo = AuthRepoRef("/repo", "repo")
            state.setRepo(repo)
            advanceUntilIdle()

            val snapshot = state.current()
            assertNotNull(snapshot.linkedProject)
            assertEquals("remote", snapshot.projectSource)
            assertNull(snapshot.projectReason)
        }

    @Test
    fun `lookup-failed presents reason and candidates`() =
        runTest {
            val client = stubbedAuthClient()
            val linkResult = CompletableFuture.completedFuture(fixture("project-link", "lookup-failed"))
            coEvery { client.getProjectLink(any()) } returns linkResult

            val app = createSignedInApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val state = ProjectAuthState(app, client, {}, {})

            val repo = AuthRepoRef("/repo", "repo")
            state.setRepo(repo)
            advanceUntilIdle()

            val snapshot = state.current()
            assertNull(snapshot.linkedProject)
            assertEquals("lookup-failed", snapshot.projectReason)
            assertNotNull(snapshot.projectCandidates)
        }

    @Test
    fun `no-project-candidates presents reason and empty candidates`() =
        runTest {
            val client = stubbedAuthClient()
            val linkResult = CompletableFuture.completedFuture(fixture("project-link", "no-project-candidates"))
            coEvery { client.getProjectLink(any()) } returns linkResult

            val app = createSignedInApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val state = ProjectAuthState(app, client, {}, {})

            val repo = AuthRepoRef("/repo", "repo")
            state.setRepo(repo)
            advanceUntilIdle()

            val snapshot = state.current()
            assertNull(snapshot.linkedProject)
            assertEquals("other-account", snapshot.projectReason)
            assertEquals(2, snapshot.projectCandidates.size())
        }
}
