package com.codescene.jetbrains.platform.telemetry

import com.codescene.jetbrains.core.telemetry.repositoryPathsForFile
import com.codescene.jetbrains.core.telemetry.withRepositoryPaths
import com.intellij.openapi.project.ProjectManager
import git4idea.repo.GitRepositoryManager

object TelemetryRepositoryRoots {
    fun forFile(filePath: String?): List<String> {
        if (filePath.isNullOrBlank()) return emptyList()
        return repositoryPathsForFile(filePath, openRepositoryRoots())
    }

    fun withFile(
        data: Map<String, Any>,
        filePath: String?,
    ): Map<String, Any> = withRepositoryPaths(data, forFile(filePath))

    fun ofOpenProjects(): List<String> =
        try {
            openRepositoryRoots()
        } catch (e: Exception) {
            emptyList()
        }

    fun forErrorRedaction(): List<String> =
        try {
            val projects = ProjectManager.getInstance().openProjects.filterNot { it.isDisposed }
            (projects.mapNotNull { it.basePath } + openRepositoryRoots()).distinct()
        } catch (e: Exception) {
            emptyList()
        }

    private fun openRepositoryRoots(): List<String> =
        ProjectManager
            .getInstance()
            .openProjects
            .filterNot { it.isDisposed }
            .flatMap { GitRepositoryManager.getInstance(it).repositories }
            .map { it.root.path }
}
