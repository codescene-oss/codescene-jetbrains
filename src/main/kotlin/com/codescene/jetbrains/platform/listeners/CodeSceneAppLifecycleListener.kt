package com.codescene.jetbrains.platform.listeners

import com.codescene.jetbrains.platform.telemetry.TelemetryService
import com.intellij.ide.AppLifecycleListener

class CodeSceneAppLifecycleListener : AppLifecycleListener {
    override fun appWillBeClosed(isRestart: Boolean) {
        TelemetryService.ifCreated()?.endSession()
    }
}
