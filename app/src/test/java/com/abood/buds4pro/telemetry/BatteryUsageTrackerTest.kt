package com.abood.buds4pro.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryUsageTrackerTest {

    private fun state(
        left: Int,
        right: Int,
        inEar: Boolean = true,
        anc: Boolean = true,
        connected: Boolean = true
    ) = BudsTelemetryState(
        isConnected = connected,
        batteryLeft = left,
        batteryRight = right,
        batteryCase = 80,
        wearLeft = if (inEar) WearPlacement.IN_EAR else WearPlacement.OUTSIDE,
        wearRight = if (inEar) WearPlacement.IN_EAR else WearPlacement.OUTSIDE,
        noiseMode = if (anc) NoiseModeSnapshot.ANC else NoiseModeSnapshot.OFF
    )

    @Test
    fun `tracks drain, in-ear vs idle time, per-app usage, and JSON round-trip`() {
        val tracker = BatteryUsageTracker()
        val t0 = 1_700_000_000_000L

        tracker.recordSnapshot(t0, state(100, 100, inEar = true), "com.google.android.youtube", "YouTube", true)
        // 3 minutes later watching YouTube -> 98%
        tracker.recordSnapshot(t0 + 180_000L, state(98, 99, inEar = true), "com.google.android.youtube", "YouTube", true)
        // 3 minutes later idle out of ear -> 97%
        tracker.recordSnapshot(t0 + 360_000L, state(97, 98, inEar = false), null, null, false)
        // 2 minutes later PUBG -> 95%
        val summary = tracker.recordSnapshot(t0 + 480_000L, state(95, 96, inEar = true), "com.tencent.ig", "PUBG MOBILE", true)

        assertEquals(100, summary.startPercent)
        assertEquals(95, summary.currentPercent)
        assertEquals(5, summary.usedPercent)
        assertEquals(300_000L, summary.inEarMillis)
        assertEquals(180_000L, summary.idleConnectedMillis)
        assertEquals(2, summary.appUsage.size)
        assertEquals("YouTube", summary.appUsage[0].appLabel)
        assertTrue(summary.estimatedRemainingMillis > 0L)

        // JSON persistence round-trip
        val json = tracker.toJson()
        val restored = BatteryUsageTracker()
        restored.loadFromJson(json)
        val restoredSummary = restored.snapshotSummary(t0 + 480_000L)
        assertEquals(5, restoredSummary.usedPercent)
        assertEquals(300_000L, restoredSummary.inEarMillis)
        assertEquals(2, restoredSummary.appUsage.size)
    }

    @Test
    fun `resets session cleanly when buds recharge back up without negative drain`() {
        val tracker = BatteryUsageTracker()
        val t0 = 1_700_000_000_000L

        tracker.recordSnapshot(t0, state(80, 80))
        tracker.recordSnapshot(t0 + 120_000L, state(20, 20))
        // User charges buds back to 100%
        val afterCharge = tracker.recordSnapshot(t0 + 240_000L, state(100, 100))

        assertEquals(100, afterCharge.startPercent)
        assertEquals(100, afterCharge.currentPercent)
        assertEquals(0, afterCharge.usedPercent)
        assertEquals(0L, afterCharge.inEarMillis)
    }

    @Test
    fun `importSmepHistory isolates the latest charge cycle cleanly`() {
        val tracker = BatteryUsageTracker()
        val t0 = 1_700_000_000_000L
        val events = listOf(
            SmepHistoryEvent(t0, 15, 15, 90, WearPlacement.IN_EAR, WearPlacement.IN_EAR),
            SmepHistoryEvent(t0 + 600_000L, 100, 100, 75, WearPlacement.OUTSIDE, WearPlacement.OUTSIDE),
            SmepHistoryEvent(t0 + 1_200_000L, 95, 96, 75, WearPlacement.IN_EAR, WearPlacement.IN_EAR),
            SmepHistoryEvent(t0 + 1_800_000L, 90, 91, 75, WearPlacement.IN_EAR, WearPlacement.IN_EAR)
        )
        val summary = tracker.importSmepHistory(events, t0 + 1_800_000L)
        assertEquals(100, summary.startPercent)
        assertEquals(90, summary.currentPercent)
        assertEquals(10, summary.usedPercent)
        assertEquals(3, summary.samples.size)
    }
}
