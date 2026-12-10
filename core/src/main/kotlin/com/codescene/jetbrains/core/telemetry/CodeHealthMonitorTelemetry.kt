package com.codescene.jetbrains.core.telemetry

fun monitorVisibilityTelemetryData(visible: Boolean): Map<String, Any> = mapOf("visible" to visible)
