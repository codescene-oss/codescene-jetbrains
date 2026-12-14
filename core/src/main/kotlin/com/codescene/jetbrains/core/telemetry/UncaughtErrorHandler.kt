package com.codescene.jetbrains.core.telemetry

const val UNCAUGHT_ERROR_CONTEXT = "uncaught-exception"

class UncaughtErrorHandler(
    val previous: Thread.UncaughtExceptionHandler?,
    private val report: (Throwable, String) -> Unit,
) : Thread.UncaughtExceptionHandler {
    override fun uncaughtException(
        thread: Thread,
        exception: Throwable,
    ) {
        try {
            if (isOriginatingFromCodescene(exception)) report(exception, UNCAUGHT_ERROR_CONTEXT)
        } catch (_: Throwable) {
        }
        previous?.uncaughtException(thread, exception)
    }
}
