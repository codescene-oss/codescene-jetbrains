package com.codescene.jetbrains.platform.telemetry

import com.codescene.jetbrains.core.telemetry.UncaughtErrorHandler

private val lock = Any()
private var installed: UncaughtErrorHandler? = null

fun installGlobalUncaughtErrorTelemetry() =
    synchronized(lock) {
        if (installed != null) return
        val handler =
            UncaughtErrorHandler(Thread.getDefaultUncaughtExceptionHandler()) { exception, context ->
                TelemetryService.getInstance().logUnhandledError(exception, context)
            }
        installed = handler
        Thread.setDefaultUncaughtExceptionHandler(handler)
    }

fun uninstallGlobalUncaughtErrorTelemetry() =
    synchronized(lock) {
        val handler = installed ?: return
        installed = null
        if (Thread.getDefaultUncaughtExceptionHandler() === handler) {
            Thread.setDefaultUncaughtExceptionHandler(handler.previous)
        }
    }
