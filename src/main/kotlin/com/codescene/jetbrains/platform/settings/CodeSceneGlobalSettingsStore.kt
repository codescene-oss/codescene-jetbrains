package com.codescene.jetbrains.platform.settings

import com.codescene.jetbrains.core.contracts.ISettingsChangeListener
import com.codescene.jetbrains.core.contracts.ISettingsProvider
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.settings.SettingsStateManager
import com.codescene.jetbrains.core.util.isAuthTokenConfigured
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage

@State(
    name = "CodeSceneGlobalSettings",
    storages = [Storage("codescene-settings.xml")],
)
@Service(Service.Level.APP)
class CodeSceneGlobalSettingsStore : PersistentStateComponent<CodeSceneGlobalSettingsPersisted>, ISettingsProvider {
    private val stateManager = SettingsStateManager()

    override fun getState(): CodeSceneGlobalSettingsPersisted =
        stateManager.getState().toPersisted().apply {
            aceAuthToken = ""
        }

    override fun loadState(state: CodeSceneGlobalSettingsPersisted) {
        val legacyToken = state.aceAuthToken.takeIf { isAuthTokenConfigured(it) }
        val tokenConfigured = state.aceTokenConfigured || legacyToken != null
        stateManager.loadState(state.toCore().copy(authTokenConfigured = tokenConfigured))
        if (legacyToken != null) {
            migrateLegacyAuthToken(legacyToken)
        }
    }

    private fun migrateLegacyAuthToken(legacyToken: String) {
        ApplicationManager.getApplication().executeOnPooledThread {
            AuthTokenStore.setToken(legacyToken)
            stateManager.updateAuthTokenConfigured(true)
            ApplicationManager.getApplication().invokeLater {
                ApplicationManager.getApplication().saveSettings()
            }
        }
    }

    override fun currentState(): CodeSceneGlobalSettings = stateManager.currentState()

    override fun getAuthToken(): String = AuthTokenStore.getToken()

    override fun setAuthToken(token: String) {
        AuthTokenStore.setToken(token)
        stateManager.updateAuthTokenConfigured(isAuthTokenConfigured(token))
        ApplicationManager.getApplication().invokeLater {
            ApplicationManager.getApplication().saveSettings()
        }
    }

    override fun updateTelemetryConsent(hasAccepted: Boolean) {
        stateManager.updateTelemetryConsent(hasAccepted)
        ApplicationManager.getApplication().invokeLater {
            ApplicationManager.getApplication().saveSettings()
        }
    }

    override fun updateTelemetryNoticeShown(shown: Boolean) {
        stateManager.updateTelemetryNoticeShown(shown)
        ApplicationManager.getApplication().invokeLater {
            ApplicationManager.getApplication().saveSettings()
        }
    }

    override fun updateSignInNudgeDismissed(dismissed: Boolean) {
        stateManager.updateSignInNudgeDismissed(dismissed)
        ApplicationManager.getApplication().invokeLater {
            ApplicationManager.getApplication().saveSettings()
        }
    }

    fun addSettingsChangeListener(listener: ISettingsChangeListener) {
        stateManager.addSettingsChangeListener(listener)
    }

    fun removeSettingsChangeListener(listener: ISettingsChangeListener) {
        stateManager.removeSettingsChangeListener(listener)
    }

    fun notifyIfStateChanged(
        oldState: CodeSceneGlobalSettings,
        previousAuthToken: String? = null,
    ) {
        val tokenChanged = previousAuthToken != null && previousAuthToken != getAuthToken()
        stateManager.notifyIfStateChanged(oldState, tokenChanged)
    }

    companion object {
        fun getInstance(): CodeSceneGlobalSettingsStore {
            return ApplicationManager.getApplication().getService(CodeSceneGlobalSettingsStore::class.java)
        }
    }
}
