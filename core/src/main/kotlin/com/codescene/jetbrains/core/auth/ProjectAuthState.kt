package com.codescene.jetbrains.core.auth

import com.codescene.jetbrains.core.cli.AuthClient
import com.codescene.jetbrains.core.cli.RpcJson
import com.fasterxml.jackson.databind.JsonNode
import kotlinx.coroutines.future.await

class ProjectAuthState(
    private val app: AppAuthService,
    private val client: AuthClient,
    private val onSnapshot: (AuthSnapshot) -> Unit,
    private val onAuthRequested: () -> Unit,
) : ProjectAuthPort {
    private var repo: AuthRepoRef? = null
    private var linkedProject: JsonNode? = null
    private var projectSource: String? = null
    private var projectReason: String? = null
    private var projectCandidates: JsonNode = RpcJson.mapper.createArrayNode()

    private var flow: FlowState = IDLE_FLOW
    private var flowGen: Long = 0
    private var settlingGen: Long? = null
    private var repoSeq: Long = 0
    private var repoSyncing: Boolean = false
    private var linkLoading: Boolean = false
    private var syncOnSignIn: Boolean = false
    private var signInBannerHidden: Boolean = false
    private var surface: AuthSurface = AuthSurface.MONITOR
    private var surfacePending: Boolean = false

    private var lastSnapshot: AuthSnapshot? = null

    fun setRepo(repo: AuthRepoRef?) {
        if (repo == this.repo) return

        this.repo = repo
        repoSeq++
        linkLoading = false
        clearLinkFields()
        present()

        val appState = app.current()
        if (appState.signedIn) {
            val currentSeq = repoSeq
            repoSyncing = true
            app.launchOnScope {
                try {
                    val accountSwitched = app.syncAccount(repo)
                    if (currentSeq != repoSeq) return@launchOnScope

                    if (!accountSwitched) {
                        loadLink(repo)
                    }
                } finally {
                    if (currentSeq == repoSeq) {
                        repoSyncing = false
                        present()
                    }
                }
            }
        }
    }

    private fun clearLinkFields() {
        linkedProject = null
        projectSource = null
        projectReason = null
        projectCandidates = RpcJson.mapper.createArrayNode()
    }

    private fun linkFields(link: JsonNode?) {
        val project = link?.get("project")
        if (project != null && !project.isNull) {
            linkedProject = project
            projectSource = link.get("source")?.asText()
            projectReason = null
            projectCandidates = RpcJson.mapper.createArrayNode()
        } else {
            linkedProject = null
            projectSource = null
            projectReason = link?.get("reason")?.asText()
            projectCandidates = link?.get("candidates") ?: RpcJson.mapper.createArrayNode()
        }
    }

    private fun loadLink(repo: AuthRepoRef?) {
        if (repo == null) return
        val currentSeq = repoSeq
        linkLoading = true
        app.launchOnScope {
            try {
                val link = client.getProjectLink(repo.path).await()
                if (currentSeq == repoSeq) linkFields(link)
            } catch (e: Exception) {
            } finally {
                if (currentSeq == repoSeq) linkLoading = false
                present()
            }
        }
    }

    override fun onAppStateChanged() {
        val appState = app.current()

        if (syncOnSignIn && appState.signedIn) {
            syncOnSignIn = false
            settle(withSync = true)
        } else if (appState.signedIn && needsSettle()) {
            settle(withSync = false)
        }

        present()
    }

    private fun needsSettle(): Boolean = isUnresolvedSignIn(flow) && settlingGen != flowGen

    private fun isUnresolvedSignIn(state: FlowState): Boolean = state.kind == FlowKind.SIGN_IN && !state.resolved

    private fun settle(withSync: Boolean) {
        val gen = flowGen
        settlingGen = gen

        app.launchOnScope {
            try {
                if (withSync) {
                    app.syncAccount(repo)
                }
                app.awaitAccountDataSettled()
                loadLinkSettled()

                if (gen == flowGen && flow.kind == FlowKind.SIGN_IN) {
                    flow = flow.copy(resolved = true)
                    settlingGen = null
                    present()
                }
            } catch (e: Exception) {
                if (gen == flowGen) {
                    settlingGen = null
                }
            }
        }
    }

    private suspend fun loadLinkSettled() {
        val currentRepo = repo
        if (currentRepo == null) return
        val currentSeq = repoSeq
        try {
            val link = client.getProjectLink(currentRepo.path).await()
            if (currentSeq == repoSeq) {
                linkFields(link)
            }
        } catch (e: Exception) {
        }
    }

    fun present() {
        val appState = app.current()

        if (!appState.active) {
            val inactive = INACTIVE_SNAPSHOT.copy(repo = repo)
            if (flow.kind != FlowKind.IDLE) {
                flow = IDLE_FLOW
            }
            publishIfChanged(inactive)
            return
        }

        val inputs = flowInputs(appState)
        promotePendingSurface(appState)

        var currentFlow = flow
        val unresolvedDuringSignIn = isUnresolvedSignIn(currentFlow) && repoSyncing
        val effectiveFlow = if (unresolvedDuringSignIn) currentFlow.copy(resolved = false) else currentFlow

        val derivedStep = nextStep(effectiveFlow, inputs)
        val step = if (derivedStep == "done") "summary" else derivedStep

        if (derivedStep == "done") {
            flow = IDLE_FLOW
            surface = AuthSurface.MONITOR
            surfacePending = false
            currentFlow = IDLE_FLOW
        }

        val context = if (currentFlow.kind == FlowKind.SIGN_IN) "sign-in" else "manual"
        val syncing = isSyncing(currentFlow)

        val snapshot =
            AuthSnapshot(
                active = true,
                status = appState.status,
                accounts = appState.accounts,
                projects = appState.projects,
                repo = repo,
                linkedProject = linkedProject,
                projectSource = projectSource,
                projectReason = projectReason,
                projectCandidates = projectCandidates,
                surface = surface,
                step = step,
                context = context,
                syncing = syncing,
                signInBannerHidden = signInBannerHidden,
            )

        publishIfChanged(snapshot)
    }

    private fun flowInputs(appState: AppAuthState): FlowInputs =
        FlowInputs(
            signedIn = appState.signedIn,
            accountCount = (appState.accounts?.size() ?: 0),
            linkedProjectPresent = linkedProject != null,
            repoPresent = repo != null,
            projectCount = (appState.projects?.size() ?: 0),
        )

    private fun promotePendingSurface(appState: AppAuthState) {
        if (surfacePending && appState.status != null) {
            surfacePending = false
            surface = AuthSurface.AUTH
        }
    }

    private fun isSyncing(currentFlow: FlowState): Boolean =
        repoSyncing || linkLoading || app.accountLoading || app.syncing() > 0 || isUnresolvedSignIn(currentFlow)

    private fun publishIfChanged(snapshot: AuthSnapshot) {
        if (snapshot != lastSnapshot) {
            lastSnapshot = snapshot
            onSnapshot(snapshot)
        }
    }

    fun startFlow(kind: FlowKind) {
        flowGen++
        flow = FlowState(kind = kind, resolved = false, accountChosen = false, projectSkipped = false)
        showSurface()
    }

    fun showSurface() {
        if (app.current().status != null) {
            surface = AuthSurface.AUTH
        } else {
            surfacePending = true
        }
        onAuthRequested()
        present()
    }

    fun isSignInFlow(): Boolean = flow.kind == FlowKind.SIGN_IN

    fun endFlow() {
        flow = IDLE_FLOW
        surface = AuthSurface.MONITOR
        surfacePending = false
        present()
    }

    fun current(): AuthSnapshot = lastSnapshot ?: INACTIVE_SNAPSHOT.copy(repo = repo)

    fun linkedProject(): JsonNode? = linkedProject

    fun hideSignInBanner() {
        signInBannerHidden = true
        present()
    }

    fun skipProject() {
        if (flow.kind != FlowKind.SIGN_IN) return
        flow = flow.copy(projectSkipped = true)
        present()
    }

    fun markAccountChosen() {
        flow = flow.copy(accountChosen = true)
        if (flow.kind == FlowKind.SIGN_IN) {
            flow = flow.copy(resolved = false)
        }
        present()
    }

    override fun armSignInSync() {
        syncOnSignIn = true
    }

    override fun repo(): AuthRepoRef? = repo

    override suspend fun loadLinkFor(key: String) {
        loadLink(repo)
    }

    fun currentFlowGen(): Long = flowGen

    fun applyLink(
        forRepo: AuthRepoRef,
        link: JsonNode,
    ) {
        if (forRepo == repo) {
            linkFields(link)
            present()
        }
    }
}
