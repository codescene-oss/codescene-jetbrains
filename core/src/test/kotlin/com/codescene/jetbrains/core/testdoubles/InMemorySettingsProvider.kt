package com.codescene.jetbrains.core.testdoubles

import com.codescene.jetbrains.core.contracts.ISettingsProvider
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.util.isAuthTokenConfigured

class InMemorySettingsProvider(
    private var settings: CodeSceneGlobalSettings = CodeSceneGlobalSettings(),
    private var authToken: String = "",
) : ISettingsProvider {
    override fun currentState(): CodeSceneGlobalSettings = settings

    override fun getAuthToken(): String = authToken

    override fun setAuthToken(token: String) {
        authToken = token
        settings = settings.copy(authTokenConfigured = isAuthTokenConfigured(token))
    }

    override fun updateTelemetryConsent(hasAccepted: Boolean) {
        settings = settings.copy(telemetryConsentGiven = hasAccepted)
    }

    override fun updateTelemetryNoticeShown(shown: Boolean) {
        settings = settings.copy(telemetryNoticeShown = shown)
    }

    override fun updateSignInNudgeDismissed(dismissed: Boolean) {
        settings = settings.copy(signInNudgeDismissed = dismissed)
    }
}
