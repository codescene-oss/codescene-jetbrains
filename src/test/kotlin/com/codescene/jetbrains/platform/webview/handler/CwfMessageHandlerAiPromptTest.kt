package com.codescene.jetbrains.platform.webview.handler

import com.codescene.jetbrains.core.aiprompt.AiPromptAction
import com.codescene.jetbrains.core.aiprompt.AiPromptPayload
import com.codescene.jetbrains.core.aiprompt.AiPromptTarget
import com.codescene.jetbrains.core.aiprompt.handleAiPromptMessage
import com.codescene.jetbrains.platform.util.isCwfLocalFilePathAllowedForProject
import com.intellij.openapi.application.Application
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.unmockkAll
import io.mockk.verify
import java.util.concurrent.CompletableFuture
import org.junit.After
import org.junit.Before
import org.junit.Test

class CwfMessageHandlerAiPromptTest {
    private val project = mockk<Project>(relaxed = true)
    private val application = mockk<Application>(relaxed = true)

    @Before
    fun setUp() {
        mockkStatic(ApplicationManager::class)
        every { ApplicationManager.getApplication() } returns application
        every { application.executeOnPooledThread(any()) } answers {
            firstArg<Runnable>().run()
            CompletableFuture.completedFuture(null)
        }
        mockkStatic("com.codescene.jetbrains.platform.util.CwfLocalFilePathGuardKt")
        every { isCwfLocalFilePathAllowedForProject(project, "/repo/a.kt") } returns true
        every { isCwfLocalFilePathAllowedForProject(project, "/elsewhere/a.kt") } returns false
        mockkStatic("com.codescene.jetbrains.core.aiprompt.AiPromptFlowKt")
        every { handleAiPromptMessage(any(), any(), any()) } just runs
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `a prompt for a file in the project is handled`() {
        val payload = AiPromptPayload(AiPromptTarget.File("/repo/a.kt"))

        CwfMessageHandler(project).handleAiPrompt(AiPromptAction.COPY, payload)

        verify(exactly = 1) { handleAiPromptMessage(AiPromptAction.COPY, payload, any()) }
    }

    @Test
    fun `a prompt for a file outside the project is ignored`() {
        val payload = AiPromptPayload(AiPromptTarget.Function("/elsewhere/a.kt"))

        CwfMessageHandler(project).handleAiPrompt(AiPromptAction.OPEN_CHAT, payload)

        verify(exactly = 0) { handleAiPromptMessage(any(), any(), any()) }
    }

    @Test
    fun `a goal prompt is handled without a path check`() {
        val payload = AiPromptPayload(AiPromptTarget.Goal(7, "src/a.kt"))

        CwfMessageHandler(project).handleAiPrompt(AiPromptAction.COPY, payload)

        verify(exactly = 1) { handleAiPromptMessage(AiPromptAction.COPY, payload, any()) }
    }
}
