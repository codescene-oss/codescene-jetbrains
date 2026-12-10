package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthStatePresentTest {
    private val bundle = ContractBundle.default

    private fun fixture(
        entity: String,
        variant: String,
    ): JsonNode = bundle.fixture(entity, variant)

    private fun kotlinx.coroutines.test.TestScope.createApp(
        client: AuthClient,
        signInEnabled: Boolean = true,
        capabilities: Set<String> = setOf("auth-v1"),
    ): AppAuthService {
        val host =
            mockk<AuthHost> {
                every { readSettings() } returns
                    AuthSettingsSnapshot(
                        signInEnabled = signInEnabled,
                        serverUrl = "",
                        accessToken = "",
                    )
                every { capabilities() } returns capabilities
                every { logger } returns mockk(relaxed = true)
                every { logUsage(any(), any()) } returns Unit
            }
        val dispatcher = kotlinx.coroutines.test.StandardTestDispatcher(testScheduler)
        val scope = kotlinx.coroutines.test.TestScope(dispatcher)

        return AppAuthService(client, host, scope)
    }

    @Test
    fun `an unchanged state publishes nothing`() =
        runTest {
            val client = stubbedAuthClient()
            val configureResult = CompletableFuture.completedFuture(fixture("auth-status", "signed-in"))
            coEvery { client.configure(any(), any()) } returns configureResult

            val app = createApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            var snapshotCount = 0
            val state = ProjectAuthState(app, client, { snapshotCount++ }, {})

            state.present()
            val countBefore = snapshotCount

            state.present()
            advanceUntilIdle()

            assertEquals(countBefore, snapshotCount)
        }

    @Test
    fun `inactive publishes INACTIVE_SNAPSHOT with the repo kept`() =
        runTest {
            val client = stubbedAuthClient()
            val app = createApp(client, signInEnabled = false, capabilities = emptySet())

            val snapshots = mutableListOf<AuthSnapshot>()
            val state = ProjectAuthState(app, client, { snapshots.add(it) }, {})

            val repo = AuthRepoRef("/repo", "repo")
            state.setRepo(repo)
            state.present()
            advanceUntilIdle()

            val snapshot = snapshots.last()
            assertFalse(snapshot.active)
            assertEquals(repo, snapshot.repo)
        }

    @Test
    fun `syncing reflects each source`() =
        runTest {
            val client = stubbedAuthClient()
            val configureResult = CompletableFuture.completedFuture(fixture("auth-status", "signed-in"))
            coEvery { client.configure(any(), any()) } returns configureResult
            coEvery {
                client.syncAccount(
                    any(),
                )
            } returns CompletableFuture.completedFuture(fixture("auth-status", "signed-in"))
            coEvery { client.listAccounts() } returns CompletableFuture<JsonNode>()
            coEvery { client.listProjects() } returns CompletableFuture<JsonNode>()
            coEvery {
                client.getProjectLink(
                    any(),
                )
            } returns CompletableFuture.completedFuture(fixture("project-link", "remote"))

            val app = createApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val snapshots = mutableListOf<AuthSnapshot>()
            val state = ProjectAuthState(app, client, { snapshots.add(it) }, {})

            val repo = AuthRepoRef("/repo", "repo")
            state.setRepo(repo)
            advanceUntilIdle()

            val syncingSnapshots = snapshots.filter { it.syncing }
            assertTrue("Expected syncing snapshots", syncingSnapshots.isNotEmpty())
        }

    @Test
    fun `a sign-in flow walks resolving to pick-account to pick-project to done to monitor summary`() =
        runTest {
            val client = stubbedAuthClient()
            val signingInStatus = fixture("auth-status", "signing-in")
            val signedInStatus = fixture("auth-status", "signed-in")

            val configureResult = CompletableFuture.completedFuture(signingInStatus)
            coEvery { client.configure(any(), any()) } returns configureResult
            coEvery { client.syncAccount(any()) } returns CompletableFuture.completedFuture(signedInStatus)

            val accounts =
                RpcJson.mapper.createArrayNode().apply {
                    add(RpcJson.objectNode().put("id", "1"))
                    add(RpcJson.objectNode().put("id", "2"))
                }
            val projects =
                RpcJson.mapper.createArrayNode().apply {
                    add(RpcJson.objectNode().put("id", "p1"))
                }
            coEvery { client.listAccounts() } returns CompletableFuture.completedFuture(accounts)
            coEvery { client.listProjects() } returns CompletableFuture.completedFuture(projects)
            coEvery { client.getProjectLink(any()) } returns
                CompletableFuture.completedFuture(
                    fixture(
                        "project-link",
                        "no-project-candidates",
                    ),
                )

            val app = createApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val snapshots = mutableListOf<AuthSnapshot>()
            val state = ProjectAuthState(app, client, { snapshots.add(it) }, {})

            val repo = AuthRepoRef("/repo", "repo")
            state.setRepo(repo)
            state.startFlow(FlowKind.SIGN_IN)
            advanceUntilIdle()

            assertEquals("summary", snapshots.last().step)

            app.onNotification("cs-ide/authStatusChanged", signedInStatus)
            advanceUntilIdle()
            state.onAppStateChanged()
            advanceUntilIdle()

            val resolvingSnapshot = snapshots.find { it.step == "resolving" }
            assertNotNull("Expected resolving step", resolvingSnapshot)

            val pickAccountSnapshot = snapshots.find { it.step == "pick-account" }
            assertNotNull("Expected pick-account step", pickAccountSnapshot)

            state.markAccountChosen()
            state.onAppStateChanged()
            advanceUntilIdle()

            val pickProjectSnapshot = snapshots.find { it.step == "pick-project" }
            assertNotNull("Expected pick-project step", pickProjectSnapshot)

            state.skipProject()
            advanceUntilIdle()

            val doneSnapshot = snapshots.last()
            assertEquals("summary", doneSnapshot.step)
            assertEquals(AuthSurface.MONITOR, doneSnapshot.surface)
        }

    @Test
    fun `two projects keep independent flows and surfaces while sharing one status`() =
        runTest {
            val client = stubbedAuthClient()
            val configureResult = CompletableFuture.completedFuture(fixture("auth-status", "signed-in"))
            coEvery { client.configure(any(), any()) } returns configureResult

            val app = createApp(client)
            app.onSessionStarted(1)
            advanceUntilIdle()

            val state1 = ProjectAuthState(app, client, {}, {})
            val state2 = ProjectAuthState(app, client, {}, {})

            state1.startFlow(FlowKind.SIGN_IN)
            advanceUntilIdle()

            assertEquals(AuthSurface.AUTH, state1.current().surface)
            assertEquals(AuthSurface.MONITOR, state2.current().surface)
        }

    @Test
    fun `a transition out of signing-in resolves every project's sign-in flow and outcome telemetry is emitted once`() =
        runTest {
            val client = stubbedAuthClient()
            val signingInStatus = fixture("auth-status", "signing-in")
            val signedInStatus = fixture("auth-status", "signed-in")

            val configureResult = CompletableFuture.completedFuture(signingInStatus)
            coEvery { client.configure(any(), any()) } returns configureResult
            coEvery { client.syncAccount(any()) } returns CompletableFuture.completedFuture(signedInStatus)
            coEvery { client.listAccounts() } returns
                CompletableFuture.completedFuture(
                    RpcJson.mapper.createArrayNode(),
                )
            coEvery { client.listProjects() } returns
                CompletableFuture.completedFuture(
                    RpcJson.mapper.createArrayNode(),
                )
            coEvery {
                client.getProjectLink(
                    any(),
                )
            } returns CompletableFuture.completedFuture(fixture("project-link", "remote"))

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

            app.onSessionStarted(1)
            advanceUntilIdle()

            val state1 = ProjectAuthState(app, client, {}, {})
            val state2 = ProjectAuthState(app, client, {}, {})

            state1.startFlow(FlowKind.SIGN_IN)
            state2.startFlow(FlowKind.SIGN_IN)
            advanceUntilIdle()

            app.onNotification("cs-ide/authStatusChanged", signedInStatus)
            state1.onAppStateChanged()
            state2.onAppStateChanged()
            advanceUntilIdle()

            verify(exactly = 1) { host.logUsage("auth-sign-in-completed", any()) }
        }

    @Test
    fun `starting a flow before the first status arrives stays on surface monitor until the status exists then switches to auth`() =
        runTest {
            val client = stubbedAuthClient()
            val configureResult = CompletableFuture<JsonNode>()
            coEvery { client.configure(any(), any()) } returns configureResult

            val app = createApp(client)

            val snapshots = mutableListOf<AuthSnapshot>()
            val state = ProjectAuthState(app, client, { snapshots.add(it) }, {})

            state.startFlow(FlowKind.SIGN_IN)
            advanceUntilIdle()

            val beforeStatus = snapshots.last()
            assertEquals(AuthSurface.MONITOR, beforeStatus.surface)

            app.onSessionStarted(1)
            configureResult.complete(fixture("auth-status", "signed-in"))
            advanceUntilIdle()

            state.onAppStateChanged()
            advanceUntilIdle()

            val afterStatus = state.current()
            assertEquals(AuthSurface.AUTH, afterStatus.surface)
        }
}
