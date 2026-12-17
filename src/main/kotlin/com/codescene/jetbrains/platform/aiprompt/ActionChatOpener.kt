package com.codescene.jetbrains.platform.aiprompt

import com.codescene.jetbrains.core.aiprompt.AiChatWindow
import com.codescene.jetbrains.core.aiprompt.ChatInsert
import com.codescene.jetbrains.core.aiprompt.holdsPrompt
import com.codescene.jetbrains.core.aiprompt.insertWithRetry
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataKey
import com.intellij.openapi.actionSystem.PlatformCoreDataKeys
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.WindowManager

private const val OPEN_ATTEMPTS = 15
private const val OPEN_PAUSE_MS = 200L
private val INITIAL_TEXT = DataKey.create<String>("AgentPrompt.initialText")

class ActionChatOpener(
    private val project: Project,
) {
    fun open(
        chat: AiChatWindow,
        text: String,
    ): Boolean {
        var invoked = false
        ApplicationManager.getApplication().invokeAndWait { invoked = invoke(chat, text) }
        if (!invoked) return false
        return insertWithRetry(OPEN_ATTEMPTS, { Thread.sleep(OPEN_PAUSE_MS) }) {
            var result = ChatInsert.NOT_FOUND
            ApplicationManager.getApplication().invokeAndWait { if (promptShown(text)) result = ChatInsert.INSERTED }
            result
        }
    }

    private fun invoke(
        chat: AiChatWindow,
        text: String,
    ): Boolean {
        if (project.isDisposed) return false
        val action = ActionManager.getInstance().getAction(chat.id) ?: return false
        val context =
            SimpleDataContext
                .builder()
                .add(CommonDataKeys.PROJECT, project)
                .add(PlatformCoreDataKeys.CONTEXT_COMPONENT, WindowManager.getInstance().getFrame(project)?.rootPane)
                .add(INITIAL_TEXT, text)
                .build()
        ActionUtil.invokeAction(action, context, ActionPlaces.UNKNOWN, null, null)
        return true
    }

    private fun promptShown(text: String): Boolean =
        EditorFactory.getInstance().allEditors.any {
            !it.isViewer && it.component.isShowing && holdsPrompt(it.document.text, text)
        }
}
