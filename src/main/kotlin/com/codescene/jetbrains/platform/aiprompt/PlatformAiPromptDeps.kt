package com.codescene.jetbrains.platform.aiprompt

import com.codescene.data.review.Review
import com.codescene.jetbrains.core.aiprompt.AiPromptDeps
import com.codescene.jetbrains.core.aiprompt.SendToChat
import com.codescene.jetbrains.core.aiprompt.pickAiChatWindow
import com.codescene.jetbrains.platform.di.CodeSceneProjectServiceProvider
import com.codescene.jetbrains.platform.objectives.ObjectivesProjectService
import com.codescene.jetbrains.platform.util.Log
import com.codescene.jetbrains.platform.util.showInfoNotification
import com.fasterxml.jackson.databind.JsonNode
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.wm.ToolWindowManager
import java.awt.datatransfer.StringSelection
import java.io.File

class PlatformAiPromptDeps(
    private val project: Project,
) : AiPromptDeps {
    private val services by lazy { CodeSceneProjectServiceProvider.getInstance(project) }
    private val serviceName = "AiPrompt"

    override fun review(fsPath: String): Review? = services.reviewCacheService.getLastKnown(fsPath)

    override fun goalSnapshot(goalId: Long): JsonNode? =
        ObjectivesProjectService.getInstance(project).findSnapshotWithGoal(goalId)

    override fun relativePath(fsPath: String): String {
        val root = contentRoot(fsPath) ?: return fsPath
        val file = LocalFileSystem.getInstance().findFileByPath(fsPath) ?: return fsPath
        return VfsUtilCore.getRelativePath(file, root, '/') ?: fsPath
    }

    override fun repoInstructions(fsPath: String): Pair<String, String>? {
        val root = services.gitService.getRepoRoot(fsPath) ?: contentRoot(fsPath)?.path ?: return null
        val file = File(root, ".codescene/ai-prompt.md")
        return try {
            if (file.isFile) file.path to file.readText(Charsets.UTF_8) else null
        } catch (e: Exception) {
            Log.warn("Could not read ${file.path}: ${e.message}", serviceName)
            null
        }
    }

    override fun personalInstructions(): String = services.settingsProvider.currentState().aiPromptPersonalInstructions

    override fun sendToChat(): SendToChat =
        SendToChat.fromValue(services.settingsProvider.currentState().aiPromptSendToChat)

    override fun openChat(): String? {
        var opened: String? = null
        ApplicationManager.getApplication().invokeAndWait {
            if (project.isDisposed) return@invokeAndWait
            val manager = ToolWindowManager.getInstance(project)
            val chat = pickAiChatWindow(manager.toolWindowIds.toList()) ?: return@invokeAndWait
            val toolWindow = manager.getToolWindow(chat.id)?.takeIf { it.isAvailable } ?: return@invokeAndWait
            toolWindow.activate(null)
            opened = chat.name
        }
        return opened
    }

    override fun copy(text: String) {
        ApplicationManager.getApplication().invokeAndWait {
            CopyPasteManager.getInstance().setContents(StringSelection(text))
        }
    }

    override fun notify(message: String) {
        showInfoNotification(message, project)
    }

    override fun logUsage(
        event: String,
        data: Map<String, Any>,
    ) {
        services.telemetryService.logUsage(event, data)
    }

    override fun warn(message: String) {
        Log.warn(message, serviceName)
    }

    private fun contentRoot(fsPath: String) =
        LocalFileSystem.getInstance().findFileByPath(fsPath)?.let { file ->
            ReadAction.compute<com.intellij.openapi.vfs.VirtualFile?, RuntimeException> {
                ProjectFileIndex.getInstance(project).getContentRootForFile(file)
            }
        }
}
