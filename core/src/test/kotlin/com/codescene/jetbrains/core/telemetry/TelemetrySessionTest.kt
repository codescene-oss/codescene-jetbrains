package com.codescene.jetbrains.core.telemetry

import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.util.TelemetryEvents.MONITOR_VISIBILITY
import com.codescene.jetbrains.core.util.TelemetryEvents.OPEN_LINK
import com.codescene.jetbrains.core.util.TelemetryEvents.SESSION_ENDED
import com.codescene.jetbrains.core.util.TelemetryEvents.SESSION_STARTED
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class TelemetrySessionTest {
    @Test
    fun `blocked start does not count`() {
        val s = TelemetrySession()

        assertEquals(emptyList<String>(), s.admit(SESSION_STARTED, false))
        assertEquals(listOf(SESSION_STARTED), s.admit(SESSION_STARTED, true))
        assertEquals(emptyList<String>(), s.admit(SESSION_STARTED, true))
    }

    @Test
    fun `first allowed event is preceded by the start`() =
        assertEquals(listOf(SESSION_STARTED, MONITOR_VISIBILITY), TelemetrySession().admit(MONITOR_VISIBILITY, true))

    @Test
    fun `blocked events send nothing`() =
        assertEquals(emptyList<String>(), TelemetrySession().admit(MONITOR_VISIBILITY, false))

    @Test
    fun `end without a sent start is not sent`() {
        val s = TelemetrySession()

        s.admit(SESSION_STARTED, false)
        assertEquals(emptyList<String>(), s.admit(SESSION_ENDED, true))
    }

    @Test
    fun `blocked end does not count and a later allowed end is sent once`() {
        val s = TelemetrySession()

        s.admit(SESSION_STARTED, true)
        assertEquals(emptyList<String>(), s.admit(SESSION_ENDED, false))
        assertEquals(listOf(SESSION_ENDED), s.admit(SESSION_ENDED, true))
        assertEquals(emptyList<String>(), s.admit(SESSION_ENDED, true))
    }

    @Test
    fun `no second start after re-allow or after the end`() {
        val s = TelemetrySession()

        s.admit(SESSION_STARTED, true)
        s.admit(OPEN_LINK, false)
        assertEquals(listOf(OPEN_LINK), s.admit(OPEN_LINK, true))
        s.admit(SESSION_ENDED, true)
        assertEquals(listOf(OPEN_LINK), s.admit(OPEN_LINK, true))
    }

    @Test
    fun `admit is atomic under concurrency`() {
        val s = TelemetrySession()
        val threads = 32
        val gate = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val results =
                (1..threads).map {
                    pool.submit<List<String>> {
                        gate.await()
                        s.admit(OPEN_LINK, true)
                    }
                }
            gate.countDown()
            val admitted = results.map { it.get(10, TimeUnit.SECONDS) }

            assertEquals(listOf(listOf(SESSION_STARTED, OPEN_LINK)), admitted.filter { SESSION_STARTED in it })
            assertEquals(threads - 1, admitted.count { it == listOf(OPEN_LINK) })
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun `admitted events keep the admit-time settings when consent is revoked before sending`() {
        val live = CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = true)
        val admission = TelemetrySession().admit(OPEN_LINK, live)

        live.telemetryConsentGiven = false

        assertEquals(listOf(SESSION_STARTED, OPEN_LINK), admission.names)
        val start =
            resolveTelemetryEventData(
                consentGiven = admission.settings.telemetryConsentGiven,
                noticeDisplayed = admission.settings.telemetryNoticeShown,
                request = TelemetryRequest("jetbrains", SESSION_STARTED, emptyMap(), "idea", "2023.3", "1.0"),
            )
        assertNotNull(start)
    }

    @Test
    fun `settings that are not allowed admit nothing`() {
        val settings = CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = false)

        assertEquals(emptyList<String>(), TelemetrySession().admit(OPEN_LINK, settings).names)
    }
}
