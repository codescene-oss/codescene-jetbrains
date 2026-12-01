package com.codescene.jetbrains.platform.webview

import com.codescene.jetbrains.core.auth.AuthSurface
import com.codescene.jetbrains.core.auth.INACTIVE_SNAPSHOT
import com.codescene.jetbrains.core.auth.injectIntoContext
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.models.View
import com.codescene.jetbrains.core.models.shared.AutoRefactorConfig
import com.codescene.jetbrains.core.models.shared.FileMetaType
import com.codescene.jetbrains.core.models.view.AceAcknowledgeData
import com.codescene.jetbrains.core.models.view.AceData
import com.codescene.jetbrains.platform.auth.ProjectAuthService
import com.intellij.openapi.application.Application
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WebViewInitializerTest {
    private val project = mockk<Project>(relaxed = true)
    private val authService = mockk<ProjectAuthService>()
    private val activeSnapshot =
        INACTIVE_SNAPSHOT.copy(
            active = true,
            status = RpcJson.mapper.readTree("""{"state":"signed-in"}"""),
            surface = AuthSurface.MONITOR,
        )

    @Before
    fun setUp() {
        mockkStatic(ApplicationManager::class)
        every { ApplicationManager.getApplication() } returns mockk<Application>(relaxed = true)
        mockkObject(ProjectAuthService.Companion)
        every { ProjectAuthService.getInstance(project) } returns authService
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `getInitialContext passes the encoded context through injectIntoContext with the project snapshot`() {
        every { authService.snapshot() } returns activeSnapshot
        mockkStatic("com.codescene.jetbrains.core.auth.CwfAuthInjectionKt")
        val context = slot<String>()
        every { injectIntoContext(capture(context), activeSnapshot) } returns "INJECTED"

        val result = WebViewInitializer(project).getInitialContext(View.HOME)

        assertEquals("INJECTED", result)
        verify(exactly = 1) { injectIntoContext(any(), activeSnapshot) }
        assertEquals("home", RpcJson.mapper.readTree(context.captured).get("view").asText())
    }

    @Test
    fun `initial home context stays view home without auth when the snapshot is inactive`() {
        every { authService.snapshot() } returns INACTIVE_SNAPSHOT

        val context = RpcJson.mapper.readTree(WebViewInitializer(project).getInitialContext(View.HOME))

        assertEquals("home", context.get("view").asText())
        assertTrue(context.get("data").isObject)
        assertFalse(context.has("auth"))
    }

    @Test
    fun `initial home context stays view home and carries auth when the snapshot is on the auth surface`() {
        every { authService.snapshot() } returns activeSnapshot.copy(surface = AuthSurface.AUTH)

        val context = RpcJson.mapper.readTree(WebViewInitializer(project).getInitialContext(View.HOME))

        assertEquals("home", context.get("view").asText())
        assertEquals("signed-in", context.get("auth").get("status").get("state").asText())
        assertTrue(context.has("authFlow"))
    }

    @Test
    fun `missing initial data yields an empty context unchanged by an active snapshot`() {
        every { authService.snapshot() } returns activeSnapshot

        assertEquals("{}", WebViewInitializer(project).getInitialContext(View.DOCS))
    }

    @Test
    fun `ace views encode their initial data with the matching view name`() {
        every { authService.snapshot() } returns INACTIVE_SNAPSHOT
        val fileData = FileMetaType(fileName = "Main.kt", fn = null)
        val aceData = AceData(fileData = fileData, aceResultData = null, isStale = false, loading = true)
        val ackData = AceAcknowledgeData(fileData = fileData, autoRefactor = AutoRefactorConfig())
        val initializer = WebViewInitializer(project)

        val ace = RpcJson.mapper.readTree(initializer.getInitialContext(View.ACE, aceData))
        val ack = RpcJson.mapper.readTree(initializer.getInitialContext(View.ACE_ACKNOWLEDGE, ackData))

        assertEquals("ace", ace.get("view").asText())
        assertTrue(ace.get("data").get("loading").asBoolean())
        assertEquals(View.ACE_ACKNOWLEDGE.value, ack.get("view").asText())
        assertEquals("Main.kt", ack.get("data").get("fileData").get("fileName").asText())
    }
}
