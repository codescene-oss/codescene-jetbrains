package com.codescene.jetbrains.platform.listeners

import com.codescene.jetbrains.platform.telemetry.TelemetryService
import com.codescene.jetbrains.platform.util.PlatformConstants.CODESCENE_PLUGIN_ID
import com.intellij.ide.plugins.DynamicPluginListener
import com.intellij.ide.plugins.IdeaPluginDescriptor

class CodeSceneDynamicPluginListener : DynamicPluginListener {
    override fun beforePluginUnload(
        pluginDescriptor: IdeaPluginDescriptor,
        isUpdate: Boolean,
    ) {
        if (pluginDescriptor.pluginId.idString != CODESCENE_PLUGIN_ID) return
        TelemetryService.ifCreated()?.endSession()
    }
}
