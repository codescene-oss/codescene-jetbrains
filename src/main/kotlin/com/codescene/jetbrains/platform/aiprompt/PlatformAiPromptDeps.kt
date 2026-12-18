package com.codescene.jetbrains.platform.aiprompt

import com.codescene.data.review.Review
import com.codescene.jetbrains.core.aiprompt.AiChatWindow
import com.codescene.jetbrains.core.aiprompt.AiPromptDeps
import com.codescene.jetbrains.core.aiprompt.ChatOpener
import com.codescene.jetbrains.core.aiprompt.SendToChat
import com.codescene.jetbrains.core.aiprompt.pickAiChatWindow
import com.codescene.jetbrains.core.aiprompt.promptPath
import com.codescene.jetbrains.platform.di.CodeSceneProjectServiceProvider
import com.codescene.jetbrains.platform.objectives.ObjectivesProjectService
import com.codescene.jetbrains.platform.util.Log
import com.codescene.jetbrains.platform.util.showInfoNotification
import com.fasterxml.jackson.databind.JsonNode
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.vfs.LocalFileSystem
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

    override fun relativePath(fsPath: String): String =
        promptPath(fsPath, listOf(services.gitService.getRepoRoot(fsPath), project.basePath, contentRoot(fsPath)?.path))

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

    override fun openChat(setting: SendToChat): AiChatWindow? {
        var opened: AiChatWindow? = null
        ApplicationManager.getApplication().invokeAndWait {
            if (project.isDisposed) return@invokeAndWait
            val chat = pickAiChatWindow(setting) { isInstalled(it) } ?: return@invokeAndWait
            if (chat.opener == ChatOpener.TOOL_WINDOW) {
                ToolWindowManager.getInstance(project).getToolWindow(chat.id)?.activate(null) ?: return@invokeAndWait
            }
            opened = chat
        }
        return opened
    }

    override fun insertIntoChat(
        chat: AiChatWindow,
        text: String,
    ): Boolean =
        when (chat.opener) {
            ChatOpener.TOOL_WINDOW -> ChatInputInserter(project).insert(chat, text)
            ChatOpener.ACTION -> ActionChatOpener(project).open(chat, text)
        }

    private fun isInstalled(chat: AiChatWindow): Boolean =
        when (chat.opener) {
            ChatOpener.TOOL_WINDOW -> ToolWindowManager.getInstance(project).getToolWindow(chat.id)?.isAvailable == true
            ChatOpener.ACTION -> ActionManager.getInstance().getAction(chat.id) != null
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
