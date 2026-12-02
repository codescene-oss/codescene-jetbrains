package com.codescene.jetbrains.core.util

import com.codescene.jetbrains.core.flag.AceAvailability
import com.codescene.jetbrains.core.models.settings.AceStatus
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.telemetry.telemetryAllowed

sealed class SettingsChangeAction {
    object RefreshCodeVision : SettingsChangeAction()

    data class RefreshAceUI(val enabled: Boolean) : SettingsChangeAction()

    object PublishAceStatusChange : SettingsChangeAction()

    object UpdateStatusBarWidget : SettingsChangeAction()

    object StartTelemetrySession : SettingsChangeAction()
}

fun resolveSettingsChangeActions(
    oldState: CodeSceneGlobalSettings,
    newState: CodeSceneGlobalSettings,
    aceAuthTokenChanged: Boolean = false,
    aceEnabled: Boolean = AceAvailability.ENABLED,
): List<SettingsChangeAction> {
    val actions = mutableListOf<SettingsChangeAction>()

    if (oldState.enableCodeLenses != newState.enableCodeLenses) {
        actions.add(SettingsChangeAction.RefreshCodeVision)
    }

    if (!telemetryAllowed(oldState) && telemetryAllowed(newState)) {
        actions.add(SettingsChangeAction.StartTelemetrySession)
    }

    if (!aceEnabled) {
        return actions
    }

    if (oldState.aceStatus != newState.aceStatus) {
        actions.add(SettingsChangeAction.RefreshAceUI(newState.aceStatus != AceStatus.DEACTIVATED))
        actions.add(SettingsChangeAction.PublishAceStatusChange)
    }

    if (oldState.aceTokenConfigured != newState.aceTokenConfigured || aceAuthTokenChanged) {
        actions.add(SettingsChangeAction.RefreshAceUI(newState.aceTokenConfigured))
        actions.add(SettingsChangeAction.UpdateStatusBarWidget)
    }

    return actions
}
