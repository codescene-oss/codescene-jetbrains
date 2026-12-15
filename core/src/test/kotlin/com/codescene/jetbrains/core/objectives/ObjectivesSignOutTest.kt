package com.codescene.jetbrains.core.objectives

import com.codescene.jetbrains.core.auth.AuthRepoRef
import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ObjectivesSignOutTest : ObjectivesServiceFixture() {
    @Test
    fun `sign-out drops the served snapshot and notifies`() {
        val service = started()
        service.setContext(context())
        requests.single().second.complete(snapshot())
        service.onNotification(ObjectivesNotices.CHANGED, snapshot(repoRoot = "/work/other"))
        notifications = 0

        service.setContext(signedOut())

        assertNull(service.view().snapshot)
        assertNull(service.findSnapshotWithGoal(2))
        assertEquals(1, notifications)
    }

    @Test
    fun `nothing is stored after sign-out`() {
        val service = started()
        service.setContext(context())
        val inFlight = requests.single().second

        service.setContext(signedOut())
        inFlight.complete(snapshot())
        service.onNotification(ObjectivesNotices.CHANGED, snapshot())

        assertNull(service.view().snapshot)
        assertNull(service.findSnapshotWithGoal(2))
    }

    @Test
    fun `signing in again reloads and serves the new snapshot`() {
        val service = started()
        service.setContext(context())
        requests[0].second.complete(snapshot(variant = "minimal"))
        service.setContext(signedOut())

        service.setContext(context())
        requests[1].second.complete(snapshot())

        assertEquals(2, requests.size)
        assertEquals(snapshot(), service.view().snapshot)
    }

    @Test
    fun `syncing while signed in keeps the snapshot and accepts pushes`() {
        val service = started()
        service.setContext(context())
        requests.single().second.complete(snapshot(variant = "minimal"))

        service.setContext(context(settled = false))
        service.onNotification(ObjectivesNotices.CHANGED, snapshot())

        assertEquals(snapshot(), service.view().snapshot)
    }

    @Test
    fun `objectivesContext maps auth snapshot`() {
        val status = jackson.readTree("""{"state":"signed-in","reauthorize-needed":true}""")
        val auth = INACTIVE_SNAPSHOT.copy(active = true, status = status, repo = AuthRepoRef(REPO, "fake-repo"))

        val signedOut = auth.copy(status = jackson.readTree("""{"state":"signed-out"}"""))

        assertEquals(ObjectivesContext(true, true, true, REPO, true), objectivesContext(auth))
        assertEquals(ObjectivesContext(true, false, true, REPO, true), objectivesContext(auth.copy(syncing = true)))
        assertEquals(ObjectivesContext(true, false, false, REPO, false), objectivesContext(signedOut))
        assertFalse(objectivesContext(auth.copy(active = false)).reauthorizable)
    }
}
