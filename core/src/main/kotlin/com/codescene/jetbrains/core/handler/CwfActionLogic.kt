package com.codescene.jetbrains.core.handler

import com.codescene.jetbrains.core.git.isPathUnderRoot
import com.codescene.jetbrains.core.models.message.OpenDocsForFunction
import com.codescene.jetbrains.core.models.shared.FileMetaType
import com.codescene.jetbrains.core.models.view.DocsData
import com.codescene.jetbrains.core.util.AllowedUrlRule
import com.codescene.jetbrains.core.util.Constants.ALLOWED_URL_RULES
import com.codescene.jetbrains.core.util.TelemetryEvents
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.nio.file.Paths

fun isUrlAllowed(url: String): Boolean {
    if (url.isBlank()) return false

    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return false

    return uri.scheme == "https" &&
        uri.userInfo == null &&
        uri.port == -1 &&
        !host.endsWith(".") &&
        ALLOWED_URL_RULES.any { it.matches(host, uri.path.orEmpty()) }
}

private fun AllowedUrlRule.matches(
    host: String,
    path: String,
): Boolean =
    (host == this.host || (includeSubdomains && host.endsWith(".${this.host}"))) &&
        (pathPrefix == null || path.startsWith(pathPrefix))

internal fun resolveRealPathString(path: Path): String? =
    try {
        path.toRealPath().toString()
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

internal fun isRealPathUnderAllowedRoot(
    candidatePath: Path,
    root: String,
): Boolean {
    if (root.isBlank()) {
        return false
    }
    val rootPath =
        try {
            Paths.get(root)
        } catch (_: InvalidPathException) {
            return false
        }
    val realRoot = resolveRealPathString(rootPath) ?: return false
    val realTarget = resolveRealPathString(candidatePath) ?: return false
    return isPathUnderRoot(realTarget, realRoot)
}

private fun isRejectedCwfFilePathInput(trimmed: String): Boolean =
    trimmed.isEmpty() || trimmed.indexOf('\u0000') >= 0 || trimmed.lowercase().startsWith("file:")

internal fun parseCwfPath(trimmed: String): Path? =
    try {
        Paths.get(trimmed)
    } catch (_: InvalidPathException) {
        null
    }

private fun isAbsoluteCwfPathAllowed(
    path: Path,
    allowedRoots: Collection<String>,
): Boolean {
    return allowedRoots.any { root -> isRealPathUnderAllowedRoot(path.toAbsolutePath(), root) }
}

private fun isRelativeCwfPathAllowed(
    trimmed: String,
    allowedRoots: Collection<String>,
): Boolean =
    allowedRoots.any { root ->
        val combined =
            try {
                Paths.get(root, trimmed).toAbsolutePath().normalize()
            } catch (_: InvalidPathException) {
                return@any false
            }
        isRealPathUnderAllowedRoot(combined, root)
    }

fun isCwfLocalFilePathAllowed(
    filePath: String,
    allowedRoots: Collection<String>,
): Boolean {
    val trimmed = filePath.trim()
    if (isRejectedCwfFilePathInput(trimmed)) {
        return false
    }
    val path = parseCwfPath(trimmed) ?: return false
    return when {
        path.isAbsolute || trimmed.startsWith("/") -> isAbsoluteCwfPathAllowed(path, allowedRoots)
        else -> isRelativeCwfPathAllowed(trimmed, allowedRoots)
    }
}

fun toDocsData(docsForFunction: OpenDocsForFunction): DocsData =
    DocsData(
        docType = docsForFunction.docType,
        fileData =
            FileMetaType(
                fileName = docsForFunction.fileName,
                fn = docsForFunction.fn,
            ),
    )

data class CwfTelemetryEvent(
    val eventName: String,
    val data: Map<String, Any> = emptyMap(),
)

fun telemetryForOpenUrl(url: String): CwfTelemetryEvent =
    CwfTelemetryEvent(TelemetryEvents.OPEN_LINK, mutableMapOf(Pair("host", telemetryHost(url))))

private fun telemetryHost(url: String): String {
    return try {
        URI(url).host?.lowercase() ?: ""
    } catch (_: URISyntaxException) {
        ""
    }
}

fun telemetryForOpenSettings(): CwfTelemetryEvent = CwfTelemetryEvent(TelemetryEvents.OPEN_SETTINGS)
