package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AuthHost
import com.codescene.jetbrains.core.auth.AuthSettingsSnapshot
import com.codescene.jetbrains.core.contracts.IBrowserService
import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.contracts.ISettingsProvider
import com.codescene.jetbrains.core.contracts.ITelemetryService
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.intellij.openapi.application.ApplicationManager

class PlatformAuthHost(
    private val server: CsIdeServerService,
    private val settings: ISettingsProvider,
    private val browser: IBrowserService,
    private val telemetry: () -> ITelemetryService,
    override val logger: ILogger,
) : AuthHost {
    override fun readSettings(): AuthSettingsSnapshot {
        val state = settings.currentState()
        return AuthSettingsSnapshot(
            signInEnabled = state.signInEnabled,
            serverUrl = state.signInServerUrl,
            accessToken = settings.getAceAuthToken(),
        )
    }

    override fun capabilities(): Set<String> = server.metadata()?.capabilities ?: emptySet()

    override fun ensureSession() {
        server.ensureSession()
    }

    override fun restartServer() {
        server.restart()
    }

    override fun openExternal(url: String) {
        ApplicationManager.getApplication().invokeLater { browser.openUrl(url) }
    }

    override fun logUsage(
        name: String,
        data: Map<String, Any>,
    ) {
        telemetry().logUsage(name, data)
    }
}
