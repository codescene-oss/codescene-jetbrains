package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.telemetry.telemetryErrorParams

class ErrorTelemetrySender(
    private val logger: ILogger,
    private val allowed: () -> Boolean,
    private val transport: () -> CsIdeLiveTransport,
    private val repositoryPaths: () -> List<String>,
) {
    private val reporting = ThreadLocal.withInitial { false }

    fun report(
        throwable: Throwable,
        context: String? = null,
    ) {
        if (reporting.get()) return
        reporting.set(true)
        try {
            if (allowed()) send(throwable, context)
        } catch (e: Throwable) {
            logger.debug("The error could not be reported: ${e.message}", SERVICE)
        } finally {
            reporting.set(false)
        }
    }

    private fun send(
        throwable: Throwable,
        context: String?,
    ) {
        val params = telemetryErrorParams(throwable, context, repositoryPaths())
        val future = transport().requestIfRunning(METHOD, params)
        if (future == null) {
            logger.debug("cs-ide is not running, the error is not reported", SERVICE)
            return
        }
        future.whenComplete { result, error ->
            logger.debug("cs-ide error report: ${error?.let { CsIdeErrors.unwrap(it).message } ?: result}", SERVICE)
        }
    }

    companion object {
        const val METHOD = "cs-ide/telemetry-error"
        private const val SERVICE = "ErrorTelemetrySender"
    }
}
