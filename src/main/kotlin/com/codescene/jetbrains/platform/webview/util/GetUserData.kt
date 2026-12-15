package com.codescene.jetbrains.platform.webview.util

import com.codescene.jetbrains.core.models.view.DocsData
import com.codescene.jetbrains.platform.UiLabelsBundle
import com.codescene.jetbrains.platform.fileeditor.documentation.CWF_DOCS_DATA_KEY
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key

/**
 * Retrieves user data stored in a custom editor tab of a given type.
 *
 * @param T Type of the user data.
 * @param project The IntelliJ project.
 * @param tabTitle The display name of the tab to look for.
 * @param key The Key associated with the user data.
 * @return The user data if a matching open file is found, null otherwise.
 */
private fun <T> getUserDataForTab(
    project: Project,
    tabTitle: String,
    key: Key<T>,
): T? =
    FileEditorManager
        .getInstance(project)
        .openFiles
        .find { it.name == tabTitle }
        ?.getUserData(key)

fun getDocsUserData(project: Project): DocsData? =
    getUserDataForTab(project, UiLabelsBundle.message("codeSmellDocs"), CWF_DOCS_DATA_KEY)
