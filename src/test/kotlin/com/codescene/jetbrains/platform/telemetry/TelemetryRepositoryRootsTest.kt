package com.codescene.jetbrains.platform.telemetry

import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.vfs.VirtualFile
import git4idea.repo.GitRepository
import git4idea.repo.GitRepositoryManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TelemetryRepositoryRootsTest {
    private val projectManager = mockk<ProjectManager>()

    @Before
    fun setUp() {
        mockkStatic(ProjectManager::class)
        mockkStatic(GitRepositoryManager::class)
        every { ProjectManager.getInstance() } returns projectManager
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun project(
        vararg roots: String,
        disposed: Boolean = false,
        basePath: String? = null,
    ): Project {
        val project =
            mockk<Project> {
                every { isDisposed } returns disposed
                every { this@mockk.basePath } returns basePath
            }
        val manager = mockk<GitRepositoryManager> { every { repositories } returns roots.map(::repo) }
        every { GitRepositoryManager.getInstance(project) } returns manager
        return project
    }

    private fun repo(path: String): GitRepository {
        val root = mockk<VirtualFile> { every { this@mockk.path } returns path }
        return mockk { every { this@mockk.root } returns root }
    }

    @Test
    fun `ofOpenProjects lists the git roots of every open project`() {
        every { projectManager.openProjects } returns
            arrayOf(project("/a", "/b"), project("/c"), project("/gone", disposed = true))

        assertEquals(listOf("/a", "/b", "/c"), TelemetryRepositoryRoots.ofOpenProjects())
    }

    @Test
    fun `ofOpenProjects returns nothing when the projects cannot be read`() {
        every { projectManager.openProjects } throws IllegalStateException("shutting down")

        assertEquals(emptyList<String>(), TelemetryRepositoryRoots.ofOpenProjects())
    }

    @Test
    fun `forErrorRedaction lists the base paths and git roots of every open project once`() {
        every { projectManager.openProjects } returns
            arrayOf(
                project("/a", "/a/sub", basePath = "/a"),
                project(basePath = "/no-git"),
                project("/gone", disposed = true, basePath = "/gone"),
            )

        assertEquals(listOf("/a", "/no-git", "/a/sub"), TelemetryRepositoryRoots.forErrorRedaction())
    }

    @Test
    fun `forErrorRedaction returns nothing when the projects cannot be read`() {
        every { projectManager.openProjects } throws IllegalStateException("shutting down")

        assertEquals(emptyList<String>(), TelemetryRepositoryRoots.forErrorRedaction())
    }
}
