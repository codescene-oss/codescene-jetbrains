package com.codescene.jetbrains.platform.util

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import java.io.File
import javax.swing.SwingUtilities

private fun resolveTextEditorForFilePath(
    project: Project,
    filePath: String,
    source: String,
): Editor? {
    val editorManager = FileEditorManager.getInstance(project)
    if (filePath.isNotBlank()) {
        val virtualFile =
            LocalFileSystem.getInstance().findFileByPath(filePath)
                ?: LocalFileSystem.getInstance().findFileByIoFile(File(filePath))
        if (virtualFile != null) {
            val opened =
                editorManager.openTextEditor(OpenFileDescriptor(project, virtualFile), true)
            if (opened != null) {
                return opened
            }
        }
    }

    val openEditor =
        editorManager.allEditors.firstOrNull { filePath.isNotBlank() && it.file.path == filePath }
            ?: editorManager.allEditors.firstOrNull()

    if (editorManager.selectedTextEditor == null && openEditor != null) {
        Log.debug("Selected editor was null, opening file: ${openEditor.file.path}", source)
        editorManager.openFile(openEditor.file, true, true)
    }

    return editorManager.selectedTextEditor
}

fun getSelectedTextEditor(
    project: Project,
    filePath: String,
    source: String = "",
): Editor? {
    if (SwingUtilities.isEventDispatchThread()) {
        return resolveTextEditorForFilePath(project, filePath, source)
    }

    var result: Editor? = null
    ApplicationManager.getApplication().invokeAndWait {
        result = resolveTextEditorForFilePath(project, filePath, source)
    }
    return result
}
