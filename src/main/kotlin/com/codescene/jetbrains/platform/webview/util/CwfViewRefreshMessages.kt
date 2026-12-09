package com.codescene.jetbrains.platform.webview.util

import com.codescene.jetbrains.core.flag.RuntimeFlags
import com.codescene.jetbrains.core.mapper.DocumentationMapper
import com.intellij.openapi.project.Project

fun docsRefreshMessage(project: Project): String? {
    val docsData = getDocsUserData(project) ?: return null
    return DocumentationMapper().toMessage(docsData, devmode = RuntimeFlags.isDevMode)
}
