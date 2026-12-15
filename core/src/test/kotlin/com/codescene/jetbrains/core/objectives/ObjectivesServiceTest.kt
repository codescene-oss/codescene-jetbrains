package com.codescene.jetbrains.core.objectives

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjectivesServiceTest : ObjectivesServiceFixture() {
    @Test
    fun `requests nothing without objectives-v1`() {
        capabilities = emptySet()
        val service = started()

        service.setContext(context())

        assertTrue(requests.isEmpty())
        assertEquals(NO_OBJECTIVES, service.view())
    }

    @Test
    fun `requests nothing while auth inactive or unsettled`() {
        val service = started()

        service.setContext(context(active = false))
        service.setContext(context(settled = false))
        service.setContext(context(repoPath = null))

        assertTrue(requests.isEmpty())
    }

    @Test
    fun `loads once settled with a repo and serves the response`() {
        val service = started()

        service.setContext(context())
        requests.single().second.complete(snapshot())

        assertEquals(jackson.readTree("""{"repo-path":"$REPO"}"""), requests.single().first)
        assertEquals(snapshot(), service.view().snapshot)
        assertFalse(service.view().loading)
    }

    @Test
    fun `reports loading while the request is pending`() {
        val service = started()

        service.setContext(context())

        assertTrue(service.view().loading)
        assertNull(service.view().snapshot)
        assertEquals(1, notifications)
    }

    @Test
    fun `same repo context does not reload`() {
        val service = started()

        service.setContext(context())
        service.setContext(context())

        assertEquals(1, requests.size)
    }

    @Test
    fun `repo change reloads`() {
        val service = started()

        service.setContext(context())
        service.setContext(context(repoPath = "/work/other"))

        assertEquals(2, requests.size)
        assertEquals("/work/other", requests[1].first.get("repo-path").asText())
    }

    @Test
    fun `push for the current repo is served and notifies once`() {
        val service = started()
        service.setContext(context())
        requests.single().second.complete(snapshot(variant = "minimal"))
        notifications = 0

        service.onNotification(ObjectivesNotices.CHANGED, snapshot())
        service.onNotification(ObjectivesNotices.CHANGED, snapshot())

        assertEquals(snapshot(), service.view().snapshot)
        assertEquals(1, notifications)
    }

    @Test
    fun `other notifications are ignored`() {
        val service = started()
        service.setContext(context())
        requests.single().second.complete(snapshot(variant = "minimal"))

        service.onNotification("cs-ide/authStatusChanged", snapshot())

        assertEquals(snapshot(variant = "minimal"), service.view().snapshot)
    }

    @Test
    fun `push for another repo is cached silently and found by findSnapshotWithGoal`() {
        val service = started()
        service.setContext(context())
        requests.single().second.complete(snapshot(variant = "minimal"))
        notifications = 0

        service.onNotification(ObjectivesNotices.CHANGED, snapshot(repoRoot = "/work/other"))

        assertEquals(0, notifications)
        assertEquals(snapshot(variant = "minimal"), service.view().snapshot)
        assertEquals("/work/other", service.findSnapshotWithGoal(2)?.get("repo-root")?.asText())
    }

    @Test
    fun `findSnapshotWithGoal prefers the current snapshot`() {
        val service = started()
        service.setContext(context(settled = false))
        service.onNotification(ObjectivesNotices.CHANGED, snapshot(repoRoot = "/work/other"))
        service.setContext(context())
        requests.single().second.complete(snapshot())

        assertEquals(REPO, service.findSnapshotWithGoal(2)?.get("repo-root")?.asText())
        assertNull(service.findSnapshotWithGoal(99))
    }

    @Test
    fun `push before settle is served after settle`() {
        val service = started()
        service.setContext(context(settled = false))
        service.onNotification(ObjectivesNotices.CHANGED, snapshot())

        assertNull(service.view().snapshot)

        service.setContext(context())

        assertEquals(snapshot(), service.view().snapshot)
        assertEquals(1, requests.size)
    }

    @Test
    fun `response from older session is dropped`() {
        val service = started()
        service.setContext(context())
        val stale = requests.single().second

        service.onSessionStarted()
        stale.complete(snapshot(variant = "minimal"))

        assertNull(service.view().snapshot)
        assertEquals(2, requests.size)
    }

    @Test
    fun `session start clears the cache and reloads`() {
        val service = started()
        service.setContext(context())
        requests.single().second.complete(snapshot())

        service.onSessionStarted()

        assertNull(service.view().snapshot)
        assertTrue(service.view().loading)
        assertEquals(2, requests.size)
    }

    @Test
    fun `failed request keeps previous snapshot and stops loading`() {
        val service = started()
        service.setContext(context())
        requests[0].second.complete(snapshot())
        service.onSessionStarted()
        service.onNotification(ObjectivesNotices.CHANGED, snapshot())

        requests[1].second.completeExceptionally(RuntimeException("boom"))

        assertEquals(snapshot(), service.view().snapshot)
        assertFalse(service.view().loading)
    }

    @Test
    fun `stays served while auth re-syncs after settling`() {
        val service = started()
        service.setContext(context())
        requests.single().second.complete(snapshot())

        service.setContext(context(settled = false))

        assertNotNull(service.view().snapshot)
    }

    @Test
    fun `abandoned request stops loading`() {
        val service = started()
        service.setContext(context())

        service.setContext(context(active = false))

        assertFalse(service.view().loading)
    }

    @Test
    fun `windows paths match regardless of case and separator`() {
        val service = started(service(windows = true))

        service.setContext(context(repoPath = "C:\\Git\\X"))
        requests.single().second.complete(snapshot(repoRoot = "c:/Git/x/"))

        assertNotNull(service.view().snapshot)
    }

    @Test
    fun `workSessions follows goal-work-sessions-v1`() {
        capabilities = setOf("objectives-v1", "goal-work-sessions-v1")
        val service = started()
        service.setContext(context())
        requests.single().second.complete(snapshot())

        assertTrue(service.workSessionsCapable)
        assertTrue(service.view().workSessions)
    }
}
