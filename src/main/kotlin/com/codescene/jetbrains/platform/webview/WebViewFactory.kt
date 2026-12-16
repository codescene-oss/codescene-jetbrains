package com.codescene.jetbrains.platform.webview

import com.codescene.jetbrains.core.flag.RuntimeFlags
import com.codescene.jetbrains.core.models.View
import com.codescene.jetbrains.platform.UiLabelsBundle
import com.codescene.jetbrains.platform.webview.handler.CwfMessageHandler
import com.intellij.openapi.project.Project
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.content.Content
import com.intellij.ui.content.ContentFactory
import com.intellij.ui.jcef.JBCefApp
import com.intellij.ui.jcef.JBCefBrowser
import javax.swing.JLabel
import org.cef.browser.CefMessageRouter

object WebViewFactory {
    init {
        System.setProperty("ide.browser.jcef.out-of-process.enabled", "false")
    }

    /**
     * Creates a generic JCEF WebView component for a given project, view type, and optional initial data.
     * This encapsulates:
     * - Browser initialization,
     * - Loading the HTML content,
     * - Message router setup,
     * - Fallback if JCEF is not supported.
     *
     * @param project The current project.
     * @param view The view type (HOME, DOCS)
     * @return Content containing the initialized WebView.
     */
    fun createWebViewComponent(
        project: Project,
        view: View,
        initialData: Any? = null,
    ): Content {
        val contentFactory = ContentFactory.getInstance()
        val isDevMode = RuntimeFlags.isDevMode

        if (!JBCefApp.isSupported()) {
            return contentFactory.createContent(
                JBScrollPane().apply { add(JLabel(UiLabelsBundle.message("jcefNotSupported"))) },
                null,
                false,
            )
        }

        val jcefBrowser =
            JBCefBrowser
                .createBuilder()
                .setEnableOpenDevToolsMenuItem(isDevMode)
                .build()

        val webViewInitializer = WebViewInitializer.getInstance(project)

        // Setup message router for IDE ↔ CWF communication
        val messageHandler = CwfMessageHandler.getInstance(project)
        val messageRouter = CefMessageRouter.create()
        messageRouter.addHandler(messageHandler, true)

        jcefBrowser.apply {
            jbCefClient.addRequestHandler(CwfWebViewContentRegistry.requestHandler, cefBrowser)
            jbCefClient.cefClient.addMessageRouter(messageRouter)
            webViewInitializer.loadInitialContent(view, jcefBrowser, initialData)
        }

        return contentFactory.createContent(jcefBrowser.component, null, false)
    }
}
