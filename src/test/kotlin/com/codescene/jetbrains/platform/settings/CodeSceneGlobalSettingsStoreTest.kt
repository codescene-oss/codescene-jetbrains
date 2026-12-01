package com.codescene.jetbrains.platform.settings

import com.codescene.jetbrains.core.contracts.ISettingsChangeListener
import com.intellij.openapi.application.Application
import com.intellij.openapi.application.ApplicationManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CodeSceneGlobalSettingsStoreTest {
    private val application = mockk<Application>(relaxed = true)
    private val listener = mockk<ISettingsChangeListener>(relaxed = true)
    private lateinit var store: CodeSceneGlobalSettingsStore

    @Before
    fun setup() {
        mockkStatic(ApplicationManager::class)
        every { ApplicationManager.getApplication() } returns application
        every { application.invokeLater(any()) } answers { firstArg<Runnable>().run() }
        store = CodeSceneGlobalSettingsStore()
        store.addSettingsChangeListener(listener)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `updateSignInNudgeDismissed stores the flag, notifies listeners and saves settings`() {
        store.updateSignInNudgeDismissed(true)

        assertTrue(store.currentState().signInNudgeDismissed)
        verifyOrder {
            listener.onSettingsChanged(any(), any(), any())
            application.saveSettings()
        }
    }

    @Test
    fun `removed listeners are no longer notified`() {
        store.removeSettingsChangeListener(listener)

        store.updateSignInNudgeDismissed(true)

        verify(exactly = 0) { listener.onSettingsChanged(any(), any(), any()) }
    }
}
