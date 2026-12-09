package com.codescene.jetbrains.core.webview

import com.codescene.jetbrains.core.models.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class CwfWebviewOutboundLifecycleStateTest {
    @Test
    fun `reset clears initialized and pending messages`() {
        val s = CwfWebviewOutboundLifecycleState()
        s.setInitialized(View.HOME, true)
        s.offerOutboundMessage(View.HOME, "h")
        s.offerOutboundMessage(View.DOCS, "d")

        s.resetForNewBrowser(View.HOME)
        assertFalse(s.isInitialized(View.HOME))
        assertNull(s.takePendingHome())

        s.resetForNewBrowser(View.DOCS)
        assertNull(s.takePendingDocs())
    }

    @Test
    fun `HOME and DOCS are last-wins`() {
        val s = CwfWebviewOutboundLifecycleState()
        s.offerOutboundMessage(View.HOME, "a")
        s.offerOutboundMessage(View.HOME, "b")
        assertEquals("b", s.takePendingHome())
        assertNull(s.takePendingHome())

        s.offerOutboundMessage(View.DOCS, "x")
        s.offerOutboundMessage(View.DOCS, "y")
        assertEquals("y", s.takePendingDocs())
    }
}
