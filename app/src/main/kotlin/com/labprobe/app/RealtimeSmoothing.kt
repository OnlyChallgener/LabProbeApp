package com.labprobe.app

import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * One-second presentation filter for compact realtime samples.
 *
 * A router ``fast`` frame may arrive about once per second and terminal samples
 * about once every two seconds. Each real sample can change the visible number
 * at most once; there is no 200 ms animation loop and no generated intermediate
 * sequence. Continuous values use a single EMA step, while connection counts and
 * online/offline events always use the latest real integers.
 */
class RealtimeDisplaySmoother {
    internal val trendHistory = RouterTrendHistory()
    companion object {
        const val FRAME_INTERVAL_MS = 1_000L
        const val STALE_WARNING_AGE_MS = 10_000L
        private const val ROUTER_SAMPLE_WEIGHT = 0.72
        private const val DEVICE_SAMPLE_WEIGHT = 0.72
        private const val SLOW_METRIC_WEIGHT = 0.58
    }

    private data class RouterVector(
        val uploadBps: Double = -1.0,
        val downloadBps: Double = -1.0,
        val cpuPercent: Double = -1.0,
        val memoryPercent: Double = -1.0,
        val temperatureC: Double = -1.0,
        val temperature2gC: Double = -1.0,
        val temperature5gC: Double = -1.0,
        val storagePercent: Double = -1.0,
    )

    private data class RouterDiscrete(
        val totalUploadBytes: Long = 0L,
        val totalDownloadBytes: Long = 0L,
        val uptimeSeconds: Long = 0L,
        val onlineDeviceCount: Int = 0,
        val ipv4Connections: Long = 0L,
        val ipv6Connections: Long = -1L,
        val ipv4HalfConnections: Long = 0L,
        val ipv6HalfConnections: Long = 0L,
        val cps: Long = 0L,
    )

    private data class RouterRenderKey(
        val vector: RouterVector,
        val discrete: RouterDiscrete,
        val wans: String?,
        val sampleEpochMs: Long,
        val stale: Boolean,
    )

    private data class DeviceTrack(
        var displayedUpload: Double,
        var displayedDownload: Double,
        var targetUpload: Double,
        var targetDownload: Double,
        var connectionCount: Int,
        var dirty: Boolean,
    )

    private data class DeviceDisplay(
        val uploadBps: Long?,
        val downloadBps: Long?,
        val connectionCount: Int?,
    )

    private var routerInitialized = false
    private var routerDisplayed = RouterVector()
    private var routerTarget = RouterVector()
    private var routerDiscrete = RouterDiscrete()
    private var routerWans: String? = null
    private var routerDirty = false
    private var routerSampleEpochMs = 0L
    private var routerSource = ""
    private var routerInitialAgeMs = Long.MAX_VALUE
    private var routerReceivedAt = 0L
    private var routerConnectionsEpochMs = 0L
    private var routerSlowEpochMs = 0L
    private var lastRouterRender: RouterRenderKey? = null

    private val deviceTracks = LinkedHashMap<String, DeviceTrack>()
    private val deviceDisplaySnapshot = LinkedHashMap<String, DeviceDisplay>()
    private var devicesDirty = false
    private var devicesSampleEpochMs = 0L
    private var devicesInitialAgeMs = Long.MAX_VALUE
    private var devicesReceivedAt = 0L
    private var devicesOnlineCount: Int? = null
    private var lastDevicePreparedAt = Long.MIN_VALUE

    fun acceptRouter(payload: JSONObject, now: Long = SystemClock.elapsedRealtime()) {
        val epochMs = payload.optLong("sampleEpochMs", 0L)
        if (epochMs <= 0L) return
        val ageMs = payload.optLong("sampleAgeMs", 0L).coerceAtLeast(0L)
        val connectionsEpochMs = payload.optLong("connectionsEpochMs", epochMs)
        val slowEpochMs = payload.optLong("slowEpochMs", 0L)

        if (epochMs == routerSampleEpochMs) {
            var changed = false
            if (connectionsEpochMs > routerConnectionsEpochMs) {
                routerDiscrete = routerDiscrete.copy(
                    ipv4Connections = payload.optLong("ipv4Connections", routerDiscrete.ipv4Connections).coerceAtLeast(0L),
                    ipv6Connections = if (payload.has("ipv6Connections") && !payload.isNull("ipv6Connections")) {
                        payload.optLong("ipv6Connections", -1L).coerceAtLeast(0L)
                    } else routerDiscrete.ipv6Connections,
                    ipv4HalfConnections = payload.optLong("ipv4HalfConnections", routerDiscrete.ipv4HalfConnections).coerceAtLeast(0L),
                    ipv6HalfConnections = payload.optLong("ipv6HalfConnections", routerDiscrete.ipv6HalfConnections).coerceAtLeast(0L),
                    cps = payload.optLong("cps", routerDiscrete.cps).coerceAtLeast(0L),
                )
                routerConnectionsEpochMs = connectionsEpochMs
                changed = true
            }
            if (slowEpochMs > routerSlowEpochMs) {
                routerTarget = routerTarget.copy(
                    cpuPercent = measuredRouterNumber(payload, "cpuPercent") ?: routerTarget.cpuPercent,
                    memoryPercent = measuredRouterNumber(payload, "memoryPercent") ?: routerTarget.memoryPercent,
                    temperatureC = measuredRouterNumber(payload, "temperatureC") ?: routerTarget.temperatureC,
                    temperature2gC = measuredRouterNumber(payload, "temperature2gC") ?: routerTarget.temperature2gC,
                    temperature5gC = measuredRouterNumber(payload, "temperature5gC") ?: routerTarget.temperature5gC,
                    storagePercent = measuredRouterNumber(payload, "storagePercent") ?: routerTarget.storagePercent,
                )
                routerSlowEpochMs = slowEpochMs
                changed = true
            }
            if (changed) routerDirty = true
            routerInitialAgeMs = max(effectiveAge(routerInitialAgeMs, routerReceivedAt, now), ageMs)
            routerReceivedAt = now
            return
        }
        if (epochMs < routerSampleEpochMs) return

        if (payload.has("wans")) {
            routerWans = payload.optJSONArray("wans")?.toString()
        }

        val target = RouterVector(
            uploadBps = measuredRouterNumber(payload, "uploadBps") ?: routerTarget.uploadBps,
            downloadBps = measuredRouterNumber(payload, "downloadBps") ?: routerTarget.downloadBps,
            cpuPercent = measuredRouterNumber(payload, "cpuPercent") ?: routerTarget.cpuPercent,
            memoryPercent = measuredRouterNumber(payload, "memoryPercent") ?: routerTarget.memoryPercent,
            temperatureC = measuredRouterNumber(payload, "temperatureC") ?: routerTarget.temperatureC,
            temperature2gC = measuredRouterNumber(payload, "temperature2gC") ?: routerTarget.temperature2gC,
            temperature5gC = measuredRouterNumber(payload, "temperature5gC") ?: routerTarget.temperature5gC,
            storagePercent = measuredRouterNumber(payload, "storagePercent") ?: routerTarget.storagePercent,
        )
        if (!routerInitialized) {
            routerDisplayed = target
            routerInitialized = true
        }
        routerTarget = target
        routerDirty = true
        routerSampleEpochMs = epochMs
        routerSource = payload.optString("source").trim().ifBlank { routerSource }
        routerInitialAgeMs = ageMs
        routerReceivedAt = now
        routerConnectionsEpochMs = maxOf(routerConnectionsEpochMs, connectionsEpochMs)
        routerSlowEpochMs = maxOf(routerSlowEpochMs, slowEpochMs)
        val previousDiscrete = routerDiscrete
        routerDiscrete = RouterDiscrete(
            totalUploadBytes = payload.optLong("totalUploadBytes", previousDiscrete.totalUploadBytes).coerceAtLeast(0L),
            totalDownloadBytes = payload.optLong("totalDownloadBytes", previousDiscrete.totalDownloadBytes).coerceAtLeast(0L),
            uptimeSeconds = payload.optLong("uptimeSeconds", previousDiscrete.uptimeSeconds).coerceAtLeast(0L),
            onlineDeviceCount = payload.optInt("onlineDeviceCount", previousDiscrete.onlineDeviceCount).coerceAtLeast(0),
            ipv4Connections = payload.optLong("ipv4Connections", previousDiscrete.ipv4Connections).coerceAtLeast(0L),
            ipv6Connections = if (payload.has("ipv6Connections") && !payload.isNull("ipv6Connections")) {
                payload.optLong("ipv6Connections", -1L).coerceAtLeast(0L)
            } else previousDiscrete.ipv6Connections,
            ipv4HalfConnections = payload.optLong("ipv4HalfConnections", previousDiscrete.ipv4HalfConnections).coerceAtLeast(0L),
            ipv6HalfConnections = payload.optLong("ipv6HalfConnections", previousDiscrete.ipv6HalfConnections).coerceAtLeast(0L),
            cps = payload.optLong("cps", previousDiscrete.cps).coerceAtLeast(0L),
        )
    }

    fun acceptDevices(payload: JSONObject, now: Long = SystemClock.elapsedRealtime()) {
        val epochMs = payload.optLong("sampleEpochMs", 0L)
        if (epochMs <= 0L) return
        val ageMs = payload.optLong("sampleAgeMs", 0L).coerceAtLeast(0L)

        if (epochMs == devicesSampleEpochMs) {
            devicesInitialAgeMs = max(effectiveAge(devicesInitialAgeMs, devicesReceivedAt, now), ageMs)
            devicesReceivedAt = now
            return
        }
        if (epochMs < devicesSampleEpochMs) return

        val rows = payload.optJSONArray("devices") ?: JSONArray()
        val delta = payload.optBoolean("delta", false)
        if (payload.has("onlineDeviceCount")) {
            devicesOnlineCount = payload.optInt("onlineDeviceCount", 0).coerceAtLeast(0)
        }
        val seen = HashSet<String>(rows.length())
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: continue
            val mac = cleanMac(row.optString("mac"))
            if (mac.isBlank()) continue
            seen += mac
            val targetUpload = deviceUploadBitsPerSecondOrNull(row)?.toDouble()
            val targetDownload = deviceDownloadBitsPerSecondOrNull(row)?.toDouble()
            val hasConnectionCount = row.hasRate("connectionCount")
            val previous = deviceTracks[mac]
            if (previous == null) {
                if (targetUpload == null && targetDownload == null && !hasConnectionCount) continue
                deviceTracks[mac] = DeviceTrack(
                    displayedUpload = targetUpload ?: -1.0,
                    displayedDownload = targetDownload ?: -1.0,
                    targetUpload = targetUpload ?: -1.0,
                    targetDownload = targetDownload ?: -1.0,
                    connectionCount = if (hasConnectionCount) row.optInt("connectionCount", 0).coerceAtLeast(0) else -1,
                    dirty = true,
                )
            } else {
                if (targetUpload != null) previous.targetUpload = targetUpload
                if (targetDownload != null) previous.targetDownload = targetDownload
                if (hasConnectionCount) previous.connectionCount = row.optInt("connectionCount", 0).coerceAtLeast(0)
                if (targetUpload != null || targetDownload != null || hasConnectionCount) previous.dirty = true
            }
        }
        if (!delta) deviceTracks.keys.retainAll(seen)
        devicesDirty = true
        devicesSampleEpochMs = epochMs
        devicesInitialAgeMs = ageMs
        devicesReceivedAt = now
        lastDevicePreparedAt = Long.MIN_VALUE
    }

    fun renderRouter(base: JSONObject?, now: Long = SystemClock.elapsedRealtime()): JSONObject? {
        if (!routerInitialized) return null
        val ageMs = effectiveAge(routerInitialAgeMs, routerReceivedAt, now)
        val stale = ageMs > STALE_WARNING_AGE_MS
        if (routerDirty) {
            routerDisplayed = RouterVector(
                uploadBps = blendRate(routerDisplayed.uploadBps, routerTarget.uploadBps, ROUTER_SAMPLE_WEIGHT),
                downloadBps = blendRate(routerDisplayed.downloadBps, routerTarget.downloadBps, ROUTER_SAMPLE_WEIGHT),
                cpuPercent = blend(routerDisplayed.cpuPercent, routerTarget.cpuPercent, SLOW_METRIC_WEIGHT),
                memoryPercent = blend(routerDisplayed.memoryPercent, routerTarget.memoryPercent, SLOW_METRIC_WEIGHT),
                temperatureC = blend(routerDisplayed.temperatureC, routerTarget.temperatureC, SLOW_METRIC_WEIGHT),
                temperature2gC = blend(routerDisplayed.temperature2gC, routerTarget.temperature2gC, SLOW_METRIC_WEIGHT),
                temperature5gC = blend(routerDisplayed.temperature5gC, routerTarget.temperature5gC, SLOW_METRIC_WEIGHT),
                storagePercent = if (routerTarget.storagePercent < 0.0) routerDisplayed.storagePercent else blend(
                    routerDisplayed.storagePercent.coerceAtLeast(0.0),
                    routerTarget.storagePercent,
                    SLOW_METRIC_WEIGHT,
                ),
            )
            routerDirty = false
        }
        val rounded = RouterVector(
            uploadBps = routerDisplayed.uploadBps.roundToLong().toDouble(),
            downloadBps = routerDisplayed.downloadBps.roundToLong().toDouble(),
            cpuPercent = roundedTenth(routerDisplayed.cpuPercent),
            memoryPercent = roundedTenth(routerDisplayed.memoryPercent),
            temperatureC = roundedTenth(routerDisplayed.temperatureC),
            temperature2gC = roundedTenth(routerDisplayed.temperature2gC),
            temperature5gC = roundedTenth(routerDisplayed.temperature5gC),
            storagePercent = if (routerDisplayed.storagePercent < 0.0) -1.0 else roundedTenth(routerDisplayed.storagePercent),
        )
        val discrete = devicesOnlineCount?.let { routerDiscrete.copy(onlineDeviceCount = it) } ?: routerDiscrete
        val key = RouterRenderKey(rounded, discrete, routerWans, routerSampleEpochMs, stale)
        if (key == lastRouterRender) return null
        lastRouterRender = key

        val sample = JSONObject()
            .put("sampleEpochMs", routerSampleEpochMs)
            .put("sampleAgeMs", ageMs)
            .put("stale", stale)
            .put("totalUploadBytes", discrete.totalUploadBytes)
            .put("totalDownloadBytes", discrete.totalDownloadBytes)
            .put("uptimeSeconds", discrete.uptimeSeconds)
            .put("onlineDeviceCount", discrete.onlineDeviceCount)
            .put("ipv4Connections", discrete.ipv4Connections)
            .put("ipv4HalfConnections", discrete.ipv4HalfConnections)
            .put("ipv6HalfConnections", discrete.ipv6HalfConnections)
            .put("cps", discrete.cps)
        listOf(
            "uploadBps" to rounded.uploadBps,
            "downloadBps" to rounded.downloadBps,
            "cpuPercent" to rounded.cpuPercent,
            "memoryPercent" to rounded.memoryPercent,
            "temperatureC" to rounded.temperatureC,
            "temperature2gC" to rounded.temperature2gC,
            "temperature5gC" to rounded.temperature5gC,
            "storagePercent" to rounded.storagePercent,
        ).forEach { (field, value) ->
            if (value >= 0.0) sample.put(field, value)
        }
        if (discrete.ipv6Connections >= 0L) sample.put("ipv6Connections", discrete.ipv6Connections)
        if (routerConnectionsEpochMs > 0L) sample.put("connectionsEpochMs", routerConnectionsEpochMs)
        if (routerSlowEpochMs > 0L) sample.put("slowEpochMs", routerSlowEpochMs)
        routerWans?.let { sample.put("wans", JSONArray(it)) }
        if (routerSource.isNotBlank()) sample.put("source", routerSource)
        trendHistory.record(sample, now)
        return mergeLiteRouterRealtime(base, sample).also {
            it.put("realtimeSampleAgeMs", ageMs)
            it.put("realtimeSmoothing", !stale)
        }
    }

    fun renderDevices(items: List<DeviceItem>, now: Long = SystemClock.elapsedRealtime()): List<DeviceItem> {
        if (items.isEmpty() || deviceTracks.isEmpty()) return items
        prepareDeviceDisplay(now)
        if (deviceDisplaySnapshot.isEmpty()) return items
        var changed = false
        val next = items.map { item ->
            val value = deviceDisplaySnapshot[cleanMac(item.mac)] ?: return@map item
            val uploadBytes = value.uploadBps?.let(::rateBitsPerSecondToBytesPerSecond) ?: item.realtimeUploadBytes
            val downloadBytes = value.downloadBps?.let(::rateBitsPerSecondToBytesPerSecond) ?: item.realtimeDownloadBytes
            val connections = value.connectionCount ?: item.connectionCount
            if (
                item.realtimeUploadBytes == uploadBytes &&
                item.realtimeDownloadBytes == downloadBytes &&
                item.connectionCount == connections
            ) {
                item
            } else {
                changed = true
                item.copy(
                    realtimeUploadBytes = uploadBytes,
                    realtimeDownloadBytes = downloadBytes,
                    connectionCount = connections,
                )
            }
        }
        return if (changed) next else items
    }

    private fun prepareDeviceDisplay(now: Long) {
        if (lastDevicePreparedAt == now) return
        if (devicesDirty) {
            for (track in deviceTracks.values) {
                if (!track.dirty) continue
                track.displayedUpload = blendRate(track.displayedUpload, track.targetUpload, DEVICE_SAMPLE_WEIGHT)
                track.displayedDownload = blendRate(track.displayedDownload, track.targetDownload, DEVICE_SAMPLE_WEIGHT)
                track.dirty = false
            }
            deviceDisplaySnapshot.clear()
            for ((mac, track) in deviceTracks) {
                deviceDisplaySnapshot[mac] = DeviceDisplay(
                    uploadBps = track.displayedUpload.takeIf { it >= 0.0 }?.roundToLong(),
                    downloadBps = track.displayedDownload.takeIf { it >= 0.0 }?.roundToLong(),
                    connectionCount = track.connectionCount.takeIf { it >= 0 },
                )
            }
            devicesDirty = false
        }
        lastDevicePreparedAt = now
    }

    /** Pause presentation work without erasing values already shown by Compose. */
    fun pause() = reset()

    fun reset() {
        routerInitialized = false
        routerDisplayed = RouterVector()
        routerTarget = RouterVector()
        routerDiscrete = RouterDiscrete()
        routerWans = null
        routerDirty = false
        routerSampleEpochMs = 0L
        routerSource = ""
        routerInitialAgeMs = Long.MAX_VALUE
        routerReceivedAt = 0L
        routerConnectionsEpochMs = 0L
        routerSlowEpochMs = 0L
        lastRouterRender = null
        deviceTracks.clear()
        deviceDisplaySnapshot.clear()
        devicesDirty = false
        devicesSampleEpochMs = 0L
        devicesInitialAgeMs = Long.MAX_VALUE
        devicesReceivedAt = 0L
        devicesOnlineCount = null
        lastDevicePreparedAt = Long.MIN_VALUE
    }

    private fun blend(previous: Double, target: Double, weight: Double): Double {
        if (!target.isFinite() || target < 0.0) return previous
        if (!previous.isFinite() || previous <= 0.0) return target
        return previous + (target - previous) * weight
    }

    private fun blendRate(previous: Double, target: Double, baseWeight: Double): Double {
        if (target < 0.0) return previous
        if (!previous.isFinite() || previous <= 0.0) return target.coerceAtLeast(0.0)
        if (!target.isFinite()) return previous.coerceAtLeast(0.0)
        if (target <= 0.0) return previous * 0.28
        val low = min(previous, target).coerceAtLeast(1.0)
        val high = max(previous, target)
        val ratio = high / low
        val weight = when {
            ratio >= 8.0 -> 0.75
            ratio >= 3.0 -> 0.68
            abs(target - previous) < 512.0 -> 0.58
            else -> baseWeight
        }
        return blend(previous, target, weight).coerceAtLeast(0.0)
    }

    private fun roundedTenth(value: Double): Double = (value * 10.0).roundToLong() / 10.0

    private fun effectiveAge(initialAge: Long, receivedAt: Long, now: Long): Long {
        if (receivedAt <= 0L || initialAge == Long.MAX_VALUE) return Long.MAX_VALUE
        return initialAge + (now - receivedAt).coerceAtLeast(0L)
    }
}
