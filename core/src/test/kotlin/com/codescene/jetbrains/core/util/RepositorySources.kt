package com.codescene.jetbrains.core.util

import java.io.File

fun repositoryRoot(): File =
    generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile && File(it, "core").isDirectory }

fun mainKotlinSources(): List<File> {
    val root = repositoryRoot()
    val mainDirs =
        listOf(
            File(root, "src/main/kotlin"),
            File(root, "core/src/main/kotlin"),
        )
    return mainDirs.flatMap { dir ->
        if (dir.exists()) {
            dir.walk().filter { it.isFile && it.extension == "kt" }.toList()
        } else {
            emptyList()
        }
    }
}

fun mainSourcesContaining(text: String): List<String> {
    val root = repositoryRoot()
    return mainKotlinSources()
        .filter { it.readText().contains(text) }
        .map { it.relativeTo(root).path.replace('\\', '/') }
}
