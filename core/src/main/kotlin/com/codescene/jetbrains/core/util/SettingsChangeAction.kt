package com.codescene.jetbrains.core.util

import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.telemetry.telemetryAllowed

sealed class SettingsChangeAction {
    object RefreshCodeVision : SettingsChangeAction()

    object StartTelemetrySession : SettingsChangeAction()

    object RefreshWebviews : SettingsChangeAction()
}

fun resolveSettingsChangeActions(
    oldState: CodeSceneGlobalSettings,
    newState: CodeSceneGlobalSettings,
): List<SettingsChangeAction> {
    val actions = mutableListOf<SettingsChangeAction>()

    if (oldState.enableCodeLenses != newState.enableCodeLenses) {
        actions.add(SettingsChangeAction.RefreshCodeVision)
    }

    if (oldState.authTokenConfigured != newState.authTokenConfigured ||
        oldState.aiPromptEnabled != newState.aiPromptEnabled
    ) {
        actions.add(SettingsChangeAction.RefreshWebviews)
    }

    if (!telemetryAllowed(oldState) && telemetryAllowed(newState)) {
        actions.add(SettingsChangeAction.StartTelemetrySession)
    }

    return actions
}
