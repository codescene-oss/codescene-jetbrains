package com.codescene.jetbrains.core.aiprompt

import org.junit.Assert.assertEquals
import org.junit.Test

class PromptPathTest {
    @Test
    fun `the path is relative to the first root that contains the file`() {
        assertEquals(
            "core/src/main/kotlin/Foo.kt",
            promptPath("C:\\repo\\core\\src\\main\\kotlin\\Foo.kt", listOf("C:/repo", "C:/repo/core/src/main")),
        )
    }

    @Test
    fun `roots that do not contain the file are skipped`() {
        assertEquals("src/a.kt", promptPath("/work/app/src/a.kt", listOf(null, "/other", "/work/app/")))
    }

    @Test
    fun `a root is not matched by a sibling with the same prefix`() {
        assertEquals("/work/app2/a.kt", promptPath("/work/app2/a.kt", listOf("/work/app")))
    }

    @Test
    fun `drive letters match regardless of case`() {
        assertEquals("src/a.kt", promptPath("c:/repo/src/a.kt", listOf("C:/repo")))
    }

    @Test
    fun `a file outside every root keeps its path with forward slashes`() {
        assertEquals("D:/elsewhere/a.kt", promptPath("D:\\elsewhere\\a.kt", listOf("C:/repo")))
    }
}
