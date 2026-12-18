package com.codescene.jetbrains.platform.settings.tab

import com.codescene.jetbrains.core.aiprompt.SendToChat
import com.codescene.jetbrains.core.util.Constants.TELEMETRY_EVENTS_URL
import com.codescene.jetbrains.core.util.Constants.TELEMETRY_SAMPLES_URL
import com.codescene.jetbrains.platform.UiLabelsBundle
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.dsl.builder.Align
import com.intellij.ui.dsl.builder.bindItem
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.dsl.builder.rows
import javax.swing.JPasswordField
import kotlin.properties.Delegates

@Suppress("DialogTitleCapitalization")
class SettingsTab : BoundConfigurable(UiLabelsBundle.message("settingsTitle")) {
    private val settingsStore = CodeSceneGlobalSettingsStore.getInstance()
    private val settings = settingsStore.currentState()
    private var authToken by Delegates.observable("") { _, _, _ -> }
    private var authTokenField: JPasswordField? = null
    private var originalAuthToken = ""

    override fun createPanel(): DialogPanel {
        loadAuthTokenAsync()
        return panel {
            row {
                checkBox(UiLabelsBundle.message("enableCodeLenses"))
                    .bindSelected(settings::enableCodeLenses)
                    .comment(UiLabelsBundle.message("enableCodeLensesComment"))
            }

            groupRowsRange(UiLabelsBundle.message("cloudConnection")) {
                row(UiLabelsBundle.message("authToken")) {
                    passwordField()
                        .align(Align.FILL)
                        .resizableColumn()
                        .comment(UiLabelsBundle.message("authTokenComment"))
                        .bindText(::authToken)
                        .also { authTokenField = it.component }
                }

                row(UiLabelsBundle.message("signInServerUrl")) {
                    textField()
                        .align(Align.FILL)
                        .resizableColumn()
                        .comment(UiLabelsBundle.message("signInServerUrlComment"))
                        .bindText(settings::signInServerUrl)
                }

                row(UiLabelsBundle.message("serverUrl")) {
                    textField()
                        .align(Align.FILL)
                        .resizableColumn()
                        .bindText(settings::serverUrl)
                }.visible(false)
            }

            groupRowsRange(UiLabelsBundle.message("aiPrompt")) {
                row {
                    checkBox(UiLabelsBundle.message("aiPromptEnabled"))
                        .bindSelected(settings::aiPromptEnabled)
                        .comment(UiLabelsBundle.message("aiPromptEnabledComment"))
                }

                row(UiLabelsBundle.message("aiPromptPersonalInstructions")) {
                    textArea()
                        .rows(4)
                        .align(Align.FILL)
                        .resizableColumn()
                        .comment(UiLabelsBundle.message("aiPromptPersonalInstructionsComment"))
                        .bindText(settings::aiPromptPersonalInstructions)
                }

                row(UiLabelsBundle.message("aiPromptSendToChat")) {
                    comboBox(SendToChat.entries.map { it.value })
                        .comment(UiLabelsBundle.message("aiPromptSendToChatComment"))
                        .bindItem(
                            { SendToChat.fromValue(settings.aiPromptSendToChat).value },
                            { settings.aiPromptSendToChat = SendToChat.fromValue(it).value },
                        )
                }
            }

            groupRowsRange(UiLabelsBundle.message("statistics")) {
                row {
                    cell(telemetryDescriptionTextArea())
                        .align(Align.FILL)
                }
                row {
                    cell(telemetrySampleLink(TELEMETRY_SAMPLES_URL, UiLabelsBundle.message("dataSamples")))
                }
                row {
                    cell(telemetrySampleLink(TELEMETRY_EVENTS_URL, UiLabelsBundle.message("eventsList")))
                }
                row {
                    checkBox(UiLabelsBundle.message("telemetryCheckbox"))
                        .bindSelected(settings::telemetryConsentGiven)
                }
            }

            groupRowsRange(UiLabelsBundle.message("experimental")) {
                row {
                    checkBox(UiLabelsBundle.message("browserSignIn"))
                        .bindSelected(settings::signInEnabled)
                        .comment(UiLabelsBundle.message("browserSignInComment"))
                }
            }
        }
    }

    override fun reset() {
        loadAuthTokenAsync()
        super.reset()
    }

    private fun loadAuthTokenAsync() {
        ApplicationManager.getApplication().executeOnPooledThread {
            val token = settingsStore.getAuthToken()
            ApplicationManager.getApplication().invokeLater {
                authToken = token
                originalAuthToken = token
                authTokenField?.text = token
            }
        }
    }

    override fun apply() {
        val previousState = settings.copy()
        val previousToken = originalAuthToken
        super.apply()
        settingsStore.setAuthToken(authToken)
        originalAuthToken = authToken
        settingsStore.notifyIfStateChanged(previousState, previousToken)
    }
}
