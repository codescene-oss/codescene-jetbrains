package com.codescene.jetbrains.platform.telemetry

import com.codescene.jetbrains.core.contracts.ITelemetryService
import com.codescene.jetbrains.core.flag.RuntimeFlags
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.review.BaseService
import com.codescene.jetbrains.core.telemetry.TELEMETRY_EDITOR_TYPE
import com.codescene.jetbrains.core.telemetry.TelemetryRequest
import com.codescene.jetbrains.core.telemetry.TelemetryRoutingGate
import com.codescene.jetbrains.core.telemetry.TelemetryRuntimeInfo
import com.codescene.jetbrains.core.telemetry.TelemetrySession
import com.codescene.jetbrains.core.telemetry.buildTelemetryEvent
import com.codescene.jetbrains.core.telemetry.normalizeIdeName
import com.codescene.jetbrains.core.telemetry.resolveTelemetryEventData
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

@Service
class TelemetryService : BaseService(Log), Disposable, ITelemetryService {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val session = TelemetrySession()
    private val gate =
        TelemetryRoutingGate<QueuedTelemetry>(
            timerScope = scope,
            send = { item -> scope.launch { deliver(item) } },
            isFirst = { it.name == TelemetryEvents.SESSION_STARTED },
        )
    private val authGeneration = gate.hold()

    companion object {
        private const val SESSION_END_TIMEOUT_MS = 3000L

        fun getInstance(): TelemetryService = service<TelemetryService>()

        fun ifCreated(): TelemetryService? = serviceIfCreated<TelemetryService>()
    }

    override fun logUsage(
        eventName: String,
        eventData: Map<String, Any>,
    ) {
        enqueue(eventName, eventData)
    }

    override fun logUsageDelivered(
        eventName: String,
        eventData: Map<String, Any>,
    ): CompletableFuture<Unit> {
        val delivered = CompletableFuture<Unit>()
        if (!enqueue(eventName, eventData, delivered)) delivered.complete(Unit)
        return delivered
    }

    fun logUsage(eventName: String) = logUsage(eventName, emptyMap())

    fun startSession() {
        enqueue(TelemetryEvents.SESSION_STARTED, emptyMap())
    }

    fun authResolved() = gate.ready(authGeneration)

    fun endSession(timeoutMs: Long = SESSION_END_TIMEOUT_MS) {
        val admitted = enqueue(TelemetryEvents.SESSION_ENDED, emptyMap())
        gate.close()
        if (!admitted) return
        val inFlight = scope.coroutineContext[Job]?.children?.toList().orEmpty()
        if (inFlight.isEmpty()) return
        runBlocking { withTimeoutOrNull(timeoutMs) { inFlight.joinAll() } }
    }

    private fun enqueue(
        eventName: String,
        eventData: Map<String, Any>,
        delivered: CompletableFuture<Unit>? = null,
    ): Boolean {
        return synchronized(session) {
            val admission = session.admit(eventName, CodeSceneGlobalSettingsStore.getInstance().currentState())
            val names = admission.names
            names.forEach { name ->
                val own = name == eventName
                val data = if (own) eventData else emptyMap()
                gate.submit(QueuedTelemetry(name, data, admission.settings, delivered.takeIf { own }))
            }
            names.isNotEmpty()
        }
    }

    private fun deliver(item: QueuedTelemetry) {
        try {
            send(item.name, item.data, item.settings)
        } finally {
            item.delivered?.complete(Unit)
        }
    }

    private fun send(
        eventName: String,
        eventData: Map<String, Any>,
        settings: CodeSceneGlobalSettings,
    ) {
        try {
            val eventInfo =
                resolveTelemetryEventData(
                    consentGiven = settings.telemetryConsentGiven,
                    noticeDisplayed = settings.telemetryNoticeShown,
                    request =
                        TelemetryRequest(
                            editorType = TELEMETRY_EDITOR_TYPE,
                            eventName = eventName,
                            data = eventData,
                            ideInfo = getIdeInfo(),
                            editorVersion = getEditorVersion(),
                            pluginVersion = getPluginVersion(),
                            userId = CodeSceneAuthService.getInstance().telemetryUserId(),
                            sessionId = session.id,
                            defaultRepositoryPaths = TelemetryRepositoryRoots.ofOpenProjects(),
                        ),
                ) ?: return

            val telemetryEvent =
                buildTelemetryEvent(
                    eventInfo,
                    TelemetryRuntimeInfo(
                        eventTime = Instant.now().toString(),
                        processPlatform = processPlatform(),
                        processArch = processArch(),
                        internal = internalTelemetryFlag(),
                    ),
                )

            runTimed {
                CsIdeServerService.getInstance().client().telemetry(telemetryEvent)
            }
            log.debug("Telemetry event logged: ${telemetryEvent.eventName}")
        } catch (e: Exception) {
            log.debug("Error during telemetry event $eventName sending. ${e.message}")
        }
    }

    private fun getIdeInfo(): String = normalizeIdeName(ApplicationInfo.getInstance().versionName)

    private fun getEditorVersion(): String = ApplicationInfo.getInstance().fullVersion

    private fun getPluginVersion(): String {
        val classLoader = this.javaClass.getClassLoader()
        if (classLoader is PluginAwareClassLoader) {
            return classLoader.pluginDescriptor.version
        }
        return "unknown"
    }

    override fun dispose() {
        scope.cancel()
    }
}

private data class QueuedTelemetry(
    val name: String,
    val data: Map<String, Any>,
    val settings: CodeSceneGlobalSettings,
    val delivered: CompletableFuture<Unit>? = null,
)

private fun processPlatform(): String {
    val os = System.getProperty("os.name", "").lowercase()
    return when {
        os.contains("mac") -> "darwin"
        os.contains("win") -> "win32"
        os.contains("nux") || os.contains("nix") || os.contains("aix") -> "linux"
        else -> os.replace(" ", "_").ifEmpty { "unknown" }
    }
}

private fun processArch(): String {
    val arch = System.getProperty("os.arch", "").lowercase()
    return when (arch) {
        "amd64", "x86_64" -> "x64"
        "aarch64", "arm64" -> "arm64"
        else -> arch.ifEmpty { "unknown" }
    }
}

private fun internalTelemetryFlag(): Boolean =
    !System.getenv("X_CODESCENE_INTERNAL").isNullOrBlank() || RuntimeFlags.isDevMode
