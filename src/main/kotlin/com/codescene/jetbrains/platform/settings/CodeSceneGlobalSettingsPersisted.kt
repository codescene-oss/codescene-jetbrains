package com.codescene.jetbrains.platform.settings

import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.models.settings.MonitorTreeSortOptions
import com.codescene.jetbrains.core.util.Constants.CODESCENE_SERVER_URL

class CodeSceneGlobalSettingsPersisted {
    var serverUrl: String = CODESCENE_SERVER_URL
    var previewCodeHealthGate: Boolean = false
    var telemetryConsentGiven: Boolean = true
    var telemetryNoticeShown: Boolean = false
    var enableCodeLenses: Boolean = true

    // aceAuthToken / aceTokenConfigured are serialized keys in codescene-settings.xml, kept for
    // compatibility with existing installs (aceAuthToken is only read for the legacy token migration).
    var aceAuthToken: String = ""
    var aceTokenConfigured: Boolean = false
    var codeHealthMonitorEnabled: Boolean = true
    var monitorTreeSortOption: MonitorTreeSortOptions = MonitorTreeSortOptions.SCORE_ASCENDING
    var signInEnabled: Boolean = false
    var signInServerUrl: String = ""
    var signInNudgeDismissed: Boolean = false
    var aiPromptEnabled: Boolean = true
    var aiPromptPersonalInstructions: String = ""
    var aiPromptSendToChat: String = "auto"
    var version: Int? = null
}

fun CodeSceneGlobalSettingsPersisted.toCore(): CodeSceneGlobalSettings =
    CodeSceneGlobalSettings(
        serverUrl = serverUrl,
        previewCodeHealthGate = previewCodeHealthGate,
        telemetryConsentGiven = telemetryConsentGiven,
        telemetryNoticeShown = telemetryNoticeShown,
        enableCodeLenses = enableCodeLenses,
        authTokenConfigured = aceTokenConfigured,
        codeHealthMonitorEnabled = codeHealthMonitorEnabled,
        monitorTreeSortOption = monitorTreeSortOption,
        signInEnabled = signInEnabled,
        signInServerUrl = signInServerUrl,
        signInNudgeDismissed = signInNudgeDismissed,
        aiPromptEnabled = aiPromptEnabled,
        aiPromptPersonalInstructions = aiPromptPersonalInstructions,
        aiPromptSendToChat = aiPromptSendToChat,
        version = version,
    )

fun CodeSceneGlobalSettings.toPersisted(): CodeSceneGlobalSettingsPersisted =
    CodeSceneGlobalSettingsPersisted().also { persisted ->
        persisted.serverUrl = serverUrl
        persisted.previewCodeHealthGate = previewCodeHealthGate
        persisted.telemetryConsentGiven = telemetryConsentGiven
        persisted.telemetryNoticeShown = telemetryNoticeShown
        persisted.enableCodeLenses = enableCodeLenses
        persisted.aceTokenConfigured = authTokenConfigured
        persisted.codeHealthMonitorEnabled = codeHealthMonitorEnabled
        persisted.monitorTreeSortOption = monitorTreeSortOption
        persisted.signInEnabled = signInEnabled
        persisted.signInServerUrl = signInServerUrl
        persisted.signInNudgeDismissed = signInNudgeDismissed
        persisted.aiPromptEnabled = aiPromptEnabled
        persisted.aiPromptPersonalInstructions = aiPromptPersonalInstructions
        persisted.aiPromptSendToChat = aiPromptSendToChat
        persisted.version = version
    }
