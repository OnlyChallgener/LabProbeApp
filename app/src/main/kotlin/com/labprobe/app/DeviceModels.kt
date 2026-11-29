package com.labprobe.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class DeviceItem(
    val name: String,
    val mac: String,
    val online: Boolean,
    val ip: String,
    val ssid: String,
    val band: String,
    val rssi: String,
    val rxrate: String,
    val onlineSince: String,
    val offlineAt: String,
    val onlineDurationText: String,
    val lastSeenAt: String,
    val ipv6: List<String> = emptyList(),
    val ipv6Candidates: List<Ipv6AddressCandidate> = emptyList(),
    val manufacture: String = "",
    val devType: String = "",
    val osType: String = "",
    val hostName: String = "",
    val wolMode: String = "",
    val connectType: String = "",
    val remark: String = "",
    val manualType: String = "",
    val wolEnabledOverride: Boolean? = null,
    val followedOverride: Boolean? = null,
    val todayUpload: String = "",
    val todayDownload: String = "",
    val totalUpload: String = "",
    val totalDownload: String = "",
    val realtimeUploadBytes: Long = 0L,
    val realtimeDownloadBytes: Long = 0L,
    val connectionCount: Int = 0,
    val todayOnlineDurationSec: Long = 0L,
    val todayOnlineDurationText: String = "",
    val todayOnlineDate: String = "",
    val devModel: String = "",
    /** online/offline/unknown/online_unconfirmed; blank keeps legacy callers compatible. */
    val presenceState: String = ""
)

internal const val DEVICE_PRESENCE_ONLINE = "online"
internal const val DEVICE_PRESENCE_OFFLINE = "offline"
internal const val DEVICE_PRESENCE_UNKNOWN = "unknown"
internal const val DEVICE_PRESENCE_ONLINE_UNCONFIRMED = "online_unconfirmed"

internal fun normalizePresenceState(raw: String): String =
    when (raw.trim().lowercase(java.util.Locale.ROOT).replace('-', '_').replace(' ', '_')) {
        "online", "online_confirm", "online_confirmed", "connected", "associated", "up", "reachable", "active", "1" ->
            DEVICE_PRESENCE_ONLINE
        "offline", "offline_confirm", "offline_confirmed", "disconnected", "down", "left", "inactive", "3", "4", "delete", "deleted" ->
            DEVICE_PRESENCE_OFFLINE
        "online_unconfirm", "online_unconfirmed", "unconfirm", "unconfirmed", "sleeping", "sleep", "2" ->
            DEVICE_PRESENCE_ONLINE_UNCONFIRMED
        "unknown", "discover", "0", "max", "" -> DEVICE_PRESENCE_UNKNOWN
        else -> DEVICE_PRESENCE_UNKNOWN
    }

internal fun DeviceItem.effectivePresenceState(): String =
    if (presenceState.isBlank()) {
        if (online) DEVICE_PRESENCE_ONLINE else DEVICE_PRESENCE_OFFLINE
    } else {
        normalizePresenceState(presenceState)
    }

internal fun DeviceItem.isConfirmedOnline(): Boolean =
    online && effectivePresenceState() == DEVICE_PRESENCE_ONLINE

internal fun DeviceItem.isConfirmedOffline(): Boolean =
    !online && effectivePresenceState() == DEVICE_PRESENCE_OFFLINE

internal fun DeviceItem.isUnknownPresence(): Boolean =
    effectivePresenceState() in setOf(DEVICE_PRESENCE_UNKNOWN, DEVICE_PRESENCE_ONLINE_UNCONFIRMED)

internal fun DeviceItem.withPresenceState(state: String): DeviceItem = copy(
    online = state == DEVICE_PRESENCE_ONLINE,
    presenceState = state
)

internal fun DeviceItem.asOfflinePreservingUnknown(): DeviceItem = when {
    isUnknownPresence() -> copy(online = false, presenceState = effectivePresenceState())
    else -> withPresenceState(DEVICE_PRESENCE_OFFLINE)
}

internal fun DeviceItem.presenceLabel(): String = when (effectivePresenceState()) {
    DEVICE_PRESENCE_ONLINE -> "在线"
    DEVICE_PRESENCE_OFFLINE -> "离线"
    DEVICE_PRESENCE_ONLINE_UNCONFIRMED -> "在线未确认"
    else -> "状态未知"
}

data class DeviceVisualProfile(
    val type: String,
    val label: String,
    val icon: ImageVector,
    val accent: Color,
    val wolCandidate: Boolean,
    val confidence: Int,
    val note: String,
    val iconKey: String = "unknown"
)

data class EventItem(
    val id: Int,
    val title: String,
    val type: String,
    val name: String,
    val oldValue: String,
    val newValue: String,
    val time: String,
    val ip: String = "",
    val rssi: String = "",
    val band: String = "",
    val rxrate: String = "",
    val ssid: String = "",
    val onlineSince: String = "",
    val offlineAt: String = "",
    val onlineDurationText: String = "",
    val mac: String = "",
    val manufacture: String = "",
    val devType: String = "",
    val osType: String = "",
    val hostName: String = "",
    val remark: String = "",
    val manualType: String = "",
    val devModel: String = ""
)
