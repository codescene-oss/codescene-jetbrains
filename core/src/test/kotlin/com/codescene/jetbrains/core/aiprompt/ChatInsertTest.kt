package com.codescene.jetbrains.core.aiprompt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatInsertTest {
    @Test
    fun `the only input is picked`() {
        assertEquals("input", pickChatInput(listOf("input")) { false })
    }

    @Test
    fun `of several inputs the focused one is picked`() {
        assertEquals("b", pickChatInput(listOf("a", "b", "c")) { it == "b" })
    }

    @Test
    fun `several inputs without one focused give none`() {
        assertNull(pickChatInput(listOf("a", "b")) { false })
        assertNull(pickChatInput(emptyList<String>()) { true })
    }

    @Test
    fun `the insert is retried until the input is found`() {
        val results = ArrayDeque(listOf(ChatInsert.NOT_FOUND, ChatInsert.NOT_FOUND, ChatInsert.INSERTED))
        var pauses = 0

        assertTrue(insertWithRetry(5, { pauses++ }) { results.removeFirst() })
        assertEquals(2, pauses)
    }

    @Test
    fun `an input with text in it is left alone and not retried`() {
        var attempts = 0

        assertFalse(insertWithRetry(5, {}) { ChatInsert.NOT_EMPTY.also { attempts++ } })
        assertEquals(1, attempts)
    }

    @Test
    fun `the insert gives up after the last attempt without pausing again`() {
        var attempts = 0
        var pauses = 0

        assertFalse(insertWithRetry(3, { pauses++ }) { ChatInsert.NOT_FOUND.also { attempts++ } })
        assertEquals(3, attempts)
        assertEquals(2, pauses)
    }

    @Test
    fun `an input holds the prompt regardless of line endings and outer whitespace`() {
        assertTrue(holdsPrompt("Fix it\r\nnow\n", "Fix it\nnow"))
        assertFalse(holdsPrompt("", "Fix it"))
        assertFalse(holdsPrompt("Something else", "Fix it"))
    }
}
