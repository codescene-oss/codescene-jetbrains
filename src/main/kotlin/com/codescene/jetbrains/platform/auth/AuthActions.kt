package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AppAuthState
import com.codescene.jetbrains.core.auth.INACTIVE_MESSAGE
import com.codescene.jetbrains.core.auth.SignOutResult
import com.codescene.jetbrains.core.auth.isReauthorizeVisible
import com.codescene.jetbrains.core.auth.isSignInActionVisible
import com.codescene.jetbrains.core.auth.signInActionBehavior
import com.codescene.jetbrains.core.auth.signOutResult
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.platform.util.showInfoNotification
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.Project

internal class AuthActionDeps(
    val appState: () -> AppAuthState = { CodeSceneAuthService.getInstance().core().current() },
    val handle: (Project, AuthMessage) -> Unit = { project, message ->
        ProjectAuthService.getInstance(project).handle(message)
    },
    val notify: (String, Project) -> Unit = { message, project -> showInfoNotification(message, project) },
)

internal fun runSignIn(
    project: Project,
    deps: AuthActionDeps,
) {
    val state = deps.appState()
    if (!state.active) {
        deps.notify(INACTIVE_MESSAGE, project)
        return
    }
    val (showSurface, startSignIn) = signInActionBehavior(state.active, state.status)
    if (showSurface) deps.handle(project, AuthMessage.OpenAuth(null))
    if (startSignIn) deps.handle(project, AuthMessage.AuthSignIn)
}

abstract class AuthAction internal constructor(
    internal val deps: AuthActionDeps,
) : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible = isVisible(deps.appState())
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        perform(project, deps.appState())
    }

    internal abstract fun isVisible(state: AppAuthState): Boolean

    internal abstract fun perform(
        project: Project,
        state: AppAuthState,
    )
}

class SignInAction internal constructor(
    deps: AuthActionDeps,
) : AuthAction(deps) {
    constructor() : this(AuthActionDeps())

    override fun isVisible(state: AppAuthState): Boolean = isSignInActionVisible(state.active)

    override fun perform(
        project: Project,
        state: AppAuthState,
    ) = runSignIn(project, deps)
}

class SignOutAction internal constructor(
    deps: AuthActionDeps,
) : AuthAction(deps) {
    constructor() : this(AuthActionDeps())

    override fun isVisible(state: AppAuthState): Boolean = isSignInActionVisible(state.active)

    override fun perform(
        project: Project,
        state: AppAuthState,
    ) {
        when (val result = signOutResult(state.active, state.status)) {
            SignOutResult.Logout -> deps.handle(project, AuthMessage.AuthSignOut)
            is SignOutResult.Message -> deps.notify(result.text, project)
        }
    }
}

class OpenAccountAction internal constructor(
    deps: AuthActionDeps,
) : AuthAction(deps) {
    constructor() : this(AuthActionDeps())

    override fun isVisible(state: AppAuthState): Boolean = isSignInActionVisible(state.active)

    override fun perform(
        project: Project,
        state: AppAuthState,
    ) {
        if (state.active) {
            deps.handle(project, AuthMessage.OpenAuth(null))
        } else {
            deps.notify(INACTIVE_MESSAGE, project)
        }
    }
}

class ReauthorizeAction internal constructor(
    deps: AuthActionDeps,
) : AuthAction(deps) {
    constructor() : this(AuthActionDeps())

    override fun isVisible(state: AppAuthState): Boolean = isReauthorizeVisible(state.active, state.status)

    override fun perform(
        project: Project,
        state: AppAuthState,
    ) {
        if (isVisible(state)) deps.handle(project, AuthMessage.AuthReauthorize)
    }
}
