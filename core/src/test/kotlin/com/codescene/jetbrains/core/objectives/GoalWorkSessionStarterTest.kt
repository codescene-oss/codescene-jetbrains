package com.codescene.jetbrains.core.objectives

import com.codescene.jetbrains.core.TestLogger
import com.codescene.jetbrains.core.cli.CsIdeTransport
import com.codescene.jetbrains.core.contract.ContractBundle
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import java.util.concurrent.CompletableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalWorkSessionStarterTest {
    private val jackson = ContractBundle.mapper
    private var capabilities = setOf("objectives-v1", "goal-work-sessions-v1")
    private var startAnswer: CompletableFuture<JsonNode> = result("started")
    private val startCalls = mutableListOf<JsonNode>()

    private val client =
        ObjectivesClient(
            CsIdeTransport { method, params ->
                if (method == "cs-ide/goalWorkSessionStart") {
                    startCalls.add(params)
                    startAnswer
                } else {
                    CompletableFuture()
                }
            },
        )

    private fun result(value: String): CompletableFuture<JsonNode> =
        CompletableFuture.completedFuture(jackson.readTree("""{"result":"$value"}"""))

    private fun service(
        reauthorizable: Boolean = false,
        repoRoot: String = "/work/fake-repo",
    ): ObjectivesService =
        ObjectivesService(client, { capabilities }, TestLogger).also { service ->
            service.onSessionStarted()
            service.setContext(ObjectivesContext(true, true, true, "/work/fake-repo", reauthorizable))
            val snapshot = ContractBundle.default.fixture("objectives-snapshot", "work-sessions") as ObjectNode
            service.onNotification(ObjectivesNotices.CHANGED, snapshot.deepCopy().put("repo-root", repoRoot))
        }

    private fun start(
        goalId: Long = 2,
        reauthorizable: Boolean = false,
    ): WorkSessionNotice? = GoalWorkSessionStarter(service(reauthorizable), client, TestLogger).start(goalId).get()

    @Test
    fun `ignores when not capable`() {
        capabilities = setOf("objectives-v1")

        assertNull(start())
        assertTrue(startCalls.isEmpty())
    }

    @Test
    fun `ignores unknown goal`() {
        assertNull(start(goalId = 99))
        assertTrue(startCalls.isEmpty())
    }

    @Test
    fun `uses the repo-root of the snapshot containing the goal`() {
        GoalWorkSessionStarter(service(repoRoot = "/work/other"), client, TestLogger).start(2).get()

        assertEquals("""{"repo-path":"/work/other","goal-id":2}""", startCalls.single().toString())
    }

    @Test
    fun `started shows nothing`() {
        startAnswer = result("started")

        assertNull(start())
    }

    @Test
    fun `unavailable shows nothing`() {
        startAnswer = result("unavailable")

        assertNull(start())
    }

    @Test
    fun `goal-inactive explains the goal is inactive`() {
        startAnswer = result("goal-inactive")

        assertEquals(
            WorkSessionNotice("This Goal is no longer active, so a work session can't be started."),
            start(),
        )
    }

    @Test
    fun `parent-inactive explains the policy is inactive`() {
        startAnswer = result("parent-inactive")

        assertEquals(
            WorkSessionNotice("This Goal's Policy is inactive, so a work session can't be started."),
            start(),
        )
    }

    @Test
    fun `network asks to try again`() {
        startAnswer = result("network")

        assertEquals(WorkSessionNotice(NETWORK), start())
    }

    @Test
    fun `rpc failure gives network notice`() {
        startAnswer = CompletableFuture.failedFuture(RuntimeException("down"))

        assertEquals(WorkSessionNotice(NETWORK), start())
    }

    @Test
    fun `scope-missing offers re-authorize only when reauthorizable`() {
        startAnswer = result("scope-missing")

        assertEquals(
            WorkSessionNotice("Re-authorize CodeScene to use work sessions.", WorkSessionAction.REAUTHORIZE),
            start(reauthorizable = true),
        )
        assertEquals(WorkSessionNotice("Your access token doesn't allow work sessions."), start())
    }

    @Test
    fun `signed-out offers sign in`() {
        startAnswer = result("signed-out")

        assertEquals(
            WorkSessionNotice("Sign in to CodeScene to use work sessions.", WorkSessionAction.SIGN_IN),
            start(),
        )
    }

    @Test
    fun `actions carry their button labels`() {
        assertEquals("Re-authorize", WorkSessionAction.REAUTHORIZE.label)
        assertEquals("Sign in", WorkSessionAction.SIGN_IN.label)
    }

    private companion object {
        const val NETWORK = "Couldn't reach CodeScene to start the work session. Try again."
    }
}
