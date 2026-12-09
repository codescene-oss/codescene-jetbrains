package com.codescene.jetbrains.core.settings

import com.codescene.jetbrains.core.contracts.ISettingsChangeListener
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings

class SettingsStateManager {
    private var extensionSettingsState: CodeSceneGlobalSettings =
        CodeSceneGlobalSettings(version = CodeSceneGlobalSettings.CURRENT_SETTINGS_VERSION)
    private val listeners = mutableSetOf<ISettingsChangeListener>()

    fun getState(): CodeSceneGlobalSettings = extensionSettingsState

    fun loadState(state: CodeSceneGlobalSettings) {
        val oldState = extensionSettingsState.copy()
        extensionSettingsState =
            if (state.version == null) {
                state.copy(
                    telemetryConsentGiven = false,
                    version = CodeSceneGlobalSettings.CURRENT_SETTINGS_VERSION,
                )
            } else {
                state
            }
        notifyListeners(oldState, extensionSettingsState.copy())
    }

    fun currentState(): CodeSceneGlobalSettings = extensionSettingsState

    fun updateTelemetryConsent(hasAccepted: Boolean) {
        val oldState = extensionSettingsState.copy()
        extensionSettingsState.telemetryConsentGiven = hasAccepted
        notifyListeners(oldState, extensionSettingsState.copy())
    }

    fun updateTelemetryNoticeShown(shown: Boolean) {
        val oldState = extensionSettingsState.copy()
        extensionSettingsState.telemetryNoticeShown = shown
        notifyListeners(oldState, extensionSettingsState.copy())
    }

    fun updateAuthTokenConfigured(configured: Boolean) {
        val oldState = extensionSettingsState.copy()
        extensionSettingsState.authTokenConfigured = configured
        notifyListeners(oldState, extensionSettingsState.copy())
    }

    fun updateSignInNudgeDismissed(dismissed: Boolean) {
        val oldState = extensionSettingsState.copy()
        extensionSettingsState.signInNudgeDismissed = dismissed
        notifyListeners(oldState, extensionSettingsState.copy())
    }

    fun addSettingsChangeListener(listener: ISettingsChangeListener) {
        listeners += listener
    }

    fun removeSettingsChangeListener(listener: ISettingsChangeListener) {
        listeners -= listener
    }

    fun notifyIfStateChanged(
        oldState: CodeSceneGlobalSettings,
        authTokenChanged: Boolean = false,
    ) {
        val newState = extensionSettingsState.copy()
        if (oldState != newState || authTokenChanged) {
            notifyListeners(oldState, newState, authTokenChanged)
        }
    }

    private fun notifyListeners(
        oldState: CodeSceneGlobalSettings,
        newState: CodeSceneGlobalSettings,
        authTokenChanged: Boolean = false,
    ) {
        listeners.forEach { it.onSettingsChanged(oldState, newState, authTokenChanged) }
    }
}
