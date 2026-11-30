package com.labprobe.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

internal data class RouterTrendSample(
    val epochMs: Long,
    val elapsedMs: Long,
    val uploadBps: Long,
    val downloadBps: Long,
    val ipv4: Long,
    val ipv6: Long,
) {
    val sessions: Long get() = if (ipv4 < 0L) -1L else ipv4 + ipv6.coerceAtLeast(0)
}

/** Bounded, raw telemetry history owned by the app state, never by a screen. */
internal class RouterTrendHistory {
    companion object {
        const val RETENTION_MS = 15 * 60_000L
        const val GAP_MS = 15_000L
        const val FRAME_INTERVAL_MS = 1_000L
        const val MAX_SAMPLES = 1_800
        const val MAX_VALID_SPEED_BPS = 10_000_000_000L // 10 Gbps physical link ceiling
    }

    private val mutableSamples = MutableStateFlow<List<RouterTrendSample>>(emptyList())
    val samples = mutableSamples.asStateFlow()

    @Synchronized
    fun record(payload: JSONObject, receivedElapsedMs: Long) {
        val epoch = payload.optLong("sampleEpochMs", 0L)
        val age = payload.optLong("sampleAgeMs", 0L).coerceAtLeast(0L)
        val previous = mutableSamples.value
        if (epoch <= 0L || epoch <= (previous.lastOrNull()?.epochMs ?: 0L)) return
        if (age > GAP_MS || payload.optBoolean("stale", false)) return
        val upload = payload.opt("uploadBps")?.toString()?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0 && it < Long.MAX_VALUE.toDouble() }
            ?.toLong() ?: return
        val download = payload.opt("downloadBps")?.toString()?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0 && it < Long.MAX_VALUE.toDouble() }
            ?.toLong() ?: return
        val elapsed = receivedElapsedMs - age
        val last = previous.lastOrNull()
        if (last != null && elapsed <= last.elapsedMs) return
        if (last != null && elapsed - last.elapsedMs < FRAME_INTERVAL_MS) return

        val connectionsEpoch = payload.optLong("connectionsEpochMs", epoch)
        val connectionsAge = if (connectionsEpoch > 0L) maxOf(0L, epoch - connectionsEpoch + age) else Long.MAX_VALUE
        val connectionsFresh = connectionsAge <= GAP_MS
        val ipv4 = if (connectionsFresh) payload.opt("ipv4Connections")?.toString()?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0 && it < Long.MAX_VALUE.toDouble() }
            ?.toLong() ?: -1L else -1L
        val ipv6 = if (connectionsFresh) payload.opt("ipv6Connections")?.toString()?.toDoubleOrNull()
            ?.takeIf { it.isFinite() && it >= 0 && it < Long.MAX_VALUE.toDouble() }
            ?.toLong() ?: -1L else -1L
        if (ipv4 > Long.MAX_VALUE - ipv6.coerceAtLeast(0L)) return
        val safeUpload = if (upload > MAX_VALID_SPEED_BPS) previous.lastOrNull()?.uploadBps ?: 0L else upload
        val safeDownload = if (download > MAX_VALID_SPEED_BPS) previous.lastOrNull()?.downloadBps ?: 0L else download
        val point = RouterTrendSample(epoch, elapsed, safeUpload, safeDownload, ipv4, ipv6)
        mutableSamples.value = (previous.dropWhile { it.elapsedMs < elapsed - RETENTION_MS } + point)
            .takeLast(MAX_SAMPLES)
    }

}
