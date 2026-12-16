package com.codescene.jetbrains.core.webview

import com.codescene.jetbrains.core.models.CwfData
import com.codescene.jetbrains.core.models.View
import com.codescene.jetbrains.core.models.view.DocsData
import com.codescene.jetbrains.core.models.view.HomeData
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

fun encodeInitialContext(
    data: Any?,
    serializer: KSerializer<out Any>,
    view: View,
    pro: Boolean,
    devmode: Boolean,
): String {
    val json =
        Json {
            encodeDefaults = true
            prettyPrint = true
        }

    return when (view) {
        View.HOME -> {
            val typed = data as? HomeData ?: return "{}"
            val cwfData = buildCwfData(typed, view, pro, devmode)
            json.encodeToString(CwfData.serializer(HomeData.serializer()), cwfData)
        }

        View.DOCS -> {
            val typed = data as? DocsData ?: return "{}"
            val cwfData = buildCwfData(typed, view, pro, devmode)
            json.encodeToString(CwfData.serializer(DocsData.serializer()), cwfData)
        }
    }
}

private fun <T> buildCwfData(
    data: T,
    view: View,
    isPro: Boolean,
    isDevMode: Boolean,
): CwfData<T> =
    CwfData(
        view = view.value,
        pro = isPro,
        devmode = isDevMode,
        data = data,
    )
