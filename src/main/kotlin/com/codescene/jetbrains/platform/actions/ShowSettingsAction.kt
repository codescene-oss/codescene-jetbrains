package com.codescene.jetbrains.platform.actions

import com.codescene.jetbrains.core.handler.telemetryForOpenSettings
import com.codescene.jetbrains.core.util.Constants.CODESCENE
import com.codescene.jetbrains.platform.di.CodeSceneProjectServiceProvider
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.options.ShowSettingsUtil

class ShowSettingsAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun update(e: AnActionEvent) {
        e.presentation.text = "Open $CODESCENE Settings"
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        ShowSettingsUtil.getInstance().showSettingsDialog(
            project,
            CODESCENE,
        )
        val event = telemetryForOpenSettings()
        CodeSceneProjectServiceProvider.getInstance(project).telemetryService.logUsage(event.eventName, event.data)
    }
}
