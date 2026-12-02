package com.codescene.jetbrains.platform.telemetry

import com.codescene.jetbrains.core.contracts.ITelemetryService
import com.codescene.jetbrains.core.flag.RuntimeFlags
import com.codescene.jetbrains.core.review.BaseService
import com.codescene.jetbrains.core.telemetry.TELEMETRY_EDITOR_TYPE
import com.codescene.jetbrains.core.telemetry.TelemetryRequest
import com.codescene.jetbrains.core.telemetry.TelemetryRuntimeInfo
import com.codescene.jetbrains.core.telemetry.TelemetrySession
import com.codescene.jetbrains.core.telemetry.UnhandledErrorTelemetry
import com.codescene.jetbrains.core.telemetry.buildTelemetryEvent
import com.codescene.jetbrains.core.telemetry.buildUnhandledErrorPayload
import com.codescene.jetbrains.core.telemetry.normalizeIdeName
import com.codescene.jetbrains.core.telemetry.resolveTelemetryEventData
import com.codescene.jetbrains.core.util.TelemetryEvents
import com.codescene.jetbrains.platform.auth.CodeSceneAuthService
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.codescene.jetbrains.platform.di.CodeSceneApplicationServiceProvider
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.codescene.jetbrains.platform.util.Log
import com.intellij.ide.plugins.cl.PluginAwareClassLoader
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationInfo
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.components.serviceIfCreated
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

@Service
class TelemetryService : BaseService(Log), Disposable, ITelemetryService {
    private val scope = CoroutineScope(Dispatchers.IO)
    private val session = TelemetrySession()

    companion object {
        private const val SESSION_END_TIMEOUT_MS = 3000L

        fun getInstance(): TelemetryService = service<TelemetryService>()

        fun ifCreated(): TelemetryService? = serviceIfCreated<TelemetryService>()
    }

    override fun logUsage(
        eventName: String,
        eventData: Map<String, Any>,
    ) {
        val settings = CodeSceneGlobalSettingsStore.getInstance().currentState()
        if (!settings.telemetryConsentGiven || !settings.telemetryNoticeShown) return

        scope.launch {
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
                                deviceId = CodeSceneApplicationServiceProvider.getInstance().deviceIdStore.get(),
                                userId = CodeSceneAuthService.getInstance().telemetryUserId(),
                                sessionId = session.id,
                            ),
                    ) ?: return@launch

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
                log.debug("Error during telemetry event $eventName sending.")
            }
        }
    }

    fun logUsage(eventName: String) = logUsage(eventName, emptyMap())

    fun startSession() {
        if (session.markStarted()) logUsage(TelemetryEvents.SESSION_STARTED)
    }

    fun endSession(timeoutMs: Long = SESSION_END_TIMEOUT_MS) {
        if (!session.markEnded()) return
        logUsage(TelemetryEvents.SESSION_ENDED)
        val inFlight = scope.coroutineContext[Job]?.children?.toList().orEmpty()
        if (inFlight.isEmpty()) return
        runBlocking { withTimeoutOrNull(timeoutMs) { inFlight.joinAll() } }
    }

    override fun logUnhandledError(
        throwable: Throwable,
        extraData: Map<String, Any>,
    ) {
        val settings = CodeSceneGlobalSettingsStore.getInstance().currentState()
        if (!settings.telemetryConsentGiven || !settings.telemetryNoticeShown) return
        if (!UnhandledErrorTelemetry.trySend()) return
        val payload =
            buildUnhandledErrorPayload(
                throwable,
                openProjectPathPrefixes(),
                extraData,
            )
        logUsage(TelemetryEvents.UNHANDLED_ERROR, payload)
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
