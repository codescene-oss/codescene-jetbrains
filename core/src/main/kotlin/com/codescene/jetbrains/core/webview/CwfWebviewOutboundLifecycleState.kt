package com.codescene.jetbrains.core.webview

import com.codescene.jetbrains.core.models.View
import java.util.EnumMap

class CwfWebviewOutboundLifecycleState {
    private val initialized: MutableMap<View, Boolean> =
        EnumMap<View, Boolean>(View::class.java).apply {
            View.entries.forEach { put(it, false) }
        }

    private var pendingHomeMessage: String? = null
    private var pendingDocsMessage: String? = null

    @Synchronized
    fun resetForNewBrowser(view: View) {
        initialized[view] = false
        when (view) {
            View.HOME -> pendingHomeMessage = null
            View.DOCS -> pendingDocsMessage = null
        }
    }

    fun isInitialized(view: View): Boolean = initialized[view] == true

    fun setInitialized(
        view: View,
        value: Boolean,
    ) {
        initialized[view] = value
    }

    fun offerOutboundMessage(
        view: View,
        message: String,
    ) {
        when (view) {
            View.HOME -> pendingHomeMessage = message
            View.DOCS -> pendingDocsMessage = message
        }
    }

    fun takePendingHome(): String? = pendingHomeMessage.also { pendingHomeMessage = null }

    fun takePendingDocs(): String? = pendingDocsMessage.also { pendingDocsMessage = null }
}
