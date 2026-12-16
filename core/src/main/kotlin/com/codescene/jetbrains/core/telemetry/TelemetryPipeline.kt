package com.codescene.jetbrains.core.telemetry

import com.codescene.data.telemetry.TelemetryEvent
import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.util.TelemetryEvents
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

data class TelemetryProduct(
    val ideInfo: String,
    val editorVersion: String,
    val pluginVersion: String,
)

interface TelemetryPorts {
    fun settings(): CodeSceneGlobalSettings

    fun userId(): String

    fun repositoryRoots(): List<String>

    fun product(): TelemetryProduct

    fun runtime(): TelemetryRuntimeInfo

    fun send(event: TelemetryEvent)
}

private data class QueuedTelemetry(
    val name: String,
    val data: Map<String, Any>,
    val settings: CodeSceneGlobalSettings,
    val repositoryRoots: List<String>,
    val delivered: CompletableFuture<Unit>?,
)

class TelemetryPipeline(
    private val scope: CoroutineScope,
    private val ports: TelemetryPorts,
    private val log: ILogger,
    holdBoundMs: Long = TELEMETRY_HOLD_BOUND_MS,
) {
    private val session = TelemetrySession()
    private val gate =
        TelemetryRoutingGate<QueuedTelemetry>(
            timerScope = scope,
            send = { item -> scope.launch { deliver(item) } },
            isFirst = { it.name == TelemetryEvents.SESSION_STARTED },
            boundMs = holdBoundMs,
        )

    // The bound starts with cs-ide: cs-ide can take longer than the bound to start, and an event it receives
    // before its sign-in is restored never reaches the CodeScene event store.
    private val authGeneration = gate.hold(armBound = false)

    fun log(
        eventName: String,
        eventData: Map<String, Any>,
    ): Boolean = enqueue(eventName, eventData, null)

    fun logDelivered(
        eventName: String,
        eventData: Map<String, Any>,
    ): CompletableFuture<Unit> {
        val delivered = CompletableFuture<Unit>()
        if (!enqueue(eventName, eventData, delivered)) delivered.complete(Unit)
        return delivered
    }

    fun authResolved() = gate.ready(authGeneration)

    fun serverStarted() = gate.armBound()

    fun context(): TelemetryContext =
        telemetryContext(ports.product(), session.id, ports.runtime().internal, ports.settings())

    fun endSession(timeoutMs: Long) {
        val admitted = log(TelemetryEvents.SESSION_ENDED, emptyMap())
        gate.close()
        if (!admitted) return
        val inFlight =
            scope.coroutineContext[Job]
                ?.children
                ?.toList()
                .orEmpty()
        if (inFlight.isEmpty()) return
        runBlocking { withTimeoutOrNull(timeoutMs) { inFlight.joinAll() } }
    }

    private fun enqueue(
        eventName: String,
        eventData: Map<String, Any>,
        delivered: CompletableFuture<Unit>?,
    ): Boolean =
        synchronized(session) {
            val admission = session.admit(eventName, ports.settings())
            if (admission.names.isEmpty()) return false
            // Roots are captured at enqueue, so events queued before IntelliJ finishes git detection carry none;
            // this is usually session/started, which ProjectStartupActivity sends.
            val roots = ports.repositoryRoots()
            admission.names.forEach { name ->
                val own = name == eventName
                val data = if (own) eventData else emptyMap()
                gate.submit(QueuedTelemetry(name, data, admission.settings, roots, delivered.takeIf { own }))
            }
            true
        }

    private fun deliver(item: QueuedTelemetry) {
        try {
            send(item)
        } finally {
            item.delivered?.complete(Unit)
        }
    }

    private fun send(item: QueuedTelemetry) {
        try {
            val event = buildEvent(item) ?: return
            ports.send(event)
            log.debug("Telemetry event logged: ${event.eventName}")
        } catch (e: Exception) {
            log.debug("Error during telemetry event ${item.name} sending. ${e.message}")
        }
    }

    private fun buildEvent(item: QueuedTelemetry): TelemetryEvent? {
        val product = ports.product()
        val eventInfo =
            resolveTelemetryEventData(
                consentGiven = item.settings.telemetryConsentGiven,
                noticeDisplayed = item.settings.telemetryNoticeShown,
                request =
                    TelemetryRequest(
                        editorType = TELEMETRY_EDITOR_TYPE,
                        eventName = item.name,
                        data = item.data,
                        ideInfo = product.ideInfo,
                        editorVersion = product.editorVersion,
                        pluginVersion = product.pluginVersion,
                        userId = ports.userId(),
                        sessionId = session.id,
                        defaultRepositoryPaths = item.repositoryRoots,
                    ),
            ) ?: return null
        return buildTelemetryEvent(eventInfo, ports.runtime())
    }
}
