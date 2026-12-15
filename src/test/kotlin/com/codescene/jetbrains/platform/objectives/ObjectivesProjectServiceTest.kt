package com.codescene.jetbrains.platform.objectives

import com.codescene.jetbrains.core.auth.AuthRepoRef
import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.cli.CsIdeServerMetadata
import com.codescene.jetbrains.core.cli.CsIdeTransport
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.objectives.ObjectivesClient
import com.codescene.jetbrains.core.objectives.WorkSessionAction
import com.codescene.jetbrains.core.objectives.WorkSessionNotice
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.fasterxml.jackson.databind.JsonNode
import com.intellij.openapi.project.Project
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.util.concurrent.CompletableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ObjectivesProjectServiceTest {
    private val project = mockk<Project>(relaxed = true)
    private val server = mockk<CsIdeServerService>()
    private val sessionRegistration = mockk<AutoCloseable>(relaxed = true)
    private val notificationRegistration = mockk<AutoCloseable>(relaxed = true)
    private val sessionListener = slot<(Long) -> Unit>()
    private val notificationHandler = slot<(String, JsonNode) -> Unit>()
    private val notices = mutableListOf<WorkSessionNotice>()
    private var refreshes = 0
    private val tasks = mutableListOf<Runnable>()
    private val requests = mutableListOf<String>()
    private lateinit var service: ObjectivesProjectService

    private val snapshot =
        RpcJson.mapper.readTree(
            """{"repo-root":"/work/repo","state":"ok","objectives":[{"kind":"goal","id":2}]}""",
        )

    private val auth =
        INACTIVE_SNAPSHOT.copy(
            active = true,
            status = RpcJson.mapper.readTree("""{"state":"signed-in"}"""),
            repo = AuthRepoRef("/work/repo", "repo"),
        )

    @Before
    fun setUp() {
        every { project.isDisposed } returns false
        every { server.addSessionStartListener(capture(sessionListener)) } returns sessionRegistration
        every { server.addNotificationHandler(capture(notificationHandler)) } returns notificationRegistration
        every { server.metadata() } returns
            CsIdeServerMetadata("sha", "1", setOf("objectives-v1", "goal-work-sessions-v1"))
        every { server.objectivesClient() } returns
            ObjectivesClient(
                CsIdeTransport { method, _ ->
                    requests.add(method)
                    if (method == "cs-ide/goalWorkSessionStart") {
                        CompletableFuture.completedFuture(RpcJson.mapper.readTree("""{"result":"signed-out"}"""))
                    } else {
                        CompletableFuture()
                    }
                },
            )
        service =
            ObjectivesProjectService(
                project,
                server,
                { refreshes++ },
                { _, notice -> notices.add(notice) },
                { tasks.add(it) },
            )
        runTasks()
    }

    private fun runTasks() {
        while (tasks.isNotEmpty()) tasks.removeAt(0).run()
    }

    @Test
    fun `session start is handled off the notifying thread`() {
        service.onAuthSnapshot(auth)
        requests.clear()

        sessionListener.captured(2L)

        assertEquals(emptyList<String>(), requests)
        runTasks()
        assertEquals(listOf("cs-ide/objectives"), requests)
    }

    @Test
    fun `startWorkSession is sent off the calling thread`() {
        service.onAuthSnapshot(auth)
        notificationHandler.captured("cs-ide/objectivesChanged", snapshot)

        service.startWorkSession(2)

        assertEquals(listOf("cs-ide/objectives"), requests)
        runTasks()
        assertEquals(listOf("cs-ide/objectives", "cs-ide/goalWorkSessionStart"), requests)
    }

    @Test
    fun `registers session-start and notification listeners and closes them on dispose`() {
        service.dispose()

        verify(exactly = 1) { sessionRegistration.close() }
        verify(exactly = 1) { notificationRegistration.close() }
    }

    @Test
    fun `objectivesChanged push for the auth repo triggers refresh and is served`() {
        service.onAuthSnapshot(auth)
        refreshes = 0

        notificationHandler.captured("cs-ide/objectivesChanged", snapshot)

        assertEquals(1, refreshes)
        assertEquals(snapshot, service.view().snapshot)
    }

    @Test
    fun `session start reloads`() {
        service.onAuthSnapshot(auth)
        notificationHandler.captured("cs-ide/objectivesChanged", snapshot)

        sessionListener.captured(2L)
        runTasks()

        assertNull(service.view().snapshot)
    }

    @Test
    fun `startWorkSession shows the mapped notice`() {
        service.onAuthSnapshot(auth)
        notificationHandler.captured("cs-ide/objectivesChanged", snapshot)

        service.startWorkSession(2)
        runTasks()

        assertEquals(
            listOf(WorkSessionNotice("Sign in to CodeScene to use work sessions.", WorkSessionAction.SIGN_IN)),
            notices,
        )
    }
}
