package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.aiprompt.isAiPromptEnabled
import com.codescene.jetbrains.core.auth.AppAuthService
import com.codescene.jetbrains.core.auth.AuthProjectHost
import com.codescene.jetbrains.core.auth.AuthSnapshot
import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.auth.ProjectAuthActions
import com.codescene.jetbrains.core.auth.ProjectAuthState
import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.codescene.jetbrains.platform.di.CodeSceneApplicationServiceProvider
import com.codescene.jetbrains.platform.objectives.ObjectivesProjectService
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.codescene.jetbrains.platform.telemetry.TelemetryService
import com.codescene.jetbrains.platform.util.Log
import com.codescene.jetbrains.platform.webview.util.updateDocs
import com.codescene.jetbrains.platform.webview.util.updateMonitor
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindowManager

@Service(Service.Level.PROJECT)
class ProjectAuthService internal constructor(
    private val project: Project,
    private val app: AppAuthService,
    client: AuthClient,
    host: AuthProjectHost,
    private val nudge: (Project, AuthSnapshot) -> Unit,
) : Disposable {
    @Volatile
    private var snapshot: AuthSnapshot = INACTIVE_SNAPSHOT

    private val state = ProjectAuthState(app, client, ::onSnapshot, ::onAuthRequested)
    private val actions = ProjectAuthActions(state, app, client, host, Log)
    private val registration: AutoCloseable = app.register(state)
    private val tracker = AuthRepositoryTracker(project) { repo -> app.launchOnScope { state.setRepo(repo) } }

    constructor(project: Project) : this(
        project,
        CodeSceneAuthService.getInstance().core(),
        CsIdeServerService.getInstance().authClient(),
        PlatformAuthProjectHost(
            project = project,
            store = CodeSceneGlobalSettingsStore.getInstance(),
            browser = CodeSceneApplicationServiceProvider.getInstance().browserService,
            telemetry = { TelemetryService.getInstance() },
        ),
        { target, next -> SignInNudge.getInstance().onSnapshot(target, next) },
    )

    init {
        tracker.start(this)
    }

    fun snapshot(): AuthSnapshot = snapshot

    fun aiPromptEnabled(): Boolean {
        val settings = CodeSceneGlobalSettingsStore.getInstance().currentState()
        return isAiPromptEnabled(settings.aiPromptEnabled, snapshot, settings.authTokenConfigured)
    }

    fun handle(message: AuthMessage) {
        actions.handle(message)
    }

    private fun onSnapshot(next: AuthSnapshot) {
        snapshot = next
        if (project.isDisposed) return
        ObjectivesProjectService.getInstance(project).onAuthSnapshot(next)
        updateMonitor(project)
        updateDocs(project)
        nudge(project, next)
    }

    private fun onAuthRequested() {
        ApplicationManager.getApplication().invokeLater {
            if (project.isDisposed) return@invokeLater
            ToolWindowManager.getInstance(project).getToolWindow(TOOL_WINDOW_ID)?.activate(null)
        }
    }

    override fun dispose() {
        registration.close()
    }

    companion object {
        private const val TOOL_WINDOW_ID = "CodeScene"

        fun getInstance(project: Project): ProjectAuthService = project.service()
    }
}
