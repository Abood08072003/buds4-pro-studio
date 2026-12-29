package com.abood.buds4pro.telemetry

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class BatterySample(
    val timestampMs: Long,
    val batteryPercent: Int,
    val leftPercent: Int,
    val rightPercent: Int,
    val inEar: Boolean,
    val ancActive: Boolean
)

data class AppAudioUsage(
    val packageName: String,
    val appLabel: String,
    val activeMillis: Long,
    val estimatedBatteryPercent: Double
)

data class BatteryUsageSummary(
    val sessionStartMs: Long = 0L,
    val startPercent: Int = 100,
    val currentPercent: Int = -1,
    val usedPercent: Int = 0,
    val elapsedMillis: Long = 0L,
    val inEarMillis: Long = 0L,
    val idleConnectedMillis: Long = 0L,
    val ancActiveMillis: Long = 0L,
    val estimatedRemainingMillis: Long = 0L,
    val drainRatePerHour: Double = 0.0,
    val leftBattery: Int = -1,
    val rightBattery: Int = -1,
    val caseBattery: Int = -1,
    val samples: List<BatterySample> = emptyList(),
    val appUsage: List<AppAudioUsage> = emptyList()
)

/**
 * Tracks Galaxy Buds4 Pro battery consumption since last charge, active in-ear time,
 * idle connected time, drain rate, remaining-time forecast, and per-app audio usage —
 * matching Samsung One UI 7 Device Care's "Since last charge" screen.
 */
class BatteryUsageTracker {
    companion object {
        private const val MAX_SAMPLES = 240
        private const val MAX_TICK_GAP_MS = 5 * 60 * 1000L // 5 min cap per tick
        private const val SAMPLE_MIN_INTERVAL_MS = 2 * 60 * 1000L // 2 min unless % changes
        private const val DEFAULT_ANC_DRAIN_PCT_PER_HOUR = 16.5 // ~6h Buds4 Pro with ANC
        private const val DEFAULT_OFF_DRAIN_PCT_PER_HOUR = 13.3 // ~7.5h Buds4 Pro without ANC
    }

    private var sessionStartMs: Long = 0L
    private var startPercent: Int = 100
    private var minSeenPercent: Int = 100
    private var lastTickMs: Long = 0L
    private var lastLeft: Int = -1
    private var lastRight: Int = -1
    private var lastCase: Int = -1
    private var lastCombined: Int = -1
    private var lastAncActive: Boolean = false

    private var inEarMillis: Long = 0L
    private var idleConnectedMillis: Long = 0L
    private var ancActiveMillis: Long = 0L

    private val samples = mutableListOf<BatterySample>()
    private val appMillis = linkedMapOf<String, Long>()
    private val appLabels = mutableMapOf<String, String>()

    @Synchronized
    fun recordSnapshot(
        nowMs: Long,
        telemetry: BudsTelemetryState,
        activeAppPkg: String? = null,
        activeAppLabel: String? = null,
        isPlayingAudio: Boolean = false
    ): BatteryUsageSummary {
        val pct = telemetry.combinedBatteryPercent
        if (!telemetry.isConnected || pct !in 0..100) {
            return snapshotSummary(nowMs)
        }

        // Detect fresh charge cycle (recharged back up by >=10% or topped up to >=95% after draining <=85%)
        val chargedBackUp = sessionStartMs > 0L && (
            (pct >= 95 && minSeenPercent <= 85) ||
                (pct - minSeenPercent >= 10)
            )

        if (sessionStartMs == 0L || chargedBackUp) {
            startNewSession(
                nowMs = nowMs,
                pct = pct,
                left = telemetry.batteryLeft,
                right = telemetry.batteryRight,
                caseBat = telemetry.batteryCase,
                inEar = telemetry.isAnyInEar,
                ancActive = telemetry.noiseMode == NoiseModeSnapshot.ANC ||
                    telemetry.noiseMode == NoiseModeSnapshot.ADAPTIVE
            )
            return snapshotSummary(nowMs)
        }

        val dt = if (lastTickMs > 0L && nowMs > lastTickMs) {
            (nowMs - lastTickMs).coerceAtMost(MAX_TICK_GAP_MS)
        } else {
            0L
        }

        val ancActive = telemetry.noiseMode == NoiseModeSnapshot.ANC ||
            telemetry.noiseMode == NoiseModeSnapshot.ADAPTIVE

        if (dt > 0L) {
            if (telemetry.isAnyInEar) {
                inEarMillis += dt
                if (ancActive) ancActiveMillis += dt
            } else {
                idleConnectedMillis += dt
            }

            if ((isPlayingAudio || telemetry.isAnyInEar) && !activeAppPkg.isNullOrBlank()) {
                appMillis[activeAppPkg] = (appMillis[activeAppPkg] ?: 0L) + dt
                if (!activeAppLabel.isNullOrBlank()) {
                    appLabels[activeAppPkg] = activeAppLabel
                }
            }
        }

        if (pct < minSeenPercent) minSeenPercent = pct
        lastTickMs = nowMs
        lastCombined = pct
        if (telemetry.batteryLeft in 0..100) lastLeft = telemetry.batteryLeft
        if (telemetry.batteryRight in 0..100) lastRight = telemetry.batteryRight
        if (telemetry.batteryCase in 0..100) lastCase = telemetry.batteryCase
        lastAncActive = ancActive

        val lastSample = samples.lastOrNull()
        val shouldAppend = lastSample == null ||
            lastSample.batteryPercent != pct ||
            (nowMs - lastSample.timestampMs) >= SAMPLE_MIN_INTERVAL_MS

        if (shouldAppend) {
            samples += BatterySample(
                timestampMs = nowMs,
                batteryPercent = pct,
                leftPercent = lastLeft,
                rightPercent = lastRight,
                inEar = telemetry.isAnyInEar,
                ancActive = ancActive
            )
            trimSamplesIfNeeded()
        }

        return snapshotSummary(nowMs)
    }

    /**
     * Imports Samsung's own SMEP historical battery/wear log (from dumpsys bluetooth_manager)
     * for the most recent charge cycle, cleanly filling the One UI 7 area graph on first open.
     */
    @Synchronized
    fun importSmepHistory(events: List<SmepHistoryEvent>, nowMs: Long = System.currentTimeMillis()): BatteryUsageSummary {
        val valid = events.filter { it.combinedBattery in 0..100 }.sortedBy { it.timestampMs }
        if (valid.isEmpty()) return snapshotSummary(nowMs)

        // Find the most recent charge peak (where battery jumped up by >=10% or reached >=95%)
        var cycleStartIdx = 0
        for (i in 1 until valid.size) {
            val prev = valid[i - 1].combinedBattery
            val cur = valid[i].combinedBattery
            if (cur - prev >= 10 || (cur >= 95 && prev <= 85)) {
                cycleStartIdx = i
            }
        }
        val cycleEvents = valid.subList(cycleStartIdx, valid.size)
        if (cycleEvents.isEmpty()) return snapshotSummary(nowMs)

        // Only replace if we don't already have a richer live session for this same charge cycle
        val firstEv = cycleEvents.first()
        if (sessionStartMs > 0L && sessionStartMs <= firstEv.timestampMs && samples.size >= cycleEvents.size) {
            return snapshotSummary(nowMs)
        }

        val preservedApps = appMillis.toMap()
        val preservedLabels = appLabels.toMap()

        sessionStartMs = firstEv.timestampMs
        startPercent = firstEv.combinedBattery
        minSeenPercent = firstEv.combinedBattery
        inEarMillis = 0L
        idleConnectedMillis = 0L
        ancActiveMillis = 0L
        samples.clear()

        var prevTime = firstEv.timestampMs
        var prevInEar = firstEv.isInEar
        for (ev in cycleEvents) {
            val dt = (ev.timestampMs - prevTime).coerceIn(0L, 15 * 60 * 1000L)
            if (dt > 0L) {
                if (prevInEar) inEarMillis += dt else idleConnectedMillis += dt
            }
            val pct = ev.combinedBattery
            if (pct < minSeenPercent) minSeenPercent = pct
            lastTickMs = ev.timestampMs
            lastCombined = pct
            if (ev.batteryLeft in 0..100) lastLeft = ev.batteryLeft
            if (ev.batteryRight in 0..100) lastRight = ev.batteryRight
            if (ev.batteryCase in 0..100) lastCase = ev.batteryCase

            if (samples.isEmpty() ||
                samples.last().batteryPercent != pct ||
                ev.timestampMs - samples.last().timestampMs >= SAMPLE_MIN_INTERVAL_MS
            ) {
                samples += BatterySample(
                    timestampMs = ev.timestampMs,
                    batteryPercent = pct,
                    leftPercent = ev.batteryLeft,
                    rightPercent = ev.batteryRight,
                    inEar = ev.isInEar,
                    ancActive = lastAncActive
                )
            }
            prevTime = ev.timestampMs
            prevInEar = ev.isInEar
        }
        trimSamplesIfNeeded()

        appMillis.clear()
        appMillis.putAll(preservedApps)
        appLabels.clear()
        appLabels.putAll(preservedLabels)

        return snapshotSummary(nowMs)
    }

    @Synchronized
    fun resetSession(nowMs: Long, currentTelemetry: BudsTelemetryState? = null): BatteryUsageSummary {
        val pct = currentTelemetry?.combinedBatteryPercent?.takeIf { it in 0..100 }
            ?: lastCombined.takeIf { it in 0..100 } ?: 100
        startNewSession(
            nowMs = nowMs,
            pct = pct,
            left = currentTelemetry?.batteryLeft ?: lastLeft,
            right = currentTelemetry?.batteryRight ?: lastRight,
            caseBat = currentTelemetry?.batteryCase ?: lastCase,
            inEar = currentTelemetry?.isAnyInEar ?: false,
            ancActive = lastAncActive
        )
        return snapshotSummary(nowMs)
    }

    @Synchronized
    fun snapshotSummary(nowMs: Long = System.currentTimeMillis()): BatteryUsageSummary {
        if (sessionStartMs == 0L || lastCombined !in 0..100) {
            return BatteryUsageSummary(
                leftBattery = lastLeft,
                rightBattery = lastRight,
                caseBattery = lastCase
            )
        }

        val used = (startPercent - lastCombined).coerceAtLeast(0)
        val elapsed = (nowMs - sessionStartMs).coerceAtLeast(0L)
        val activeHours = (inEarMillis + idleConnectedMillis).toDouble() / 3_600_000.0
        val measuredDrainRate = if (activeHours >= 0.25 && used >= 2) {
            used.toDouble() / activeHours
        } else {
            if (lastAncActive) DEFAULT_ANC_DRAIN_PCT_PER_HOUR else DEFAULT_OFF_DRAIN_PCT_PER_HOUR
        }
        val clampedRate = measuredDrainRate.coerceIn(4.0, 35.0)
        val remainingHours = lastCombined.toDouble() / clampedRate
        val remainingMs = (remainingHours * 3_600_000.0).toLong().coerceAtLeast(0L)

        val totalAppMs = appMillis.values.sum().coerceAtLeast(1L)
        val appList = appMillis.entries
            .filter { it.value >= 10_000L } // At least 10 seconds
            .sortedByDescending { it.value }
            .take(15)
            .map { (pkg, ms) ->
                val share = if (used > 0) (used.toDouble() * ms.toDouble() / totalAppMs.toDouble()) else 0.0
                val roundedShare = (share * 10.0).roundToInt() / 10.0
                AppAudioUsage(
                    packageName = pkg,
                    appLabel = appLabels[pkg] ?: pkg.substringAfterLast('.'),
                    activeMillis = ms,
                    estimatedBatteryPercent = roundedShare
                )
            }

        return BatteryUsageSummary(
            sessionStartMs = sessionStartMs,
            startPercent = startPercent,
            currentPercent = lastCombined,
            usedPercent = used,
            elapsedMillis = elapsed,
            inEarMillis = inEarMillis,
            idleConnectedMillis = idleConnectedMillis,
            ancActiveMillis = ancActiveMillis,
            estimatedRemainingMillis = remainingMs,
            drainRatePerHour = (clampedRate * 10.0).roundToInt() / 10.0,
            leftBattery = lastLeft,
            rightBattery = lastRight,
            caseBattery = lastCase,
            samples = samples.toList(),
            appUsage = appList
        )
    }

    private fun startNewSession(
        nowMs: Long,
        pct: Int,
        left: Int,
        right: Int,
        caseBat: Int,
        inEar: Boolean,
        ancActive: Boolean
    ) {
        sessionStartMs = nowMs
        startPercent = pct
        minSeenPercent = pct
        lastTickMs = nowMs
        lastCombined = pct
        if (left in 0..100) lastLeft = left
        if (right in 0..100) lastRight = right
        if (caseBat in 0..100) lastCase = caseBat
        lastAncActive = ancActive
        inEarMillis = 0L
        idleConnectedMillis = 0L
        ancActiveMillis = 0L
        samples.clear()
        appMillis.clear()
        samples += BatterySample(nowMs, pct, lastLeft, lastRight, inEar, ancActive)
    }

    private fun trimSamplesIfNeeded() {
        while (samples.size > MAX_SAMPLES) {
            // Keep first and last, drop every second interior point
            val compacted = ArrayList<BatterySample>(MAX_SAMPLES)
            compacted.add(samples.first())
            for (i in 1 until samples.size - 1 step 2) {
                compacted.add(samples[i])
            }
            compacted.add(samples.last())
            samples.clear()
            samples.addAll(compacted)
        }
    }

    @Synchronized
    fun toJson(): String {
        val root = JSONObject()
        root.put("sessionStartMs", sessionStartMs)
        root.put("startPercent", startPercent)
        root.put("minSeenPercent", minSeenPercent)
        root.put("lastTickMs", lastTickMs)
        root.put("lastLeft", lastLeft)
        root.put("lastRight", lastRight)
        root.put("lastCase", lastCase)
        root.put("lastCombined", lastCombined)
        root.put("lastAncActive", lastAncActive)
        root.put("inEarMillis", inEarMillis)
        root.put("idleConnectedMillis", idleConnectedMillis)
        root.put("ancActiveMillis", ancActiveMillis)

        val sArr = JSONArray()
        for (s in samples) {
            sArr.put(
                JSONObject()
                    .put("t", s.timestampMs)
                    .put("p", s.batteryPercent)
                    .put("l", s.leftPercent)
                    .put("r", s.rightPercent)
                    .put("e", s.inEar)
                    .put("a", s.ancActive)
            )
        }
        root.put("samples", sArr)

        val aArr = JSONArray()
        for ((pkg, ms) in appMillis) {
            aArr.put(
                JSONObject()
                    .put("pkg", pkg)
                    .put("lbl", appLabels[pkg] ?: pkg)
                    .put("ms", ms)
            )
        }
        root.put("apps", aArr)
        return root.toString()
    }

    @Synchronized
    fun loadFromJson(json: String) {
        if (json.isBlank()) return
        runCatching {
            val root = JSONObject(json)
            sessionStartMs = root.optLong("sessionStartMs", 0L)
            startPercent = root.optInt("startPercent", 100)
            minSeenPercent = root.optInt("minSeenPercent", 100)
            lastTickMs = root.optLong("lastTickMs", 0L)
            lastLeft = root.optInt("lastLeft", -1)
            lastRight = root.optInt("lastRight", -1)
            lastCase = root.optInt("lastCase", -1)
            lastCombined = root.optInt("lastCombined", -1)
            lastAncActive = root.optBoolean("lastAncActive", false)
            inEarMillis = root.optLong("inEarMillis", 0L)
            idleConnectedMillis = root.optLong("idleConnectedMillis", 0L)
            ancActiveMillis = root.optLong("ancActiveMillis", 0L)

            samples.clear()
            val sArr = root.optJSONArray("samples")
            if (sArr != null) {
                for (i in 0 until sArr.length()) {
                    val o = sArr.getJSONObject(i)
                    samples += BatterySample(
                        timestampMs = o.getLong("t"),
                        batteryPercent = o.getInt("p"),
                        leftPercent = o.optInt("l", -1),
                        rightPercent = o.optInt("r", -1),
                        inEar = o.optBoolean("e", false),
                        ancActive = o.optBoolean("a", false)
                    )
                }
            }

            appMillis.clear()
            appLabels.clear()
            val aArr = root.optJSONArray("apps")
            if (aArr != null) {
                for (i in 0 until aArr.length()) {
                    val o = aArr.getJSONObject(i)
                    val pkg = o.getString("pkg")
                    appMillis[pkg] = o.getLong("ms")
                    appLabels[pkg] = o.optString("lbl", pkg)
                }
            }
        }
    }
}

fun formatDurationShort(millis: Long, isArabic: Boolean = false): String {
    val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (isArabic) {
        when {
            hours > 0 && minutes > 0 -> "${hours} س ${minutes} د"
            hours > 0 -> "${hours} س"
            else -> "${minutes} د"
        }
    } else {
        when {
            hours > 0 && minutes > 0 -> "${hours} h ${minutes} m"
            hours > 0 -> "${hours} h"
            else -> "${minutes} m"
        }
    }
}
