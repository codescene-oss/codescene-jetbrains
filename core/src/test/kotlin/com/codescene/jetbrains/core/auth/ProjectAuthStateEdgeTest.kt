package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.JsonRpcException
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectAuthStateEdgeTest {
    private val bundle = ContractBundle.default
    private val client: AuthClient = stubbedAuthClient(bundle)
    private val repoRef = AuthRepoRef("/repo", "repo")
    private val linkFailure =
        CompletableFuture.failedFuture<JsonNode>(JsonRpcException(rpcCode = -32803, message = "x", dataCode = "net"))

    private val signedInState =
        AppAuthState(
            active = true,
            capabilities = setOf("auth-v1"),
            status = bundle.fixture("auth-status", "signed-in"),
            signedIn = true,
            accounts = null,
            projects = null,
            accountDataKey = "key",
        )

    private fun TestScope.scriptedApp(): AppAuthService =
        mockk(relaxed = true) {
            every { current() } returns signedInState
            every { launchOnScope(any()) } answers {
                val block = firstArg<suspend () -> Unit>()
                launch { block() }
            }
            coEvery { syncAccount(any()) } returns false
        }

    @Test
    fun `a failing link read after a repo change leaves the link empty and stops syncing`() =
        runTest {
            val app = scriptedApp()
            every { client.getProjectLink("/repo") } returns linkFailure
            val state = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = {})

            state.setRepo(repoRef)
            advanceUntilIdle()

            assertNull(state.linkedProject())
            assertFalse(state.current().syncing)
            coVerify(exactly = 1) { client.getProjectLink("/repo") }
        }

    @Test
    fun `a failing settle releases the guard so the next app change settles again`() =
        runTest {
            val app = scriptedApp()
            coEvery { app.awaitAccountDataSettled() } throws IllegalStateException("boom")
            val state = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = {})
            state.startFlow(FlowKind.SIGN_IN)
            state.armSignInSync()

            state.onAppStateChanged()
            advanceUntilIdle()
            state.onAppStateChanged()
            advanceUntilIdle()

            coVerify(exactly = 2) { app.awaitAccountDataSettled() }
            assertEquals("resolving", state.current().step)
        }

    @Test
    fun `a failing link read while settling still resolves the sign-in flow`() =
        runTest {
            val app = scriptedApp()
            val state = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = {})
            state.setRepo(repoRef)
            advanceUntilIdle()
            every { client.getProjectLink("/repo") } returns linkFailure
            state.startFlow(FlowKind.SIGN_IN)

            state.onAppStateChanged()
            advanceUntilIdle()

            assertEquals("summary", state.current().step)
            assertFalse(state.current().syncing)
        }

    @Test
    fun `linkedProject exposes the project of an applied link`() =
        runTest {
            val app = scriptedApp()
            val state = ProjectAuthState(app, client, onSnapshot = {}, onAuthRequested = {})
            state.setRepo(repoRef)
            advanceUntilIdle()
            val project = RpcJson.objectNode().put("id", "7")
            val link = RpcJson.objectNode().apply { set<JsonNode>("project", project) }

            state.applyLink(repoRef, link)

            assertSame(project, state.linkedProject())
        }
}
