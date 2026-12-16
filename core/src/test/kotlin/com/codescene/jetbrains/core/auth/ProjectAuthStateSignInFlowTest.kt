package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthStateSignInFlowTest {
    private val bundle = ContractBundle.default

    private fun fixture(
        entity: String,
        variant: String,
    ): JsonNode = bundle.fixture(entity, variant)

    private fun done(node: JsonNode): CompletableFuture<JsonNode> = CompletableFuture.completedFuture(node)

    private fun twoAccounts(): JsonNode =
        RpcJson.mapper.createArrayNode().apply {
            add(
                RpcJson
                    .objectNode()
                    .put("id", "42")
                    .put("name", "A")
                    .put("signed-in-locally", true),
            )
            add(
                RpcJson
                    .objectNode()
                    .put("id", "43")
                    .put("name", "B")
                    .put("signed-in-locally", true),
            )
        }

    private fun signedOutClient(accounts: JsonNode): AuthClient {
        val client = stubbedAuthClient(bundle)
        coEvery { client.configure(any(), any()) } returns done(fixture("auth-status", "signed-out"))
        coEvery { client.syncAccount(any()) } returns done(fixture("auth-status", "signed-in"))
        coEvery { client.listAccounts() } returns done(accounts)
        coEvery { client.listProjects() } returns done(fixture("project-list", "full"))
        coEvery { client.getProjectLink(any()) } returns done(fixture("project-link", "no-project-candidates"))
        return client
    }

    private fun TestScope.activeApp(client: AuthClient): AppAuthService {
        val host =
            mockk<AuthHost>(relaxed = true) {
                every { readSettings() } returns AuthSettingsSnapshot(true, "", "")
                every { capabilities() } returns setOf("auth-v1")
                every { logger } returns mockk(relaxed = true)
            }
        val app = AppAuthService(client, host, TestScope(StandardTestDispatcher(testScheduler)))
        app.onSessionStarted(1)
        advanceUntilIdle()
        return app
    }

    private class Project(
        app: AppAuthService,
        client: AuthClient,
    ) {
        val state = ProjectAuthState(app, client, {}, {})
        val actions = ProjectAuthActions(state, app, client, mockk(relaxed = true), mockk(relaxed = true))

        init {
            app.register(state)
        }
    }

    @Test
    fun `a signing-in status before sign-in completes does not resolve the flow early`() =
        runTest {
            val client = signedOutClient(twoAccounts())
            val app = activeApp(client)
            val project = Project(app, client)
            app.launchOnScope { project.state.setRepo(AuthRepoRef("/repo", "repo")) }
            advanceUntilIdle()

            project.actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()
            app.onNotification("cs-ide/authStatusChanged", fixture("auth-status", "signing-in"))
            advanceUntilIdle()
            assertEquals("summary", project.state.current().step)
            assertEquals(AuthSurface.AUTH, project.state.current().surface)

            app.onNotification("cs-ide/authStatusChanged", fixture("auth-status", "signed-in"))
            advanceUntilIdle()

            assertEquals("pick-account", project.state.current().step)
            assertEquals("sign-in", project.state.current().context)
            assertEquals(AuthSurface.AUTH, project.state.current().surface)
        }

    @Test
    fun `no project link is read while the status is still signing-in`() =
        runTest {
            val client = signedOutClient(twoAccounts())
            val app = activeApp(client)
            val project = Project(app, client)
            app.launchOnScope { project.state.setRepo(AuthRepoRef("/repo", "repo")) }
            advanceUntilIdle()

            project.actions.handle(AuthMessage.AuthSignIn)
            app.onNotification("cs-ide/authStatusChanged", fixture("auth-status", "signing-in"))
            advanceUntilIdle()

            verify(exactly = 0) { client.getProjectLink(any()) }
        }

    @Test
    fun `open-auth during a sign-in flow keeps the flow and shows the surface`() =
        runTest {
            val client = signedOutClient(twoAccounts())
            val app = activeApp(client)
            val project = Project(app, client)
            app.launchOnScope { project.state.setRepo(AuthRepoRef("/repo", "repo")) }
            advanceUntilIdle()

            project.actions.handle(AuthMessage.AuthSignIn)
            app.onNotification("cs-ide/authStatusChanged", fixture("auth-status", "signing-in"))
            advanceUntilIdle()
            project.actions.handle(AuthMessage.OpenAuth(null))
            advanceUntilIdle()
            assertEquals("sign-in", project.state.current().context)

            app.onNotification("cs-ide/authStatusChanged", fixture("auth-status", "signed-in"))
            advanceUntilIdle()

            assertEquals("pick-account", project.state.current().step)
            assertEquals(AuthSurface.AUTH, project.state.current().surface)
        }

    @Test
    fun `open-auth with a screen during a sign-in flow does not switch to the manual flow`() =
        runTest {
            val client = signedOutClient(twoAccounts())
            val app = activeApp(client)
            val project = Project(app, client)

            project.actions.handle(AuthMessage.AuthSignIn)
            advanceUntilIdle()
            project.actions.handle(AuthMessage.OpenAuth("project"))
            advanceUntilIdle()

            assertEquals("sign-in", project.state.current().context)
            assertEquals(AuthSurface.AUTH, project.state.current().surface)
        }
}
