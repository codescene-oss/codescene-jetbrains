package com.codescene.jetbrains.platform.aiprompt

import com.codescene.jetbrains.core.aiprompt.AiChatWindow
import com.codescene.jetbrains.core.aiprompt.ChatInsert
import com.codescene.jetbrains.core.aiprompt.insertWithRetry
import com.codescene.jetbrains.core.aiprompt.pickChatInput
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.wm.IdeFocusManager
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowManager
import com.intellij.util.ui.UIUtil
import javax.swing.JComponent
import javax.swing.SwingUtilities
import javax.swing.text.JTextComponent

private const val INSERT_ATTEMPTS = 15
private const val INSERT_PAUSE_MS = 200L

private interface ChatInput {
    val component: JComponent
    val text: String

    fun replaceText(text: String)
}

private class EditorInput(
    private val project: Project,
    private val editor: Editor,
) : ChatInput {
    override val component: JComponent get() = editor.contentComponent
    override val text: String get() = editor.document.text

    override fun replaceText(text: String) {
        WriteCommandAction.runWriteCommandAction(project) {
            editor.document.setText(StringUtil.convertLineSeparators(text))
        }
        editor.caretModel.moveToOffset(editor.document.textLength)
    }
}

private class TextInput(
    private val textComponent: JTextComponent,
) : ChatInput {
    override val component: JComponent get() = textComponent
    override val text: String get() = textComponent.text.orEmpty()

    override fun replaceText(text: String) {
        textComponent.text = StringUtil.convertLineSeparators(text)
        textComponent.caretPosition = textComponent.document.length
    }
}

class ChatInputInserter(
    private val project: Project,
) {
    fun insert(
        chat: AiChatWindow,
        text: String,
    ): Boolean =
        insertWithRetry(INSERT_ATTEMPTS, { Thread.sleep(INSERT_PAUSE_MS) }) {
            var result = ChatInsert.NOT_FOUND
            ApplicationManager.getApplication().invokeAndWait {
                chatWindow(chat)?.let { result = tryInsert(it, text) }
            }
            result
        }

    private fun chatWindow(chat: AiChatWindow): ToolWindow? =
        if (project.isDisposed) null else ToolWindowManager.getInstance(project).getToolWindow(chat.id)

    private fun tryInsert(
        window: ToolWindow,
        text: String,
    ): ChatInsert {
        val input =
            pickChatInput(editorInputs(window)) { it.component.hasFocus() }
                ?: pickChatInput(textInputs(window)) { it.component.hasFocus() }
                ?: return ChatInsert.NOT_FOUND
        if (input.text.isNotBlank()) return ChatInsert.NOT_EMPTY
        input.replaceText(text)
        IdeFocusManager.getInstance(project).requestFocus(input.component, true)
        return ChatInsert.INSERTED
    }

    private fun editorInputs(window: ToolWindow): List<ChatInput> =
        EditorFactory
            .getInstance()
            .allEditors
            .filter {
                !it.isViewer && it.document.isWritable && it.component.isShowing &&
                    SwingUtilities.isDescendingFrom(it.component, window.component)
            }.map { EditorInput(project, it) }

    private fun textInputs(window: ToolWindow): List<ChatInput> {
        val editorComponents =
            EditorFactory
                .getInstance()
                .allEditors
                .map { it.contentComponent }
                .toSet()
        return UIUtil
            .findComponentsOfType(window.component, JTextComponent::class.java)
            .filter { it.isEditable && it.isEnabled && it.isShowing && it !in editorComponents }
            .map { TextInput(it) }
    }
}
