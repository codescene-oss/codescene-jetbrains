package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contracts.ILogger
import com.fasterxml.jackson.databind.JsonNode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountDataLoaderTest {
    private fun createAccountsList(): JsonNode =
        RpcJson.objectNode().apply {
            putArray("accounts")
        }

    private fun createProjectsList(): JsonNode =
        RpcJson.objectNode().apply {
            putArray("projects")
        }

    private fun createLoader(
        client: AuthClient,
        logger: ILogger = mockk(relaxed = true),
        testScope: TestScope,
    ): AccountDataLoader {
        val dispatcher = StandardTestDispatcher(testScope.testScheduler)
        val scope = TestScope(dispatcher)
        return AccountDataLoader(client, logger, scope)
    }

    @Test
    fun `one load per key across two projects`() =
        runTest {
            val accounts = createAccountsList()
            val projects = createProjectsList()
            val client = mockk<AuthClient>()
            coEvery { client.listAccounts() } returns CompletableFuture.completedFuture(accounts)
            coEvery { client.listProjects() } returns CompletableFuture.completedFuture(projects)

            val loader = createLoader(client, testScope = this)

            loader.load("key1")
            testScheduler.advanceUntilIdle()
            loader.load("key1")
            testScheduler.advanceUntilIdle()

            coVerify(exactly = 1) { client.listAccounts() }
            coVerify(exactly = 1) { client.listProjects() }
            assertEquals(accounts, loader.accounts())
            assertEquals(projects, loader.projects())
        }

    @Test
    fun `a forced reload loads again`() =
        runTest {
            val accounts = createAccountsList()
            val projects = createProjectsList()
            val client = mockk<AuthClient>()
            coEvery { client.listAccounts() } returns CompletableFuture.completedFuture(accounts)
            coEvery { client.listProjects() } returns CompletableFuture.completedFuture(projects)

            val loader = createLoader(client, testScope = this)

            loader.load("key1")
            testScheduler.advanceUntilIdle()
            loader.load("key1", force = true)
            testScheduler.advanceUntilIdle()

            coVerify(exactly = 2) { client.listAccounts() }
            coVerify(exactly = 2) { client.listProjects() }
        }

    @Test
    fun `a failure of either list leaves only that field null`() =
        runTest {
            val projects = createProjectsList()
            val client = mockk<AuthClient>()
            val logger = mockk<ILogger>(relaxed = true)
            coEvery { client.listAccounts() } returns
                CompletableFuture.failedFuture(
                    Exception("network error"),
                )
            coEvery { client.listProjects() } returns CompletableFuture.completedFuture(projects)

            val loader = createLoader(client, logger, testScope = this)

            loader.load("key1")
            testScheduler.advanceUntilIdle()

            assertNull(loader.accounts())
            assertNotNull(loader.projects())
            assertEquals(projects, loader.projects())
        }

    @Test
    fun `a stale load is dropped`() =
        runTest {
            val accounts1 = createAccountsList()
            val projects1 = createProjectsList()
            val accounts2 =
                RpcJson.objectNode().apply {
                    putArray("accounts").add("acc2")
                }
            val projects2 =
                RpcJson.objectNode().apply {
                    putArray("projects").add("proj2")
                }

            val client = mockk<AuthClient>()
            var accountsCallCount = 0
            var projectsCallCount = 0

            coEvery { client.listAccounts() } answers {
                accountsCallCount++
                if (accountsCallCount == 1) {
                    CompletableFuture.completedFuture(accounts1)
                } else {
                    CompletableFuture.completedFuture(accounts2)
                }
            }

            coEvery { client.listProjects() } answers {
                projectsCallCount++
                if (projectsCallCount == 1) {
                    CompletableFuture.completedFuture(projects1)
                } else {
                    CompletableFuture.completedFuture(projects2)
                }
            }

            val loader = createLoader(client, testScope = this)

            loader.load("key1")
            loader.load("key2")
            testScheduler.advanceUntilIdle()

            assertEquals(accounts2, loader.accounts())
            assertEquals(projects2, loader.projects())
        }

    @Test
    fun `a null key clears the lists without requests`() =
        runTest {
            val accounts = createAccountsList()
            val projects = createProjectsList()
            val client = mockk<AuthClient>()
            coEvery { client.listAccounts() } returns CompletableFuture.completedFuture(accounts)
            coEvery { client.listProjects() } returns CompletableFuture.completedFuture(projects)

            val loader = createLoader(client, testScope = this)

            loader.load("key1")
            testScheduler.advanceUntilIdle()

            assertNotNull(loader.accounts())
            assertNotNull(loader.projects())

            loader.load(null)
            testScheduler.advanceUntilIdle()

            assertNull(loader.accounts())
            assertNull(loader.projects())
            coVerify(exactly = 1) { client.listAccounts() }
            coVerify(exactly = 1) { client.listProjects() }
        }

    @Test
    fun `settled waits for a replacing load`() =
        runTest {
            val accounts1 = createAccountsList()
            val projects1 = createProjectsList()
            val accounts2 =
                RpcJson.objectNode().apply {
                    putArray("accounts").add("acc2")
                }
            val projects2 =
                RpcJson.objectNode().apply {
                    putArray("projects").add("proj2")
                }

            val client = mockk<AuthClient>()
            var accountsCallCount = 0
            var projectsCallCount = 0

            coEvery { client.listAccounts() } answers {
                accountsCallCount++
                if (accountsCallCount == 1) {
                    CompletableFuture.completedFuture(accounts1)
                } else {
                    CompletableFuture.completedFuture(accounts2)
                }
            }

            coEvery { client.listProjects() } answers {
                projectsCallCount++
                if (projectsCallCount == 1) {
                    CompletableFuture.completedFuture(projects1)
                } else {
                    CompletableFuture.completedFuture(projects2)
                }
            }

            val loader = createLoader(client, testScope = this)

            loader.load("key1")
            loader.load("key2")
            testScheduler.advanceUntilIdle()
            loader.settled()
            testScheduler.advanceUntilIdle()

            assertEquals(accounts2, loader.accounts())
            assertEquals(projects2, loader.projects())
            assertFalse(loader.accountLoading)
        }

    @Test
    fun `accountLoading is true while loading`() =
        runTest {
            val accounts = createAccountsList()
            val projects = createProjectsList()
            val client = mockk<AuthClient>()
            val accountsFuture = CompletableFuture<JsonNode>()
            val projectsFuture = CompletableFuture<JsonNode>()
            coEvery { client.listAccounts() } returns accountsFuture
            coEvery { client.listProjects() } returns projectsFuture

            val dispatcher = StandardTestDispatcher(testScheduler)
            val scope = TestScope(dispatcher)
            val loader = AccountDataLoader(client, mockk(relaxed = true), scope)

            assertFalse(loader.accountLoading)
            scope.launch { loader.load("key1") }
            testScheduler.runCurrent()
            assertTrue(loader.accountLoading)
            accountsFuture.complete(accounts)
            projectsFuture.complete(projects)
            testScheduler.advanceUntilIdle()
            assertFalse(loader.accountLoading)
        }
}
