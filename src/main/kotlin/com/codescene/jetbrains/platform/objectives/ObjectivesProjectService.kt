package com.codescene.jetbrains.platform.objectives

import com.codescene.jetbrains.core.auth.AuthSnapshot
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.objectives.CwfObjectives
import com.codescene.jetbrains.core.objectives.GoalWorkSessionStarter
import com.codescene.jetbrains.core.objectives.ObjectivesService
import com.codescene.jetbrains.core.objectives.WorkSessionAction
import com.codescene.jetbrains.core.objectives.WorkSessionNotice
import com.codescene.jetbrains.core.objectives.objectivesContext
import com.codescene.jetbrains.core.util.Constants.CODESCENE
import com.codescene.jetbrains.platform.auth.ProjectAuthService
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.codescene.jetbrains.platform.util.Log
import com.codescene.jetbrains.platform.util.PlatformConstants.INFO_NOTIFICATION_GROUP
import com.codescene.jetbrains.platform.webview.util.updateMonitor
import com.fasterxml.jackson.databind.JsonNode
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.util.concurrency.AppExecutorUtil
import java.util.concurrent.Executor

@Service(Service.Level.PROJECT)
class ObjectivesProjectService internal constructor(
    private val project: Project,
    server: CsIdeServerService,
    refresh: (Project) -> Unit,
    private val showNotice: (Project, WorkSessionNotice) -> Unit,
    private val executor: Executor,
) : Disposable {
    private val core =
        ObjectivesService(server.objectivesClient(), { server.metadata()?.capabilities ?: emptySet() }, Log)
    private val starter = GoalWorkSessionStarter(core, server.objectivesClient(), Log)
    private val registrations: List<AutoCloseable>

    constructor(project: Project) : this(
        project,
        CsIdeServerService.getInstance(),
        ::updateMonitor,
        ::showWorkSessionNotice,
        AppExecutorUtil.getAppExecutorService(),
    )

    init {
        registrations =
            listOf(
                server.addSessionStartListener { executor.execute(core::onSessionStarted) },
                server.addNotificationHandler { method, params -> core.onNotification(method, params) },
                core.addListener { if (!project.isDisposed) refresh(project) },
            )
        if (server.metadata() != null) executor.execute(core::onSessionStarted)
    }

    fun onAuthSnapshot(snapshot: AuthSnapshot) {
        core.setContext(objectivesContext(snapshot))
    }

    fun view(): CwfObjectives = core.view()

    fun findSnapshotWithGoal(goalId: Long): JsonNode? = core.findSnapshotWithGoal(goalId)

    fun startWorkSession(goalId: Long) {
        executor.execute {
            starter.start(goalId).thenAccept { notice ->
                if (notice != null && !project.isDisposed) showNotice(project, notice)
            }
        }
    }

    override fun dispose() {
        registrations.forEach { registration ->
            try {
                registration.close()
            } catch (e: Exception) {
                Log.warn("[objectives] closing registration failed: ${e.message}")
            }
        }
    }

    companion object {
        fun getInstance(project: Project): ObjectivesProjectService = project.service()
    }
}

private fun showWorkSessionNotice(
    project: Project,
    notice: WorkSessionNotice,
) {
    val notification =
        NotificationGroupManager
            .getInstance()
            .getNotificationGroup(INFO_NOTIFICATION_GROUP)
            .createNotification(CODESCENE, notice.message, NotificationType.WARNING)
    notice.action?.let { action ->
        notification.addAction(
            NotificationAction.createSimpleExpiring(action.label) {
                ProjectAuthService.getInstance(project).handle(authMessage(action))
            },
        )
    }
    notification.notify(project)
}

private fun authMessage(action: WorkSessionAction): AuthMessage =
    when (action) {
        WorkSessionAction.REAUTHORIZE -> AuthMessage.AuthReauthorize
        WorkSessionAction.SIGN_IN -> AuthMessage.AuthSignIn
    }
