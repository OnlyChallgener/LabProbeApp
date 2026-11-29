package com.labprobe.app

import java.text.SimpleDateFormat
import java.text.ParsePosition
import java.time.LocalDate
import java.util.Calendar
import java.util.Date
import java.util.IdentityHashMap
import java.util.Locale

private const val DEVICE_EVENT_OFFLINE_COOLDOWN_MS = 5 * 60 * 1000L
private const val DEVICE_EVENT_MAX_DAYS = 15
private val EVENT_DAY_PATTERN = Regex("""\d{4}-\d{2}-\d{2}""")
private val EVENT_TIME_PATTERNS = listOf(
    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    "yyyy-MM-dd'T'HH:mm:ssXXX",
    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    "yyyy-MM-dd'T'HH:mm:ss'Z'",
    "yyyy-MM-dd HH:mm:ss",
    "yyyy/MM/dd HH:mm:ss",
    "MM-dd HH:mm:ss",
    "HH:mm:ss"
)

private class EventTimestampCache {
    private val values = IdentityHashMap<EventItem, Long?>()

    fun get(event: EventItem): Long? {
        if (values.containsKey(event)) return values[event]
        return parseEventMillis(event.time).also { values[event] = it }
    }
}

internal fun mergeDeviceSnapshot(old: DeviceItem, fresh: DeviceItem): DeviceItem {
    val freshPresence = fresh.effectivePresenceState()
    val mergedPresence = when {
        fresh.isConfirmedOnline() -> DEVICE_PRESENCE_ONLINE
        fresh.isConfirmedOffline() -> DEVICE_PRESENCE_OFFLINE
        else -> freshPresence
    }
    val mergedOnline = mergedPresence == DEVICE_PRESENCE_ONLINE
    val oldConnectType = normalizeConnectType(old.connectType)
    val freshConnectType = normalizeConnectType(fresh.connectType)
    val mergedConnectType = when {
        freshConnectType != "unknown" -> freshConnectType
        mergedPresence == DEVICE_PRESENCE_OFFLINE && oldConnectType == "wire" -> "unknown"
        oldConnectType != "unknown" -> oldConnectType
        else -> "unknown"
    }
    val currentWireless = mergedOnline && mergedConnectType == "wireless"
    val wirelessHistory = mergedConnectType == "wireless"
    val continuousOnline = old.isConfirmedOnline() && fresh.isConfirmedOnline()
    val oldTodayValid = old.todayOnlineDate == LocalDate.now().toString()
    val mergedIpv6 = mergeIpv6Candidates(
        fresh.ipv6Candidates,
        fresh.ipv6.map { Ipv6AddressCandidate(it) },
        old.ipv6Candidates,
        old.ipv6.map { Ipv6AddressCandidate(it) }
    ).take(24)
    val oldHasManualIdentity = old.remark.isNotBlank() || old.manualType.isNotBlank()
    val oldNameIsUsable = old.name.isNotBlank() &&
        !old.name.equals(old.mac, ignoreCase = true) &&
        old.name.lowercase(Locale.ROOT) !in setOf("unknown", "device", "未知设备")

    return fresh.copy(
        name = when {
            oldHasManualIdentity -> old.name.ifBlank { fresh.name }
            oldNameIsUsable -> old.name
            else -> fresh.name.ifBlank { old.name }
        },
        online = mergedOnline,
        presenceState = mergedPresence,
        ip = fresh.ip.ifBlank { old.ip },
        ssid = when {
            currentWireless -> fresh.ssid
            wirelessHistory -> fresh.ssid.ifBlank { old.ssid }
            else -> ""
        },
        band = when {
            currentWireless -> fresh.band
            wirelessHistory -> fresh.band.ifBlank { old.band }
            else -> ""
        },
        rssi = if (currentWireless) fresh.rssi else "",
        rxrate = if (currentWireless) fresh.rxrate else "",
        onlineSince = if (continuousOnline) {
            old.onlineSince.ifBlank { fresh.onlineSince }
        } else {
            fresh.onlineSince.ifBlank { old.onlineSince }
        },
        offlineAt = fresh.offlineAt.ifBlank { old.offlineAt },
        onlineDurationText = if (continuousOnline) {
            mergeContinuousOnlineDuration(old.onlineDurationText, fresh.onlineDurationText)
        } else {
            fresh.onlineDurationText.ifBlank { old.onlineDurationText }
        },
        todayOnlineDurationSec = when {
            fresh.todayOnlineDate.isNotBlank() -> fresh.todayOnlineDurationSec
            oldTodayValid -> old.todayOnlineDurationSec
            else -> 0L
        },
        todayOnlineDurationText = when {
            fresh.todayOnlineDate.isNotBlank() -> fresh.todayOnlineDurationText
            oldTodayValid -> old.todayOnlineDurationText
            else -> ""
        },
        todayOnlineDate = fresh.todayOnlineDate.ifBlank { old.todayOnlineDate.takeIf { oldTodayValid }.orEmpty() },
        lastSeenAt = fresh.lastSeenAt.ifBlank { old.lastSeenAt },
        ipv6 = mergedIpv6.map { it.address },
        ipv6Candidates = mergedIpv6,
        manufacture = fresh.manufacture.ifBlank { old.manufacture },
        devModel = fresh.devModel.ifBlank { old.devModel },
        devType = fresh.devType.ifBlank { old.devType },
        osType = fresh.osType.ifBlank { old.osType },
        hostName = fresh.hostName.ifBlank { old.hostName },
        wolMode = fresh.wolMode.ifBlank { old.wolMode },
        connectType = mergedConnectType,
        remark = old.remark.ifBlank { fresh.remark },
        manualType = old.manualType.ifBlank { fresh.manualType },
        wolEnabledOverride = old.wolEnabledOverride ?: fresh.wolEnabledOverride,
        followedOverride = when {
            old.followedOverride == true || fresh.followedOverride == true -> true
            old.followedOverride == false || fresh.followedOverride == false -> false
            else -> null
        },
        todayUpload = fresh.todayUpload.ifBlank { old.todayUpload },
        todayDownload = fresh.todayDownload.ifBlank { old.todayDownload },
        totalUpload = fresh.totalUpload.ifBlank { old.totalUpload },
        totalDownload = fresh.totalDownload.ifBlank { old.totalDownload }
    )
}

private fun mergeContinuousOnlineDuration(old: String, fresh: String): String {
    if (old.isBlank()) return fresh
    if (fresh.isBlank()) return old
    val oldSeconds = parseDurationSeconds(old)
    val freshSeconds = parseDurationSeconds(fresh)
    return when {
        oldSeconds == null -> fresh
        freshSeconds == null -> old
        freshSeconds >= oldSeconds -> fresh
        else -> old
    }
}

fun mergeDeviceCache(old: List<DeviceItem>, fresh: List<DeviceItem>): List<DeviceItem> {
    val oldByMac = old.associateBy { cleanMac(it.mac) }
    val freshKeys = fresh.map { cleanMac(it.mac) }.toSet()
    val merged = fresh.map { n ->
        oldByMac[cleanMac(n.mac)]?.let { mergeDeviceSnapshot(it, n) } ?: n
    }.toMutableList()
    old.filter { it.isConfirmedOffline() && cleanMac(it.mac) !in freshKeys }.forEach { merged += it }
    return merged
}

internal fun DeviceItem.withPreviousModel(previous: DeviceItem?): DeviceItem {
    if (devModel.isNotBlank() || previous == null || previous.devModel.isBlank()) return this
    val key = cleanMac(mac)
    return if (key.isNotBlank() && key == cleanMac(previous.mac)) copy(devModel = previous.devModel) else this
}

internal fun retainDeviceModels(previous: List<DeviceItem>, fresh: List<DeviceItem>): List<DeviceItem> {
    val byMac = previous.filter { it.devModel.isNotBlank() && it.mac.isNotBlank() }.associateBy { cleanMac(it.mac) }
    if (byMac.isEmpty()) return fresh
    return fresh.map { it.withPreviousModel(byMac[cleanMac(it.mac)]) }
}

fun normalizeDeviceEvents(raw: List<EventItem>): List<EventItem> {
    if (raw.isEmpty()) return raw
    // One snapshot is sorted, normalized and retained below.  Cache its parsed
    // timestamps for this pass so large history imports do not repeatedly
    // allocate formatters while preserving the exact existing ordering rules.
    val timestamps = EventTimestampCache()
    val chronological = raw.sortedWith(compareBy<EventItem> { timestamps.get(it) ?: Long.MAX_VALUE }.thenBy { it.id })
    val stateByKey = mutableMapOf<String, String>()
    val onlineAtByKey = mutableMapOf<String, Long>()
    val lastOfflineAtByKey = mutableMapOf<String, Long>()
    val kept = mutableListOf<EventItem>()

    chronological.forEach { event ->
        val key = eventDeviceKey(event)
        if (key.isBlank()) {
            kept += event
            return@forEach
        }
        val type = event.type
        if (type != "device_online" && type != "device_offline") {
            kept += event
            return@forEach
        }

        val at = timestamps.get(event)
        val previousState = stateByKey[key]
        if (type == "device_online") {
            if (previousState == "online") return@forEach
            stateByKey[key] = "online"
            at?.let { onlineAtByKey[key] = it }
            // A confirmed online transition starts a new state interval. An
            // offline event shortly after it is therefore not a duplicate of
            // the previous interval's offline boundary.
            lastOfflineAtByKey.remove(key)
            kept += event
            return@forEach
        }

        val fixedDuration = bestOfflineDurationText(event, onlineAtByKey[key], at)
        val durationSec = parseDurationSeconds(fixedDuration.ifBlank { event.onlineDurationText })
        if (durationSec != null && durationSec <= 0L) return@forEach

        val lastOffline = lastOfflineAtByKey[key]
        val isDuplicateState = previousState == "offline"
        val isCooldownDuplicate = at != null && lastOffline != null && at - lastOffline in 0..DEVICE_EVENT_OFFLINE_COOLDOWN_MS
        if (isDuplicateState || isCooldownDuplicate) return@forEach

        kept += event.copy(onlineDurationText = fixedDuration.ifBlank { event.onlineDurationText })
        stateByKey[key] = "offline"
        if (at != null) lastOfflineAtByKey[key] = at
        onlineAtByKey.remove(key)
    }
    return trimDeviceEventsToRecentDays(
        kept.sortedWith(compareByDescending<EventItem> { timestamps.get(it) ?: 0L }.thenByDescending { it.id }),
        timestamps::get
    )
}

private fun trimDeviceEventsToRecentDays(
    events: List<EventItem>,
    timestampOf: (EventItem) -> Long? = { parseEventMillis(it.time) }
): List<EventItem> {
    if (events.isEmpty()) return events
    val days = events.mapNotNull { eventRetentionDay(it, timestampOf) }.distinct().sortedDescending().take(DEVICE_EVENT_MAX_DAYS).toSet()
    if (days.isEmpty()) return events
    return events.filter { eventRetentionDay(it, timestampOf)?.let { day -> day in days } ?: true }
}

private fun eventRetentionDay(event: EventItem, timestampOf: (EventItem) -> Long?): String? {
    EVENT_DAY_PATTERN.find(event.time)?.value?.let { return it }
    val millis = timestampOf(event) ?: return null
    return SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(millis))
}
fun eventDeviceKey(e: EventItem): String {
    val mac = e.mac.trim().lowercase(Locale.getDefault())
    if (mac.isNotBlank() && mac != "null" && mac != "-") return "mac:$mac"
    val name = e.name.ifBlank { e.title.removeSuffix(" 上线").removeSuffix(" 离线") }.trim().lowercase(Locale.getDefault())
    val ip = e.ip.trim().lowercase(Locale.getDefault())
    return when {
        name.isNotBlank() -> "name:$name"
        ip.isNotBlank() -> "ip:$ip"
        else -> ""
    }
}

fun bestOfflineDurationText(e: EventItem, trackedOnlineAt: Long?, offlineAt: Long?): String {
    val end = parseEventMillis(e.offlineAt).orElse(offlineAt)
    val start = parseEventMillis(e.onlineSince).orElse(trackedOnlineAt)
    if (start != null && end != null && end >= start) return formatDurationMs(end - start)
    return formatDurationText(e.onlineDurationText)
}

fun Long?.orElse(other: Long?): Long? = this ?: other

fun parseDurationSeconds(raw: String): Long? {
    val s = raw.trim()
    if (s.isBlank()) return null
    var total = 0L
    Regex("(\\d+)天").find(s)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { total += it * 86400L }
    Regex("(\\d+)小时").find(s)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { total += it * 3600L }
    Regex("(\\d+)分").find(s)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { total += it * 60L }
    Regex("(\\d+)秒").find(s)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { total += it }
    return if (total > 0L || s.contains("0秒")) total else null
}

fun parseEventMillis(raw: String): Long? {
    val s = raw.trim()
    if (s.isBlank() || s == "-") return null
    for (pattern in EVENT_TIME_PATTERNS) {
        val parsed = runCatching {
            val formatter = SimpleDateFormat(pattern, Locale.CHINA).apply { isLenient = false }
            val position = ParsePosition(0)
            formatter.parse(s, position)?.takeIf { position.index == s.length }
        }.getOrNull() ?: continue
        val cal = Calendar.getInstance(Locale.CHINA)
        cal.time = parsed
        if (pattern == "MM-dd HH:mm:ss") {
            cal.set(Calendar.YEAR, Calendar.getInstance(Locale.CHINA).get(Calendar.YEAR))
        } else if (pattern == "HH:mm:ss") {
            val now = Calendar.getInstance(Locale.CHINA)
            cal.set(Calendar.YEAR, now.get(Calendar.YEAR))
            cal.set(Calendar.MONTH, now.get(Calendar.MONTH))
            cal.set(Calendar.DAY_OF_MONTH, now.get(Calendar.DAY_OF_MONTH))
        }
        return cal.timeInMillis
    }
    return null
}

fun formatDurationMs(msRaw: Long): String {
    val totalSec = (msRaw / 1000L).coerceAtLeast(0L)
    val days = totalSec / 86400L
    val hours = (totalSec % 86400L) / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return buildString {
        if (days > 0) append(days).append("天")
        if (hours > 0) append(hours).append("小时")
        if (minutes > 0 || days > 0 || hours > 0) append(minutes).append("分")
        append(seconds).append("秒")
    }
}
