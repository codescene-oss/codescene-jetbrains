package com.codescene.jetbrains.platform.auth

import com.codescene.jetbrains.core.auth.AppAuthService
import com.codescene.jetbrains.core.contracts.ISettingsChangeListener
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.codescene.jetbrains.platform.di.CodeSceneApplicationServiceProvider
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.codescene.jetbrains.platform.telemetry.TelemetryService
import com.codescene.jetbrains.platform.util.Log
import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

@Service(Service.Level.APP)
class CodeSceneAuthService internal constructor(
    private val server: CsIdeServerService,
    private val settingsStore: CodeSceneGlobalSettingsStore,
    private val scope: CoroutineScope,
    onAuthResolved: () -> Unit = { TelemetryService.getInstance().authResolved() },
    coreFactory: (CoroutineScope) -> AppAuthService,
) : Disposable {
    private val core: AppAuthService = coreFactory(scope)
    private val settingsListener =
        ISettingsChangeListener { oldState, newState, tokenChanged ->
            core.onSettingsChanged(oldState, newState, tokenChanged)
        }
    private val registrations: List<AutoCloseable>

    constructor() : this(CsIdeServerService.getInstance(), CodeSceneGlobalSettingsStore.getInstance())

    private constructor(
        server: CsIdeServerService,
        settingsStore: CodeSceneGlobalSettingsStore,
    ) : this(server, settingsStore, newAuthScope(), coreFactory = { scope ->
        AppAuthService(
            server.authClient(),
            PlatformAuthHost(
                server = server,
                settings = settingsStore,
                browser = CodeSceneApplicationServiceProvider.getInstance().browserService,
                telemetry = { TelemetryService.getInstance() },
                logger = Log,
            ),
            scope,
        )
    })

    init {
        settingsStore.addSettingsChangeListener(settingsListener)
        registrations =
            listOf(
                server.addSessionStartListener { session -> core.onSessionStarted(session) },
                server.addNotificationHandler { method, params -> core.onNotification(method, params) },
                core.addListener { onAuthResolved() },
                AutoCloseable { settingsStore.removeSettingsChangeListener(settingsListener) },
            )
        core.start()
    }

    fun core(): AppAuthService = core

    fun telemetryUserId(): String = core.telemetryUserId()

    override fun dispose() {
        registrations.forEach { registration ->
            try {
                registration.close()
            } catch (e: Exception) {
                Log.warn("[auth] closing registration failed: ${e.message}")
            }
        }
        scope.cancel()
    }

    companion object {
        fun getInstance(): CodeSceneAuthService = service()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun newAuthScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
