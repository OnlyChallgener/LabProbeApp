package com.labprobe.app

import com.labprobe.app.ui.design.LabActionIcons

import androidx.compose.ui.draw.clip

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet6Address
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

private val PortBlue = Color(0xFF0284C7)
private val PortCyan = Color(0xFF0EA5E9)
private val PortGreen = Color(0xFF12B981)
private val PortRed = Color(0xFFEF5350)
private val PortSlate = Color(0xFF718096)
private val PortSheetBg = Color(0xFFFFFFFF)
private val PortPopupBg = Color(0xFFFFFFFF)

enum class PortMapRuntimeMetric {
    CONNECTIONS,
    UPLOAD_BYTES,
    DOWNLOAD_BYTES,
    UPLOAD_PACKETS,
    DOWNLOAD_PACKETS,
}

data class PortMapRuntime(
    val state: String = "stopped",
    val resolvedTarget: String = "",
    val activeConnections: Long = 0,
    val activePeers: Long = 0,
    val totalUploadBytes: Long = 0,
    val totalDownloadBytes: Long = 0,
    val totalUploadPackets: Long = 0,
    val totalDownloadPackets: Long = 0,
    val startedAt: Long? = null,
    val expiresAt: Long? = null,
    val lastResolvedAt: Long? = null,
    val lastError: String = "",
    val availableMetrics: Set<PortMapRuntimeMetric> = emptySet(),
)

data class PortMapRule(
    val id: String,
    val name: String,
    val enabled: Boolean,
    val mode: String,
    val listenPort: Int,
    val targetType: String = "manual",
    val targetMode: String,
    val targetIpv4: String,
    val targetIpv6: String,
    val targetIpv6Snapshot: String = "",
    val targetIpv6Suffix: String,
    val targetMac: String,
    val targetPort: Int,
    val serviceType: String = "",
    val transportProtocol: String = "TCP",
    val preferCurrentPrefix: Boolean,
    val expiresAt: Long?,
    val leaseSeconds: Long,
    val maxConnections: Int,
    val idleTimeoutSec: Int,
    val desiredState: String = "",
    val actualState: String = "",
    val syncState: String = "",
    val firewallState: String = "",
    val firewallMessage: String = "",
    val firewallOwner: String = "",
    val revision: Long = 0L,
    val runtime: PortMapRuntime = PortMapRuntime()
) {
    val effectiveActualState: String get() = actualState.ifBlank { runtime.state }
    val effectiveDesiredState: String get() = desiredState.ifBlank { if (enabled) "running" else "stopped" }
    val isRunning: Boolean get() = effectiveActualState == "running"
    val isActiveOrPending: Boolean get() = effectiveActualState in setOf("starting", "running", "waiting_target", "waiting_agent", "draining") || syncState == "syncing"
    val shouldStop: Boolean get() = effectiveActualState in setOf("starting", "running", "waiting_target", "waiting_agent", "draining") || (syncState in setOf("syncing", "stale") && effectiveDesiredState == "running")
    val modeText: String get() = if (mode == "6to4") "6→4" else "6→6"
    val targetText: String get() = when {
        targetType == "router_self" && mode == "6to4" -> "路由器本机 · 127.0.0.1:$targetPort"
        targetType == "router_self" -> "路由器本机 · [::1]:$targetPort"
        mode == "6to4" -> "$targetIpv4:$targetPort"
        targetMode == "ipv6_suffix" -> "${targetMac.ifBlank { "任意设备" }} · $targetIpv6Suffix:$targetPort"
        else -> "[$targetIpv6]:$targetPort"
    }
}

data class PortMapAgentInfo(
    val online: Boolean,
    val router: String,
    val lastSeenAt: String,
    val portMin: Int,
    val portMax: Int,
    val protocolVersion: String = "",
    val hubVersion: String = "",
    val agentVersion: String = "",
    val capabilities: String = "",
    val state: String = if (online) "online" else "offline",
    val ageSeconds: Long = 0L,
    val lastSeenEpoch: Long = 0L,
    val revision: Long = 0L,
    val receivedAtEpoch: Long = 0L,
    val stunStatusFresh: Boolean? = null,
    val stunStatusAgeSeconds: Long? = null,
    val relayDaemonHealthy: Boolean? = null,
    val stunStatusError: String = "",
) {
    internal fun isOnlineAt(nowEpoch: Long): Boolean = online && receivedAtEpoch > 0L &&
        nowEpoch - receivedAtEpoch in 0L..35L
}

data class PortMapHistoryPoint(
    val time: Long,
    val activeConnections: Long,
    val uploadBytes: Long,
    val downloadBytes: Long
)

internal fun parsePortMapRule(o: JSONObject): PortMapRule {
    val r = o.optJSONObject("runtime") ?: JSONObject()
    fun nullableEpoch(obj: JSONObject, key: String): Long? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val raw = obj.optLong(key)
        if (raw <= 0L) return null
        return if (raw > 10_000_000_000L) raw / 1000L else raw
    }
    return PortMapRule(
        id = cleanApiText(o.optString("id")),
        name = cleanApiText(o.optString("name")),
        enabled = o.optBoolean("enabled", false),
        mode = cleanApiText(o.optString("mode", "6to4")),
        listenPort = o.optInt("listenPort"),
        targetType = cleanApiText(o.optString("targetType")).ifBlank {
            if (cleanApiText(o.optString("targetIpv4")) == "127.0.0.1" || cleanApiText(o.optString("targetIpv6")) == "::1") "router_self" else "manual"
        },
        targetMode = cleanApiText(o.optString("targetMode")),
        targetIpv4 = cleanApiText(o.optString("targetIpv4")),
        targetIpv6 = cleanApiText(o.optString("targetIpv6")),
        targetIpv6Snapshot = cleanApiText(o.optString("targetIpv6Snapshot")),
        targetIpv6Suffix = cleanApiText(o.optString("targetIpv6Suffix")),
        targetMac = cleanMac(o.optString("targetMac")),
        targetPort = o.optInt("targetPort"),
        serviceType = cleanApiText(o.optString("serviceType")),
        transportProtocol = cleanApiText(o.optString("transportProtocol", "TCP")).uppercase(Locale.ROOT).ifBlank { "TCP" },
        preferCurrentPrefix = o.optBoolean("preferCurrentPrefix", true),
        expiresAt = nullableEpoch(o, "expiresAt"),
        leaseSeconds = o.optLong("leaseSeconds", 0L).coerceAtLeast(0L),
        maxConnections = o.optInt("maxConnections", 32),
        idleTimeoutSec = o.optInt("idleTimeoutSec", 300),
        desiredState = cleanApiText(o.optString("desiredState", if (o.optBoolean("enabled")) "running" else "stopped")),
        actualState = cleanApiText(o.optString("actualState", r.optString("state"))),
        syncState = cleanApiText(o.optString("syncState", "synced")),
        firewallState = cleanApiText(o.optString("firewallState")),
        firewallMessage = cleanApiText(o.optString("firewallMessage")),
        firewallOwner = cleanApiText(o.optString("firewallOwner")),
        revision = o.optLong("revision", 0L),
        runtime = PortMapRuntime(
            state = cleanApiText(r.optString("state", if (o.optBoolean("enabled")) "waiting_agent" else "stopped")),
            resolvedTarget = cleanApiText(r.optString("resolvedTarget")),
            activeConnections = r.optLong("activeConnections"),
            activePeers = r.optLong("activePeers"),
            totalUploadBytes = r.optLong("totalUploadBytes"),
            totalDownloadBytes = r.optLong("totalDownloadBytes"),
            totalUploadPackets = r.optLong("totalUploadPackets"),
            totalDownloadPackets = r.optLong("totalDownloadPackets"),
            startedAt = nullableEpoch(r, "startedAt"),
            expiresAt = nullableEpoch(r, "expiresAt") ?: nullableEpoch(o, "expiresAt"),
            lastResolvedAt = nullableEpoch(r, "lastResolvedAt"),
            lastError = cleanApiText(r.optString("lastError")),
            availableMetrics = buildSet {
                val fields = mapOf(
                    PortMapRuntimeMetric.CONNECTIONS to "activeConnections",
                    PortMapRuntimeMetric.UPLOAD_BYTES to "totalUploadBytes",
                    PortMapRuntimeMetric.DOWNLOAD_BYTES to "totalDownloadBytes",
                    PortMapRuntimeMetric.UPLOAD_PACKETS to "totalUploadPackets",
                    PortMapRuntimeMetric.DOWNLOAD_PACKETS to "totalDownloadPackets",
                )
                fields.forEach { (metric, key) -> if (r.has(key) && !r.isNull(key)) add(metric) }
            },
        )
    )
}

data class PortMapListSnapshot(
    val rules: List<PortMapRule>,
    val agent: PortMapAgentInfo,
    val rulesLoaded: Boolean,
    val rulesRevision: Long,
    val rulesUpdatedAt: String,
    val revision: Long,
)

internal fun shouldAcceptPortMapSnapshot(
    snapshot: PortMapListSnapshot,
    currentRules: List<PortMapRule>,
    currentRulesRevision: Long,
    currentSnapshotRevision: Long,
    hasPersistedDocument: Boolean,
): Boolean {
    val explicitNewerEmpty = snapshot.rulesLoaded && snapshot.rules.isEmpty() && snapshot.rulesRevision > currentRulesRevision
    val sourceIsCurrent = snapshot.revision >= currentSnapshotRevision
    return sourceIsCurrent && snapshot.rulesLoaded && (
        snapshot.rules.isNotEmpty() || explicitNewerEmpty ||
            (currentRules.isEmpty() && !hasPersistedDocument && snapshot.rulesLoaded)
        )
}

class PortMapApi(private val prefs: AppPrefs) {
    private val hubApi = HubApi(prefs)

    suspend fun list(router: String = ""): PortMapListSnapshot = withContext(Dispatchers.IO) {
        val query = if (router.isNotBlank()) "?router=" + java.net.URLEncoder.encode(router, "UTF-8") else ""
        val root = JSONObject(get("/api/portmaps$query"))
        val range = root.optJSONObject("portRange") ?: JSONObject()
        val array = root.optJSONArray("rules") ?: JSONArray()
        val rows = (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(::parsePortMapRule) }
        val agent = PortMapAgentInfo(
            online = root.optBoolean("agentOnline", false),
            router = cleanApiText(root.optString("router", "Router")),
            lastSeenAt = cleanApiText(root.optString("agentLastSeenAt")),
            portMin = range.optInt("min", 1),
            portMax = range.optInt("max", 65535),
            protocolVersion = cleanApiText(root.optString("protocolVersion")),
            hubVersion = cleanApiText(root.optString("hubVersion")),
            agentVersion = cleanApiText(root.optString("agentVersion")),
            capabilities = compactPortCapabilities(root.opt("capabilities")),
            state = cleanApiText(root.optString("agentState")).ifBlank {
                if (root.optBoolean("agentOnline", false)) "online" else "offline"
            },
            ageSeconds = root.optLong("agentAgeSeconds", 0L),
            lastSeenEpoch = root.optLong("agentLastSeenEpoch", 0L),
            revision = root.optLong("agentRevision", 0L),
        )
        PortMapListSnapshot(
            rules = rows,
            agent = agent,
            rulesLoaded = root.optBoolean("rulesLoaded", false),
            rulesRevision = root.optLong("rulesRevision", 0L).coerceAtLeast(0L),
            rulesUpdatedAt = cleanApiText(root.optString("rulesUpdatedAt")),
            revision = root.optLong("revision", 0L).coerceAtLeast(0L),
        )
    }

    suspend fun create(draft: PortMapDraft): PortMapRule = withContext(Dispatchers.IO) {
        parsePortMapRule(JSONObject(post("/api/portmaps", draft.toJson().toString())).getJSONObject("rule"))
    }

    suspend fun update(id: String, draft: PortMapDraft): PortMapRule = withContext(Dispatchers.IO) {
        parsePortMapRule(JSONObject(put("/api/portmaps/$id", draft.toJson().toString())).getJSONObject("rule"))
    }

    suspend fun action(id: String, action: String): JSONObject = withContext(Dispatchers.IO) {
        JSONObject(post("/api/portmaps/$id/$action", "{}"))
    }

    suspend fun delete(id: String): JSONObject = withContext(Dispatchers.IO) {
        JSONObject(deleteRequest("/api/portmaps/$id"))
    }

    suspend fun history(id: String, minutes: Int = 60): List<PortMapHistoryPoint> = withContext(Dispatchers.IO) {
        val root = JSONObject(get("/api/portmaps/$id/history?minutes=$minutes"))
        val arr = root.optJSONArray("samples") ?: JSONArray()
        (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let {
                PortMapHistoryPoint(
                    time = it.optLong("time"),
                    activeConnections = it.optLong("activeConnections"),
                    uploadBytes = it.optLong("uploadBytes"),
                    downloadBytes = it.optLong("downloadBytes")
                )
            }
        }
    }

    private fun get(path: String): String = hubApi.requestText(path)
    private fun post(path: String, json: String): String = hubApi.requestText(path, "POST", json)
    private fun put(path: String, json: String): String = hubApi.requestText(path, "PUT", json)
    private fun deleteRequest(path: String): String = hubApi.requestText(path, "DELETE")
}

private fun compactPortCapabilities(raw: Any?): String = when (raw) {
    is JSONArray -> (0 until raw.length()).map { cleanApiText(raw.optString(it)) }.filter { it.isNotBlank() }.joinToString(" · ")
    is JSONObject -> raw.keys().asSequence().filter { raw.optBoolean(it, false) }.toList().joinToString(" · ")
    else -> cleanApiText(raw?.toString())
}

data class PortMapDraft(
    val id: String = "",
    val name: String = "",
    val enabled: Boolean = false,
    val mode: String = "6to4",
    val listenPort: String = "20001",
    val targetType: String = "manual",
    val targetMode: String = "ipv6_suffix",
    val targetIpv4: String = "",
    val targetIpv6: String = "",
    val targetIpv6Snapshot: String = "",
    val targetIpv6Suffix: String = "",
    val targetMac: String = "",
    val targetPort: String = "443",
    val serviceType: String = "",
    val transportProtocol: String = "TCP",
    val duration: String = "永久",
    val originalExpiresAt: Long? = null,
    val leaseSeconds: Long = 0L,
    val maxConnections: String = "32",
    val idleTimeoutSec: String = "300"
) {
    fun toJson(): JSONObject {
        val now = System.currentTimeMillis() / 1000L
        val selectedLease = when (duration) {
            "保持原有效期" -> leaseSeconds.coerceAtLeast(0L)
            "1小时" -> 3600L
            "6小时" -> 6L * 3600L
            "24小时" -> 24L * 3600L
            else -> 0L
        }
        val expires = when (duration) {
            "保持原有效期" -> originalExpiresAt
            "永久" -> null
            else -> now + selectedLease
        }
        return JSONObject().apply {
            if (id.isNotBlank()) put("id", id)
            put("name", name.trim())
            put("enabled", enabled)
            put("mode", mode)
            put("listenPort", listenPort.toIntOrNull() ?: 0)
            put("targetType", targetType)
            put("targetMode", if (mode == "6to4") "ipv4" else targetMode)
            put("targetIpv4", targetIpv4.trim())
            put("targetIpv6", targetIpv6.trim().removePrefix("[").removeSuffix("]"))
            put("targetIpv6Snapshot", targetIpv6Snapshot.trim().removePrefix("[").removeSuffix("]"))
            put("targetIpv6Suffix", targetIpv6Suffix.trim())
            put("targetMac", cleanMac(targetMac))
            put("targetPort", targetPort.toIntOrNull() ?: 0)
            serviceType.trim().takeIf { it.isNotBlank() }?.let { put("serviceType", it) }
            put("transportProtocol", transportProtocol.trim().uppercase(Locale.ROOT).ifBlank { "TCP" })
            put("preferCurrentPrefix", true)
            if (expires == null) put("expiresAt", JSONObject.NULL) else put("expiresAt", expires)
            put("leaseSeconds", selectedLease)
            put("maxConnections", maxConnections.toIntOrNull() ?: 32)
            put("idleTimeoutSec", idleTimeoutSec.toIntOrNull() ?: 300)
        }
    }

    companion object {
        fun new(listenPort: String): PortMapDraft = PortMapDraft(
            listenPort = listenPort,
            targetIpv4 = "",
            targetPort = ""
        )

        fun from(rule: PortMapRule): PortMapDraft = PortMapDraft(
            id = rule.id,
            name = rule.name,
            enabled = rule.enabled,
            mode = rule.mode,
            listenPort = rule.listenPort.toString(),
            targetType = rule.targetType,
            targetMode = rule.targetMode.ifBlank { if (rule.mode == "6to6") "ipv6_suffix" else "ipv4" },
            targetIpv4 = rule.targetIpv4,
            targetIpv6 = rule.targetIpv6,
            targetIpv6Snapshot = rule.targetIpv6Snapshot.ifBlank { rule.targetIpv6 },
            targetIpv6Suffix = rule.targetIpv6Suffix,
            targetMac = rule.targetMac,
            targetPort = rule.targetPort.toString(),
            serviceType = rule.serviceType,
            transportProtocol = rule.transportProtocol.ifBlank { "TCP" },
            duration = if (rule.expiresAt == null) "永久" else "保持原有效期",
            originalExpiresAt = rule.expiresAt,
            leaseSeconds = rule.leaseSeconds,
            maxConnections = rule.maxConnections.toString(),
            idleTimeoutSec = rule.idleTimeoutSec.toString()
        )
    }
}

internal data class PortMapServiceTemplate(
    val label: String,
    val serviceType: String,
    val targetPort: Int?,
    val protocols: Set<String>,
    val defaultProtocol: String,
)

internal val PORT_MAP_SERVICE_TEMPLATES = listOf(
    PortMapServiceTemplate("HTTPS", "HTTPS", 443, setOf("TCP"), "TCP"),
    PortMapServiceTemplate("HTTP", "HTTP", 80, setOf("TCP"), "TCP"),
    PortMapServiceTemplate("SSH", "SSH", 22, setOf("TCP"), "TCP"),
    PortMapServiceTemplate("RDP", "RDP", 3389, setOf("TCP"), "TCP"),
    PortMapServiceTemplate("Telnet", "Telnet", 23, setOf("TCP"), "TCP"),
    PortMapServiceTemplate("OpenVPN", "OpenVPN", 1194, setOf("TCP", "UDP"), "UDP"),
    PortMapServiceTemplate("DNS", "DNS", 53, setOf("TCP", "UDP"), "UDP"),
    PortMapServiceTemplate("WireGuard", "WireGuard", 51820, setOf("UDP"), "UDP"),
    PortMapServiceTemplate("自定义", "Custom", null, setOf("TCP", "UDP"), "TCP")
)

/**
 * Compatibility inference for old rules which predate serviceType. Keep this
 * shared with Favorites so an empty UDP rule is never presented as TCP.
 */
internal fun defaultPortMapServiceType(targetPort: Int, transportProtocol: String = "TCP"): String {
    val protocol = transportProtocol.trim().uppercase(Locale.ROOT).ifBlank { "TCP" }
    val recognized = recognizeMappingService(
        name = "",
        protocol = protocol,
        internalPort = targetPort.toString(),
    )
    return recognized.serviceType.ifBlank { if (protocol == "UDP") "UDP" else "TCP" }
}

internal fun portMapFavoriteIconId(serviceType: String, transportProtocol: String = ""): String =
    favoriteIconForServiceType(serviceType.ifBlank { transportProtocol })

internal fun applyPortMapServiceTemplate(
    draft: PortMapDraft,
    template: PortMapServiceTemplate
): PortMapDraft = if (draft.id.isBlank()) {
    draft.copy(
        serviceType = template.serviceType,
        targetPort = template.targetPort?.toString().orEmpty(),
        transportProtocol = template.defaultProtocol,
    )
} else {
    draft.copy(serviceType = template.serviceType, transportProtocol = template.defaultProtocol)
}

internal fun portMapDraftForSave(draft: PortMapDraft): PortMapDraft = if (draft.id.isBlank()) {
    draft.copy(enabled = true)
} else {
    draft
}

/** Keeps a selected full address as a shortcut snapshot and derives the lower 64 bits on demand. */
internal fun switchPortMapTargetMode(draft: PortMapDraft, targetMode: String): PortMapDraft {
    val normalized = if (targetMode == "ipv6_full") "ipv6_full" else "ipv6_suffix"
    val full = draft.targetIpv6.trim().removePrefix("[").removeSuffix("]")
        .ifBlank { draft.targetIpv6Snapshot.trim().removePrefix("[").removeSuffix("]") }
    return draft.copy(
        targetMode = normalized,
        targetIpv6Snapshot = draft.targetIpv6Snapshot.ifBlank { full },
        targetIpv6Suffix = if (normalized == "ipv6_suffix") ipv6Suffix64(full).ifBlank { draft.targetIpv6Suffix } else draft.targetIpv6Suffix,
    )
}

internal fun switchPortMapTargetType(draft: PortMapDraft, targetType: String): PortMapDraft = when (targetType) {
    "router_self" -> if (draft.mode == "6to6") {
        draft.copy(
            targetType = "router_self",
            targetMode = "ipv6_full",
            targetIpv4 = "",
            targetIpv6 = "::1",
            targetIpv6Snapshot = "::1",
            targetIpv6Suffix = "",
            targetMac = "",
        )
    } else {
        draft.copy(
            targetType = "router_self",
            targetMode = "ipv4",
            targetIpv4 = "127.0.0.1",
            targetIpv6 = "",
            targetIpv6Snapshot = "",
            targetIpv6Suffix = "",
            targetMac = "",
        )
    }
    "device" -> if (draft.targetType == "router_self") {
        draft.copy(targetType = "device", targetIpv4 = "", targetIpv6 = "", targetIpv6Snapshot = "", targetIpv6Suffix = "", targetMac = "", targetMode = if (draft.mode == "6to6") "ipv6_suffix" else "ipv4")
    } else draft.copy(targetType = "device")
    else -> if (draft.targetType == "router_self") {
        draft.copy(targetType = "manual", targetIpv4 = "", targetIpv6 = "", targetIpv6Snapshot = "", targetIpv6Suffix = "", targetMac = "", targetMode = if (draft.mode == "6to6") "ipv6_suffix" else "ipv4")
    } else draft.copy(targetType = "manual")
}

internal fun switchPortMapMode(draft: PortMapDraft, mode: String): PortMapDraft {
    val changed = draft.copy(mode = if (mode == "6to6") "6to6" else "6to4")
    return if (draft.targetType == "router_self") switchPortMapTargetType(changed, "router_self") else changed
}

internal fun portMapValidationField(message: String): String = when {
    message == "请输入规则名称" -> "service"
    message.contains("监听端口") -> "externalPort"
    message.contains("目标") || message.contains("IPv6 后缀") -> "target"
    message.contains("最大连接") || message.contains("空闲超时") -> "advanced"
    else -> "general"
}

internal class PortMappingMemoryCache private constructor() {
    var rules: List<PortMapRule> = emptyList()
    var rulesRevision: Long = 0L
    var rulesUpdatedAt: String = ""
    var snapshotRevision: Long = 0L
    var devices: List<DeviceItem> = emptyList()
    var devicesUpdatedAt: Long = 0L
    var agent: PortMapAgentInfo? = null
    private val deviceSeenAt = linkedMapOf<String, Long>()

    fun mergeDevices(fresh: List<DeviceItem>, now: Long = System.currentTimeMillis()) {
        fresh.forEach { device ->
            cleanMac(device.mac).takeIf { it.isNotBlank() }?.let { deviceSeenAt[it] = now }
        }
        pruneDevices(now)
        val retained = devices.filter { cleanMac(it.mac) in deviceSeenAt }
        devices = mergeSharedDeviceState(retained + fresh, emptyList()).map(DeviceItem::retainIpv6Candidates)
        devicesUpdatedAt = now
    }

    fun pruneDevices(now: Long = System.currentTimeMillis()) {
        deviceSeenAt.entries.removeAll { now - it.value > PORT_MAP_DEVICE_STICKY_MS }
        val liveKeys = deviceSeenAt.keys
        devices = devices.filter { cleanMac(it.mac) in liveKeys }
    }

    fun isDevicesFresh(maxAgeMs: Long = 60_000L): Boolean {
        return devices.isNotEmpty() && (System.currentTimeMillis() - devicesUpdatedAt < maxAgeMs)
    }

    fun updateFromApp(watched: List<DeviceItem>, online: List<DeviceItem>, offline: List<DeviceItem> = emptyList()) {
        val merged = mergeSharedDeviceState(watched + offline, online)
        if (merged.isNotEmpty()) {
            mergeDevices(merged)
        }
    }

    companion object {
        private val scopes = java.util.concurrent.ConcurrentHashMap<String, PortMappingMemoryCache>()

        fun forScope(hub: String, token: String): PortMappingMemoryCache =
            scopes.computeIfAbsent(workspaceDigest(normalizeHubBaseUrl(hub) + "|" + token.trim())) {
                PortMappingMemoryCache()
            }
    }
}

/**
 * Loads the same watched + online device snapshot used by the device page and
 * the IPv6 mapping picker. Reuses warm memory cache for 0ms load time and
 * queries single-snapshot fast path when network refresh is needed.
 */
internal suspend fun loadCanonicalPortMappingDevices(api: HubApi, cache: PortMappingMemoryCache, forceRefresh: Boolean = false): List<DeviceItem> = coroutineScope {
    cache.pruneDevices()
    if (!forceRefresh && cache.isDevicesFresh()) {
        return@coroutineScope cache.devices
    }

    // Fast-path: 1 single snapshot HTTP request to fetch status + watched + online + offline devices.
    val snapshot = runCatching { api.getSyncSnapshot() }.getOrNull()
    if (snapshot != null) {
        val syncWatched = mergeIpv6NeighborsFromStatus(snapshot.statusRoot, snapshot.watchedDevices)
        val syncOnline = mergeIpv6NeighborsFromStatus(snapshot.statusRoot, snapshot.onlineDevices)
        val syncMerged = mergeSharedDeviceState(syncWatched + snapshot.offlineDevices, syncOnline)
        if (syncMerged.isNotEmpty()) {
            cache.mergeDevices(syncMerged)
            return@coroutineScope cache.devices
        }
    }

    // Fallback path: concurrent status + watched + online devices query for older Hub versions.
    val statusRequest = async { runCatching { api.getStatus() }.getOrNull() }
    val watchedRequest = async { runCatching { api.getDevices(false) }.getOrDefault(emptyList()) }
    val onlineRequest = async { runCatching { api.getDevices(true) }.getOrDefault(emptyList()) }

    val status = statusRequest.await()
    val watchedList = watchedRequest.await()
    val onlineList = onlineRequest.await()

    val watched = mergeIpv6NeighborsFromStatus(status, watchedList)
    val online = mergeIpv6NeighborsFromStatus(status, onlineList)
    val merged = mergeSharedDeviceState(watched, online)
    if (merged.isNotEmpty()) {
        cache.mergeDevices(merged)
        cache.devices
    } else {
        cache.devices
    }
}

internal const val PORT_MAP_DEVICE_STICKY_MS = 10 * 60 * 1000L



@Composable
fun PortMappingScreen(
    prefs: AppPrefs,
    onBack: () -> Unit,
    embedded: Boolean = false,
    onOpenSsh: (String, Int) -> Unit = { _, _ -> },
    onOpenWireGuard: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
) {
    val context = LocalContext.current
    val pageHub = prefs.hub
    val pageToken = prefs.token
    val cache = remember(pageHub, pageToken) { PortMappingMemoryCache.forScope(pageHub, pageToken) }
    val workspaceActivation = remember(cache) { RouterWorkspaceStore.activationVersion() }
    fun ownsPage(): Boolean = prefs.hub == pageHub && prefs.token == pageToken &&
        RouterWorkspaceStore.isActive(prefs.workspaceId, workspaceActivation)
    val api = remember(prefs.hub, prefs.token, prefs.hubDns) { PortMapApi(prefs) }
    val deviceApi = remember(prefs.hub, prefs.token, prefs.hubDns) { HubApi(prefs) }
    val routerRepository = remember(prefs.hub, prefs.token, prefs.hubDns) { RouterRepositoryRegistry.get(prefs) }
    val ddnsResource by routerRepository.labProbeDdns.collectAsState()
    val ddnsSnapshot = ddnsResource.value
    val nativeDdnsResource by routerRepository.ddns.collectAsState()
    val presenceStore = remember(prefs.hub, prefs.token, prefs.hubDns) { AgentPresenceStoreRegistry.get(prefs) }
    val liveAgent by presenceStore.state.collectAsState()
    val initialRules = remember(cache) {
        cache.rules
    }
    val scope = rememberCoroutineScope()
    var rules by remember(cache) { mutableStateOf(initialRules) }
    var rulesRevision by remember(cache) {
        mutableLongStateOf(cache.rulesRevision)
    }
    var rulesUpdatedAt by remember(cache) {
        mutableStateOf(cache.rulesUpdatedAt)
    }
    var snapshotRevision by remember(cache) {
        mutableLongStateOf(cache.snapshotRevision)
    }
    var devices by remember(cache) { mutableStateOf(cache.devices) }
    var agent by remember(cache) { mutableStateOf(cache.agent ?: PortMapAgentInfo(false, "Router", "", 1, 65535)) }
    var canonicalDevicesLoaded by remember(cache) { mutableStateOf(false) }
    var hasPersistedDocument by remember(cache) {
        mutableStateOf(cache.rules.isNotEmpty())
    }
    var loading by remember(cache) { mutableStateOf(cache.agent == null && initialRules.isEmpty()) }
    var refreshInFlight by remember(cache) { mutableStateOf(false) }
    var message by remember(cache) { mutableStateOf("") }
    var filter by rememberSaveable(cache) { mutableStateOf("全部") }
    var selectedId by remember(cache) { mutableStateOf<String?>(null) }
    var editDraft by remember(cache) { mutableStateOf<PortMapDraft?>(null) }
    var deleteTarget by remember(cache) { mutableStateOf<PortMapRule?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(cache) {
        val persistent = withContext(Dispatchers.IO) {
            PortMappingRuleStore.load(context, prefs)
        }
        if (!ownsPage()) return@LaunchedEffect
        hasPersistedDocument = persistent.hasDocument
        if (rules.isEmpty() && persistent.rules.isNotEmpty()) {
            rules = persistent.rules
            rulesRevision = maxOf(rulesRevision, persistent.revision)
            rulesUpdatedAt = rulesUpdatedAt.ifBlank { persistent.updatedAt }
            loading = false
        }
    }

    LaunchedEffect(routerRepository) {
        routerRepository.refreshLabProbeDdns(false)
        routerRepository.refreshDdns(false)
    }
    LaunchedEffect(cache, ddnsResource.updatedAt, nativeDdnsResource.updatedAt, rulesRevision) {
        if (!ownsPage()) return@LaunchedEffect
        if (rules.isNotEmpty()) {
            rules.forEach {
                syncExistingMappingFavorite(
                    prefs,
                    it,
                    devices,
                    ddnsSnapshot,
                    nativeDdnsResource.value.orEmpty(),
                )
            }
        }
    }

    fun commitRulesLocally(next: List<PortMapRule>, revision: Long = rulesRevision, updatedAt: String = rulesUpdatedAt, sourceRevision: Long = snapshotRevision) {
        if (!ownsPage()) return
        rules = next
        rulesRevision = revision.coerceAtLeast(rulesRevision)
        snapshotRevision = sourceRevision.coerceAtLeast(snapshotRevision)
        rulesUpdatedAt = updatedAt.ifBlank { rulesUpdatedAt }
        hasPersistedDocument = true
        cache.rules = next
        cache.rulesRevision = rulesRevision
        cache.snapshotRevision = snapshotRevision
        cache.rulesUpdatedAt = rulesUpdatedAt
        PortMappingRuleStore.save(context, prefs, next, rulesRevision, rulesUpdatedAt)
    }

    fun markSyncing(rule: PortMapRule, action: String) {
        if (!ownsPage()) return
        rules = rules.map {
            if (it.id == rule.id) it.copy(
                desiredState = if (action == "start") "running" else "stopped",
                syncState = "syncing"
            ) else it
        }
    }

    suspend fun refresh(silent: Boolean = false) {
        if (refreshInFlight || !ownsPage()) return
        refreshInFlight = true
        if (!silent) loading = true
        try {
            val routerArg = liveAgent?.router?.takeIf { it.isNotBlank() && it.lowercase() != "router" }
                ?: agent.router.takeIf { it.isNotBlank() && it.lowercase() != "router" }
                ?: ""
            val snapshot = kotlinx.coroutines.withTimeout(4_000L) { api.list(routerArg) }
            if (!ownsPage()) return
            val newAgent = snapshot.agent
            val mayAccept = shouldAcceptPortMapSnapshot(
                snapshot = snapshot,
                currentRules = rules,
                currentRulesRevision = rulesRevision,
                currentSnapshotRevision = snapshotRevision,
                hasPersistedDocument = hasPersistedDocument,
            )
            if (mayAccept) {
                commitRulesLocally(snapshot.rules, snapshot.rulesRevision, snapshot.rulesUpdatedAt, snapshot.revision)
            }
            presenceStore.acceptHttp(newAgent)
            val currentBestAgent = liveAgent ?: agent
            val isSnapshotNewer = if (newAgent.revision > 0L || currentBestAgent.revision > 0L) {
                newAgent.revision >= currentBestAgent.revision
            } else {
                newAgent.lastSeenEpoch >= currentBestAgent.lastSeenEpoch
            }
            val resolvedAgent = if (isSnapshotNewer || (!currentBestAgent.online && newAgent.online)) {
                newAgent
            } else if (currentBestAgent.online && !newAgent.online) {
                currentBestAgent
            } else {
                currentBestAgent
            }
            agent = resolvedAgent
            cache.agent = resolvedAgent
            if (!canonicalDevicesLoaded) {
                val loaded = runCatching { loadCanonicalPortMappingDevices(deviceApi, cache) }.getOrNull()
                if (!ownsPage()) return
                if (loaded != null) {
                    devices = loaded
                    canonicalDevicesLoaded = true
                }
            }
            cache.devices = devices
            if (mayAccept) snapshot.rules.forEach {
                syncExistingMappingFavorite(
                    prefs,
                    it,
                    devices,
                    ddnsSnapshot,
                    nativeDdnsResource.value.orEmpty(),
                )
            }
            if (mayAccept && snapshot.rulesLoaded) {
                // Keep cards visible when their source disappears.
            }
            message = if (!mayAccept && snapshot.rules.isEmpty() && rules.isNotEmpty()) {
                "Hub 本次未返回规则，已保留 APP 中的映射设置"
            } else ""
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (!ownsPage()) return
            val agentKnownOnline = liveAgent?.online == true || agent.online
            if (rules.isNotEmpty() && agentKnownOnline) {
                val staleRules = rules.map { it.copy(syncState = "stale") }
                rules = staleRules
                cache.rules = staleRules
            }
            message = if (rules.isNotEmpty()) {
                if (agentKnownOnline) "Agent 在线，正在重新获取映射运行状态" else "映射状态暂未同步，已保留全部设置"
            } else uiMessageZh(error.message).ifBlank { "加载失败" }
        } finally {
            refreshInFlight = false
            loading = false
        }
    }

    LaunchedEffect(cache) { refresh(silent = rules.isNotEmpty() || cache.agent != null) }
    LaunchedEffect(cache, liveAgent?.lastSeenAt) {
        if (!ownsPage()) return@LaunchedEffect
        liveAgent?.let {
            agent = it
            cache.agent = it
            loading = false
            if (it.online) refresh(true)
        }
    }
    LaunchedEffect(cache, agent.online) {
        while (true) {
            kotlinx.coroutines.delay(if (agent.online) 15_000L else 30_000L)
            refresh(true)
        }
    }

    val favoriteShortcuts = prefs.favoriteShortcuts()
    val favoriteHints = remember(favoriteShortcuts) { favoriteServiceHints(favoriteShortcuts) }
    val visible = rules.filter {
        when (filter) {
            "运行中" -> it.isRunning
            "已停止" -> it.effectiveActualState == "stopped" && it.syncState != "syncing"
            "已到期" -> it.effectiveActualState == "expired"
            else -> true
        }
    }
    val selected = selectedId?.let { id -> rules.firstOrNull { it.id == id } }

    if (selected != null) {
        BackHandler { selectedId = null }
        val linkedFavorite = favoriteShortcuts.firstOrNull { it.id == "mapping-${selected.id}" }
            ?: favoriteShortcuts.firstOrNull { it.mappingId == selected.id }
        PortMapDetailPage(
            rule = selected,
            api = api,
            remoteEndpoint = linkedFavorite?.let { resolveFavoriteRemoteEndpoint(it, ddnsSnapshot, rules, nativeDdnsResource.value.orEmpty()) }.orEmpty(),
            isFavorited = linkedFavorite != null,
            onDismiss = { selectedId = null },
            onEdit = { editDraft = PortMapDraft.from(selected); selectedId = null },
            onOpenFavorites = onOpenFavorites,
            onAddFavorite = {
                upsertMappingFavorite(
                    prefs,
                    selected,
                    devices,
                    ddnsSnapshot,
                    nativeDdnsResource.value.orEmpty(),
                )
                toast(context, "已加入收藏")
            },
            onToggle = {
                val action = if (selected.shouldStop) "stop" else "start"
                markSyncing(selected, action)
                scope.launch {
                    if (!ownsPage()) return@launch
                    runCatching { api.action(selected.id, action) }
                        .onFailure { if (ownsPage()) message = uiMessageZh(it.message).ifBlank { "操作失败" } }
                    refresh(true)
                }
            },
            onDelete = {
                scope.launch {
                    if (!ownsPage()) return@launch
                    runCatching { api.delete(selected.id) }
                        .onSuccess {
                            if (!ownsPage()) return@onSuccess
                            val removedFavorites = 0 // Removing a source does not remove user-owned cards.
                            commitRulesLocally(rules.filterNot { it.id == selected.id })
                            selectedId = null
                            if (removedFavorites > 0) message = "已同时删除 $removedFavorites 个关联收藏"
                        }
                        .onFailure { if (ownsPage()) message = uiMessageZh(it.message).ifBlank { "删除失败" } }
                    refresh(true)
                }
            }
        )
        return
    }

    val runningCount = rules.count { it.isRunning }
    val stoppedCount = rules.count { it.effectiveActualState == "stopped" && it.syncState != "syncing" }
    val expiredCount = rules.count { it.effectiveActualState == "expired" }
    val filterCounts = mapOf("全部" to rules.size, "运行中" to runningCount, "已停止" to stoppedCount, "已到期" to expiredCount)

    Box(Modifier.fillMaxSize().labV2PageBackground()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                MappingOverviewSurface(height = 72.dp) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MappingStat(rules.size.toString(), "条映射", icon = Icons.Rounded.SwapHoriz, numberSize = 12, labelSize = 12)
                            MappingStat(runningCount.toString(), "个运行中", icon = Icons.Rounded.CheckCircle, iconTint = PortGreen, numberSize = 12, labelSize = 12)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.width(1.dp).height(22.dp).background(LabCoreSurface.Border))
                            MappingStatusPill(if (agent.online) "Agent 在线" else "Agent 离线", if (agent.online) PortGreen else PortRed, textSize = 12)
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        filterCounts.forEach { (item, count) ->
                            val selected = filter == item
                            Surface(
                                onClick = { filter = item },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) PortBlue else Color.White,
                                border = BorderStroke(1.dp, if (selected) PortBlue else LabCoreSurface.Border),
                                modifier = Modifier.width(if (item == "全部") 64.dp else 72.dp).height(32.dp),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        "$item $count",
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) Color.White else LabV2.InkMuted,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Clip,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        onClick = { scope.launch { refresh() } },
                        shape = CircleShape,
                        color = Color.White,
                        border = BorderStroke(1.dp, LabCoreSurface.Border),
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) { LabRefreshIcon(loading, Modifier.size(16.dp), PortBlue) }
                    }
                }
            }
            if (message.isNotBlank()) {
                item {
                    val informational = message.startsWith("Agent 在线") || message.contains("已保留") || message.contains("关联收藏")
                    val messageColor = if (informational) Color(0xFFF59E0B) else PortRed
                    Surface(shape = RoundedCornerShape(16.dp), color = messageColor.copy(alpha = .07f), border = BorderStroke(1.dp, messageColor.copy(alpha = .14f))) {
                        Text(message, Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = messageColor, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (loading && rules.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.4.dp, color = PortBlue)
                    }
                }
            } else if (visible.isEmpty()) {
                item {
                    LabV2Card(compact = true) {
                        Text("暂无IPv6映射", color = LabV2.InkMuted, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                items(visible, key = { it.id }) { rule ->
                    val linkedFavorite = favoriteShortcuts.firstOrNull { it.mappingId == rule.id }
                    val detectedIpv6 = ddnsSnapshot?.address?.detectedIpv6.orEmpty()
                        .ifBlank { nativeDdnsResource.value.orEmpty().firstOrNull { it.enabled && it.useIpv6 }?.ip.orEmpty() }
                    val quickEndpoint = linkedFavorite?.let {
                        resolveFavoriteRemoteEndpoint(it, ddnsSnapshot, rules, nativeDdnsResource.value.orEmpty())
                    }.orEmpty().ifBlank {
                        normalizeIpv6(detectedIpv6)?.let { formatServiceHostPort(it, rule.listenPort) }.orEmpty()
                    }
                    PortMapRuleCard(
                        rule = rule,
                        devices = devices,
                        favoriteHints = favoriteHints,
                        quickEndpoint = quickEndpoint,
                        onOpenSsh = onOpenSsh,
                        onOpenWireGuard = onOpenWireGuard,
                        onOpen = { selectedId = rule.id },
                        onEdit = { editDraft = PortMapDraft.from(rule) },
                        onToggle = {
                            val action = if (rule.shouldStop) "stop" else "start"
                            markSyncing(rule, action)
                            scope.launch {
                                if (!ownsPage()) return@launch
                                runCatching { api.action(rule.id, action) }
                                    .onFailure { if (ownsPage()) message = uiMessageZh(it.message).ifBlank { "操作失败" } }
                                refresh(true)
                            }
                        },
                        onDelete = { deleteTarget = rule },
                    )
                }
            }
        }
        Surface(
            onClick = { editDraft = PortMapDraft.new(nextPort(rules, agent).toString()) },
            shape = CircleShape,
            color = PortBlue,
            shadowElevation = 6.dp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 20.dp).size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, "新建IPv6映射", tint = Color.White, modifier = Modifier.size(30.dp)) }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDialog("删除映射？", "删除“${target.name}”后，外部访问会立即中断。", "删除", {
            scope.launch {
                if (!ownsPage()) return@launch
                runCatching { api.delete(target.id) }
                    .onSuccess {
                        if (!ownsPage()) return@onSuccess
                        commitRulesLocally(rules.filterNot { it.id == target.id })
                        deleteTarget = null
                        message = ""
                    }
                    .onFailure { if (ownsPage()) message = uiMessageZh(it.message).ifBlank { "删除失败" } }
                refresh(true)
            }
        }) { deleteTarget = null }
    }

    if (editDraft != null) {
        PortMapEditorSheet(
            initial = editDraft!!,
            devices = devices,
            portRange = agent.portMin..agent.portMax,
            refreshDevices = { loadCanonicalPortMappingDevices(deviceApi, cache, forceRefresh = true) },
            onDismiss = { editDraft = null },
            onSave = { draft ->
                val saveDraft = portMapDraftForSave(draft)
                scope.launch {
                    if (!ownsPage()) return@launch
                    runCatching {
                        if (saveDraft.id.isBlank()) api.create(saveDraft) else api.update(saveDraft.id, saveDraft)
                    }.onSuccess { saved ->
                        if (!ownsPage()) return@onSuccess
                        val next = if (rules.any { it.id == saved.id }) {
                            rules.map { if (it.id == saved.id) saved else it }
                        } else rules + saved
                        commitRulesLocally(next)
                        syncExistingMappingFavorite(
                            prefs,
                            saved,
                            devices,
                            ddnsSnapshot,
                            nativeDdnsResource.value.orEmpty(),
                        )
                        editDraft = null
                        refresh(true)
                    }.onFailure { if (ownsPage()) message = uiMessageZh(it.message).ifBlank { "保存失败" } }
                }
            }
        )
    }

}

internal fun nextPort(rules: List<PortMapRule>, agent: PortMapAgentInfo): Int {
    val used = rules.map { it.listenPort }.toSet()
    val preferredStart = 20_000.coerceIn(agent.portMin, agent.portMax)
    return (preferredStart..agent.portMax).firstOrNull { it !in used }
        ?: (agent.portMin until preferredStart).firstOrNull { it !in used }
        ?: agent.portMin
}

private fun portMapCardStatus(rule: PortMapRule): PortMapStatusUi = when {
    rule.syncState == "agent_offline" -> PortMapStatusUi("Agent 离线", PortRed)
    rule.syncState == "syncing" -> PortMapStatusUi("同步中", PortBlue)
    rule.syncState == "error" -> PortMapStatusUi("同步失败", PortRed)
    rule.syncState == "stale" -> PortMapStatusUi("待同步", Color(0xFFF59E0B))
    rule.effectiveActualState == "starting" -> PortMapStatusUi("启动中", PortBlue)
    rule.effectiveActualState == "running" -> PortMapStatusUi("运行中", PortGreen)
    rule.effectiveActualState == "waiting_target" -> PortMapStatusUi("等待目标", Color(0xFFF59E0B))
    rule.effectiveActualState == "waiting_agent" -> PortMapStatusUi("等待 Agent", Color(0xFFF59E0B))
    rule.effectiveActualState == "draining" -> PortMapStatusUi("停止中", Color(0xFFF59E0B))
    rule.effectiveActualState == "expired" -> PortMapStatusUi("已到期", PortSlate)
    rule.effectiveActualState == "error" -> PortMapStatusUi("执行失败", PortRed)
    else -> PortMapStatusUi("已停止", PortSlate)
}

internal fun portMapMetricValue(rule: PortMapRule, metric: PortMapRuntimeMetric, raw: String): String =
    if (metric in rule.runtime.availableMetrics) raw else "—"

@Composable
private fun PortMapRuntimeStat(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, null, Modifier.size(12.dp), tint = color)
        Text("$label $value", fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
    }
}

@Composable
private fun PortMapRuntimeStats(rule: PortMapRule) {
    fun value(metric: PortMapRuntimeMetric, raw: String): String = portMapMetricValue(rule, metric, raw)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        PortMapRuntimeStat("连接", value(PortMapRuntimeMetric.CONNECTIONS, rule.runtime.activeConnections.toString()), Icons.Rounded.Link, LabV2.InkMuted)
        PortMapRuntimeStat("累计上传", value(PortMapRuntimeMetric.UPLOAD_BYTES, formatPortBytes(rule.runtime.totalUploadBytes)), Icons.Rounded.ArrowUpward, PortCyan)
        PortMapRuntimeStat("累计下载", value(PortMapRuntimeMetric.DOWNLOAD_BYTES, formatPortBytes(rule.runtime.totalDownloadBytes)), Icons.Rounded.ArrowDownward, PortGreen)
    }
}

private fun portMapTimeSummary(rule: PortMapRule): String =
    if (rule.isRunning) "${portMapRunningText(rule)} · 剩余 ${portMapRemainingText(rule)}" else ""

@Composable
private fun PortMapEndpointLine(label: String, endpoint: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            "$label：",
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = LabV2.InkMuted,
            maxLines = 1,
        )
        Text(
            endpoint.ifBlank { "--" },
            modifier = Modifier.weight(1f),
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = LabV2.Ink,
            softWrap = true,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
internal fun PortMapRuleCard(
    rule: PortMapRule,
    devices: List<DeviceItem>,
    favoriteHints: List<FavoriteServiceHint>,
    quickEndpoint: String,
    onOpenSsh: (String, Int) -> Unit,
    onOpenWireGuard: () -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val status = portMapCardStatus(rule)
    val targetIpv6 = listOf(rule.targetIpv6, rule.targetIpv6Snapshot).mapNotNull(::normalizeIpv6).toSet()
    val device = devices.firstOrNull { candidate ->
        rule.targetMac.isNotBlank() && cleanMac(candidate.mac).equals(cleanMac(rule.targetMac), ignoreCase = true)
    } ?: devices.firstOrNull { candidate ->
        when {
            rule.mode == "6to4" -> rule.targetIpv4.isNotBlank() && candidate.ip == rule.targetIpv4
            rule.mode == "6to6" && rule.targetMode == "ipv6_suffix" ->
                candidate.pickIpv6().best?.let(::ipv6Suffix64) == rule.targetIpv6Suffix.let(::ipv6Suffix64)
            rule.mode == "6to6" -> mergeIpv6Candidates(
                candidate.ipv6Candidates,
                candidate.ipv6.map { Ipv6AddressCandidate(it) },
            ).any { it.address in targetIpv6 }
            else -> false
        }
    }
    val profile = remember(device) { device?.let(::inferDeviceProfile) }
    val favoriteClientIp = when {
        rule.targetType == "router_self" && rule.mode == "6to4" -> "127.0.0.1"
        rule.targetType == "router_self" -> "::1"
        rule.mode == "6to4" -> rule.targetIpv4
        else -> listOf(rule.targetIpv6Snapshot, rule.targetIpv6)
            .firstNotNullOfOrNull { normalizeIpv6(it) }
            ?: device?.pickIpv6()?.best
            ?: device?.ip.orEmpty()
    }
    val recognition = remember(rule, devices, favoriteHints, favoriteClientIp) {
        recognizeMappingService(
            name = rule.name,
            explicitType = rule.serviceType,
            protocol = rule.transportProtocol,
            internalPort = rule.targetPort.toString(),
            clientIp = favoriteClientIp,
            devices = devices,
            favoriteHints = favoriteHints,
        )
    }
    val protocol = rule.transportProtocol.uppercase(Locale.ROOT).ifBlank { "TCP" }
    val showServiceTag = recognition.serviceType.isNotBlank() &&
        !recognition.serviceType.equals(protocol, true) &&
        !recognition.serviceType.equals("Custom", true)
    val deviceName = when {
        rule.targetType == "router_self" -> "路由器本机"
        device != null -> device.remark.ifBlank { device.name }.ifBlank { device.hostName }.ifBlank { rule.name }
        rule.name.isNotBlank() -> rule.name
        else -> "IPv6映射"
    }
    val targetRoute = rule.runtime.resolvedTarget.ifBlank {
        val host = when {
            rule.targetType == "router_self" && rule.mode == "6to4" -> "127.0.0.1"
            rule.targetType == "router_self" -> "::1"
            rule.mode == "6to4" -> rule.targetIpv4
            rule.targetMode == "ipv6_suffix" -> rule.targetIpv6Snapshot.ifBlank { rule.targetIpv6Suffix }
            else -> rule.targetIpv6
        }
        formatServiceHostPort(host, rule.targetPort)
    }
    val quickServiceType = recognition.serviceType.ifBlank { protocol }
    var menu by remember(rule.id) { mutableStateOf(false) }
    val timeText = portMapTimeSummary(rule)
    val error = portMapErrorText(rule.runtime.lastError)

    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = LabCoreSurface.CardShape,
        color = Color.White,
        border = BorderStroke(1.dp, LabCoreSurface.Border.copy(alpha = .85f)),
        shadowElevation = 2.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.width(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).then(
                        if (serviceSupportsQuickAccess(quickServiceType)) Modifier.clickable {
                            val target = serviceQuickAccessTarget(quickServiceType, quickEndpoint)
                            if (target == null) toast(context, "暂无访问地址")
                            else launchServiceQuickAccess(context, target, onOpenSsh, onOpenWireGuard)
                        } else Modifier
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    LabMiniDeviceIcon(profile?.iconKey ?: "unknown", profile?.accent ?: PortBlue, sizeDp = 36)
                }
                Text(rule.modeText, fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted, maxLines = 1)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        deviceName,
                        modifier = Modifier.weight(1f),
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = LabV2.Ink,
                        softWrap = true,
                        overflow = TextOverflow.Clip,
                    )
                    MappingTag(protocol)
                    if (showServiceTag) MappingTag(recognition.serviceType, accent = true)
                    MappingStatusPill(status.text, status.color)
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.MoreVert, "IPv6映射操作", Modifier.size(18.dp), tint = LabV2.InkMuted)
                        }
                        LabDropdownMenu(
                            expanded = menu,
                            onDismissRequest = { menu = false },
                            shape = LabPopupShapes.Menu,
                            containerColor = Color.White,
                            shadowElevation = 8.dp,
                            actionMenu = true,
                        ) {
                            LabDropdownMenuItem(text = { Text("详情") }, onClick = { menu = false; onOpen() })
                            LabDropdownMenuItem(text = { Text("编辑") }, onClick = { menu = false; onEdit() })
                            LabDropdownMenuItem(text = { Text(if (rule.shouldStop) "停止" else "启动") }, onClick = { menu = false; onToggle() })
                            LabDropdownMenuItem(text = { Text("删除", color = PortRed) }, onClick = { menu = false; onDelete() })
                        }
                    }
                }
                if (quickEndpoint.isNotBlank()) {
                    PortMapEndpointLine("外部", quickEndpoint)
                } else {
                    Text("外部：WAN:${rule.listenPort}", fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, color = LabV2.Ink, maxLines = 1)
                }
                PortMapEndpointLine("目标", targetRoute)
                if (timeText.isNotBlank()) {
                    Text(timeText, fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted, maxLines = 2, overflow = TextOverflow.Clip)
                }
                if (error.isNotBlank() && rule.syncState != "stale" && (rule.effectiveActualState in setOf("error", "expired") || rule.syncState == "error")) {
                    Text(error, fontSize = 10.sp, lineHeight = 13.sp, color = PortRed, softWrap = true, overflow = TextOverflow.Clip)
                }
                if (rule.enabled && rule.firewallState.isNotBlank() && rule.firewallState != "ready") {
                    Text(rule.firewallMessage.ifBlank { "IPv6 入站规则未就绪" }, fontSize = 10.sp, lineHeight = 13.sp, color = PortRed, softWrap = true, overflow = TextOverflow.Clip)
                }
                PortMapRuntimeStats(rule)
            }
        }
    }
}

@Composable
private fun PortMapCompactMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.height(42.dp), shape = LabCoreSurface.InnerShape, color = LabCoreSurface.Inner, border = androidx.compose.foundation.BorderStroke(1.dp, LabCoreSurface.Border)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 9.dp, vertical = 5.dp), verticalArrangement = Arrangement.Center) {
            Text(label, fontSize = LabTypography.Caption.fontSize, lineHeight = LabTypography.Caption.lineHeight, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted, maxLines = 1)
            Text(value, fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
        }
    }
}

private data class PortMapStatusUi(val text: String, val color: Color)
private fun portMapStatus(rule: PortMapRule): PortMapStatusUi = when {
    rule.syncState == "agent_offline" -> PortMapStatusUi("路由器 Agent 离线", PortRed)
    rule.syncState == "syncing" -> PortMapStatusUi("正在同步", PortBlue)
    rule.syncState == "error" -> PortMapStatusUi("同步失败", PortRed)
    rule.syncState == "stale" -> PortMapStatusUi("状态待同步", Color(0xFFF59E0B))
    rule.effectiveActualState == "starting" -> PortMapStatusUi("启动中", PortBlue)
    rule.effectiveActualState == "running" -> PortMapStatusUi("运行中", PortGreen)
    rule.effectiveActualState == "waiting_target" -> PortMapStatusUi("等待目标 IPv6", Color(0xFFF59E0B))
    rule.effectiveActualState == "waiting_agent" -> PortMapStatusUi("等待 Agent", Color(0xFFF59E0B))
    rule.effectiveActualState == "draining" -> PortMapStatusUi("正在停止现有连接", Color(0xFFF59E0B))
    rule.effectiveActualState == "expired" -> PortMapStatusUi("已到期", PortSlate)
    rule.effectiveActualState == "error" -> PortMapStatusUi("执行失败", PortRed)
    else -> PortMapStatusUi("已停止", PortSlate)
}

@Composable
private fun PortMapMiniMetric(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = PortBlue.copy(alpha = .70f), modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, fontSize = LabTypography.Caption.fontSize, color = LabV2.InkMuted, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

internal fun portMappingIpv6Candidates(device: DeviceItem): List<String> {
    val eligible = mergeIpv6Candidates(
        device.ipv6Candidates,
        device.ipv6.map { Ipv6AddressCandidate(it) },
    ).filter { candidate ->
        val state = candidate.state.lowercase(Locale.ROOT)
        !isInvalidIpv6(candidate.address) &&
            !isSuspectedTemporaryIpv6(candidate.address, candidate.source) &&
            !candidate.historical &&
            !state.contains("temporary") && !state.contains("deprecated") &&
            !state.contains("tentative")
    }.map { it.address }
    val recommended = device.pickIpv6().best?.takeIf { it in eligible }
    return (listOfNotNull(recommended) + eligible.filterNot { it == recommended })
        .take(IPV6_CANDIDATE_RETENTION_LIMIT)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PortMapEditorSheet(
    initial: PortMapDraft,
    devices: List<DeviceItem>,
    portRange: IntRange,
    refreshDevices: (suspend () -> List<DeviceItem>)? = null,
    onDismiss: () -> Unit,
    onSave: (PortMapDraft) -> Unit
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    var error by remember { mutableStateOf("") }
    var showDevicePicker by remember { mutableStateOf(false) }
    var selectedTemplateLabel by remember(initial.id, initial.serviceType) {
        mutableStateOf(PORT_MAP_SERVICE_TEMPLATES.firstOrNull {
            it.serviceType == initial.serviceType || (initial.serviceType == "TCP" && it.serviceType == "Custom")
        }?.label)
    }
    var advancedExpanded by remember(initial.id) { mutableStateOf(false) }
    val isNew = draft.id.isBlank()
    var selectedDeviceSnapshot by remember(initial.id) { mutableStateOf<DeviceItem?>(null) }
    val selectedDevice = remember(
        draft.targetType, draft.targetMode, draft.targetMac, draft.targetIpv4,
        draft.targetIpv6, draft.targetIpv6Snapshot, draft.targetIpv6Suffix, draft.mode,
        devices, selectedDeviceSnapshot,
    ) {
        if (draft.targetType != "device") null else {
            fun matches(device: DeviceItem): Boolean = when {
                draft.targetMac.isNotBlank() -> cleanMac(device.mac).equals(cleanMac(draft.targetMac), ignoreCase = true)
                draft.mode == "6to6" -> {
                    val candidates = mergeIpv6Candidates(
                        device.ipv6Candidates,
                        device.ipv6.map { Ipv6AddressCandidate(it) },
                    ).map { it.address }
                    val targetFull = listOf(draft.targetIpv6, draft.targetIpv6Snapshot)
                        .mapNotNull(::normalizeIpv6)
                    val targetSuffix = draft.targetIpv6Suffix.takeIf { draft.targetMode == "ipv6_suffix" }
                        ?.let(::ipv6Suffix64)
                    (targetFull.any { it in candidates } ||
                        (targetSuffix != null && candidates.any { ipv6Suffix64(it) == targetSuffix }))
                }
                else -> device.ip.isNotBlank() && device.ip == draft.targetIpv4
            }
            selectedDeviceSnapshot?.takeIf(::matches) ?: devices.firstOrNull(::matches)
        }
    }
    fun fieldError(field: String): String = error.takeIf { it.isNotBlank() && portMapValidationField(it) == field }.orEmpty()
    fun submit() {
        error = validateDraft(draft, portRange)
        if (error.isBlank()) onSave(portMapDraftForSave(draft))
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LabGradientDialogSurface(modifier = Modifier.fillMaxWidth(.94f).imePadding().heightIn(max = 720.dp), color = PortSheetBg) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (isNew) "新建映射" else "编辑映射", fontSize = LabTypography.DialogTitle.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.Ink)
                    }
                    TextButton(onClick = ::submit) { Text(if (isNew) "保存并启动" else "保存修改", style = LabTypography.CompactButton) }
                }

                LabCoreCard(compact = true) {
                    Text("服务", fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                    PortMapV2Field("服务名称", draft.name, "例如：NAS HTTPS") { draft = draft.copy(name = it) }
                    fieldError("service").takeIf { it.isNotBlank() }?.let {
                        Text(it, color = PortRed, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        PORT_MAP_SERVICE_TEMPLATES.forEach { template ->
                            val selected = selectedTemplateLabel == template.label || (selectedTemplateLabel == null && draft.serviceType == template.serviceType)
                            Surface(
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                                    selectedTemplateLabel = template.label
                                    draft = applyPortMapServiceTemplate(draft, template)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) LabV2.Primary.copy(alpha = .10f) else LabV2.Field,
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) LabV2.Primary.copy(alpha = .45f) else LabV2.BorderStrong.copy(alpha = .75f))
                            ) {
                                Text(template.label, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = if (selected) LabV2.Primary else LabV2.Ink, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    val selectedTemplate = PORT_MAP_SERVICE_TEMPLATES.firstOrNull { it.label == selectedTemplateLabel }
                    val supportedProtocols = selectedTemplate?.protocols ?: setOf("TCP", "UDP")
                    if (supportedProtocols.size > 1) {
                        Text("传输协议", fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                        LabV2SegmentedControl(
                            options = listOf("TCP", "UDP"),
                            selected = draft.transportProtocol.takeIf { it in supportedProtocols } ?: selectedTemplate?.defaultProtocol.orEmpty().ifBlank { "TCP" },
                            onSelect = { protocol -> draft = draft.copy(transportProtocol = protocol) },
                            textStyle = LabTypography.CompactButton
                        )
                    }
                }

                LabCoreCard(compact = true) {
                    Text("目标设备", fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                    val targetTypeLabel = when (draft.targetType) {
                        "router_self" -> "路由器本机"
                        "device" -> "内网设备"
                        else -> "手动目标"
                    }
                    LabV2SegmentedControl(
                        options = listOf("路由器本机", "内网设备", "手动目标"),
                        selected = targetTypeLabel,
                        onSelect = { selected ->
                            selectedDeviceSnapshot = null
                            draft = switchPortMapTargetType(
                                draft,
                                when (selected) {
                                    "路由器本机" -> "router_self"
                                    "内网设备" -> "device"
                                    else -> "manual"
                                },
                            )
                        },
                        textStyle = LabTypography.CompactButton,
                    )
                    when (draft.targetType) {
                        "router_self" -> {
                            PortMapV2ReadOnly("目标地址", if (draft.mode == "6to6") "::1" else "127.0.0.1", accent = PortBlue)
                        }
                        "device" -> {
                            PortMapSelectedDevice(
                                device = selectedDevice,
                                mode = draft.mode,
                                targetMode = draft.targetMode,
                                selectedIpv6 = draft.targetIpv6,
                                fallbackMac = draft.targetMac,
                                onClick = { showDevicePicker = true },
                            )
                            if (draft.mode == "6to6") {
                                Text("目标地址方式", fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                                LabV2SegmentedControl(
                                    options = listOf("后缀匹配", "完整 IPv6"),
                                    selected = if (draft.targetMode == "ipv6_suffix") "后缀匹配" else "完整 IPv6",
                                    onSelect = { selected -> draft = switchPortMapTargetMode(draft, if (selected == "后缀匹配") "ipv6_suffix" else "ipv6_full") },
                                    textStyle = LabTypography.CompactButton,
                                )
                            }
                        }
                        else -> {
                            if (draft.mode == "6to4") {
                                PortMapV2Field("目标 IPv4", draft.targetIpv4, "192.168.1.2") { draft = draft.copy(targetIpv4 = it) }
                            } else {
                                Text("目标地址方式", fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                                LabV2SegmentedControl(
                                    options = listOf("后缀匹配", "完整 IPv6"),
                                    selected = if (draft.targetMode == "ipv6_suffix") "后缀匹配" else "完整 IPv6",
                                    onSelect = { selected -> draft = switchPortMapTargetMode(draft, if (selected == "后缀匹配") "ipv6_suffix" else "ipv6_full") },
                                    textStyle = LabTypography.CompactButton,
                                )
                                if (draft.targetMode == "ipv6_suffix") {
                                    PortMapV2Field("目标 MAC", draft.targetMac, "6c:1f:f7:76:71:04") { draft = draft.copy(targetMac = it) }
                                    PortMapV2Field("IPv6 后缀", draft.targetIpv6Suffix, "例如 ::8dc0:a9e5:169d:a7c") { draft = draft.copy(targetIpv6Suffix = it) }
                                } else {
                                    PortMapV2Field("目标 IPv6", draft.targetIpv6, "2409:...::1234") { draft = draft.copy(targetIpv6 = it) }
                                }
                            }
                        }
                    }
                    if (draft.targetType == "device" && draft.mode == "6to6" && selectedDevice != null) {
                        val selectedAddress = draft.targetIpv6.ifBlank { selectedDevice.pickIpv6().best.orEmpty() }
                        if (draft.targetMode == "ipv6_suffix") {
                            PortMapV2Field("IPv6 后缀", draft.targetIpv6Suffix.ifBlank { ipv6Suffix64(selectedAddress) }, "例如 ::8dc0:a9e5:169d:a7c") {
                                draft = draft.copy(targetIpv6Suffix = it)
                            }
                        } else if (selectedAddress.isBlank()) {
                            PortMapV2Field("目标 IPv6", draft.targetIpv6, "2409:...::1234") {
                                draft = draft.copy(targetIpv6 = it, targetIpv6Snapshot = it)
                            }
                        } else {
                            PortMapV2ReadOnly("目标 IPv6", selectedAddress, accent = PortBlue)
                        }
                    }
                    fieldError("target").takeIf { it.isNotBlank() }?.let {
                        Text(it, color = PortRed, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold)
                    }
                }

                LabCoreCard(compact = true) {
                    Text("映射方式", fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                    LabV2SegmentedControl(
                        options = listOf("IPv6 → IPv4", "IPv6 → IPv6"),
                        selected = if (draft.mode == "6to4") "IPv6 → IPv4" else "IPv6 → IPv6",
                        onSelect = { selected -> draft = switchPortMapMode(draft, if (selected.endsWith("IPv4")) "6to4" else "6to6") },
                        textStyle = LabTypography.CompactButton
                    )
                }

                LabCoreCard(compact = true) {
                    Text("外部访问", fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PortMapV2Field("外部端口", draft.listenPort, "${portRange.first}-${portRange.last}", Modifier.weight(1f), KeyboardType.Number) {
                            draft = draft.copy(listenPort = it.filter(Char::isDigit))
                        }
                        PortMapV2Field("目标端口", draft.targetPort, "1-65535", Modifier.weight(1f), KeyboardType.Number) {
                            draft = draft.copy(targetPort = it.filter(Char::isDigit))
                        }
                    }
                    fieldError("externalPort").takeIf { it.isNotBlank() }?.let {
                        Text(it, color = PortRed, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold)
                    }
                    fieldError("target").takeIf { it.isNotBlank() }?.let {
                        Text(it, color = PortRed, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold)
                    }
                }

                val advancedSummary = "${draft.duration} · 最多 ${draft.maxConnections.ifBlank { "—" }} 连接 · 空闲 ${draft.idleTimeoutSec.ifBlank { "—" }} 秒"
                Surface(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { advancedExpanded = !advancedExpanded },
                    shape = LabCoreSurface.InnerShape,
                    color = LabCoreSurface.Inner,
                    border = androidx.compose.foundation.BorderStroke(1.dp, LabCoreSurface.Border)
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("高级设置", fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                            Text(advancedSummary, fontSize = LabTypography.Supporting.fontSize, color = LabV2.InkMuted, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = LabV2.Primary)
                    }
                }
                AnimatedVisibility(advancedExpanded) {
                    LabCoreCard(compact = true) {
                        val durationOptions = buildList {
                            if (draft.originalExpiresAt != null) add("保持原有效期")
                            addAll(listOf("1小时", "6小时", "24小时", "永久"))
                        }
                        PortMapV2Select("有效期", draft.duration, durationOptions) { draft = draft.copy(duration = it) }
                        PortMapV2Field("最大连接", draft.maxConnections, "32", keyboardType = KeyboardType.Number) {
                            draft = draft.copy(maxConnections = it.filter(Char::isDigit))
                        }
                        PortMapV2Field("空闲超时", draft.idleTimeoutSec, "300", keyboardType = KeyboardType.Number, suffix = "秒") {
                            draft = draft.copy(idleTimeoutSec = it.filter(Char::isDigit))
                        }
                        fieldError("advanced").takeIf { it.isNotBlank() }?.let {
                            Text(it, color = PortRed, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (fieldError("general").isNotBlank()) {
                    Surface(shape = RoundedCornerShape(16.dp), color = PortRed.copy(alpha = .08f), border = androidx.compose.foundation.BorderStroke(1.dp, PortRed.copy(alpha = .13f))) {
                        Text(fieldError("general"), Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), color = PortRed, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold)
                    }
                }
                Button(
                    onClick = ::submit,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    shape = LabV2.ButtonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = LabV2.Primary)
                ) { Text(if (isNew) "保存并启动" else "保存修改", style = LabTypography.Button) }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showDevicePicker && draft.targetType == "device") {
        PortMapDevicePickerDialog(
            devices = devices,
            mode = draft.mode,
            targetMode = draft.targetMode,
            selectedMac = draft.targetMac,
            selectedIpv6 = draft.targetIpv6.ifBlank { draft.targetIpv6Snapshot },
            selectedIpv6Suffix = draft.targetIpv6Suffix,
            refreshDevices = refreshDevices,
            onDismiss = { showDevicePicker = false },
            onPick = { device ->
                selectedDeviceSnapshot = device
                val bestIpv6 = portMappingIpv6Candidates(device).firstOrNull().orEmpty()
                val sameDevice = cleanMac(draft.targetMac).equals(cleanMac(device.mac), ignoreCase = true)
                draft = draft.copy(
                    targetType = "device",
                    targetMac = device.mac,
                    targetIpv4 = device.ip.ifBlank { if (sameDevice) draft.targetIpv4 else "" },
                    targetIpv6 = bestIpv6.ifBlank { if (sameDevice) draft.targetIpv6 else "" },
                    targetIpv6Snapshot = bestIpv6.ifBlank { if (sameDevice) draft.targetIpv6Snapshot else "" },
                    targetIpv6Suffix = ipv6Suffix64(bestIpv6).ifBlank { if (sameDevice) draft.targetIpv6Suffix else "" }
                )
                showDevicePicker = false
            }
        )
    }
}

private fun validateDraft(draft: PortMapDraft, range: IntRange): String {
    val listen = draft.listenPort.toIntOrNull()
    val target = draft.targetPort.toIntOrNull()
    if (draft.name.trim().isBlank()) return "请输入规则名称"
    if (listen == null || listen !in range) return "监听端口必须在 ${range.first}-${range.last}"
    if (target == null || target !in 1..65535) return "目标端口无效"
    if (draft.transportProtocol.uppercase(Locale.ROOT) !in setOf("TCP", "UDP")) return "传输协议只能是 TCP 或 UDP"
    if (draft.targetType !in setOf("router_self", "device", "manual")) return "请选择目标类型"
    if (draft.targetType != "router_self" && draft.mode == "6to4" && draft.targetIpv4.isBlank()) return "请输入目标 IPv4"
    if (draft.targetType != "router_self" && draft.mode == "6to6" && draft.targetMode == "ipv6_full" && draft.targetIpv6.isBlank()) return "请输入目标 IPv6"
    if (draft.targetType != "router_self" && draft.mode == "6to6" && draft.targetMode == "ipv6_suffix" && draft.targetIpv6Suffix.isBlank()) return "请输入 IPv6 后缀"
    if ((draft.maxConnections.toIntOrNull() ?: 0) !in 1..256) return "最大连接数应为 1-256"
    if ((draft.idleTimeoutSec.toIntOrNull() ?: 0) !in 30..3600) return "空闲超时应为 30-3600 秒"
    return ""
}

@Composable
private fun PortMapV2Field(
    label: String,
    value: String,
    hint: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    suffix: String = "",
    onChange: (String) -> Unit
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted, maxLines = 1)
        Surface(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = LabV2.FieldShape,
            color = LabV2.Field,
            border = androidx.compose.foundation.BorderStroke(1.dp, LabV2.BorderStrong.copy(alpha = .82f)),
            tonalElevation = 0.dp
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    textStyle = TextStyle(fontSize = LabTypography.SectionTitle.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.Ink),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (value.isBlank()) Text(hint, fontSize = LabTypography.Supporting.fontSize, color = LabV2.InkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            inner()
                        }
                    }
                )
                if (suffix.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(suffix, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PortMapV2ReadOnly(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    copyable: Boolean = false,
    accent: Color = LabV2.Ink
) {
    val ctx = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted, maxLines = 1)
        Surface(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = LabV2.FieldShape,
            color = accent.copy(alpha = .055f),
            border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = .11f)),
            tonalElevation = 0.dp
        ) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 13.dp).horizontalScroll(rememberScrollState()).clickable(enabled = copyable, interactionSource = remember { MutableInteractionSource() }, indication = null) { copy(ctx, value) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(value, fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, color = accent, maxLines = 1, overflow = TextOverflow.Clip)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PortMapV2Select(
    label: String,
    value: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted, maxLines = 1)
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            Surface(
                modifier = Modifier.menuAnchor().fillMaxWidth().height(48.dp),
                shape = LabV2.FieldShape,
                color = LabV2.Field,
                border = androidx.compose.foundation.BorderStroke(1.dp, if (expanded) LabV2.Primary.copy(alpha = .65f) else LabV2.BorderStrong.copy(alpha = .82f)),
                tonalElevation = 0.dp
            ) {
                Row(Modifier.fillMaxSize().padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(value, Modifier.weight(1f), fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(18.dp), tint = LabV2.InkMuted)
                }
            }
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = Color.White,
                shape = LabPopupShapes.Menu,
                tonalElevation = 0.dp,
                shadowElevation = 7.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, LabV2.Border)
            ) {
                options.forEach { option ->
                    LabDropdownMenuItem(
                        text = { Text(option, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = if (option == value) ({ Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = LabV2.Primary) }) else null,
                        onClick = { onPick(option); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun PortMapSelectedDevice(
    device: DeviceItem?,
    mode: String,
    targetMode: String,
    selectedIpv6: String,
    fallbackMac: String,
    onClick: () -> Unit
) {
    val address = when {
        device == null -> ""
        mode == "6to4" -> cleanApiText(device.ip)
        else -> selectedIpv6.ifBlank { device.pickIpv6().best.orEmpty() }
    }
    val profile = device?.let(::inferDeviceProfile)
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = LabV2.Field,
        border = androidx.compose.foundation.BorderStroke(1.dp, LabV2.BorderStrong.copy(alpha = .78f)),
        tonalElevation = 0.dp
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (device != null && profile != null) {
                LabMiniDeviceIcon(profile.iconKey, profile.accent, sizeDp = 36)
            } else {
                LabV2ToolIcon(Icons.Rounded.Devices, LabV2.Primary, size = 36)
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    device?.remark?.ifBlank { device.name }?.ifBlank { "已选设备" } ?: "从在线设备填充",
                    fontSize = LabTypography.Value.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = LabV2.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val detail = when {
                    device != null && address.isNotBlank() -> if (mode == "6to6" && targetMode == "ipv6_suffix") "$address · 后缀 ${ipv6Suffix64(address)}" else address
                    fallbackMac.isNotBlank() -> fallbackMac
                    else -> if (mode == "6to6") "暂无 IPv6" else "暂无 IPv4"
                }
                Text(
                    if (device != null) "${if (device.online) "在线" else "离线"} · $detail" else detail,
                    fontSize = LabTypography.Caption.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = if (device?.online == true) PortGreen else LabV2.InkMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Clip
                )
            }
            LabNavigationIndicator()
        }
    }
}

@Composable
private fun PortMapDevicePickerDialog(
    devices: List<DeviceItem>,
    mode: String,
    targetMode: String,
    selectedMac: String,
    selectedIpv6: String,
    selectedIpv6Suffix: String,
    refreshDevices: (suspend () -> List<DeviceItem>)? = null,
    onDismiss: () -> Unit,
    onPick: (DeviceItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var currentDevices by remember { mutableStateOf(devices) }
    var refreshing by remember { mutableStateOf(false) }
    var expandedMac by remember { mutableStateOf<String?>(null) }
    val refreshScope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        refreshDevices?.let { loader ->
            refreshing = true
            try {
                currentDevices = loader()
            } catch (_: Throwable) {
                // Keep the last canonical snapshot when a refresh fails.
            }
            refreshing = false
        }
    }
    val rows = remember(currentDevices, mode, query) {
        currentDevices.filter { d ->
            if (!isDeviceUsableForPortMappingTarget(d)) return@filter false
            val addresses = if (mode == "6to4") listOf(cleanApiText(d.ip)).filter { it.isNotBlank() } else portMappingIpv6Candidates(d)
            val text = "${d.remark} ${d.name} ${d.hostName} ${d.mac} ${addresses.joinToString(" ")}".lowercase(Locale.getDefault())
            query.isBlank() || text.contains(query.lowercase(Locale.getDefault()))
        }.sortedWith(compareByDescending<DeviceItem> { it.online }.thenBy { it.name.ifBlank { it.hostName }.lowercase(Locale.ROOT) })
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LabGradientDialogSurface(
            modifier = Modifier.fillMaxWidth(.94f).wrapContentHeight().heightIn(min = 260.dp, max = 680.dp),
            shape = LabPopupShapes.Card,
            color = Color(0xFFFAFCFF),
            border = androidx.compose.foundation.BorderStroke(1.dp, LabV2.Border),
            shadowElevation = 12.dp
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("选择目标设备", fontSize = LabTypography.PageTitle.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.Ink)
                    }
                    IconButton(
                        onClick = {
                            refreshDevices?.let { loader ->
                                refreshScope.launch {
                                    refreshing = true
                                    try {
                                        currentDevices = loader()
                                    } catch (_: Throwable) {
                                        // Keep the last canonical snapshot when a refresh fails.
                                    }
                                    refreshing = false
                                }
                            }
                        },
                        enabled = !refreshing && refreshDevices != null,
                    ) { LabRefreshIcon(refreshing, Modifier.size(24.dp), description = "刷新设备") }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null) }
                }
                PortMapV2Field("搜索", query, "设备名称 / IPv6 / MAC") { query = it }
                if (rows.isEmpty()) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 160.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.DevicesOther, null, tint = LabV2.InkMuted, modifier = Modifier.size(30.dp))
                            Text(if (mode == "6to6") "没有可用 IPv6 设备，请刷新后重试" else "没有匹配设备", color = LabV2.InkMuted, fontSize = LabTypography.Value.fontSize)
                            if (refreshDevices != null) {
                                TextButton(
                                    onClick = {
                                        refreshDevices?.let { loader ->
                                            refreshScope.launch {
                                                refreshing = true
                                                try {
                                                    currentDevices = loader()
                                                } catch (_: Throwable) {
                                                    // Keep the last canonical snapshot when a refresh fails.
                                                }
                                                refreshing = false
                                            }
                                        }
                                    },
                                    enabled = !refreshing,
                            ) { Text("刷新设备", style = LabTypography.CompactButton.copy(color = LabV2.Primary)) }
                            }
                        }
                    }
                } else {
                    LazyColumn(Modifier.heightIn(max = 500.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(rows, key = { cleanMac(it.mac).ifBlank { it.name + it.ip } }) { device ->
                            val addresses = if (mode == "6to4") listOf(cleanApiText(device.ip)).filter { it.isNotBlank() } else portMappingIpv6Candidates(device)
                            val recommended = addresses.firstOrNull().orEmpty()
                            val profile = inferDeviceProfile(device)
                            val selected = when {
                                selectedMac.isNotBlank() -> cleanMac(device.mac).equals(cleanMac(selectedMac), ignoreCase = true)
                                mode == "6to6" && targetMode == "ipv6_suffix" && selectedIpv6Suffix.isNotBlank() ->
                                    addresses.any { ipv6Suffix64(it) == ipv6Suffix64(selectedIpv6Suffix) }
                                mode == "6to6" && selectedIpv6.isNotBlank() ->
                                    addresses.any { normalizeIpv6(it) == normalizeIpv6(selectedIpv6) }
                                else -> false
                            }
                            val expanded = expandedMac == cleanMac(device.mac)
                            Surface(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                    onPick(if (mode == "6to6") device.copy(ipv6 = listOf(recommended), ipv6Candidates = listOfNotNull(recommended.takeIf { it.isNotBlank() }?.let { Ipv6AddressCandidate(it, primary = true) })) else device)
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) LabV2.Primary.copy(alpha = .07f) else Color.White,
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) LabV2.Primary.copy(alpha = .22f) else LabV2.Border),
                                tonalElevation = 0.dp
                            ) {
                                Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                                    LabMiniDeviceIcon(profile.iconKey, profile.accent, sizeDp = 38)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(device.remark.ifBlank { device.name }.ifBlank { device.mac }, fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (recommended.isBlank()) "暂无可用 IPv6" else recommended,
                                            style = LabTypography.Value.copy(
                                                color = if (recommended.isBlank()) LabV2.InkMuted else if (mode == "6to6") PortBlue else LabV2.InkMuted
                                            ),
                                            maxLines = 3,
                                            overflow = TextOverflow.Clip,
                                        )
                                        val extra = "${if (device.online) "在线" else "离线"} · " + if (mode == "6to6" && targetMode == "ipv6_suffix" && recommended.isNotBlank()) "后缀 ${ipv6Suffix64(recommended)} · ${device.mac}" else device.mac
                                        Text(extra, fontSize = LabTypography.Caption.fontSize, color = LabV2.InkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (addresses.size > 1) {
                                        IconButton(onClick = { expandedMac = if (expanded) null else cleanMac(device.mac) }, modifier = Modifier.size(30.dp)) {
                                            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, "选择 IPv6", tint = LabV2.Primary)
                                        }
                                    }
                                    if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = LabV2.Primary, modifier = Modifier.size(20.dp))
                                }
                            }
                            if (expanded && addresses.size > 1) {
                                Column(Modifier.padding(start = 48.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    addresses.drop(1).forEach { address ->
                                        TextButton(onClick = { onPick(device.copy(ipv6 = listOf(address), ipv6Candidates = listOf(Ipv6AddressCandidate(address, primary = true)))) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                            Text(address, style = LabTypography.Value.copy(color = PortBlue), maxLines = 3, overflow = TextOverflow.Clip)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PortMapDetailPage(
    rule: PortMapRule,
    api: PortMapApi,
    remoteEndpoint: String,
    isFavorited: Boolean = false,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onOpenFavorites: () -> Unit = {},
    onAddFavorite: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    var history by remember(rule.id) { mutableStateOf<List<PortMapHistoryPoint>>(emptyList()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var testingRemote by remember(rule.id, remoteEndpoint) { mutableStateOf(false) }
    var remoteTest by remember(rule.id, remoteEndpoint) { mutableStateOf<ServiceAccessReport?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(rule.id) {
        while (true) {
            runCatching { api.history(rule.id, 60) }.onSuccess { history = it }
            delay(10_000)
        }
    }
    DetailShell(
        rule.name,
        "${rule.serviceType.ifBlank { defaultPortMapServiceType(rule.targetPort, rule.transportProtocol) }} · ${rule.transportProtocol.ifBlank { "TCP" }} · ${rule.modeText}${if (rule.targetMode == "ipv6_suffix") " · IPv6 后缀匹配" else ""}",
        onDismiss,
        unifiedTypography = true,
        sectionGap = 6.dp,
        action = {
            IconButton(onClick = onOpenFavorites) {
                Icon(if (isFavorited) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "收藏页", tint = PortBlue)
            }
        },
        titleStyleOverride = LabTypography.CardTitle,
        subtitleStyleOverride = LabTypography.Caption
    ) {
            LabCoreCard(compact = true) {
                PortMapDetailLine("状态", portMapStatus(rule).text, portMapStatus(rule).color)
                PortMapDetailLine("期望 / 同步", "${portMapDesiredText(rule)} · ${portMapSyncText(rule)}")
                PortMapDetailLine("监听", "[::]:${rule.listenPort}")
                PortMapDetailLine("配置目标", rule.targetText)
                if (rule.runtime.resolvedTarget.isNotBlank()) PortMapDetailLine("实际目标", rule.runtime.resolvedTarget, PortBlue)
                PortMapDetailLine("运行时间", portMapRunningText(rule))
                PortMapDetailLine("剩余时间", portMapRemainingText(rule))
                PortMapDetailLine("启动有效期", if (rule.leaseSeconds > 0) "每次启动 ${formatPortDuration(rule.leaseSeconds)}" else "永久")
                PortMapDetailLine("最近解析", formatEpoch(rule.runtime.lastResolvedAt))
                if (rule.revision > 0L) PortMapDetailLine("配置版本", "revision ${rule.revision}")
            }

            LabCoreCard(compact = true, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("流量统计", fontSize = LabTypography.Value.fontSize, lineHeight = LabTypography.Value.lineHeight, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PortMapBigMetric("累计上传", portMapMetricValue(rule, PortMapRuntimeMetric.UPLOAD_BYTES, formatPortBytes(rule.runtime.totalUploadBytes)), PortBlue, Modifier.weight(1f))
                        PortMapBigMetric("累计下载", portMapMetricValue(rule, PortMapRuntimeMetric.DOWNLOAD_BYTES, formatPortBytes(rule.runtime.totalDownloadBytes)), PortGreen, Modifier.weight(1f))
                        PortMapBigMetric("当前连接", portMapMetricValue(rule, PortMapRuntimeMetric.CONNECTIONS, rule.runtime.activeConnections.toString()), PortCyan, Modifier.weight(1f))
                        PortMapBigMetric("最大连接", rule.maxConnections.toString(), PortSlate, Modifier.weight(1f))
                    }
                    Text(
                        "上行包 ${portMapMetricValue(rule, PortMapRuntimeMetric.UPLOAD_PACKETS, rule.runtime.totalUploadPackets.toString())} · 下行包 ${portMapMetricValue(rule, PortMapRuntimeMetric.DOWNLOAD_PACKETS, rule.runtime.totalDownloadPackets.toString())}",
                        fontSize = LabTypography.Caption.fontSize,
                        color = LabV2.InkMuted,
                    )
                }
            }

            LabCoreCard(compact = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("近 1 小时吞吐", Modifier.weight(1f), fontSize = LabTypography.SectionTitle.fontSize, fontWeight = FontWeight.SemiBold)
                    Text("60 秒采样", fontSize = LabTypography.Caption.fontSize, color = LabV2.InkFaint)
                }
                PortMapTrafficChart(history, Modifier.fillMaxWidth().height(184.dp))
            }

            if (rule.runtime.lastError.isNotBlank() && (rule.effectiveActualState in setOf("error", "expired") || rule.syncState == "error")) {
                Surface(shape = RoundedCornerShape(18.dp), color = PortRed.copy(alpha = .08f)) {
                    Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("最近错误", color = PortRed, fontWeight = FontWeight.SemiBold, fontSize = LabTypography.Supporting.fontSize)
                        Text(portMapErrorText(rule.runtime.lastError), color = PortRed, fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight)
                    }
                }
            }

            LabCoreCard(compact = true) {
                Text("远程访问诊断", fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold)
                Text(
                    if (remoteEndpoint.isBlank()) "请先在关联收藏中填写可访问的远程入口。" else "由当前手机直接检测远程入口，不经过 Hub。",
                    fontSize = LabTypography.Caption.fontSize,
                    lineHeight = LabTypography.Caption.lineHeight,
                    color = LabV2.InkMuted,
                )
                Button(
                    onClick = {
                        scope.launch {
                            testingRemote = true
                            remoteTest = testServiceRemoteEndpoint(
                                remoteEndpoint,
                                ServiceAddressFamily.Any,
                                rule.serviceType.ifBlank { defaultPortMapServiceType(rule.targetPort, rule.transportProtocol) },
                                rule.transportProtocol.ifBlank { "TCP" },
                            )
                            testingRemote = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    enabled = !testingRemote && remoteEndpoint.isNotBlank(),
                    shape = LabV2.ButtonShape,
                ) {
                    if (testingRemote) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("正在测试", style = LabTypography.Button)
                    } else {
                        Icon(Icons.Rounded.Speed, null, Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("测试远程访问", style = LabTypography.Button)
                    }
                }
                remoteTest?.let { report ->
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PortMapDiagChip("DNS", report.dns, if (report.dns == "正常") PortGreen else PortRed, Modifier.weight(1f))
                                PortMapDiagChip("IPv6", report.ipv6, when (report.ipv6) {
                                    "可用" -> PortGreen
                                    "—" -> PortSlate
                                    else -> PortRed
                                }, Modifier.weight(1f))
                                if (rule.transportProtocol.equals("UDP", ignoreCase = true)) {
                                    PortMapDiagChip("UDP", report.udp, when (report.udp) {
                                        "可用" -> PortGreen
                                        "未验证" -> PortSlate
                                        else -> PortRed
                                    }, Modifier.weight(1f))
                                } else {
                                    PortMapDiagChip("TCP", report.tcp, if (report.tcp == "可达") PortGreen else PortRed, Modifier.weight(1f))
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (report.https != "—") {
                                    PortMapDiagChip("HTTPS", report.https, when (report.https) {
                                        "正常" -> PortGreen
                                        "证书警告" -> Color(0xFFF59E0B)
                                        else -> PortRed
                                    }, Modifier.weight(1f))
                                }
                                PortMapDiagChip("延迟", report.latencyMs?.let { "${it} ms" } ?: "—", PortBlue, Modifier.weight(1f))
                            }
                            if (report.reason.isNotBlank()) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("结果：", fontSize = 11.5.sp, color = LabV2.InkMuted, fontWeight = FontWeight.Medium)
                                    Text(
                                        report.reason,
                                        fontSize = 12.sp,
                                        color = if (report.reason.contains("证书")) Color(0xFFF59E0B) else if (report.reachable) PortGreen else PortRed,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    if (!isFavorited) {
                        onAddFavorite()
                    }
                    onOpenFavorites()
                },
                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                shape = LabV2.ButtonShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PortBlue)
            ) {
                Icon(if (isFavorited) Icons.Rounded.BookmarkAdded else Icons.Rounded.Bookmark, null, Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (isFavorited) "查看收藏" else "加入收藏", style = LabTypography.Button)
            }
            Button(onClick = onToggle, modifier = Modifier.weight(1f).heightIn(min = 40.dp), shape = LabV2.ButtonShape, colors = ButtonDefaults.buttonColors(containerColor = if (rule.shouldStop) PortRed else PortBlue)) {
                Icon(if (rule.shouldStop) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null)
                Spacer(Modifier.width(5.dp))
                Text(if (rule.shouldStop) "停止映射" else "启动映射", style = LabTypography.Button)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f).heightIn(min = 40.dp), shape = LabV2.ButtonShape) {
                Icon(Icons.Rounded.Edit, null, Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("编辑", style = LabTypography.Button)
            }
            OutlinedButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                shape = LabV2.ButtonShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PortRed),
                border = androidx.compose.foundation.BorderStroke(1.dp, PortRed.copy(alpha = .55f)),
            ) {
                Icon(LabActionIcons.Delete, null, Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("删除", style = LabTypography.Button.copy(color = PortRed))
            }
        }
        Spacer(Modifier.height(2.dp))
    }

    if (confirmDelete) {
        LabCompactAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除端口映射？", style = LabTypography.DialogTitle.copy(color = LabV2.Ink)) },
            text = { Text("删除后会通知路由器停止并移除该规则。", style = LabTypography.DialogBody.copy(color = LabV2.InkMuted)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("删除", style = LabTypography.CompactButton.copy(color = PortRed)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消", style = LabTypography.CompactButton.copy(color = LabV2.InkMuted)) } },
            shape = RoundedCornerShape(24.dp),
            containerColor = Color.White,
            tonalElevation = 0.dp
        )
    }
}

@Composable
private fun PortMapDiagChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFFE2E8F0)),
        modifier = modifier
    ) {
        Row(
            Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 11.sp, color = LabV2.InkMuted, fontWeight = FontWeight.Normal)
            Text(value, fontSize = 11.5.sp, color = color, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PortMapDetailLine(label: String, value: String, color: Color = LabV2.Ink, copyable: Boolean = false, compactValue: Boolean = false) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(76.dp), fontSize = 12.sp, lineHeight = 16.sp, color = LabV2.InkMuted, fontWeight = FontWeight.Medium)
        if (copyable && value.isNotBlank()) {
            SelectionContainer(Modifier.weight(1f)) {
                Text(value, Modifier.fillMaxWidth(), fontSize = 12.5.sp, lineHeight = 17.sp, color = color, fontWeight = FontWeight.SemiBold, softWrap = true)
            }
            IconButton(onClick = { copy(context, value) }, modifier = Modifier.size(26.dp)) {
                Icon(Icons.Rounded.ContentCopy, "复制", Modifier.size(14.dp), tint = PortBlue)
            }
        } else {
            SelectionContainer(Modifier.weight(1f)) {
                Text(value.ifBlank { "—" }, Modifier.fillMaxWidth(), fontSize = 12.5.sp, lineHeight = 17.sp, color = color, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Clip)
            }
        }
    }
}

@Composable
private fun PortMapBigMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    PortMapCompactMetric(label = label, value = value, color = color, modifier = modifier)
}

private fun nicePortChartCeiling(rawMax: Float): Float {
    val minCeil = 10 * 1024f // At least 10 KB/s ceiling so small bytes never distort Y ticks
    if (rawMax <= minCeil) return minCeil
    val mag = 10.0.pow(floor(log10(rawMax.toDouble()))).toFloat()
    val norm = rawMax / mag
    val ceilNorm = when {
        norm <= 1f -> 1f
        norm <= 2f -> 2f
        norm <= 5f -> 5f
        else -> 10f
    }
    return max(ceilNorm * mag, minCeil)
}

@Composable
private fun PortMapTrafficChart(points: List<PortMapHistoryPoint>, modifier: Modifier = Modifier) {
    val rates = remember(points) {
        points.zipWithNext().mapNotNull { (a, b) ->
            val dt = (b.time - a.time).coerceAtLeast(1)
            val up = (b.uploadBytes - a.uploadBytes).coerceAtLeast(0) / dt.toFloat()
            val down = (b.downloadBytes - a.downloadBytes).coerceAtLeast(0) / dt.toFloat()
            Triple(b.time, up, down)
        }.takeLast(60)
    }
    if (rates.size < 2) {
        Box(modifier.background(Color(0xFFF7FAFE), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            Text("等待流量采样", color = LabV2.InkFaint, fontSize = LabTypography.Supporting.fontSize)
        }
        return
    }
    val maxValue = nicePortChartCeiling(rates.maxOf { max(it.second, it.third) })
    var selectedIndex by remember(rates) { mutableStateOf<Int?>(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color(0xFFF8FBFF), RoundedCornerShape(14.dp))
                .pointerInput(rates) {
                    val left = 10.dp.toPx()
                    val right = 10.dp.toPx()
                    val plotWidth = (size.width - left - right).coerceAtLeast(1f)
                    detectTapGestures { point ->
                        selectedIndex = (((point.x - left) / plotWidth).coerceIn(0f, 1f) * rates.lastIndex).roundToInt()
                    }
                }
                .pointerInput(rates) {
                    val left = 10.dp.toPx()
                    val right = 10.dp.toPx()
                    val plotWidth = (size.width - left - right).coerceAtLeast(1f)
                    detectDragGestures(
                        onDragStart = { offset ->
                            selectedIndex = (((offset.x - left) / plotWidth).coerceIn(0f, 1f) * rates.lastIndex).roundToInt()
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            selectedIndex = (((change.position.x - left) / plotWidth).coerceIn(0f, 1f) * rates.lastIndex).roundToInt()
                        }
                    )
                }
        ) {
            val left = 10.dp.toPx()
            val right = 10.dp.toPx()
            val top = 16.dp.toPx()
            val bottom = 22.dp.toPx()
            val plotWidth = size.width - left - right
            val plotHeight = size.height - top - bottom
            val gridColor = Color(0xFFE2E8F0).copy(alpha = .75f)
            val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.rgb(148, 163, 184)
                textSize = LabTypography.Caption.fontSize.toPx()
            }
            val peakPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.rgb(148, 163, 184)
                textSize = (LabTypography.Caption.fontSize.toPx() * 0.95f)
                textAlign = android.graphics.Paint.Align.RIGHT
            }

            // Top peak watermark text
            val peakText = "峰值 ${formatPortRate(maxValue)}"
            drawContext.canvas.nativeCanvas.drawText(peakText, size.width - right - 2.dp.toPx(), top - 4.dp.toPx(), peakPaint)

            // Horizontal dashed grid reference lines
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            drawLine(gridColor, Offset(left, top), Offset(left + plotWidth, top), 0.7.dp.toPx(), pathEffect = dashEffect)
            val midY = top + plotHeight / 2f
            drawLine(gridColor, Offset(left, midY), Offset(left + plotWidth, midY), 0.7.dp.toPx(), pathEffect = dashEffect)

            // Solid baseline
            drawLine(Color(0xFFE2E8F0), Offset(left, top + plotHeight), Offset(left + plotWidth, top + plotHeight), 0.8.dp.toPx())

            // X-axis time labels
            val xLabels = listOf("60分", "40分", "20分", "现在")
            xLabels.forEachIndexed { index, label ->
                val x = left + plotWidth * index / 3f
                val textWidth = labelPaint.measureText(label)
                val drawX = when (index) { 0 -> x; 3 -> x - textWidth; else -> x - textWidth / 2f }
                drawContext.canvas.nativeCanvas.drawText(label, drawX, size.height - 4.dp.toPx(), labelPaint)
            }

            fun seriesPoints(selector: (Triple<Long, Float, Float>) -> Float): List<Offset> = rates.mapIndexed { index, row ->
                val x = left + plotWidth * index / rates.lastIndex.toFloat()
                val y = top + plotHeight - (selector(row) / maxValue) * plotHeight
                Offset(x, y)
            }
            fun linePath(values: List<Offset>) = Path().apply {
                if (values.isEmpty()) return@apply
                moveTo(values.first().x, values.first().y)
                values.drop(1).forEach { lineTo(it.x, it.y) }
            }
            fun areaPath(values: List<Offset>, baselineY: Float) = Path().apply {
                if (values.isEmpty()) return@apply
                moveTo(values.first().x, baselineY)
                values.forEach { lineTo(it.x, it.y) }
                lineTo(values.last().x, baselineY)
                close()
            }

            val upload = seriesPoints { it.second }
            val download = seriesPoints { it.third }

            // Draw gradient area fills under curves
            drawPath(
                areaPath(download, top + plotHeight),
                Brush.verticalGradient(
                    colors = listOf(PortGreen.copy(alpha = 0.12f), PortGreen.copy(alpha = 0.01f)),
                    startY = top,
                    endY = top + plotHeight
                )
            )
            drawPath(
                areaPath(upload, top + plotHeight),
                Brush.verticalGradient(
                    colors = listOf(PortBlue.copy(alpha = 0.14f), PortBlue.copy(alpha = 0.01f)),
                    startY = top,
                    endY = top + plotHeight
                )
            )

            // Draw line strokes
            drawPath(linePath(download), PortGreen, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(linePath(upload), PortBlue, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

            // Draw scrubber cursor
            selectedIndex?.coerceIn(0, rates.lastIndex)?.let { index ->
                val x = upload[index].x
                drawLine(
                    Color(0xFF64748B).copy(alpha = .45f),
                    Offset(x, top),
                    Offset(x, top + plotHeight),
                    1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                )
                drawCircle(PortBlue.copy(alpha = 0.25f), 5.dp.toPx(), upload[index])
                drawCircle(PortBlue, 2.5.dp.toPx(), upload[index])
                drawCircle(PortGreen.copy(alpha = 0.25f), 5.dp.toPx(), download[index])
                drawCircle(PortGreen, 2.5.dp.toPx(), download[index])
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChartLegendDot(PortBlue, "上传")
                Spacer(Modifier.width(10.dp))
                ChartLegendDot(PortGreen, "下载")
            }
            val currentRate = selectedIndex?.coerceIn(0, rates.lastIndex)?.let { rates[it] } ?: rates.lastOrNull()
            if (currentRate != null) {
                val labelPrefix = if (selectedIndex != null) "光标: " else "最新: "
                Text(
                    "$labelPrefix↑ ${formatPortRate(currentRate.second)}  ↓ ${formatPortRate(currentRate.third)}",
                    fontSize = LabTypography.Caption.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selectedIndex != null) LabV2.Primary else LabV2.InkMuted,
                    maxLines = 1
                )
            }
        }
    }
}

private fun formatPortRate(value: Float): String = when {
    value <= 0.001f -> "0"
    value >= 1024f * 1024f -> String.format(Locale.US, "%.1fMB/s", value / 1024f / 1024f)
    value >= 1024f -> String.format(Locale.US, "%.1fKB/s", value / 1024f)
    else -> "${value.roundToInt()}B/s"
}

@Composable
private fun ChartLegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).background(color, CircleShape)); Spacer(Modifier.width(4.dp)); Text(text, fontSize = LabTypography.Caption.fontSize, color = LabV2.InkMuted)
    }
}

private fun ipv6Suffix64(raw: String): String {
    if (raw.isBlank()) return ""
    return runCatching {
        val address = InetAddress.getByName(raw.substringBefore('%').substringBefore('/')) as Inet6Address
        val b = address.address
        val groups = (8 until 16 step 2).map { i -> ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF) }
        "::" + groups.joinToString(":") { it.toString(16) }
    }.getOrDefault("")
}

private fun formatPortBytes(value: Long): String {
    if (value < 1024) return "${value}B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var v = value.toDouble()
    var idx = -1
    while (v >= 1024 && idx < units.lastIndex) { v /= 1024; idx++ }
    return String.format(Locale.US, if (v >= 100) "%.0f%s" else "%.1f%s", v, units[idx.coerceAtLeast(0)])
}

private fun formatPortDuration(seconds: Long?): String {
    val sec = seconds ?: return "—"
    val day = sec / 86400
    val hour = (sec % 86400) / 3600
    val minute = (sec % 3600) / 60
    return when {
        day > 0 -> "${day}天${hour}小时"
        hour > 0 -> "${hour}小时${minute}分"
        sec > 0 && minute == 0L -> "<1分"
        else -> "${minute}分"
    }
}

private fun remainingText(epoch: Long?): String {
    if (epoch == null) return "永久"
    val remain = epoch - System.currentTimeMillis() / 1000L
    return if (remain <= 0) "已到期" else formatPortDuration(remain)
}

private fun formatEpoch(epoch: Long?): String {
    if (epoch == null) return "—"
    return SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(epoch * 1000))
}

private fun portMapStartedAt(rule: PortMapRule): Long? {
    rule.runtime.startedAt?.let { return it }
    val expiry = rule.runtime.expiresAt ?: rule.expiresAt
    if (expiry != null && rule.leaseSeconds > 0L) return (expiry - rule.leaseSeconds).takeIf { it > 0L }
    return null
}

private fun portMapRunningDuration(rule: PortMapRule): Long? {
    val now = System.currentTimeMillis() / 1000L
    val expiry = rule.runtime.expiresAt ?: rule.expiresAt
    val leaseDerived = if (expiry != null && rule.leaseSeconds > 0L) {
        val remaining = (expiry - now).coerceIn(0L, rule.leaseSeconds)
        rule.leaseSeconds - remaining
    } else null
    val startedDerived = portMapStartedAt(rule)?.let { max(0L, now - it) }
    return when {
        leaseDerived != null && startedDerived != null -> max(leaseDerived, startedDerived)
        leaseDerived != null -> leaseDerived
        else -> startedDerived
    }
}

private fun portMapRunningText(rule: PortMapRule): String {
    val duration = portMapRunningDuration(rule)
    return if (duration == null) "运行时间同步中" else "已运行 ${formatPortDuration(duration)}"
}

private fun portMapDesiredText(rule: PortMapRule): String = when (rule.effectiveDesiredState) {
    "running" -> "期望启动"
    "stopped" -> "期望停止"
    else -> rule.effectiveDesiredState.ifBlank { "期望未知" }
}

private fun portMapSyncText(rule: PortMapRule): String = when (rule.syncState) {
    "synced" -> "已同步"
    "syncing" -> "正在同步"
    "agent_offline" -> "路由器 Agent 离线"
    "error" -> "同步失败"
    "stale" -> "状态待同步"
    else -> rule.syncState.ifBlank { "同步状态未知" }
}

private fun portMapStateTrail(rule: PortMapRule): String = buildList {
    add(portMapDesiredText(rule))
    add(portMapSyncText(rule))
    if (rule.revision > 0L) add("r${rule.revision}")
}.joinToString(" · ")

private fun portMapErrorText(raw: String): String {
    val value = cleanApiText(raw)
    if (value.isBlank()) return ""
    val mappings = linkedMapOf(
        "PORT_IN_USE" to "监听端口已被占用",
        "LISTEN_PERMISSION" to "无权限监听该端口",
        "TARGET_TIMEOUT" to "目标连接超时",
        "TARGET_REFUSED" to "目标拒绝连接",
        "IPV6_NOT_FOUND" to "未找到设备 IPv6",
        "IPV6_AMBIGUOUS" to "IPv6 后缀对应多个设备",
        "TARGET_OUTSIDE_LAN" to "目标不在允许的 LAN 路由中",
        "MAX_CONNECTIONS" to "已达到最大连接数",
        "RULE_EXPIRED" to "规则已到期",
        "VERSION_MISMATCH" to "组件版本不兼容"
    )
    val upper = value.uppercase(Locale.US)
    mappings.entries.firstOrNull { upper.contains(it.key) }?.let { return it.value }
    if (upper.contains("RULE EXPIRED") || upper == "EXPIRED") return "规则已到期"
    return value
}

private fun portMapRemainingText(rule: PortMapRule): String {
    val expiry = rule.runtime.expiresAt ?: rule.expiresAt
    if (expiry == null) return "永久"
    val remain = expiry - System.currentTimeMillis() / 1000L
    if (remain > 0L) return formatPortDuration(remain)
    return if (rule.effectiveActualState in setOf("starting", "running") || rule.syncState == "syncing") "等待 Hub 更新" else "已到期"
}

private fun portMapTimeText(rule: PortMapRule): String = when {
    rule.syncState == "agent_offline" -> "等待路由器 Agent 恢复"
    rule.syncState == "syncing" -> if (rule.effectiveDesiredState == "stopped") "停止命令已提交 · 正在同步" else "启动命令已提交 · 正在同步"
    rule.syncState == "stale" -> "Agent 在线 · 正在重新获取运行状态"
    rule.effectiveActualState == "starting" -> "启动中 · 等待 Hub 返回实际状态"
    rule.effectiveActualState == "running" -> "${portMapRunningText(rule)} · 剩余 ${portMapRemainingText(rule)}"
    rule.effectiveActualState == "waiting_target" -> "等待目标 IPv6 · 每 30 秒重试"
    rule.effectiveActualState == "waiting_agent" -> "命令等待路由器领取"
    rule.effectiveActualState == "draining" -> "正在停止现有连接"
    rule.effectiveActualState == "expired" -> "已到期${if (rule.leaseSeconds > 0) " · 再次启动后按 ${formatPortDuration(rule.leaseSeconds)} 重新计时" else ""}"
    rule.effectiveActualState == "error" -> portMapErrorText(rule.runtime.lastError).ifBlank { "执行失败" }
    else -> "尚未启动"
}
