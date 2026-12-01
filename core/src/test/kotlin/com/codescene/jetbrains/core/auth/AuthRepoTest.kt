package com.codescene.jetbrains.core.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthRepoTest {
    @Test
    fun `nested roots collapse to the outer root`() {
        val roots = listOf("/workspace/repo", "/workspace/repo/subdir", "/workspace/repo/another/deep")
        val result = pickRepo(roots, null)
        assertEquals("/workspace/repo", result?.path)
    }

    @Test
    fun `active file selects its root`() {
        val roots = listOf("/workspace/repo1", "/workspace/repo2")
        val result = pickRepo(roots, "/workspace/repo2/src/file.kt")
        assertEquals("/workspace/repo2", result?.path)
    }

    @Test
    fun `active file in first root selects first`() {
        val roots = listOf("/workspace/repo1", "/workspace/repo2")
        val result = pickRepo(roots, "/workspace/repo1/src/file.kt")
        assertEquals("/workspace/repo1", result?.path)
    }

    @Test
    fun `file outside every root falls back to the first root`() {
        val roots = listOf("/workspace/repo1", "/workspace/repo2")
        val result = pickRepo(roots, "/other/path/file.kt")
        assertEquals("/workspace/repo1", result?.path)
    }

    @Test
    fun `no roots gives null`() {
        val result = pickRepo(emptyList(), "/some/file.kt")
        assertNull(result)
    }

    @Test
    fun `null active file falls back to first root`() {
        val roots = listOf("/workspace/repo1", "/workspace/repo2")
        val result = pickRepo(roots, null)
        assertEquals("/workspace/repo1", result?.path)
    }

    @Test
    fun `Windows-style paths work for roots`() {
        val roots = listOf("C:\\workspace\\repo1", "C:\\workspace\\repo2")
        val result = pickRepo(roots, "C:\\workspace\\repo2\\src\\file.kt")
        assertEquals("C:\\workspace\\repo2", result?.path)
    }

    @Test
    fun `Windows-style paths with nested roots`() {
        val roots = listOf("C:\\workspace\\repo", "C:\\workspace\\repo\\subdir")
        val result = pickRepo(roots, null)
        assertEquals("C:\\workspace\\repo", result?.path)
    }

    @Test
    fun `name is the folder name`() {
        val roots = listOf("/workspace/my-repo")
        val result = pickRepo(roots, null)
        assertEquals("my-repo", result?.name)
    }

    @Test
    fun `name is the folder name with trailing slash`() {
        val roots = listOf("/workspace/my-repo/")
        val result = pickRepo(roots, null)
        assertEquals("my-repo", result?.name)
    }

    @Test
    fun `name works with Windows paths`() {
        val roots = listOf("C:\\workspace\\my-repo")
        val result = pickRepo(roots, null)
        assertEquals("my-repo", result?.name)
    }

    @Test
    fun `multiple outermost roots keeps all`() {
        val roots = listOf("/workspace/repo1", "/other/repo2", "/workspace/repo1/nested")
        val result1 = pickRepo(roots, "/workspace/repo1/file.kt")
        val result2 = pickRepo(roots, "/other/repo2/file.kt")
        assertEquals("/workspace/repo1", result1?.path)
        assertEquals("/other/repo2", result2?.path)
    }

    @Test
    fun `outermost roots with different parents`() {
        val roots = listOf("/home/user/repo1", "/var/projects/repo2", "/home/user/repo1/subdir")
        val collapsed = pickRepo(roots, null)
        assertEquals("/home/user/repo1", collapsed?.path)
    }
}
