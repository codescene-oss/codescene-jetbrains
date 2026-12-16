package com.codescene.jetbrains.platform.webview.handler

import com.codescene.jetbrains.core.aiprompt.AiPromptAction
import com.codescene.jetbrains.core.aiprompt.AiPromptPayload
import com.codescene.jetbrains.core.aiprompt.AiPromptTarget
import com.codescene.jetbrains.core.aiprompt.handleAiPromptMessage
import com.codescene.jetbrains.core.auth.postMessageScript
import com.codescene.jetbrains.core.handler.ICwfActionHandler
import com.codescene.jetbrains.core.handler.isUrlAllowed
import com.codescene.jetbrains.core.handler.routeCwfMessage
import com.codescene.jetbrains.core.handler.telemetryForOpenSettings
import com.codescene.jetbrains.core.handler.telemetryForOpenUrl
import com.codescene.jetbrains.core.handler.toDocsData
import com.codescene.jetbrains.core.models.CwfMessage
import com.codescene.jetbrains.core.models.DocsEntryPoint
import com.codescene.jetbrains.core.models.View
import com.codescene.jetbrains.core.models.message.AuthMessage
import com.codescene.jetbrains.core.models.message.GotoFunctionLocation
import com.codescene.jetbrains.core.models.message.OpenDocsForFunction
import com.codescene.jetbrains.platform.aiprompt.PlatformAiPromptDeps
import com.codescene.jetbrains.platform.auth.ProjectAuthService
import com.codescene.jetbrains.platform.di.CodeSceneApplicationServiceProvider
import com.codescene.jetbrains.platform.di.CodeSceneProjectServiceProvider
import com.codescene.jetbrains.platform.objectives.ObjectivesProjectService
import com.codescene.jetbrains.platform.util.Log
import com.codescene.jetbrains.platform.util.isCwfLocalFilePathAllowedForProject
import com.codescene.jetbrains.platform.webview.CwfWebviewLifecycle
import com.codescene.jetbrains.platform.webview.WebViewInitializer
import com.codescene.jetbrains.platform.webview.util.docsRefreshMessage
import com.codescene.jetbrains.platform.webview.util.markCwfInitializedForUiTests
import com.codescene.jetbrains.platform.webview.util.openDocs
import com.codescene.jetbrains.platform.webview.util.updateMonitor
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.ui.jcef.JBCefBrowser
import kotlinx.serialization.json.Json
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.callback.CefQueryCallback
import org.cef.handler.CefMessageRouterHandlerAdapter

@Service(Service.Level.PROJECT)
class CwfMessageHandler(
    private val project: Project,
) : CefMessageRouterHandlerAdapter(),
    ICwfActionHandler {
    private val serviceName = this::class::simpleName.toString()
    private val services by lazy { CodeSceneProjectServiceProvider.getInstance(project) }
    private val appServices by lazy { CodeSceneApplicationServiceProvider.getInstance() }

    companion object {
        fun getInstance(project: Project): CwfMessageHandler = project.service<CwfMessageHandler>()
    }

    // @codescene(disable:"Excess Number of Function Arguments")

    override fun onQuery(
        browser: CefBrowser?,
        frame: CefFrame?,
        queryId: Long,
        request: String?,
        persistent: Boolean,
        callback: CefQueryCallback?,
    ): Boolean {
        if (request == null) return false

        val json =
            Json {
                encodeDefaults = true
                prettyPrint = true
                ignoreUnknownKeys = true
            }

        val message =
            try {
                json.decodeFromString<CwfMessage>(request)
            } catch (e: Throwable) {
                Log.warn("Failed to parse CWF message: ${e.message}", serviceName)
                callback?.failure(0, "Invalid message.")
                return true
            }
        val processed = routeCwfMessage(message, this, json)
        if (!processed) {
            Log.warn("Message could not be processed: ${message.messageType}", serviceName)
            callback?.failure(0, "Message could not be processed.")
            return true
        }

        callback?.success("Message processed.")

        return true
    }

    override fun onQueryCanceled(
        browser: CefBrowser?,
        frame: CefFrame?,
        queryId: Long,
    ) {
        // TODO...
    }

    fun postMessage(
        view: View,
        message: String,
        browser: JBCefBrowser? = null,
    ) {
        val lifecycle = CwfWebviewLifecycle.getInstance(project)
        if (lifecycle.isInitialized(view)) {
            postMessageDirect(view, message, browser)
            return
        }
        lifecycle.offerOutboundMessage(view, message)
    }

    fun postMessageDirect(
        view: View,
        message: String,
        browser: JBCefBrowser? = null,
    ) {
        val registeredBrowser = browser ?: WebViewInitializer.getInstance(project).getBrowser(view)
        if (registeredBrowser == null) {
            Log.warn("postMessageDirect browser null view=${view.value}", serviceName)
            return
        }
        val script =
            postMessageScript(
                message,
                ProjectAuthService.getInstance(project).snapshot(),
                ObjectivesProjectService.getInstance(project).view(),
                ProjectAuthService.getInstance(project).aiPromptEnabled(),
            )
        registeredBrowser.cefBrowser.executeJavaScript(script, null, 0)
    }

    override fun handleInit(payload: String?) {
        val lifecycle = CwfWebviewLifecycle.getInstance(project)
        val webViews = WebViewInitializer.getInstance(project)
        when (payload) {
            View.HOME.value, "auth" -> {
                lifecycle.setInitialized(View.HOME, true)
                lifecycle.takePendingHome()
                updateMonitor(project)
                markCwfInitializedForUiTests(project, View.HOME)
            }

            View.DOCS.value -> {
                lifecycle.setInitialized(View.DOCS, true)
                val stalePending = lifecycle.takePendingDocs()
                val browser = webViews.getBrowser(View.DOCS)
                val message = docsRefreshMessage(project) ?: stalePending
                if (message != null) {
                    postMessageDirect(View.DOCS, message, browser)
                }
                markCwfInitializedForUiTests(project, View.DOCS)
            }

            else -> {
                Unit
            }
        }
    }

    override fun handleOpenDocs(docsForFunction: OpenDocsForFunction) {
        val filePath = docsForFunction.fileName
        if (!isCwfLocalFilePathAllowedForProject(project, filePath)) {
            Log.warn("Rejected CWF open docs for path outside project roots", serviceName)
            return
        }
        openDocs(toDocsData(docsForFunction), project, DocsEntryPoint.CODE_HEALTH_DETAILS)
    }

    override fun handleAuthMessage(message: AuthMessage) {
        ProjectAuthService.getInstance(project).handle(message)
    }

    override fun handleGoalWorkSessionStart(goalId: Long) {
        ObjectivesProjectService.getInstance(project).startWorkSession(goalId)
    }

    override fun handleAiPrompt(
        action: AiPromptAction,
        payload: AiPromptPayload,
    ) {
        val fileName =
            (payload.target as? AiPromptTarget.Function)?.fileName ?: (payload.target as? AiPromptTarget.File)?.fileName
        if (fileName != null && !isCwfLocalFilePathAllowedForProject(project, fileName)) {
            Log.warn("Rejected CWF AI prompt for path outside project roots", serviceName)
            return
        }
        ApplicationManager.getApplication().executeOnPooledThread {
            handleAiPromptMessage(action, payload, PlatformAiPromptDeps(project))
        }
    }

    override fun handleUnsupportedMessage(messageType: String) {
        Log.debug("Ignoring CWF message '$messageType', it is not supported by this IDE", serviceName)
    }

    override fun handleGotoFunctionLocation(location: GotoFunctionLocation) {
        handleOpenFile(location)
    }

    override fun handleOpenUrl(url: String) {
        if (!isUrlAllowed(url)) return

        appServices.browserService.openUrl(url)
        val event = telemetryForOpenUrl(url)
        services.telemetryService.logUsage(event.eventName, event.data)
    }

    override fun handleOpenSettings() {
        ApplicationManager.getApplication().executeOnPooledThread {
            ApplicationManager.getApplication().invokeLater {
                ShowSettingsUtil.getInstance().showSettingsDialog(project, "CodeScene")
            }
        }
        val event = telemetryForOpenSettings()
        services.telemetryService.logUsage(event.eventName, event.data)
    }

    private fun handleOpenFile(message: GotoFunctionLocation) {
        val filePath = message.fileName ?: return
        if (!isCwfLocalFilePathAllowedForProject(project, filePath)) {
            Log.warn("Rejected CWF goto location for path outside project roots", serviceName)
            return
        }
        val line = message.fn?.range?.startLine ?: 0
        val column = message.fn?.range?.startColumn ?: 0

        ApplicationManager.getApplication().executeOnPooledThread {
            val file = LocalFileSystem.getInstance().findFileByPath(filePath) ?: return@executeOnPooledThread
            val descriptor = OpenFileDescriptor(project, file, line, column)

            ApplicationManager.getApplication().invokeLater {
                descriptor.navigate(true)
            }
        }
    }
}
