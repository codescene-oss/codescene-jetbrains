package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AuthProjectHost
import com.codescene.jetbrains.core.contracts.IBrowserService
import com.codescene.jetbrains.core.contracts.ITelemetryService
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import java.util.concurrent.Callable
import kotlinx.coroutines.future.await

class PlatformAuthProjectHost(
    private val project: Project,
    private val store: CodeSceneGlobalSettingsStore,
    private val browser: IBrowserService,
    private val telemetry: () -> ITelemetryService,
) : AuthProjectHost {
    override fun openExternal(url: String) {
        ApplicationManager.getApplication().invokeLater { browser.openUrl(url) }
    }

    override fun openServerSettings() {
        ApplicationManager.getApplication().invokeLater {
            if (project.isDisposed) return@invokeLater
            ShowSettingsUtil.getInstance().showSettingsDialog(project, "CodeScene")
        }
    }

    override fun writeAccessToken(token: String?): Boolean =
        ApplicationManager
            .getApplication()
            .executeOnPooledThread(
                Callable {
                    val previous = store.currentState().copy()
                    val previousToken = store.getAuthToken()
                    store.setAuthToken(token.orEmpty())
                    store.notifyIfStateChanged(previous, previousToken)
                    previousToken != token.orEmpty()
                },
            ).get()

    override fun logUsage(
        name: String,
        data: Map<String, Any>,
    ) {
        telemetry().logUsage(name, data)
    }

    override suspend fun logUsageDelivered(
        name: String,
        data: Map<String, Any>,
    ) {
        telemetry().logUsageDelivered(name, data).await()
    }
}
