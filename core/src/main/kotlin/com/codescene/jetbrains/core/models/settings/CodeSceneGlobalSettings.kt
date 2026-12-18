package com.codescene.jetbrains.core.models.settings

import com.codescene.jetbrains.core.util.Constants.CODESCENE_SERVER_URL

enum class MonitorTreeSortOptions {
    FILE_NAME, // Sort by key in alphabetic order (ascending)
    SCORE_ASCENDING, // Sort by largest decline
    SCORE_DESCENDING, // Sort by smallest decline
}

data class CodeSceneGlobalSettings(
    var serverUrl: String = CODESCENE_SERVER_URL,
    var previewCodeHealthGate: Boolean = false,
    var telemetryConsentGiven: Boolean = true,
    var telemetryNoticeShown: Boolean = false,
    var enableCodeLenses: Boolean = true,
    var authTokenConfigured: Boolean = false,
    // This is a freemium flag for the Code Health Monitor. If a proper CHM feature flag becomes necessary, use the same approach as CWF. If not,
    // TODO delete this after the integration with core is complete.
    val codeHealthMonitorEnabled: Boolean = true,
    var monitorTreeSortOption: MonitorTreeSortOptions = MonitorTreeSortOptions.SCORE_ASCENDING,
    var signInEnabled: Boolean = false,
    var signInServerUrl: String = "",
    var signInNudgeDismissed: Boolean = false,
    var aiPromptEnabled: Boolean = true,
    var aiPromptPersonalInstructions: String = "",
    var aiPromptSendToChat: String = "auto",
    var version: Int? = null,
) {
    companion object {
        const val CURRENT_SETTINGS_VERSION = 1
    }
}
