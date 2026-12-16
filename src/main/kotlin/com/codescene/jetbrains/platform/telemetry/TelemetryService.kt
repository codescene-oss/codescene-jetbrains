package com.codescene.jetbrains.platform.telemetry

import com.codescene.data.telemetry.TelemetryEvent
import com.codescene.jetbrains.core.cli.ErrorTelemetrySender
import com.codescene.jetbrains.core.cli.TelemetryContextSync
import com.codescene.jetbrains.core.contracts.ISettingsChangeListener
import com.codescene.jetbrains.core.contracts.ITelemetryService
import com.codescene.jetbrains.core.flag.RuntimeFlags
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.review.BaseService
import com.codescene.jetbrains.core.telemetry.TelemetryPipeline
import com.codescene.jetbrains.core.telemetry.TelemetryPorts
import com.codescene.jetbrains.core.telemetry.TelemetryProduct
import com.codescene.jetbrains.core.telemetry.TelemetryRuntimeInfo
import com.codescene.jetbrains.core.telemetry.nodeProcessArch
import com.codescene.jetbrains.core.telemetry.nodeProcessPlatform
import com.codescene.jetbrains.core.telemetry.normalizeIdeName
import com.codescene.jetbrains.core.telemetry.telemetryAllowed
import com.codescene.jetbrains.core.util.TelemetryEvents
import com.codescene.jetbrains.platform.auth.CodeSceneAuthService
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.codescene.jetbrains.platform.util.Log
import com.intellij.ide.plugins.cl.PluginAwareClassLoader
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationInfo
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.components.serviceIfCreated
import java.time.Instant
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@Service
class TelemetryService :
    BaseService(Log),
    Disposable,
    ITelemetryService {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val pipeline = TelemetryPipeline(scope, PlatformTelemetryPorts(), log)
    private val contextSync = TelemetryContextSync(pipeline::context, log)
    private val errorSender =
        ErrorTelemetrySender(
            logger = log,
            allowed = { telemetryAllowed(CodeSceneGlobalSettingsStore.getInstance().currentState()) },
            transport = { CsIdeServerService.getInstance().liveTransport() },
            repositoryPaths = TelemetryRepositoryRoots::forErrorRedaction,
        )
    private val settingsListener = ISettingsChangeListener { _, _, _ -> updateTelemetryContext() }
    private val registrations: List<AutoCloseable> =
        CsIdeServerService.getInstance().let { server ->
            listOf(
                server.addSessionStartListener { pipeline.serverStarted() },
                server.addStartHook(contextSync::onStart),
                CodeSceneGlobalSettingsStore.getInstance().let { store ->
                    store.addSettingsChangeListener(settingsListener)
                    AutoCloseable { store.removeSettingsChangeListener(settingsListener) }
                },
            ).also {
                if (server.liveSession() != 0L) {
                    pipeline.serverStarted()
                    updateTelemetryContext()
                }
            }
        }

    companion object {
        private const val SESSION_END_TIMEOUT_MS = 3000L

        fun getInstance(): TelemetryService = service<TelemetryService>()

        fun ifCreated(): TelemetryService? = serviceIfCreated<TelemetryService>()
    }

    override fun logUsage(
        eventName: String,
        eventData: Map<String, Any>,
    ) {
        pipeline.log(eventName, eventData)
    }

    override fun logUsageDelivered(
        eventName: String,
        eventData: Map<String, Any>,
    ): CompletableFuture<Unit> = pipeline.logDelivered(eventName, eventData)

    fun logUsage(eventName: String) = logUsage(eventName, emptyMap())

    override fun logUnhandledError(
        throwable: Throwable,
        context: String?,
    ) = errorSender.report(throwable, context)

    fun startSession() {
        pipeline.log(TelemetryEvents.SESSION_STARTED, emptyMap())
    }

    fun authResolved() = pipeline.authResolved()

    fun endSession(timeoutMs: Long = SESSION_END_TIMEOUT_MS) = pipeline.endSession(timeoutMs)

    private fun updateTelemetryContext() {
        scope.launch { contextSync.update(CsIdeServerService.getInstance().liveTransport()) }
    }

    override fun dispose() {
        registrations.forEach { it.close() }
        scope.cancel()
    }

    private inner class PlatformTelemetryPorts : TelemetryPorts {
        override fun settings(): CodeSceneGlobalSettings = CodeSceneGlobalSettingsStore.getInstance().currentState()

        override fun userId(): String = CodeSceneAuthService.getInstance().telemetryUserId()

        override fun repositoryRoots(): List<String> = TelemetryRepositoryRoots.ofOpenProjects()

        override fun product(): TelemetryProduct =
            TelemetryProduct(
                ideInfo = normalizeIdeName(ApplicationInfo.getInstance().versionName),
                editorVersion = ApplicationInfo.getInstance().fullVersion,
                pluginVersion = pluginVersion(),
            )

        override fun runtime(): TelemetryRuntimeInfo =
            TelemetryRuntimeInfo(
                eventTime = Instant.now().toString(),
                processPlatform = nodeProcessPlatform(System.getProperty("os.name", "")),
                processArch = nodeProcessArch(System.getProperty("os.arch", "")),
                internal = internalTelemetryFlag(),
            )

        override fun send(event: TelemetryEvent) {
            runTimed { CsIdeServerService.getInstance().client().telemetry(event) }
        }

        private fun pluginVersion(): String {
            val classLoader = TelemetryService::class.java.classLoader
            if (classLoader is PluginAwareClassLoader) {
                return classLoader.pluginDescriptor.version
            }
            return "unknown"
        }
    }
}

private fun internalTelemetryFlag(): Boolean =
    !System.getenv("X_CODESCENE_INTERNAL").isNullOrBlank() || RuntimeFlags.isDevMode
