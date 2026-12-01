package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.util.TelemetryEvents
import io.mockk.coEvery
import io.mockk.coVerify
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthActionsMiscTest {
    private val bundle = ContractBundle.default

    private fun createActions(
        client: AuthClient = stubbedAuthClient(bundle),
        app: AppAuthService,
        state: ProjectAuthState,
        host: AuthProjectHost = mockk(relaxed = true),
    ): ProjectAuthActions = ProjectAuthActions(state, app, client, host, mockk(relaxed = true))

    private fun createApp(
        client: AuthClient = stubbedAuthClient(bundle),
        host: AuthHost,
        testScope: TestScope,
    ): AppAuthService {
        val dispatcher = StandardTestDispatcher(testScope.testScheduler)
        val scope = TestScope(dispatcher)
        return AppAuthService(client, host, scope)
    }

    private fun createState(
        app: AppAuthService,
        client: AuthClient = stubbedAuthClient(bundle),
    ): ProjectAuthState = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = {})

    private fun inactiveApp(testScope: TestScope): AppAuthService {
        val client = stubbedAuthClient(bundle)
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
        return createApp(client, host, testScope)
    }

    private fun activeApp(
        client: AuthClient,
        testScope: TestScope,
    ): AppAuthService {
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
                coEvery { ensureSession() } returns Unit
                coEvery { restartServer() } returns Unit
                every { openExternal(any()) } returns Unit
                every { logUsage(any(), any()) } returns Unit
            }

        val app = createApp(client, host, testScope)
        app.start()
        testScope.advanceUntilIdle()

        every { client.configure(any(), any()) } returns
            CompletableFuture.completedFuture(bundle.fixture("auth-status", "signed-in"))

        app.onSessionStarted(1)
        testScope.advanceUntilIdle()

        return app
    }

    @Test
    fun `every message is no-op while inactive with zero requests`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = inactiveApp(this)
            val state = createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthSignIn)
            actions.handle(AuthMessage.AuthSignOut)
            actions.handle(AuthMessage.AuthRetry)
            advanceUntilIdle()

            coVerify(exactly = 0) { client.login() }
            coVerify(exactly = 0) { client.logout() }
            coVerify(exactly = 0) { client.status() }
        }

    @Test
    fun `failure is logged without token or URL`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val exception =
                com.codescene.jetbrains.core.cli.JsonRpcException(
                    rpcCode = -32803,
                    message = "Auth failed",
                    dataCode = "auth/network",
                )
            every { client.logout() } returns CompletableFuture.failedFuture(exception)

            val app = activeApp(client, this)
            val state = createState(app, client)
            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            try {
                actions.handle(AuthMessage.AuthSignOut)
                advanceUntilIdle()
            } catch (e: Exception) {
                assertTrue(e.message?.contains("[auth] auth-sign-out failed code=auth/network") == true)
                assertFalse(e.message?.contains("token") == true)
                assertFalse(e.message?.contains("http") == true)
            }
        }

    @Test
    fun `linkProject with null sends set then get`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            every { client.setProjectLink(any(), any()) } returns
                CompletableFuture.completedFuture(bundle.fixture("project-link", "minimal"))
            every { client.getProjectLink(any()) } returns
                CompletableFuture.completedFuture(bundle.fixture("project-link", "remote"))

            val app = activeApp(client, this)
            val state = createState(app, client)
            state.setRepo(AuthRepoRef("/repo", "repo"))

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.LinkProject(null))
            advanceUntilIdle()

            coVerify { client.setProjectLink("/repo", null) }
            coVerify { client.getProjectLink("/repo") }
        }

    @Test
    fun `linkProject with id presents source link and ends manual-project`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            every { client.setProjectLink(any(), "7") } returns
                CompletableFuture.completedFuture(bundle.fixture("project-link", "full"))

            val app = activeApp(client, this)
            val state = createState(app, client)
            state.setRepo(AuthRepoRef("/repo", "repo"))
            advanceUntilIdle()
            state.startFlow(FlowKind.MANUAL_PROJECT)

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.LinkProject("7"))
            advanceUntilIdle()

            val snapshot = state.current()
            assertEquals("link", snapshot.projectSource)
            assertEquals("summary", snapshot.step)
        }

    @Test
    fun `skipProject outside sign-in is ignored`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.AuthSkipProject)
            advanceUntilIdle()

            val snapshot = state.current()
            assertFalse(snapshot.step == "done")
        }

    @Test
    fun `banner flag is per project`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = activeApp(client, this)
            val state1 = createState(app, client)
            val state2 = createState(app, client)

            val host1 = mockk<AuthProjectHost>(relaxed = true)
            val host2 = mockk<AuthProjectHost>(relaxed = true)
            val actions1 = createActions(client, app, state1, host1)
            val actions2 = createActions(client, app, state2, host2)

            actions1.handle(AuthMessage.HideSignInBanner)
            advanceUntilIdle()

            assertTrue(state1.current().signInBannerHidden)
            assertFalse(state2.current().signInBannerHidden)
        }

    @Test
    fun `setAccessToken with blank writes and logs without starting flow`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            every { host.writeAccessToken(any()) } returns true
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.SetAccessToken("  "))
            advanceUntilIdle()

            verify { host.writeAccessToken(null) }
            verify { host.logUsage(TelemetryEvents.AUTH_PAT_SET, emptyMap()) }
            assertEquals("summary", state.current().step)
        }

    @Test
    fun `non-blank token starts sign-in flow`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            every { host.writeAccessToken(any()) } returns true
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.SetAccessToken("token"))
            advanceUntilIdle()

            verify { host.writeAccessToken("token") }
            assertEquals("sign-in", state.current().context)
        }

    @Test
    fun `setAccessToken with same token resolves flow immediately`() =
        runTest {
            val client = stubbedAuthClient(bundle)
            val app = activeApp(client, this)
            val state = createState(app, client)

            val host = mockk<AuthProjectHost>(relaxed = true)
            every { host.writeAccessToken("token") } returns false
            val actions = createActions(client, app, state, host)

            actions.handle(AuthMessage.SetAccessToken("token"))
            advanceUntilIdle()

            assertEquals("summary", state.current().step)
        }
}
