package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.util.TelemetryEvents
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withTimeoutOrNull

const val SIGN_OUT_TELEMETRY_TIMEOUT_MS = 2_000L

class ProjectAuthActions(
    private val state: ProjectAuthState,
    private val app: AppAuthService,
    private val client: AuthClient,
    private val host: AuthProjectHost,
    private val logger: ILogger,
) {
    private var reauthorizeLoginId: String? = null

    fun handle(message: AuthMessage) {
        app.launchOnScope {
            if (!app.current().active) return@launchOnScope

            try {
                when (message) {
                    is AuthMessage.OpenAuth -> openAuth(message.screen)
                    is AuthMessage.AuthClose -> closeAuth()
                    is AuthMessage.AuthSkipProject -> skipProject()
                    is AuthMessage.HideSignInBanner -> hideSignInBanner()
                    is AuthMessage.AuthSignIn -> signIn()
                    is AuthMessage.AuthOpenBrowserAgain -> openBrowserAgain()
                    is AuthMessage.AuthSignOut -> signOut()
                    is AuthMessage.AuthRetry -> retry()
                    is AuthMessage.SelectAccount -> selectAccount(message.accountId)
                    is AuthMessage.LinkProject -> linkProject(message.projectId)
                    is AuthMessage.SetAccessToken -> setAccessToken(message.token)
                    is AuthMessage.AuthRemoveAccessToken -> removeAccessToken()
                    is AuthMessage.AuthOpenServerSetting -> openServerSetting()
                    is AuthMessage.AuthOpenPatPage -> openPatPage()
                    is AuthMessage.AuthReauthorize -> reauthorize()
                }
            } catch (e: Exception) {
                logger.warn(authFailureLog(message.messageType, e))
            }
        }
    }

    private fun openAuth(screen: String?) {
        if (state.isSignInFlow()) {
            state.showSurface()
        } else {
            state.startFlow(flowKindFor(screen))
        }
    }

    private suspend fun closeAuth() {
        app.bumpLoginEpoch()
        state.endFlow()

        val appState = app.current()
        val loginIdToCancel =
            loginId(appState.status)
                ?: reauthorizeLoginId

        if (loginIdToCancel != null) {
            try {
                val result = client.cancelLogin(loginIdToCancel).await()
                app.applyExternalStatus(result)
                clearReauthorizeLoginIdIfNotNeeded(result)
            } catch (e: Exception) {
            }
        }
    }

    private fun skipProject() {
        state.skipProject()
    }

    private fun hideSignInBanner() {
        state.hideSignInBanner()
    }

    private suspend fun signIn() {
        state.armSignInSync()
        app.bumpLoginEpoch()
        val capturedEpoch = app.currentLoginEpoch()
        state.startFlow(FlowKind.SIGN_IN)
        host.logUsage(TelemetryEvents.AUTH_SIGN_IN_STARTED, emptyMap())

        try {
            val result = client.login().await()

            if (capturedEpoch != app.currentLoginEpoch()) {
                pendingLoginId(result)?.let { cancelLoginQuietly(it) }
                return
            }

            openIfOpenable(pendingAuthorizeUrl(result))
        } catch (e: Exception) {
            signInRpcFailed(authErrorCode(e), app.signingInReachedSince(capturedEpoch))
                ?.let { host.logUsage(it.name, it.data) }
            throw e
        }
    }

    private fun openBrowserAgain() {
        openIfOpenable(authorizeUrl(app.current().status))
    }

    private fun openIfOpenable(url: String?) {
        if (isOpenableUrl(url)) {
            host.openExternal(url!!)
        }
    }

    private suspend fun cancelLoginQuietly(loginId: String) {
        try {
            client.cancelLogin(loginId).await()
        } catch (e: Exception) {
        }
    }

    private suspend fun signOut() {
        logSignOutBeforeLogout()
        val result = client.logout().await()
        app.applyExternalStatus(result)
        clearReauthorizeLoginIdIfNotNeeded(result)
    }

    private suspend fun logSignOutBeforeLogout() {
        try {
            withTimeoutOrNull(SIGN_OUT_TELEMETRY_TIMEOUT_MS) {
                host.logUsageDelivered(TelemetryEvents.AUTH_SIGN_OUT, emptyMap())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.debug("[auth] sign-out telemetry not delivered: ${e.message}")
        }
    }

    private suspend fun retry() {
        app.retry()
    }

    private suspend fun selectAccount(accountId: String) {
        val capturedFlowGen = state.currentFlowGen()
        val capturedEpoch = app.currentLoginEpoch()

        val result = client.selectAccount(accountId).await()

        if (capturedFlowGen == state.currentFlowGen()) {
            state.markAccountChosen()
        }

        app.applyExternalStatus(result)
        clearReauthorizeLoginIdIfNotNeeded(result)

        val login = loginId(result) ?: return
        if (capturedEpoch != app.currentLoginEpoch()) {
            cancelLoginQuietly(login)
            return
        }
        host.logUsage(TelemetryEvents.AUTH_SIGN_IN_STARTED, emptyMap())
        openIfOpenable(authorizeUrl(result))
    }

    private suspend fun linkProject(projectId: String?) {
        val repo = state.repo() ?: return
        val capturedFlowGen = state.currentFlowGen()

        if (projectId == null) {
            client.setProjectLink(repo.path, null).await()
            val link = client.getProjectLink(repo.path).await()
            state.applyLink(repo, link)
        } else {
            val linkResult = client.setProjectLink(repo.path, projectId).await()

            val modifiedLink = ((linkResult as? ObjectNode)?.deepCopy() ?: RpcJson.objectNode())
            modifiedLink.put("source", "link")

            state.applyLink(repo, modifiedLink)

            if (capturedFlowGen == state.currentFlowGen() && isManualProjectPick(state.current())) {
                state.endFlow()
            }
        }
    }

    private fun isManualProjectPick(snapshot: AuthSnapshot): Boolean =
        snapshot.context == "manual" && snapshot.step == "pick-project"

    private fun setAccessToken(token: String) {
        val trimmed = token.trim()
        if (trimmed.isNotBlank()) {
            state.armSignInSync()
            state.startFlow(FlowKind.SIGN_IN)
        }

        val tokenChanged = host.writeAccessToken(if (trimmed.isEmpty()) null else trimmed)
        host.logUsage(TelemetryEvents.AUTH_PAT_SET, emptyMap())

        if (trimmed.isNotBlank() && !tokenChanged) {
            val snapshot = state.current()
            if (snapshot.step == "resolving" && snapshot.context == "sign-in") {
                state.endFlow()
            }
        }
    }

    private fun removeAccessToken() {
        host.writeAccessToken(null)
        host.logUsage(TelemetryEvents.AUTH_PAT_REMOVED, emptyMap())
    }

    private fun openServerSetting() {
        host.openServerSettings()
    }

    private fun openPatPage() {
        openIfOpenable(patUrl(app.current().status))
    }

    private suspend fun reauthorize() {
        val appState = app.current()
        if (!reauthorizeNeeded(appState.status)) return

        host.logUsage(TelemetryEvents.AUTH_REAUTHORIZE_STARTED, emptyMap())

        try {
            val result = client.reauthorize().await()
            reauthorizeLoginId = pendingLoginId(result)
            openIfOpenable(pendingAuthorizeUrl(result))
        } catch (e: Exception) {
            val code = authErrorCode(e)
            host.logUsage(
                TelemetryEvents.AUTH_REAUTHORIZE_FAILED,
                mapOf("error-code" to (code ?: "unknown")),
            )
            throw e
        }
    }

    fun clearReauthorizeLoginIdIfNotNeeded(status: JsonNode?) {
        if (!reauthorizeNeeded(status)) {
            reauthorizeLoginId = null
        }
    }
}
