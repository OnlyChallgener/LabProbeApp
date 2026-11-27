package com.labprobe.app

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID

const val DEFAULT_ROUTER_WORKSPACE_ID = "default"

data class RouterWorkspace(
    val routerId: String,
    val name: String,
    val site: String,
    val model: String,
    val online: Boolean,
    val basePath: String,
    val deviceCount: Int? = null,
    val onlineDeviceCount: Int? = null,
    val followedOnlineCount: Int? = null,
    val localDraft: Boolean = false,
    val isDefault: Boolean = false,
    val serverRouterId: String = routerId,
    val wireguardSupported: Boolean = true,
    val serialNumber: String = "",
)

fun isModelWireGuardSupported(model: String, name: String, routerId: String): Boolean {
    val m = model.trim().lowercase()
    val n = name.trim().lowercase()
    val id = routerId.trim().lowercase()
    return listOf(m, n, id).none { it.contains("be50") || it.contains("be5100") }
}

/** EG 线（BE50）固件没有 Web 端防火墙/WireGuard/NAT 诊断/Beta 升级，按型号/名称/工作区 id 判。 */
fun isModelBe50(model: String, name: String, routerId: String): Boolean {
    val m = model.trim().lowercase()
    val n = name.trim().lowercase()
    val id = routerId.trim().lowercase()
    return listOf(m, n, id).any { it.contains("be50") || it.contains("be5100") }
}

fun isWorkspaceBe50(prefs: AppPrefs, model: String = "", name: String = ""): Boolean =
    prefs.routerFirmwareFamily.equals("BE50", ignoreCase = true) ||
        isModelBe50(model, name.ifBlank { prefs.routerDisplayName }, prefs.workspaceId)

/** A saved workspace must never write router credentials to the other model's Hub. */
internal fun workspaceMatchesRouterConfig(
    workspaceId: String, model: String, workspaceName: String,
    savedName: String, hubRouterName: String,
): Boolean {
    val identity = listOf(model, workspaceName, workspaceId).joinToString(" ").lowercase()
    val expected = if ("be50" in identity || "be5100" in identity || "be72" in identity) identity else savedName.lowercase()
    val actual = hubRouterName.lowercase()
    return when {
        "be50" in expected || "be5100" in expected -> "be50" in actual || "be5100" in actual
        "be72" in expected -> "be72" in actual
        else -> true
    }
}

fun validRouterWorkspaceId(value: String): Boolean =
    value == DEFAULT_ROUTER_WORKSPACE_ID || Regex("[A-Za-z0-9_-]{1,64}").matches(value)

/**
 * Hub 说了自己是哪台通道时，就以它为准 —— 这是唯一能挡住「把 BE72 的数据装进 BE50 的壳」
 * 的判据。名字比对只能算旧 Hub 的兜底：两台都叫「客厅路由」时它毫无分辨力。
 *
 * 任何一侧为空都返回 true（退到名字校验），所以单路由 Hub 的行为不会变。
 */
internal fun workspaceRouterIdMatches(expectedServerId: String, hubReportedRouterId: String): Boolean {
    val expected = expectedServerId.trim()
    val actual = hubReportedRouterId.trim()
    if (expected.isBlank() || actual.isBlank()) return true
    return expected.equals(actual, ignoreCase = true)
}

internal suspend fun resolvePendingHubConfig(
    prefs: AppPrefs, baseUrl: String, token: String, expectedServerId: String,
): Pair<String, RouterConfigSnapshot> = withContext(Dispatchers.IO) {
    val api = HubApi(prefs, baseUrl, token)
    try {
        return@withContext baseUrl to api.getRouterConfig()
    } catch (error: HubHttpException) {
        // Legacy standalone Hubs answer at the root, even without a registry.
        // Only the gateway's explicit channel-required response needs discovery.
        if (hubChannelId(baseUrl).isNotBlank() || error.statusCode != 400 ||
            error.message != "multi_router_path_required"
        ) throw error
    }

    val serial = cachedRouterSerialNumber(prefs)
    val routes = parseRouterWorkspaces(api.requestJsonShort("/api/routers"))
        .filter { it.basePath == "/r/${it.serverRouterId}" }
    val trustedId = expectedServerId.takeUnless { it == DEFAULT_ROUTER_WORKSPACE_ID }.orEmpty()
    val target = when {
        trustedId.isNotBlank() -> routes.singleOrNull { row ->
            row.serverRouterId.equals(trustedId, ignoreCase = true) &&
                (serial.isBlank() || row.serialNumber.isBlank() || row.serialNumber == serial)
        }
        serial.isNotBlank() -> routes.singleOrNull { it.serialNumber == serial }
        else -> routes.singleOrNull()
    } ?: error("无法确认目标路由器，请在 Hub 地址中填写对应的 /r/ 路由通道")
    val targetUrl = hubChannelRoot(baseUrl) + target.basePath
    targetUrl to HubApi(prefs, targetUrl, token).getRouterConfig()
}

/**
 * 换到同一 Hub 根下的另一条通道时，目标还没有令牌就沿用当前这把。
 *
 * 只在 Hub 真的自报多通道时启用：网关的钥匙本来就只有一把，而**改造前的每台 worker
 * 各有自己的 APP_TOKEN**，在没有网关的地方继承只会把界面上的「请填写该路由访问令牌」
 * 变成一次莫名其妙的认证失败。
 */
internal fun workspaceTokenForSwitch(
    targetHasOwnToken: Boolean, hubIsMultiChannel: Boolean, currentToken: String,
): String = when {
    targetHasOwnToken || !hubIsMultiChannel -> ""
    else -> currentToken.trim()
}

/** 列表里出现过多行且带 /r/ 前缀，才算这个 Hub 是多通道前端。 */
internal fun hubIsMultiChannel(rows: List<RouterWorkspace>): Boolean =
    rows.size > 1 && rows.any { it.basePath.isNotBlank() }

fun routerWorkspacePath(routerId: String): String {
    require(validRouterWorkspaceId(routerId)) { "无效的路由器标识" }
    return if (routerId == DEFAULT_ROUTER_WORKSPACE_ID) "" else "/r/$routerId"
}

fun workspaceHubUrl(hubRoot: String, routerId: String): String {
    val root = normalizeHubBaseUrl(hubRoot)
    return if (root.isBlank()) "" else root + routerWorkspacePath(routerId)
}

fun defaultRouterWorkspace(): RouterWorkspace =
    RouterWorkspace(DEFAULT_ROUTER_WORKSPACE_ID, "默认路由器", "", "", false, "", isDefault = true, wireguardSupported = true)

fun parseRouterWorkspaces(root: JSONObject, legacyServerId: String? = null): List<RouterWorkspace> {
    val rows = root.optJSONArray("routers") ?: return listOf(defaultRouterWorkspace())
    val defaultRouterId = root.optString("defaultRouterId").trim().takeIf(::validRouterWorkspaceId)
    val serverIds = (0 until rows.length()).mapNotNull { rows.optJSONObject(it)?.optString("routerId") }.toSet()
    val originalRouterId = legacyServerId?.takeIf(::validRouterWorkspaceId)
        ?.takeUnless { it == DEFAULT_ROUTER_WORKSPACE_ID && it !in serverIds } ?: defaultRouterId
    // 缺字段和 0 不是一回事：0 是「一台设备都没有」，缺才是「还不知道」。
    fun count(item: JSONObject, key: String): Int? =
        if (!item.has(key) || item.isNull(key)) null else item.optInt(key, -1).takeIf { it >= 0 }
    val parsed = buildList {
        for (index in 0 until rows.length()) {
            val item = rows.optJSONObject(index) ?: continue
            val serverId = item.optString("routerId").trim()
            if (!validRouterWorkspaceId(serverId)) continue
            val id = if (serverId == originalRouterId) DEFAULT_ROUTER_WORKSPACE_ID else serverId
            val canonicalPath = "/r/$serverId"
            val suppliedPath = item.optString("basePath").trim().trimEnd('/')
            // Keep the original router attached to its legacy local preferences even
            // after another worker becomes the Hub's default root route.
            val acceptedPaths = if (id == DEFAULT_ROUTER_WORKSPACE_ID || serverId == defaultRouterId) {
                setOf("", canonicalPath)
            } else setOf(canonicalPath)
            if (suppliedPath !in acceptedPaths) continue
            val wgSupported = if (item.has("wireguardSupported")) {
                item.optBoolean("wireguardSupported")
            } else {
                isModelWireGuardSupported(item.optString("model"), item.optString("name"), serverId)
            }
            add(
                RouterWorkspace(
                    routerId = id,
                    name = item.optString("name").trim().ifBlank { if (id == DEFAULT_ROUTER_WORKSPACE_ID) "默认路由器" else id },
                    site = item.optString("site").trim(),
                    model = item.optString("model").trim(),
                    online = item.optBoolean("online"),
                    basePath = suppliedPath,
                    deviceCount = count(item, "deviceCount"),
                    onlineDeviceCount = count(item, "onlineDeviceCount"),
                    isDefault = if (defaultRouterId == null) id == DEFAULT_ROUTER_WORKSPACE_ID else serverId == defaultRouterId,
                    serverRouterId = serverId,
                    wireguardSupported = wgSupported,
                    serialNumber = item.optString("serialNumber").trim().uppercase(java.util.Locale.ROOT),
                )
            )
        }
    }.distinctBy { it.routerId }
    val legacy = parsed.firstOrNull { it.routerId == DEFAULT_ROUTER_WORKSPACE_ID }
        ?: defaultRouterWorkspace().copy(isDefault = parsed.none { it.isDefault })
    return (listOf(legacy) + parsed.filterNot { it.routerId == DEFAULT_ROUTER_WORKSPACE_ID })
        .sortedWith(compareByDescending<RouterWorkspace> { it.isDefault })
}

fun selectableWorkspaceId(workspaces: List<RouterWorkspace>, requested: String, listingConfirmed: Boolean): String =
    if (workspaces.any { it.routerId == requested && (listingConfirmed || it.localDraft) }) requested
    else workspaces.firstOrNull { it.isDefault }?.routerId ?: DEFAULT_ROUTER_WORKSPACE_ID

/** Missing/background metadata cannot replace the router the user is using. */
internal fun preserveSelectedRouterWorkspace(
    rows: List<RouterWorkspace>, selectedId: String, previousSelection: RouterWorkspace?,
): List<RouterWorkspace> {
    if (rows.any { it.routerId == selectedId }) return rows
    val selected = previousSelection?.takeIf { it.routerId == selectedId }
        ?: defaultRouterWorkspace().copy(
            routerId = selectedId, name = selectedId,
            localDraft = selectedId.startsWith("local_"),
            isDefault = selectedId == DEFAULT_ROUTER_WORKSPACE_ID,
            serverRouterId = selectedId,
        )
    return rows + selected
}

internal fun workspaceSelectionAfterDeletion(
    selectedId: String, deletedId: String, remaining: List<RouterWorkspace>,
): String = if (deletedId != selectedId) selectedId
else remaining.firstOrNull { it.isDefault }?.routerId ?: DEFAULT_ROUTER_WORKSPACE_ID

/** New cards live on the phone until a Hub worker with the same ID is registered. */
object LocalRouterWorkspaceRegistry {
    private fun key(hubRoot: String) = "local_router_cards_v1"
    fun list(context: Context, hubRoot: String): List<RouterWorkspace> {
        val raw = context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .getString(key(hubRoot), "[]") ?: "[]"
        val rows = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val id = row.optString("id")
                if (!validRouterWorkspaceId(id) || id == DEFAULT_ROUTER_WORKSPACE_ID) continue
                val firmwareFamily = AppPrefs(context, id).routerFirmwareFamily
                val wgSupported = if (firmwareFamily.equals("BE50", ignoreCase = true)) {
                    false
                } else if (row.has("wireguardSupported")) {
                    row.optBoolean("wireguardSupported")
                } else {
                    isModelWireGuardSupported("", row.optString("name"), id)
                }
                add(RouterWorkspace(id, row.optString("name").ifBlank { id }, "", "", false,
                    routerWorkspacePath(id), localDraft = true, wireguardSupported = wgSupported))
            }
        }.distinctBy { it.routerId }
    }
    fun add(context: Context, hubRoot: String, name: String): RouterWorkspace {
        val wgSupported = isModelWireGuardSupported("", name, "")
        val item = RouterWorkspace("local_" + UUID.randomUUID().toString().replace("-", ""),
            name.trim(), "", "", false, "", localDraft = true, wireguardSupported = wgSupported)
        // 草稿生在哪台 Hub 下就绑哪台：绑定为空时绝不回落全局 Hub（0.13.75 串数据的根因）。
        RouterWorkspaceStore.bindHubRoot(context, item.routerId, hubRoot)
        save(context, hubRoot, list(context, hubRoot) + item)
        return item.copy(basePath = routerWorkspacePath(item.routerId))
    }
    private fun hiddenKey(hubRoot: String) = "hidden_${workspaceDigest(normalizeHubBaseUrl(hubRoot))}"
    fun hidden(context: Context, hubRoot: String): Set<String> {
        val raw = context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .getString(hiddenKey(hubRoot), "[]").orEmpty()
        val rows = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return (0 until rows.length()).map { rows.optString(it) }.filter(::validRouterWorkspaceId).toSet()
    }
    fun hide(context: Context, hubRoot: String, id: String) {
        val rows = JSONArray()
        (hidden(context, hubRoot) + id).forEach(rows::put)
        context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .edit().putString(hiddenKey(hubRoot), rows.toString()).apply()
    }

    fun rename(context: Context, hubRoot: String, id: String, name: String) {
        save(context, hubRoot, list(context, hubRoot).map {
            if (it.routerId == id) it.copy(name = name.trim()) else it
        })
    }
    fun remove(context: Context, hubRoot: String, id: String) {
        save(context, hubRoot, list(context, hubRoot).filterNot { it.routerId == id })
    }
    private fun save(context: Context, hubRoot: String, items: List<RouterWorkspace>) {
        val rows = JSONArray()
        items.forEach { rows.put(JSONObject().put("id", it.routerId).put("name", it.name)) }
        context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .edit().putString(key(hubRoot), rows.toString()).apply()
    }
}

fun mergeRouterWorkspaces(
    remote: List<RouterWorkspace>, local: List<RouterWorkspace>,
    boundRoutes: Map<String, String> = emptyMap(), hiddenIds: Set<String> = emptySet(),
    preferredLocalId: String = "",
): List<RouterWorkspace> {
    val linkedIds = mutableSetOf<String>()
    val linked = local.sortedByDescending { it.routerId == preferredLocalId }.mapNotNull { draft ->
        val worker = remote.firstOrNull { it.serverRouterId == boundRoutes[draft.routerId] }
        if (worker != null && !linkedIds.add(worker.serverRouterId)) return@mapNotNull null
        if (worker == null) draft else draft.copy(
            online = worker.online, deviceCount = worker.deviceCount,
            onlineDeviceCount = worker.onlineDeviceCount, isDefault = worker.isDefault,
            serverRouterId = worker.serverRouterId, basePath = worker.basePath,
            localDraft = false, model = worker.model, serialNumber = worker.serialNumber,
            wireguardSupported = worker.wireguardSupported)
    }
    val boundIds = boundRoutes.values.toSet()
    return (remote.filterNot { it.routerId in hiddenIds || it.serverRouterId in boundIds } +
        linked.filterNot { it.routerId in hiddenIds || remote.any { row -> row.routerId == it.routerId } })
        .sortedWith(compareByDescending<RouterWorkspace> { it.isDefault })
}

internal fun cachedRouterSerialNumber(prefs: AppPrefs): String {
    val root = runCatching { JSONObject(prefs.cacheRouterDashboard) }.getOrNull() ?: return ""
    val details = root.optJSONObject("details") ?: root.optJSONObject("data")?.optJSONObject("details")
    return (details?.optJSONObject("ap")?.optString("serialNumber").orEmpty()
        .ifBlank { details?.optJSONObject("identity")?.optString("serialNumber").orEmpty() })
        .trim().uppercase(java.util.Locale.ROOT)
}

/** A persisted UI placeholder is not evidence that the gateway has a router named 'default'. */
internal fun registryLegacyServerId(root: JSONObject, previous: String, cachedSerial: String, reportedId: String): String {
    val rows = root.optJSONArray("routers") ?: return previous
    val entries = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
    val ids = entries.map { it.optString("routerId") }.toSet()
    val oldId = previous.trim().lowercase(java.util.Locale.ROOT)
    val reported = reportedId.trim().lowercase(java.util.Locale.ROOT)
    if (oldId in ids) return oldId
    if (oldId.isNotBlank() && oldId != DEFAULT_ROUTER_WORKSPACE_ID) return oldId
    if (cachedSerial.isNotBlank()) {
        entries.singleOrNull { it.optString("serialNumber").equals(cachedSerial, true) }
            ?.optString("routerId")?.let { return it }
    }
    if (reported.isNotBlank() && reported != DEFAULT_ROUTER_WORKSPACE_ID && reported in ids) return reported
    return root.optString("defaultRouterId").takeIf { it in ids } ?: oldId
}

fun loadVisibleRouterWorkspaces(context: Context, hubRoot: String, remote: List<RouterWorkspace>, registryConfirmed: Boolean = false): List<RouterWorkspace> {
    // 被哪台 Hub 列出来就绑哪台：远端 worker 的 hub 由列表来源决定，不由全局回落决定。
    remote.forEach { row ->
        if (row.routerId != DEFAULT_ROUTER_WORKSPACE_ID && !row.localDraft) {
            RouterWorkspaceStore.bindHubRoot(context, row.routerId, hubRoot)
        }
    }
    val local = LocalRouterWorkspaceRegistry.list(context, hubRoot)
    val rootPrefs = AppPrefs(context, DEFAULT_ROUTER_WORKSPACE_ID)
    if (registryConfirmed && hubIsMultiChannel(remote)) {
        local.forEach { draft ->
            val prefs = AppPrefs(context, draft.routerId)
            val sameHub = hubChannelRoot(prefs.hub) == hubChannelRoot(hubRoot)
            val serial = cachedRouterSerialNumber(prefs)
            val explicit = remote.singleOrNull { row ->
                sameHub && row.serverRouterId.equals(prefs.routerHubId, ignoreCase = true) &&
                    (serial.isBlank() || row.serialNumber.isBlank() || serial == row.serialNumber)
            }
            val physical = remote.singleOrNull { serial.isNotBlank() && it.serialNumber == serial }
            val worker = explicit ?: physical
            if (worker != null) prefs.attachRegisteredRouter(hubRoot, worker.serverRouterId, rootPrefs.token)
        }
    }
    val bound = local.mapNotNull { draft ->
        val prefs = AppPrefs(context, draft.routerId)
        // 比根地址：卡片读出来的 hub 自带 /r/<id>，列表的 hubRoot 是前端根地址。
        val sameHub = hubChannelRoot(prefs.hub) == hubChannelRoot(hubRoot)
        prefs.routerHubId.takeIf { sameHub && it.isNotBlank() }
            ?.lowercase(java.util.Locale.ROOT)?.let { draft.routerId to it }
    }.toMap()
    return mergeRouterWorkspaces(remote, local, bound, LocalRouterWorkspaceRegistry.hidden(context, hubRoot),
        RouterWorkspaceStore.activeWorkspaceId(context))
}

internal fun registeredWorkspaceSelection(context: Context, hubRoot: String, rows: List<RouterWorkspace>, selectedId: String): String {
    if (rows.any { it.routerId == selectedId }) return selectedId
    val serverId = if (selectedId == DEFAULT_ROUTER_WORKSPACE_ID)
        RouterWorkspaceStore.legacyServerId(context, hubRoot) else AppPrefs(context, selectedId).routerHubId
    return rows.firstOrNull { it.serverRouterId == serverId }?.routerId ?: selectedId
}

data class WorkspaceDeviceCounts(
    val deviceCount: Int? = null,
    val onlineDeviceCount: Int? = null,
    val followedOnlineCount: Int? = null,
)

fun workspaceDeviceCounts(context: Context, routerId: String): WorkspaceDeviceCounts? {
    val prefs = AppPrefs(context.applicationContext, routerId)
    if (prefs.cacheDevices.isBlank() && prefs.cacheOnlineDevices.isBlank() && prefs.cacheOfflineDevices.isBlank()) return null
    val overrides = parseDeviceOverrides(prefs.deviceOverridesJson)
    val watched = applyDeviceOverrides(parseDeviceArray(prefs.cacheDevices), overrides)
    val online = applyDeviceOverrides(parseDeviceArray(prefs.cacheOnlineDevices), overrides)
    val offline = applyDeviceOverrides(parseDeviceArray(prefs.cacheOfflineDevices), overrides)
    val shared = mergeSharedDeviceState(watched + offline, online)
    val total = shared.size.takeIf { it > 0 || prefs.cacheDevices.isNotBlank() || prefs.cacheOnlineDevices.isNotBlank() }
    val onlineCount = online.size.takeIf { prefs.cacheOnlineDevices.isNotBlank() } ?: shared.count { it.online }
    val followedOnline = followedDeviceList(shared).count { it.online }
    return WorkspaceDeviceCounts(
        deviceCount = total,
        onlineDeviceCount = onlineCount,
        followedOnlineCount = followedOnline,
    )
}

fun workspaceFollowedOnlineCount(context: Context, routerId: String): Int? =
    workspaceDeviceCounts(context, routerId)?.followedOnlineCount


fun workspaceDigest(value: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    return bytes.take(12).joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

fun routerWorkspacePreferencesName(routerId: String, hubRoot: String = ""): String {
    require(validRouterWorkspaceId(routerId))
    // 文件名必须带上 Hub 根地址：同一个 routerId 在两台不同 Hub 下是两个互不相干的工作区。
    // 只按 routerId 命名时，换一次 Hub 根地址会直接读到另一台 Hub 下的缓存、隧道和令牌。
    return "labprobe_workspace_${workspaceDigest(normalizeHubBaseUrl(hubRoot) + "|" + routerId)}"
}

fun routerWorkspaceSecureDigest(routerId: String, hubRoot: String): String =
    workspaceDigest(normalizeHubBaseUrl(hubRoot) + "|" + routerId)

/** Only an explicit user selection changes the active router; metadata never does. */
object RouterWorkspaceStore {
    private const val SELECTED_LOCAL_CARD_KEY = "selected_local_router_card_v1"
    @Volatile private var activeId = DEFAULT_ROUTER_WORKSPACE_ID
    @Volatile private var activation = 0L
    private var settingsRestoreWorkspace: String? = null
    fun restoreSettingsAfterConnectionChange(workspaceId: String) { settingsRestoreWorkspace = workspaceId }
    fun consumeSettingsRestore(workspaceId: String): Boolean =
        (settingsRestoreWorkspace == workspaceId).also { if (it) settingsRestoreWorkspace = null }
    var connectionEpoch by mutableIntStateOf(0)
        private set

    fun activeWorkspaceId(context: Context): String = activeId
    fun activationVersion(): Long = activation
    fun isActive(routerId: String, expectedActivation: Long): Boolean =
        activeId == routerId && activation == expectedActivation

    @Synchronized
    fun hubConnectionChanged() {
        // Invalidate requests immediately while keeping the user's selected card.
        activation += 1L
        connectionEpoch += 1
    }

    @Synchronized
    fun activate(context: Context, hubRoot: String, routerId: String) {
        require(validRouterWorkspaceId(routerId))
        if (activeId != routerId) activation += 1L
        activeId = routerId
        rememberStartupSelection(context, hubRoot, routerId)
    }

    fun rememberStartupSelection(context: Context, hubRoot: String, routerId: String) {
        require(validRouterWorkspaceId(routerId))
        val editor = context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .edit().putString("selected_${workspaceDigest(normalizeHubBaseUrl(hubRoot))}", routerId)
        if (routerId.startsWith("local_")) editor.putString(SELECTED_LOCAL_CARD_KEY, routerId)
        else editor.remove(SELECTED_LOCAL_CARD_KEY)
        editor.apply()
    }

    @Synchronized
    fun restoreActive(context: Context, hubRoot: String, rows: List<RouterWorkspace>): String {
        val saved = registeredWorkspaceSelection(context, hubRoot, rows, remembered(context, hubRoot))
        val restored = saved.takeIf { rows.any { row -> row.routerId == it } }
            ?: rows.firstOrNull { it.isDefault }?.routerId ?: DEFAULT_ROUTER_WORKSPACE_ID
        if (activeId != restored) activation += 1L
        activeId = restored
        return restored
    }

    private fun identityKey(prefix: String, hubRoot: String): String =
        "${prefix}_${workspaceDigest(normalizeHubBaseUrl(hubRoot))}"

    private fun hubRootKey(routerId: String) = "hub_root_${workspaceDigest(routerId)}"

    /**
     * 这个工作区绑在哪台 Hub 上。必须存在跨工作区那张表里，不能存在工作区自己的文件里 ——
     * 「该打开哪个文件」正是要问它的事，写进文件就成了自己找自己。
     */
    fun hubRootOf(context: Context, routerId: String): String =
        context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .getString(hubRootKey(routerId), "").orEmpty()

    fun bindHubRoot(context: Context, routerId: String, hubRoot: String) {
        context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .edit().putString(hubRootKey(routerId), normalizeHubBaseUrl(hubRoot)).apply()
    }

    fun unbindHubRoot(context: Context, routerId: String) {
        context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .edit().remove(hubRootKey(routerId)).apply()
    }

    /** 旧版（文件名不含 hubRoot）工作区文件里记的 hub；只用于一次性迁移绑定。 */
    fun legacyFileHubRoot(context: Context, routerId: String): String =
        context.applicationContext
            .getSharedPreferences("labprobe_workspace_${workspaceDigest(routerId)}", Context.MODE_PRIVATE)
            .getString("hub", "").orEmpty().trim()

    fun legacyServerId(context: Context, hubRoot: String): String =
        context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .getString(identityKey("legacy_server", hubRoot), "").orEmpty()

    fun serverDefaultId(context: Context, hubRoot: String): String =
        context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .getString(identityKey("server_default", hubRoot), "").orEmpty()

    fun recordServerDefault(context: Context, hubRoot: String, serverId: String) {
        require(validRouterWorkspaceId(serverId))
        val prefs = context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
        val legacyKey = identityKey("legacy_server", hubRoot)
        val editor = prefs.edit()
        if (!prefs.contains(legacyKey)) editor.putString(legacyKey, serverId)
        editor.putString(identityKey("server_default", hubRoot), serverId).apply()
    }

    fun recordLegacyServerId(context: Context, hubRoot: String, serverId: String) {
        if (!validRouterWorkspaceId(serverId)) return
        context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .edit().putString(identityKey("legacy_server", hubRoot), serverId).apply()
    }

    fun confirmedBasePath(context: Context, hubRoot: String, serverId: String): String? {
        if (!validRouterWorkspaceId(serverId)) return null
        val raw = context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .getString(identityKey("router_list", hubRoot), "").orEmpty()
        val rows = runCatching { JSONObject(raw).optJSONArray("routers") }.getOrNull() ?: return null
        val row = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
            .singleOrNull { it.optString("routerId") == serverId } ?: return null
        return row.optString("basePath").trimEnd('/').takeIf { it.isEmpty() || it == "/r/$serverId" }
    }

    fun cacheList(context: Context, hubRoot: String, root: JSONObject) {
        context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .edit().putString(identityKey("router_list", hubRoot), root.toString()).apply()
    }

    fun cachedList(context: Context, hubRoot: String): List<RouterWorkspace> {
        val raw = context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
            .getString(identityKey("router_list", hubRoot), "").orEmpty()
        return runCatching { parseRouterWorkspaces(JSONObject(raw), legacyServerId(context, hubRoot)) }
            .getOrDefault(listOf(defaultRouterWorkspace()))
    }

    fun updateCachedDefault(context: Context, hubRoot: String, serverId: String) {
        val prefs = context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
        val key = identityKey("router_list", hubRoot)
        val root = runCatching { JSONObject(prefs.getString(key, "").orEmpty()) }.getOrNull() ?: return
        root.put("defaultRouterId", serverId)
        prefs.edit().putString(key, root.toString()).apply()
    }

    fun remembered(context: Context, hubRoot: String): String {
        val preferences = context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
        // Independent phone cards belong to their own Hub, even when the list Hub changes.
        val local = preferences.getString(SELECTED_LOCAL_CARD_KEY, "").orEmpty()
        if (local.startsWith("local_") && validRouterWorkspaceId(local) &&
            LocalRouterWorkspaceRegistry.list(context, hubRoot).any { it.routerId == local }) return local
        val id = preferences.getString("selected_${workspaceDigest(normalizeHubBaseUrl(hubRoot))}", DEFAULT_ROUTER_WORKSPACE_ID)
            .orEmpty()
        return id.takeIf(::validRouterWorkspaceId) ?: DEFAULT_ROUTER_WORKSPACE_ID
    }

    fun forgetRememberedSelection(context: Context, hubRoot: String, routerId: String) {
        val preferences = context.applicationContext.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE)
        val key = "selected_${workspaceDigest(normalizeHubBaseUrl(hubRoot))}"
        val editor = preferences.edit()
        if (preferences.getString(key, "") == routerId) editor.putString(key, DEFAULT_ROUTER_WORKSPACE_ID)
        if (preferences.getString(SELECTED_LOCAL_CARD_KEY, "") == routerId) editor.remove(SELECTED_LOCAL_CARD_KEY)
        editor.apply()
    }

    @Synchronized
    fun resetActive() {
        if (activeId != DEFAULT_ROUTER_WORKSPACE_ID) activation += 1L
        activeId = DEFAULT_ROUTER_WORKSPACE_ID
    }
}

class RouterWorkspaceApi(private val context: Context, private val defaultPrefs: AppPrefs) {
    private val targetHubRoot = defaultPrefs.hubRoot
    private val targetToken = defaultPrefs.token
    private val targetDns = defaultPrefs.hubDns
    private val api = HubApi(defaultPrefs, targetHubRoot, targetToken)

    private fun requireOriginalConnection() {
        check(defaultPrefs.hubRoot == targetHubRoot && defaultPrefs.token == targetToken && defaultPrefs.hubDns == targetDns) {
            "Hub 连接已改变，请重新读取路由器列表"
        }
    }

    suspend fun list(): List<RouterWorkspace> = withContext(Dispatchers.IO) {
        requireOriginalConnection()
        val previousHub = defaultPrefs.hub
        val root = api.requestJson("/api/routers")
        requireOriginalConnection()
        val serverDefault = root.optString("defaultRouterId").trim().takeIf(::validRouterWorkspaceId)
        val previousLegacy = RouterWorkspaceStore.legacyServerId(context, targetHubRoot)
        val legacyId = registryLegacyServerId(root, previousLegacy, cachedRouterSerialNumber(defaultPrefs), defaultPrefs.hubServerRouterId)
        val parsed = parseRouterWorkspaces(root, legacyId.ifBlank { serverDefault })
        if (serverDefault != null) RouterWorkspaceStore.recordServerDefault(context, targetHubRoot, serverDefault)
        RouterWorkspaceStore.recordLegacyServerId(context, targetHubRoot, legacyId)
        RouterWorkspaceStore.cacheList(context, targetHubRoot, root)
        if (previousHub != defaultPrefs.hub) RouterWorkspaceStore.hubConnectionChanged()
        parsed
    }

    suspend fun setDefault(serverRouterId: String) = withContext(Dispatchers.IO) {
        require(validRouterWorkspaceId(serverRouterId))
        requireOriginalConnection()
        val root = api.requestJson(
            "/api/routers/default", "POST", JSONObject().put("routerId", serverRouterId))
        requireOriginalConnection()
        if (!root.optBoolean("ok") || root.optString("defaultRouterId") != serverRouterId)
            error("Hub 未确认默认路由器变更")
        RouterWorkspaceStore.recordServerDefault(context, targetHubRoot, serverRouterId)
        RouterWorkspaceStore.updateCachedDefault(context, targetHubRoot, serverRouterId)
    }
}

/** An independent phone card has no worker to promote on the list Hub. */
internal suspend fun setRouterWorkspaceStartupDefault(
    context: Context, listPrefs: AppPrefs, target: RouterWorkspace,
): Boolean {
    val listHubRoot = listPrefs.hubRoot
    val targetPrefs = AppPrefs(context, target.routerId)
    val sameHub = normalizeHubBaseUrl(targetPrefs.hubRoot) == normalizeHubBaseUrl(listHubRoot)
    if ((target.localDraft || target.routerId.startsWith("local_")) && (!sameHub || targetPrefs.hub.isBlank())) {
        RouterWorkspaceStore.rememberStartupSelection(context, listHubRoot, target.routerId)
        return false
    }
    require(sameHub) { "这台路由器属于另一台 Hub，请在它自己的连接中设置默认路由器" }
    val api = RouterWorkspaceApi(context, listPrefs)
    val serverId = target.serverRouterId.takeIf { !target.localDraft }
        ?: targetPrefs.routerHubId.takeIf { it.isNotBlank() }
        ?: error("请先完成这台路由器的 Hub 配置")
    require(targetPrefs.hub.isNotBlank() && targetPrefs.token.isNotBlank()) {
        "请先完成这台路由器的 Hub 地址和令牌配置"
    }
    // A changed root must not turn a previously same-Hub action into a write to another Hub.
    check(listPrefs.hubRoot == listHubRoot) { "Hub 连接已改变，请重新设置默认路由器" }
    api.setDefault(serverId)
    return true
}

/** Per-router Android Keystore storage for tokens and optional SSH passwords. */
internal class SecureWorkspaceStringStore(context: Context, routerId: String, hubRoot: String = "", purpose: String) {
    private val identity = normalizeHubBaseUrl(hubRoot) + "|" + routerId
    private val prefs = context.applicationContext.getSharedPreferences(
        "labprobe_ws_sec_${workspaceDigest(identity)}", Context.MODE_PRIVATE
    )
    private val alias = "labprobe_ws_${workspaceDigest(identity)}_${workspaceDigest(purpose)}"
    private val ivKey = "${purpose}_iv"
    private val cipherKey = "${purpose}_cipher"
    private var cachedCipher: String? = null
    private var cachedIv: String? = null
    private var cachedPlain = ""

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    @Synchronized
    fun get(): String {
        val encrypted = prefs.getString(cipherKey, null) ?: return ""
        val iv = prefs.getString(ivKey, null) ?: return ""
        if (encrypted == cachedCipher && iv == cachedIv) return cachedPlain
        val plain = runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)), Charsets.UTF_8)
        }.getOrDefault("")
        cachedCipher = encrypted
        cachedIv = iv
        cachedPlain = plain
        return plain
    }

    @Synchronized
    fun set(value: String) {
        val clean = value.trim()
        cachedCipher = null
        cachedIv = null
        cachedPlain = ""
        if (clean.isBlank()) {
            prefs.edit().remove(ivKey).remove(cipherKey).apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(ivKey, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(cipherKey, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
    }
}


/**
 * 删掉一台路由器在本机的全部痕迹：工作区偏好、Keystore 里的令牌/密码、以及记住的选择。
 *
 * 只针对非默认工作区。默认那台的 `AppPrefs` 在 `usesLegacyDefault()` 时直接落在全局
 * `labprobe` 文件上（Hub 地址、令牌、收藏夹、AI 设置全在里面），删它等于清空整个 App。
 */
fun forgetRouterWorkspace(context: Context, hubRoot: String, routerId: String) {
    val app = context.applicationContext
    if (routerId == DEFAULT_ROUTER_WORKSPACE_ID) {
        val legacy = RouterWorkspaceStore.legacyServerId(app, hubRoot)
        val current = RouterWorkspaceStore.serverDefaultId(app, hubRoot)
        require(legacy.isNotBlank() && current != legacy) { "当前默认路由器不能删除" }
        // Keep the legacy management token: the gateway still needs it to list
        // and switch routes. The old router card is hidden only on this phone.
        LocalRouterWorkspaceRegistry.hide(app, hubRoot, routerId)
        return
    }
    val targetPrefs = AppPrefs(app, routerId)
    val sameHub = hubChannelRoot(targetPrefs.hub) == hubChannelRoot(hubRoot)
    val boundServerId = targetPrefs.routerHubId.takeIf {
        sameHub && it != routerId && validRouterWorkspaceId(it)
    }
    // 清的是它「真正绑在那台 Hub 下」的那份文件；绑定关系本身也要一起解掉。
    val boundRoot = RouterWorkspaceStore.hubRootOf(app, routerId).let {
        if (routerId.startsWith("local_")) it else it.ifBlank { hubRoot }
    }
    val digest = routerWorkspaceSecureDigest(routerId, boundRoot)
    app.getSharedPreferences(routerWorkspacePreferencesName(routerId, boundRoot), Context.MODE_PRIVATE)
        .edit().clear().commit()
    app.getSharedPreferences("labprobe_ws_sec_$digest", Context.MODE_PRIVATE)
        .edit().clear().commit()
    RouterWorkspaceStore.unbindHubRoot(app, routerId)
    runCatching {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.aliases().toList()
            .filter { it.startsWith("labprobe_ws_${digest}_") }
            .forEach { runCatching { store.deleteEntry(it) } }
    }
    LocalRouterWorkspaceRegistry.remove(context, hubRoot, routerId)
    LocalRouterWorkspaceRegistry.hide(context, hubRoot, routerId)
    boundServerId?.let { LocalRouterWorkspaceRegistry.hide(context, hubRoot, it) }
    RouterWorkspaceStore.forgetRememberedSelection(app, hubRoot, routerId)
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouterWorkspacePickerDialog(
    workspaces: List<RouterWorkspace>,
    selectedId: String,
    listingConfirmed: Boolean,
    loading: Boolean,
    error: String,
    onSelect: (String) -> Unit,
    onEdit: (RouterWorkspace) -> Unit,
    onAdd: () -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        dragHandle = null,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 14.dp),
            shape = LabPopupShapes.Card,
            color = Color.White,
        ) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("切换路由器", style = LabTypography.SectionTitle, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).clickable { onAdd() },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Add, "添加路由器", tint = LabV2.Ink) }
                }
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    workspaces.forEach { item ->
                        val counts = remember(item.routerId) { workspaceDeviceCounts(context, item.routerId) }
                        val effectiveItem = item.copy(
                            deviceCount = item.deviceCount ?: counts?.deviceCount,
                            onlineDeviceCount = item.onlineDeviceCount ?: counts?.onlineDeviceCount,
                            followedOnlineCount = item.followedOnlineCount ?: counts?.followedOnlineCount,
                        )
                        val selected = item.routerId == selectedId
                        val isItemBe50 = !effectiveItem.wireguardSupported || !isModelWireGuardSupported(effectiveItem.model, effectiveItem.name, effectiveItem.routerId)
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (!selected) onSelect(item.routerId) else onDismiss()
                            }.padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                painter = painterResource(if (isItemBe50) R.drawable.router_be50 else R.drawable.router_skeuomorphic_v3),
                                contentDescription = null,
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(effectiveItem.name, style = LabTypography.CardTitle,
                                    color = if (selected) Color(0xFF20B8B8) else LabV2.Ink,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val prefs = if (effectiveItem.localDraft) remember(effectiveItem.routerId) { AppPrefs(context, effectiveItem.routerId) } else null
                                val unconfigured = prefs != null && (prefs.hub.isBlank() || prefs.token.isBlank())
                                if (unconfigured) {
                                    Text("未配置", style = LabTypography.Caption, color = LabV2.InkMuted)
                                } else {
                                    Text(routerWorkspaceSummaryLine(effectiveItem), style = LabTypography.Caption,
                                        color = LabV2.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Box(
                                Modifier.size(38.dp).clip(CircleShape).clickable(
                                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                                ) { onEdit(effectiveItem) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Edit, "编辑${effectiveItem.name}", Modifier.size(16.dp), tint = LabV2.InkMuted) }
                        }
                        HorizontalDivider(color = LabV2.Border, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}


/** 本机的路由器备注优先于 Hub 下发的名字；没改过就照原样显示。 */
fun RouterWorkspace.withLocalRouterName(context: Context): RouterWorkspace {
    val local = AppPrefs(context.applicationContext, routerId).routerDisplayName
    return if (local.isBlank() || local == name) this else copy(name = local)
}


fun routerWorkspaceDeviceCountsLine(item: RouterWorkspace): String = when {
    item.deviceCount != null && item.onlineDeviceCount != null ->
        "${item.deviceCount}台设备，${item.onlineDeviceCount}台在线"
    item.deviceCount != null -> "${item.deviceCount}台设备，在线数待同步"
    item.onlineDeviceCount != null -> "设备数待同步，${item.onlineDeviceCount}台在线"
    else -> "设备数待同步，在线数待同步"
}

fun routerWorkspaceSummaryLine(item: RouterWorkspace): String {
    val devPart = routerWorkspaceDeviceCountsLine(item)
    val followedPart = item.followedOnlineCount?.let { "关注设备在线 ${it} 台" } ?: "关注设备在线待同步"
    return (if (item.localDraft) "独立配置 · 缓存 " else "") + "$devPart · $followedPart"
}

/** 一行讲清「通不通 + 有几台」；缺字段时说「待同步」，绝不拿 0 冒充已知。 */
fun routerWorkspaceCountsLine(item: RouterWorkspace): String {
    val total = item.deviceCount
    val online = item.onlineDeviceCount
    val counts = when {
        total != null && online != null -> "在线 $online / 共 $total 台"
        online != null -> "在线 $online 台"
        total != null -> "共 $total 台"
        else -> "设备数待同步"
    }
    return (if (item.online) "路由器在线" else "路由器离线") + " · " + counts
}


@Composable
fun AddRouterWorkspaceDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LabGradientDialogSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = LabPopupShapes.Card,
            color = Color.White,
            shadowElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "添加路由器",
                        style = LabTypography.SectionTitle.copy(fontSize = 18.sp),
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF3F4F6))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, "关闭", Modifier.size(16.dp), tint = LabV2.InkMuted)
                    }
                }

                Text(
                    "输入这台路由器的备注名称，添加后将直接进入连接配置。",
                    style = LabTypography.Body.copy(fontSize = 12.5.sp),
                    color = LabV2.InkMuted
                )

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFFF3F4F6),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (name.isEmpty()) {
                            Text(
                                "例如：BE50、客厅路由",
                                style = LabTypography.Body.copy(fontSize = 14.sp),
                                color = LabV2.InkMuted.copy(alpha = 0.6f)
                            )
                        }
                        BasicTextField(
                            value = name,
                            onValueChange = { name = it },
                            singleLine = true,
                            textStyle = LabTypography.CardTitle.copy(fontSize = 15.sp, color = LabV2.Ink),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                        shape = RoundedCornerShape(23.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF3F4F6),
                            contentColor = LabV2.Ink
                        ),
                        elevation = null
                    ) {
                        Text("取消", style = LabTypography.Button)
                    }
                    Button(
                        onClick = {
                            val clean = name.trim()
                            if (clean.isNotEmpty()) onAdd(clean)
                        },
                        enabled = name.trim().isNotEmpty(),
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                        shape = RoundedCornerShape(23.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LabV2.Primary,
                            contentColor = Color.White
                        ),
                        elevation = null
                    ) {
                        Text("添加", style = LabTypography.Button)
                    }
                }
            }
        }
    }
}

@Composable
fun RouterWorkspaceEditDialog(
    target: RouterWorkspace,
    hubRoot: String,
    onDismiss: () -> Unit,
    onNameSaved: () -> Unit,
    onDeleted: () -> Unit,
    onSetDefault: suspend () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember(target.routerId) { mutableStateOf(target.name) }
    var operation by remember(target.routerId) { mutableStateOf<String?>(null) }
    var result by remember(target.routerId) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var confirmDelete by remember(target.routerId) { mutableStateOf(false) }
    val busy = operation != null
    fun finish(success: Boolean, message: String, afterSuccess: () -> Unit = {}) {
        operation = null
        result = success to message
        if (success) scope.launch {
            kotlinx.coroutines.delay(1_100L)
            if (result == (true to message)) {
                result = null
                afterSuccess()
            }
        } else scope.launch {
            kotlinx.coroutines.delay(2_000L)
            if (result == (false to message)) {
                result = null
            }
        }
    }
    Dialog(onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        LabGradientDialogSurface(Modifier.fillMaxWidth(.94f).heightIn(max = 520.dp)) {
            Box(Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 18.dp)) {
                    Box(Modifier.fillMaxWidth().height(46.dp), contentAlignment = Alignment.Center) {
                        Text("编辑", style = LabTypography.DialogTitle)
                        Box(Modifier.align(Alignment.CenterStart).size(40.dp).clip(CircleShape)
                            .clickable(enabled = !busy, onClick = onDismiss), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.ArrowBack, "返回", tint = LabV2.Ink)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("路由器名称", style = LabTypography.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp), color = LabV2.InkMuted)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BasicTextField(value = name, onValueChange = { if (!busy) name = it },
                                    singleLine = true, enabled = !busy,
                                    textStyle = LabTypography.DialogBody.copy(color = LabV2.Ink),
                                    modifier = Modifier.weight(1f))
                                if (name.isNotEmpty()) Box(
                                    Modifier.size(30.dp).clip(CircleShape).clickable(enabled = !busy) { name = "" },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Rounded.Close, "清空名称", Modifier.size(18.dp), tint = LabV2.InkMuted) }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = {
                        val clean = name.trim()
                        if (clean.isBlank()) { result = false to "名称不能为空"; return@Button }
                        operation = "正在保存…"
                        scope.launch {
                            try {
                                kotlinx.coroutines.delay(300L)
                                AppPrefs(context, target.routerId).routerDisplayName = clean
                                if (target.localDraft) LocalRouterWorkspaceRegistry.rename(context, hubRoot, target.routerId, clean)
                                onNameSaved()
                                finish(true, "已保存", onDismiss)
                            } catch (error: Exception) {
                                finish(false, "保存失败：${error.message.orEmpty()}")
                            }
                        }
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LabV2.Primary, contentColor = Color.White)) {
                        Text("完成修改", style = LabTypography.Button)
                    }
                    if (!target.isDefault) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                operation = "正在设置…"
                                scope.launch {
                                    try {
                                        onSetDefault()
                                        finish(true, "已设为默认", onDismiss)
                                    } catch (error: Exception) {
                                        finish(false, "设置失败：${error.message.orEmpty()}")
                                    }
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp),
                            shape = RoundedCornerShape(25.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE6F7F8),
                                contentColor = LabV2.Primary
                            ),
                            elevation = null
                        ) {
                            Text("设为默认", style = LabTypography.Button, color = LabV2.Primary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { confirmDelete = true },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp),
                            shape = RoundedCornerShape(25.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFEE2E2),
                                contentColor = LabV2.Red
                            ),
                            elevation = null
                        ) {
                            Text("删除路由器", style = LabTypography.Button, color = LabV2.Red)
                        }
                    }
                }

                val toastText = operation ?: result?.second
                if (toastText != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xE6262626),
                            shadowElevation = 4.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = toastText,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmDelete) Dialog(
        onDismissRequest = { if (!busy) confirmDelete = false },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LabGradientDialogSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = LabPopupShapes.Card,
            color = Color.White,
            shadowElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("删除路由器？", style = LabTypography.SectionTitle.copy(fontSize = 18.sp))
                Text(
                    "仅从本机列表中移除该路由器，Hub 上的历史数据与链路保持不变。",
                    style = LabTypography.Body.copy(fontSize = 13.sp),
                    color = LabV2.InkMuted
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { confirmDelete = false },
                        enabled = !busy,
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                        shape = RoundedCornerShape(23.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF3F4F6),
                            contentColor = LabV2.Ink
                        ),
                        elevation = null
                    ) {
                        Text("取消", style = LabTypography.Button)
                    }
                    Button(
                        onClick = {
                            confirmDelete = false
                            operation = "正在删除…"
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { forgetRouterWorkspace(context, hubRoot, target.routerId) }
                                    finish(true, "已删除", onDeleted)
                                } catch (error: Exception) {
                                    finish(false, "删除失败：${error.message.orEmpty()}")
                                }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                        shape = RoundedCornerShape(23.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LabV2.Red, contentColor = Color.White),
                        elevation = null
                    ) {
                        Text("删除", style = LabTypography.Button)
                    }
                }
            }
        }
    }
}

@Composable
fun RouterWorkspaceSetupScreen(
    name: String,
    onOpenSettings: () -> Unit,
    onOpenSwitch: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = Color(0xFFF4F5F8)) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            TextButton(onClick = onOpenSwitch) { Text("切换路由器") }
            Spacer(Modifier.weight(1f))
            Text(name, style = LabTypography.SectionTitle)
            Spacer(Modifier.size(8.dp))
            Text("这台路由器尚未配置", style = LabTypography.CardTitle, color = LabV2.InkMuted)
            Spacer(Modifier.size(20.dp))
            Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = LabV2.Primary)) {
                Text("打开 APP 设置")
            }
            Spacer(Modifier.weight(1f))
        }
    }
}
