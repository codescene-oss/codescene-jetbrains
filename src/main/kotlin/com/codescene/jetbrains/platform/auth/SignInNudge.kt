package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AuthSnapshot
import com.codescene.jetbrains.core.auth.SIGN_IN_NUDGE
import com.codescene.jetbrains.core.auth.SIGN_IN_NUDGE_DONT_SHOW_AGAIN
import com.codescene.jetbrains.core.auth.SIGN_IN_NUDGE_SIGN_IN
import com.codescene.jetbrains.core.auth.SignInNudgeGate
import com.codescene.jetbrains.core.contracts.ISettingsProvider
import com.codescene.jetbrains.core.util.Constants.CODESCENE
import com.codescene.jetbrains.platform.di.CodeSceneApplicationServiceProvider
import com.codescene.jetbrains.platform.util.NotificationParams
import com.codescene.jetbrains.platform.util.showNotification
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project

private const val SIGN_IN_NUDGE_GROUP = "CodeScene"

@Service(Service.Level.APP)
class SignInNudge internal constructor(
    private val settingsProvider: ISettingsProvider,
    private val signIn: (Project) -> Unit,
    private val show: (NotificationParams) -> Unit,
) {
    internal val gate = SignInNudgeGate { settingsProvider.currentState().signInNudgeDismissed }

    constructor() : this(
        CodeSceneApplicationServiceProvider.getInstance().settingsProvider,
        { project -> runSignIn(project, AuthActionDeps()) },
        { params -> showNotification(params) },
    )

    fun onSnapshot(
        project: Project,
        snapshot: AuthSnapshot,
    ) {
        if (!gate.tryShow(snapshot)) return
        show(
            NotificationParams(
                project,
                CODESCENE,
                SIGN_IN_NUDGE,
                SIGN_IN_NUDGE_GROUP,
                listOf(
                    SIGN_IN_NUDGE_SIGN_IN to { _, notification ->
                        notification.expire()
                        signIn(project)
                    },
                    SIGN_IN_NUDGE_DONT_SHOW_AGAIN to { _, notification ->
                        notification.expire()
                        settingsProvider.updateSignInNudgeDismissed(true)
                    },
                ),
            ),
        )
    }

    companion object {
        fun getInstance(): SignInNudge = service()
    }
}
