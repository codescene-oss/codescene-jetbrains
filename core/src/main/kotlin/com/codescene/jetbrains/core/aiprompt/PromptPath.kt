package com.codescene.jetbrains.core.aiprompt

fun promptPath(
    fsPath: String,
    roots: List<String?>,
): String {
    val file = slashes(fsPath)
    return roots.filterNotNull().firstNotNullOfOrNull { relativeTo(file, slashes(it).trimEnd('/')) } ?: file
}

private fun relativeTo(
    file: String,
    root: String,
): String? {
    val prefix = "$root/"
    return if (file.startsWith(prefix, ignoreCase = true) && root.isNotEmpty()) file.substring(prefix.length) else null
}

private fun slashes(path: String): String = path.replace('\\', '/')
