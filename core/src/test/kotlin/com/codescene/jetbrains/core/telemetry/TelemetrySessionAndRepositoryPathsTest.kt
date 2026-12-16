package com.codescene.jetbrains.core.telemetry

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TelemetrySessionAndRepositoryPathsTest {
    private fun eventData(
        data: Map<String, Any>,
        sessionId: String? = null,
        defaultRepositoryPaths: List<String> = emptyList(),
    ) = buildTelemetryEventData(
        editorType = "jetbrains",
        eventName = "evt",
        data = data,
        ideInfo = "idea",
        editorVersion = "2023.3.8",
        pluginVersion = "1.0.0",
        sessionId = sessionId,
        defaultRepositoryPaths = defaultRepositoryPaths,
    )

    private val runtime =
        TelemetryRuntimeInfo(
            eventTime = "2026-01-02T03:04:05Z",
            processPlatform = "win32",
            processArch = "x64",
            internal = false,
        )

    @Test
    fun `buildTelemetryEventData moves repository paths out of the free-form data`() {
        val result = eventData(mapOf(REPOSITORY_PATHS_KEY to listOf("/repo"), "k" to "v"))

        assertEquals(listOf("/repo"), result.repositoryPaths)
        assertEquals(mapOf("k" to "v"), result.additionalProperties)
    }

    @Test
    fun `buildTelemetryEventData keeps only non-blank string repository paths`() {
        val result = eventData(mapOf(REPOSITORY_PATHS_KEY to listOf("/repo", "", 3, " ")))

        assertEquals(listOf("/repo"), result.repositoryPaths)
    }

    @Test
    fun `buildTelemetryEventData falls back to the default repository paths`() {
        val result = eventData(mapOf("k" to "v"), defaultRepositoryPaths = listOf("/a", "", "/b", "/a"))

        assertEquals(listOf("/a", "/b"), result.repositoryPaths)
    }

    @Test
    fun `buildTelemetryEventData prefers the caller-supplied repository paths over the defaults`() {
        val result =
            eventData(mapOf(REPOSITORY_PATHS_KEY to listOf("/repo")), defaultRepositoryPaths = listOf("/a", "/b"))

        assertEquals(listOf("/repo"), result.repositoryPaths)
    }

    @Test
    fun `buildTelemetryEventData carries the session id`() {
        assertEquals("session-1", eventData(emptyMap(), sessionId = "session-1").sessionId)
    }

    @Test
    fun `buildTelemetryEvent maps the session id and repository paths to the declared fields`() {
        val event =
            buildTelemetryEvent(
                eventData(mapOf(REPOSITORY_PATHS_KEY to listOf("/a", "/b")), sessionId = "session-1"),
                runtime,
            )

        assertEquals("session-1", event.sessionId.orElse(null))
        assertEquals(listOf("/a", "/b"), event.repositoryPaths.orElse(null))
        assertFalse(event.additionalProperties.containsKey(REPOSITORY_PATHS_KEY))
    }

    @Test
    fun `buildTelemetryEvent leaves the fields unset when nothing is known`() {
        val event = buildTelemetryEvent(eventData(emptyMap()), runtime)

        assertNull(event.sessionId.orElse(null))
        assertNull(event.repositoryPaths.orElse(null))
    }

    @Test
    fun `withRepositoryPaths adds the key only when there are paths`() {
        assertEquals(mapOf("k" to 1), withRepositoryPaths(mapOf("k" to 1), emptyList()))
        assertEquals(
            mapOf("k" to 1, REPOSITORY_PATHS_KEY to listOf("/repo")),
            withRepositoryPaths(mapOf("k" to 1), listOf("/repo")),
        )
    }

    @Test
    fun `repositoryPathsForFile picks the innermost repository containing the file`() {
        val roots = listOf("C:/git/outer", "C:/git/outer/inner", "C:/git/other")

        assertEquals(listOf("C:/git/outer/inner"), repositoryPathsForFile("C:/git/outer/inner/src/A.kt", roots))
        assertEquals(listOf("C:/git/outer"), repositoryPathsForFile("C:/git/outer/src/A.kt", roots))
    }

    @Test
    fun `repositoryPathsForFile accepts backslash separated file paths`() {
        assertEquals(listOf("C:/git/repo"), repositoryPathsForFile("C:\\git\\repo\\src\\A.kt", listOf("C:/git/repo")))
    }

    @Test
    fun `repositoryPathsForFile does not match a sibling directory sharing a prefix`() {
        assertEquals(emptyList<String>(), repositoryPathsForFile("C:/git/repo2/A.kt", listOf("C:/git/repo")))
    }

    @Test
    fun `repositoryPathsForFile returns nothing for a missing or blank file`() {
        assertEquals(emptyList<String>(), repositoryPathsForFile(null, listOf("/repo")))
        assertEquals(emptyList<String>(), repositoryPathsForFile("", listOf("/repo")))
    }

    @Test
    fun `a telemetry session keeps one id and a new session gets another`() {
        val session = TelemetrySession()

        assertEquals(session.id, session.id)
        assertNotEquals(session.id, TelemetrySession().id)
        UUID.fromString(session.id)
    }
}
