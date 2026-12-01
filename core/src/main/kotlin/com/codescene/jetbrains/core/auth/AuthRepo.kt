@file:Suppress("ktlint:standard:filename")

package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.WorkspacePaths
import com.codescene.jetbrains.core.git.isPathUnderRoot

data class AuthRepoRef(
    val path: String,
    val name: String,
)

fun pickRepo(
    repoRoots: List<String>,
    activeFile: String?,
): AuthRepoRef? {
    val outermost = outermostRoots(repoRoots)
    if (outermost.isEmpty()) return null

    val root = rootForFile(outermost, activeFile) ?: outermost.first()
    return AuthRepoRef(path = root, name = repoName(root))
}

private fun outermostRoots(repoRoots: List<String>): List<String> {
    val windows = System.getProperty("os.name").startsWith("Windows")
    val normalized = repoRoots.map { WorkspacePaths.normalizeRel(it.replace('\\', '/')) }

    fun isNested(index: Int): Boolean =
        normalized.indices.any { otherIndex ->
            otherIndex != index && isPathUnderRoot(normalized[index], normalized[otherIndex])
        }

    return repoRoots.filterIndexed { index, _ -> !isNested(index) }
}

private fun rootForFile(
    repoRoots: List<String>,
    file: String?,
): String? {
    if (file == null) return null
    return repoRoots.find { root -> isPathUnderRoot(file, root) }
}

private fun repoName(root: String): String {
    val normalized = root.replace('\\', '/')
    val trimmed = normalized.trimEnd('/')
    return trimmed.substringAfterLast('/')
}
