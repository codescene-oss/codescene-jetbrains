package com.codescene.jetbrains.core.telemetry

import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.fasterxml.jackson.databind.node.ObjectNode

data class TelemetryContext(
    val editorType: String,
    val editorVersion: String,
    val extensionVersion: String,
    val ideProduct: String?,
    val sessionId: String,
    val internal: Boolean,
    val telemetryEnabled: Boolean,
)

fun telemetryContext(
    product: TelemetryProduct,
    sessionId: String,
    internal: Boolean,
    settings: CodeSceneGlobalSettings,
): TelemetryContext =
    TelemetryContext(
        editorType = TELEMETRY_EDITOR_TYPE,
        editorVersion = product.editorVersion,
        extensionVersion = product.pluginVersion,
        ideProduct = product.ideInfo.ifBlank { null },
        sessionId = sessionId,
        internal = internal,
        telemetryEnabled = telemetryAllowed(settings),
    )

fun telemetryContextParams(context: TelemetryContext): ObjectNode =
    RpcJson.objectNode().apply {
        put("editor-type", context.editorType)
        put("editor-version", context.editorVersion)
        put("extension-version", context.extensionVersion)
        context.ideProduct?.let { put("ide-product", it) }
        put("session-id", context.sessionId)
        if (context.internal) put("internal", true)
        put("telemetry-enabled", context.telemetryEnabled)
    }
