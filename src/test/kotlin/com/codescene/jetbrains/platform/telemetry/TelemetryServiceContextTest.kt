package com.codescene.jetbrains.platform.telemetry

import com.codescene.jetbrains.core.cli.CsIdeLiveTransport
import com.codescene.jetbrains.core.cli.CsIdeTransport
import com.codescene.jetbrains.core.contracts.ISettingsChangeListener
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.platform.cli.CsIdeServerService
import com.codescene.jetbrains.platform.settings.CodeSceneGlobalSettingsStore
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.intellij.openapi.application.ApplicationInfo
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TelemetryServiceContextTest {
    private val server = mockk<CsIdeServerService>(relaxed = true)
    private val store = mockk<CodeSceneGlobalSettingsStore>(relaxed = true)
    private val hook = slot<(CsIdeTransport) -> Unit>()
    private val listener = slot<ISettingsChangeListener>()
    private val hookClosed = mockk<AutoCloseable>(relaxed = true)
    private val liveSent = CopyOnWriteArrayList<JsonNode>()

    @Volatile
    private var settings = CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = true)

    @Before
    fun setUp() {
        mockkObject(CsIdeServerService.Companion)
        every { CsIdeServerService.getInstance() } returns server
        mockkObject(CodeSceneGlobalSettingsStore.Companion)
        every { CodeSceneGlobalSettingsStore.getInstance() } returns store
        mockkStatic(ApplicationInfo::class)
        every { ApplicationInfo.getInstance() } returns
            mockk {
                every { versionName } returns "IntelliJ IDEA"
                every { fullVersion } returns "2024.3.7"
            }
        every { store.currentState() } answers { settings }
        every { store.addSettingsChangeListener(capture(listener)) } returns Unit
        every { server.addStartHook(capture(hook)) } returns hookClosed
        every { server.liveTransport() } returns
            CsIdeLiveTransport { _, params ->
                liveSent.add(params)
                accepted()
            }
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun accepted(): CompletableFuture<JsonNode> =
        CompletableFuture.completedFuture(JsonNodeFactory.instance.objectNode().put("accepted", true))

    private fun awaitLiveSent(count: Int) {
        val deadline = System.currentTimeMillis() + 5_000
        while (liveSent.size < count && System.currentTimeMillis() < deadline) Thread.sleep(5)
        assertEquals(count, liveSent.size)
    }

    @Test
    fun `each cs-ide start sends the plugin's telemetry context`() {
        val service = TelemetryService()
        val sent = CopyOnWriteArrayList<Pair<String, JsonNode>>()

        hook.captured(
            CsIdeTransport { method, params ->
                sent.add(method to params)
                accepted()
            },
        )

        val (method, params) = sent.single()
        assertEquals("cs-ide/telemetry-context", method)
        assertEquals("jetbrains", params.get("editor-type").asText())
        assertEquals("2024.3.7", params.get("editor-version").asText())
        assertEquals("intellij_idea", params.get("ide-product").asText())
        assertEquals(true, params.get("telemetry-enabled").asBoolean())
        service.dispose()
    }

    @Test
    fun `a consent change resends the context to the running cs-ide`() {
        val service = TelemetryService()
        hook.captured(CsIdeTransport { _, _ -> accepted() })

        val old = settings
        settings = settings.copy(telemetryConsentGiven = false)
        listener.captured.onSettingsChanged(old, settings, false)

        awaitLiveSent(1)
        assertEquals(false, liveSent.single().get("telemetry-enabled").asBoolean())
        service.dispose()
    }

    @Test
    fun `a cs-ide that is already running gets the context when the service starts`() {
        every { server.liveSession() } returns 1L

        val service = TelemetryService()

        awaitLiveSent(1)
        service.dispose()
    }

    @Test
    fun `dispose removes the start hook and the settings listener`() {
        TelemetryService().dispose()

        verify { hookClosed.close() }
        verify { store.removeSettingsChangeListener(listener.captured) }
    }
}
