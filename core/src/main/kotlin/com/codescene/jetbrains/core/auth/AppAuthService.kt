package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.AuthNotices
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch

class AppAuthService(
    private val client: AuthClient,
    private val host: AuthHost,
    private val scope: CoroutineScope,
) {
    private var active: Boolean = false
    private var capabilities: Set<String> = emptySet()
    private var status: JsonNode? = null
    private var accountDataKey: String? = null
    private var lastSessionHandled: Long = 0
    private var syncSupported: Boolean = true
    private var optedIn: Boolean = false
    private var loginEpoch: Long = 0
    private var signingInSeenEpoch: Long = -1

    private var debounceJob: Job? = null
    private var configureSeq: Long = 0
    private var syncingCount: Int = 0

    private val accountDataLoader = AccountDataLoader(client, host.logger, scope)
    private val registeredProjects = CopyOnWriteArrayList<ProjectAuthPort>()

    @Volatile
    private var currentState: AppAuthState =
        AppAuthState(
            active = false,
            capabilities = emptySet(),
            status = null,
            signedIn = false,
            accounts = null,
            projects = null,
            accountDataKey = null,
        )

    private val listeners = CopyOnWriteArrayList<(AppAuthState) -> Unit>()

    fun onSessionStarted(session: Long) {
        scope.launch {
            capabilities = host.capabilities()
            syncSupported = true
            optedIn = false
            lastSessionHandled = session
            refresh()
        }
    }

    fun onSettingsChanged(
        old: com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings,
        new: com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings,
        tokenChanged: Boolean,
    ) {
        if (!isAuthSettingsChange(old, new, tokenChanged)) return
        debounceJob?.cancel()
        debounceJob =
            scope.launch {
                delay(500)
                ensureSessionIfEnabled()
                refresh()
            }
    }

    fun onNotification(
        method: String,
        params: JsonNode,
    ) {
        val statusUpdate = AuthNotices.status(method, params) ?: return
        if (!active) return
        scope.launch {
            applyStatus(statusUpdate, reloadAccountData = false)
        }
    }

    fun start() {
        scope.launch {
            ensureSessionIfEnabled()
            val currentCapabilities = host.capabilities()
            if (currentCapabilities.isNotEmpty() && lastSessionHandled == 0L) {
                capabilities = currentCapabilities
                lastSessionHandled = 1L
                refresh()
            }
        }
    }

    private suspend fun ensureSessionIfEnabled() {
        if (host.readSettings().signInEnabled) {
            warnOnFailure("ensureSession failed") { host.ensureSession() }
        }
    }

    private suspend fun refresh() {
        val settings = host.readSettings()
        val wasActive = active

        if (settings.signInEnabled && capabilities.isEmpty()) {
            capabilities = host.capabilities()
        }

        active = "auth-v1" in capabilities && settings.signInEnabled

        if (active) configureActive(settings) else deactivate(wasActive)
    }

    private suspend fun configureActive(settings: AuthSettingsSnapshot) {
        optedIn = true
        val seq = ++configureSeq
        val (serverUrl, token) = authConfiguration(settings)

        try {
            val configResult = client.configure(serverUrl, token).await()
            if (seq != configureSeq) return
            applyStatus(configResult, reloadAccountData = true)
            registeredProjects.forEach { project ->
                warnOnFailure("armSignInSync failed") { project.armSignInSync() }
            }
        } catch (e: Exception) {
            host.logger.warn(authFailureLog("auth-configure", e))
            if (seq == configureSeq) publishState()
        }
    }

    private suspend fun deactivate(wasActive: Boolean) {
        if (wasActive || status != null) {
            accountDataKey = null
            loginEpoch++
        }
        status = null
        publishState()
        optOut()
    }

    private suspend fun applyStatus(
        newStatus: JsonNode,
        reloadAccountData: Boolean,
    ) {
        if (!active) return

        signInOutcome(status, newStatus)?.let { host.logUsage(it.name, it.data) }
        if (isSigningIn(newStatus)) signingInSeenEpoch = loginEpoch

        val oldKey = accountDataKey
        status = newStatus

        val newKey = accountDataKey(newStatus)
        val keyChanged = newKey != oldKey
        if (keyChanged) updateAccountDataKey(newKey)
        if (reloadAccountData || keyChanged) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) { reloadAccountData(newKey, reloadAccountData) }
        }

        publishState()
    }

    private fun updateAccountDataKey(newKey: String?) {
        accountDataKey = newKey
        if (newKey != null && syncSupported) loginEpoch++
    }

    private suspend fun reloadAccountData(
        newKey: String?,
        force: Boolean,
    ) {
        if (!accountDataLoader.load(newKey, force = force)) return
        registeredProjects.forEach { project ->
            warnOnFailure("loadLinkFor failed") {
                if (project.repo() != null && newKey != null) project.loadLinkFor(newKey)
            }
        }
        publishState()
    }

    private inline fun warnOnFailure(
        label: String,
        block: () -> Unit,
    ) {
        try {
            block()
        } catch (e: Exception) {
            host.logger.warn("[auth] $label: ${e.message}")
        }
    }

    private fun publishState() {
        currentState =
            AppAuthState(
                active = active,
                capabilities = capabilities,
                status = status,
                signedIn = isSignedIn(status),
                accounts = accountDataLoader.accounts(),
                projects = accountDataLoader.projects(),
                accountDataKey = accountDataKey,
            )
        listeners.forEach { listener -> warnOnFailure("listener failed") { listener(currentState) } }
        registeredProjects.forEach { project ->
            warnOnFailure("onAppStateChanged failed") { project.onAppStateChanged() }
        }
    }

    private suspend fun optOut() {
        if (optedIn) {
            optedIn = false
            warnOnFailure("restart failed during opt-out") { host.restartServer() }
        }
    }

    fun current(): AppAuthState = currentState

    fun addListener(listener: (AppAuthState) -> Unit): AutoCloseable {
        listeners.add(listener)
        return AutoCloseable { listeners.remove(listener) }
    }

    fun telemetryUserId(): String = telemetryUserId(currentState.active, currentState.status)

    fun register(project: ProjectAuthPort): AutoCloseable {
        registeredProjects.add(project)
        scope.launch {
            warnOnFailure("register initialization failed") {
                project.onAppStateChanged()
                if (accountDataKey != null && project.repo() != null) project.loadLinkFor(accountDataKey!!)
            }
        }
        return AutoCloseable { registeredProjects.remove(project) }
    }

    suspend fun syncAccount(repo: AuthRepoRef?): Boolean {
        if (!active || !syncSupported) return false
        if (repo == null) return false

        syncingCount++
        try {
            val result = client.syncAccount(repo.path).await()
            val oldKey = accountDataKey
            applyStatus(result, reloadAccountData = true)
            return accountDataKey != oldKey
        } catch (e: Exception) {
            if (isMethodNotFound(e)) {
                syncSupported = false
            } else {
                host.logger.warn("[auth] auth-sync-account failed code=${authErrorCode(e) ?: "unknown"}")
            }
            return false
        } finally {
            syncingCount--
        }
    }

    fun syncing(): Int = syncingCount

    val accountLoading: Boolean
        get() = accountDataLoader.accountLoading

    suspend fun retry() {
        if (!active) return
        try {
            val result = client.status().await()
            applyStatus(result, reloadAccountData = true)
        } catch (e: Exception) {
            host.logger.warn("[auth] auth-status failed code=${authErrorCode(e) ?: "unknown"}")
        }
    }

    fun launchOnScope(block: suspend () -> Unit) {
        scope.launch {
            block()
        }
    }

    suspend fun awaitAccountDataSettled() {
        accountDataLoader.settled()
    }

    fun bumpLoginEpoch() {
        loginEpoch++
        if (isSigningIn(status)) signingInSeenEpoch = loginEpoch
    }

    fun currentLoginEpoch(): Long = loginEpoch

    fun signingInReachedSince(epoch: Long): Boolean = signingInSeenEpoch >= epoch

    private fun isSigningIn(authStatus: JsonNode?): Boolean = authStatus?.get("state")?.asText() == "signing-in"

    suspend fun applyExternalStatus(status: JsonNode) {
        applyStatus(status, reloadAccountData = false)
    }
}
