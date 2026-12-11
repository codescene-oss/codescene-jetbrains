package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.contracts.ILogger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchFileObserverTest {
    private val bytes = "class A {}".toByteArray()
    private val messages = mutableListOf<String>()
    private val logger =
        object : ILogger {
            override fun info(
                message: String,
                service: String?,
            ) {
                messages += message
            }

            override fun warn(
                message: String,
                service: String?,
            ) {}

            override fun debug(
                message: String,
                service: String?,
            ) {}

            override fun error(
                message: String,
                service: String?,
            ) {}
        }
    private val watch = WorkspaceWatch(windows = false).apply { setScopes(mapOf("/repo" to listOf("src"))) }
    private var ignored = emptySet<String>()
    private var readable = true

    private fun observer() =
        WatchFileObserver(
            watch = watch,
            reader = WorkspaceFileReader(openText = { null }, readBytes = { if (readable) bytes else null }),
            isIgnored = { it in ignored },
            logger = logger,
        )

    @Test
    fun `a supported file in scope is observed without consulting project content`() {
        val observed = observer().observe("/repo", "src/A.cs")

        assertEquals(ObservedFile("/repo/src/A.cs", "/repo", CurrentFile(GitBlobSha.ofBytes(bytes), null)), observed)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `a path outside the watched scopes is rejected and logged`() {
        assertNull(observer().observe("/repo", "docs/A.cs"))
        assertEquals(listOf("watch result for docs/A.cs in /repo not observed: outside watched scopes"), messages)
    }

    @Test
    fun `an unsupported language is rejected and logged`() {
        assertNull(observer().observe("/repo", "src/notes.txt"))
        assertEquals(listOf("watch result for src/notes.txt in /repo not observed: unsupported language"), messages)
    }

    @Test
    fun `a git ignored file is rejected and logged`() {
        ignored = setOf("/repo/src/A.cs")

        assertNull(observer().observe("/repo", "src/A.cs"))
        assertEquals(listOf("watch result for src/A.cs in /repo not observed: ignored by git"), messages)
    }

    @Test
    fun `an unreadable file is rejected and logged`() {
        readable = false

        assertNull(observer().observe("/repo", "src/A.cs"))
        assertEquals(listOf("watch result for src/A.cs in /repo not observed: file not readable"), messages)
    }
}
