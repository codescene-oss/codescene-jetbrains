package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.util.isSupportedLanguage
import java.io.File

class WatchFileObserver(
    private val watch: WorkspaceWatch,
    private val reader: WorkspaceFileReader,
    private val isIgnored: (String) -> Boolean,
    private val logger: ILogger,
) {
    fun observe(
        repoRoot: String,
        relPath: String,
    ): ObservedFile? {
        val resolved = watch.resolve(repoRoot, relPath) ?: return reject(repoRoot, relPath, "outside watched scopes")
        val absolutePath = resolved.absolutePath
        if (!isSupportedLanguage(File(absolutePath).extension)) {
            return reject(repoRoot, relPath, "unsupported language")
        }
        if (isIgnored(absolutePath)) return reject(repoRoot, relPath, "ignored by git")
        val current = reader.current(absolutePath) ?: return reject(repoRoot, relPath, "file not readable")
        return ObservedFile(absolutePath, resolved.repoRoot, current)
    }

    private fun reject(
        repoRoot: String,
        relPath: String,
        reason: String,
    ): ObservedFile? {
        logger.info("watch result for $relPath in $repoRoot not observed: $reason", LOG_SERVICE)
        return null
    }

    private companion object {
        const val LOG_SERVICE = "WatchFileObserver"
    }
}
