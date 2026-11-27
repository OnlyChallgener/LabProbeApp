package com.labprobe.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

interface ChildInternetRepository {
    val state: ChildInternetOverviewState
    /** 进入页面 / 20 秒轮询：只读 Hub 已经算好的聚合，绝不要求路由器重扫。 */
    fun refreshOverview()
    /** 把上次成功抓取的持久缓存立刻铺回界面，网络回来后就地替换。 */
    fun hydrateFromCache()
    /** 重量级：逐设备 plans/runtime/usage 扇出，只留给用户主动要求细节的动作。 */
    fun refresh()
    fun ensureDevice(deviceId: String, name: String, iconKey: String, accentArgb: Int)
    fun setMasterEnabled(enabled: Boolean)
    fun setDeviceBlocked(deviceId: String, blocked: Boolean, durationMinutes: Int? = null, onResult: (Result<Unit>) -> Unit = {})
    /** 临时放行：只报时长代号（today/10m/30m/1h/cancel），绝对截止时间由 Hub 按北京时间算。 */
    fun setDevicePass(deviceId: String, preset: String, onResult: (Result<Unit>) -> Unit = {})
    /**
     * 每日上网总时长上限（分钟）；0 = 取消限额。
     *
     * 固件没有「每天最多上多久」这个概念，额度只存在 Hub 的聚合库里，由 Hub 判定
     * `limitState`，所以这条不经过路由器命令队列。
     */
    fun setDeviceDailyLimit(deviceId: String, minutes: Int, onResult: (Result<Unit>) -> Unit = {})
    fun savePlan(deviceId: String, plan: DeviceGuardPlan, onResult: (Result<Unit>) -> Unit = {})
    fun deletePlan(deviceId: String, planId: String, onResult: (Result<Unit>) -> Unit = {})
    fun setPlanEnabled(deviceId: String, planId: String, enabled: Boolean, onResult: (Result<Unit>) -> Unit = {})
    fun loadCandidates(onResult: (Result<List<ChildGuardDeviceCandidate>>) -> Unit)
    fun addGuardDevice(mac: String, name: String, onResult: (Result<Unit>) -> Unit)
    fun removeGuardDevice(uid: String, onResult: (Result<Unit>) -> Unit)
    /** 单台设备的官方式上网报告：先回放缓存，再后台抓取。 */
    fun loadUsageReport(deviceId: String, onResult: (Result<Unit>) -> Unit)
    fun loadDeviceSettings(deviceId: String) {}
    /** 「最近10天」点中某天时只要那一天的详情；缓存命中就不碰网络。 */
    fun loadUsageForDate(deviceId: String, date: String, onResult: (Result<Unit>) -> Unit = {})
}

/** 唯一的 Hub 传输出口；注入它才能在没有 Context 的单元测试里驱动整个仓库。 */
internal fun interface ChildGuardTransport {
    fun request(path: String, method: String, body: JSONObject?): JSONObject
}

/**
 * Hub 收了命令但路由器还没 ack（HTTP 202 + ``commandId``）。
 *
 * 这既不是失败也不是数据：把它当数据解析会得到一份空计划，把屏幕上真实的那一屏
 * 擦掉；当失败报又会弹一个「请求失败」的红色横幅。所以单独一个类型，读的时候留着
 * 缓存再查一次，写的时候留着「同步中」轮询 ``commandId``。
 */
internal class ChildGuardPendingException(val commandId: String) :
    Exception("路由器仍在处理这条命令")

private class ChildGuardConnectionGuard(private val prefs: AppPrefs) {
    private val identity = listOf(prefs.hub, prefs.token, prefs.hubDns)

    fun requireOriginalConnection() {
        check(identity == listOf(prefs.hub, prefs.token, prefs.hubDns)) {
            "Hub 连接已改变，请在原连接核对儿童上网操作结果"
        }
    }
}

internal class HubChildGuardTransport(prefs: AppPrefs) : ChildGuardTransport {
    private val connection = ChildGuardConnectionGuard(prefs)
    // Follow-up command polls must keep the Hub that accepted the command.
    private val api = HubApi(prefs)

    override fun request(path: String, method: String, body: JSONObject?): JSONObject {
        connection.requireOriginalConnection()
        val response = api.requestChildGuardJson(path, method, body)
        connection.requireOriginalConnection()
        return response
    }
}

/**
 * 儿童守护聚合缓存。键一律是 `连接范围|设备|统计日`，日期进键就保证
 * 新的一天不会把昨天的数字当成今天的实况；值是 Hub 原样返回的 JSON。
 */
internal interface ChildGuardCache {
    fun read(key: String): String?
    fun write(key: String, value: String)
    fun keys(): List<String>
}

internal fun childGuardUsageCacheKey(routerId: String, deviceKey: String, date: String): String =
    "$routerId|$deviceKey|$date"

internal fun childGuardOverviewCacheKey(routerId: String, date: String): String =
    "$routerId|${CHILD_GUARD_OVERVIEW_SEGMENT}|$date"

/** Cache scope includes the selected workspace and Hub credentials without storing the token. */
internal fun childGuardCacheNamespace(
    routerId: String, workspaceId: String, hub: String, token: String, hubDns: String
): String {
    val identity = listOf(workspaceId, routerId, hub.trimEnd('/'), token.trim(), hubDns.trim()).joinToString("\n")
    val digest = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(StandardCharsets.UTF_8))
    return "scope:" + digest.take(12).joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

internal const val CHILD_GUARD_OVERVIEW_SEGMENT = "overview"

/** 缓存只保留统计窗口内的日期，超出的整条丢掉，防止 SharedPreferences 无限膨胀。 */
internal fun childGuardCacheKeyIsExpired(key: String, today: String, keepDays: Int): Boolean {
    val date = key.lastDatePart() ?: return false
    if (date == today) return false
    val day = runCatching { LocalDate.parse(date) }.getOrNull() ?: return false
    val limit = runCatching { LocalDate.parse(today) }.getOrNull() ?: return false
    return day.isBefore(limit.minusDays((keepDays + 1).coerceAtLeast(1).toLong()))
}

/** 键的末段必须是 `YYYY-MM-DD`；否则这条不是「某一天」的报告缓存。 */
private val CHILD_GUARD_DATE_SEGMENT = Regex("""\d{4}-\d{2}-\d{2}""")

internal fun String.lastDatePart(): String? = substringAfterLast('|').takeIf { CHILD_GUARD_DATE_SEGMENT.matches(it) }

internal class SharedChildGuardCache(private val prefs: AppPrefs) : ChildGuardCache {
    private val connection = ChildGuardConnectionGuard(prefs)

    override fun read(key: String): String? = runCatching {
        connection.requireOriginalConnection()
        JSONObject(prefs.childGuardUsageCacheJson).optString(key).takeIf { it.isNotBlank() }
    }.getOrNull()

    override fun write(key: String, value: String) {
        connection.requireOriginalConnection()
        val today = childGuardStatisticsDate()
        val store = runCatching { JSONObject(prefs.childGuardUsageCacheJson) }.getOrElse { JSONObject() }
        store.put(key, value)
        connection.requireOriginalConnection()
        prefs.childGuardUsageCacheJson = pruneChildGuardCache(store, today, USAGE_REPORT_WINDOW_DAYS).toString()
    }

    override fun keys(): List<String> = runCatching {
        connection.requireOriginalConnection()
        val names = JSONObject(prefs.childGuardUsageCacheJson).names() ?: JSONArray()
        (0 until names.length()).mapNotNull { names.optString(it).takeIf(String::isNotBlank) }
    }.getOrDefault(emptyList())
}

/**
 * 丢掉超出统计窗口的日期键。`names()` 返回值本身就是 JSONArray，
 * 绝不能再套一层 `JSONArray(...)`——那会命中原始数组构造器直接抛异常，
 * 把整次上网报告写入变成「更新失败」。
 */
internal fun pruneChildGuardCache(store: JSONObject, today: String, keepDays: Int): JSONObject {
    val names = store.names() ?: return store
    (0 until names.length()).mapNotNull { names.optString(it).takeIf(String::isNotBlank) }
        .forEach { stored ->
            if (childGuardCacheKeyIsExpired(stored, today, keepDays)) store.remove(stored)
        }
    return store
}

// 202 之后多久再看一次 —— 见 ``retryDetails`` / ``awaitCommand``。
private const val PENDING_READ_RETRY_MS = 3_000L
private const val PENDING_READ_ATTEMPTS = 5
private const val COMMAND_POLL_MS = 2_000L
internal const val CHILD_GUARD_OPERATION_TIMEOUT_MS = 45_000L

/** Production repository: only confirmed router members and measured usage are shown. */
class RealChildInternetRepository internal constructor(
    private val routerId: String,
    private val transport: ChildGuardTransport,
    private val cache: ChildGuardCache,
    private val scope: CoroutineScope,
    private val operationTimeoutMs: Long = CHILD_GUARD_OPERATION_TIMEOUT_MS,
    private val commandPollMs: Long = COMMAND_POLL_MS,
    private val cacheNamespace: String = routerId,
    private val officialSync: OfficialMembershipSync? = null,
) : ChildInternetRepository {
    constructor(
        prefs: AppPrefs,
        routerId: String = "default",
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    ) : this(routerId, HubChildGuardTransport(prefs), SharedChildGuardCache(prefs), scope,
        cacheNamespace = childGuardCacheNamespace(routerId, prefs.workspaceId, prefs.hub, prefs.token, prefs.hubDns),
        officialSync = OfficialMembershipSync(prefs))

    private val api get() = ChildGuardHubApi(transport, routerId)
    private var refreshJob: kotlinx.coroutines.Job? = null
    private val offlineReportAttempts = mutableMapOf<String, Pair<String, Long?>>()
    private var overviewJob: kotlinx.coroutines.Job? = null
    private var revision = 0L
    private val pending = mutableSetOf<String>()

    private val usageJobs = mutableMapOf<String, kotlinx.coroutines.Job>()
    private val usageLocks = ConcurrentHashMap<String, Mutex>()
    // An uncertain acknowledgement is polled again, never submitted as another write.
    private val unresolvedCommands = mutableMapOf<String, String>()

    fun close() {
        revision++
        scope.cancel()
    }

    override var state by mutableStateOf(ChildInternetOverviewState(false, emptyList(), loading = true, masterKnown = false))
        private set

    init {
        // App 启动即铺缓存：页面第一帧就有内容，不依赖网络是否已经回来。
        hydrateFromCache()
    }

    override fun hydrateFromCache() {
        val expected = revision
        scope.launch {
            val today = childGuardStatisticsDate()
            // 缓存里的聚合与逐台报告都是几十到几百 KB 的 JSON，解析挪出主线程；
            // 铺回界面前后状态一致，只是不再阻塞首页第一帧之后的第一次滑动。
            val cached = withContext(Dispatchers.IO) { readCachedOverview(today) }
            if (expected != revision || cached == null || state.devices.isNotEmpty() || state.generatedAtEpoch != null) return@launch
            // 只有今天的聚合才带着「现在」的在离线；昨天的那份只留身份。
            val snapshot = if (cached.first == today) cached.second else cached.second.withoutPresence()
            applyOverview(snapshot, cacheRead = true)
            val uids = state.devices.map { device -> device.summary.deviceId }
            val reports = withContext(Dispatchers.IO) {
                uids.mapNotNull { uid -> readCachedUsagePayload(uid)?.let { payload -> uid to parseChildGuardUsageReport(payload) } }
            }
            reports.forEach { (uid, report) ->
                applyCachedReportToState(uid, report)
            }
        }
    }

    /** 今天的聚合优先；换天了才退回最近一份，至少设备名单不用等网络。 */
    private fun readCachedOverview(today: String): Pair<String, ChildGuardOverviewSnapshot>? {
        val prefix = "$cacheNamespace|$CHILD_GUARD_OVERVIEW_SEGMENT|"
        val keys = runCatching { cache.keys() }.getOrDefault(emptyList())
            .filter { it.startsWith(prefix) }.sortedBy { it.substringAfterLast('|') }
            .takeIf { it.isNotEmpty() } ?: return null
        return keys.asReversed().firstNotNullOfOrNull { key ->
            val date = key.lastDatePart() ?: return@firstNotNullOfOrNull null
            if (date > today) return@firstNotNullOfOrNull null
            val snapshot = runCatching { cache.read(key)?.let(::JSONObject)?.let(::parseChildGuardOverview) }.getOrNull()
            snapshot?.takeIf { it.hasDeviceRows }?.let { date to it }
        }
    }

    override fun refreshOverview() {
        expirePreviousDay()
        overviewJob?.cancel()
        val expected = revision
        state = state.copy(refreshing = true, loading = state.devices.isEmpty(), error = "")
        overviewJob = scope.launch { updateOverviewFromAggregate(expected) }
    }

    /**
     * 总览聚合的唯一抓取路径：GET 读的是 Hub 已经算好的行，不要求路由器重扫，
     * 失败时保留上一屏内容，只把「更新失败 · 最后更新 …」显示出来。
     */
    internal suspend fun updateOverviewFromAggregate(expected: Long = revision) {
        try {
            val root = withContext(Dispatchers.IO) { api.overview() }
            if (expected != revision) return
            val snapshot = withContext(Dispatchers.IO) {
                parseChildGuardOverview(root).also { parsed ->
                    if (parsed.hasDeviceRows) {
                        cache.write(childGuardOverviewCacheKey(cacheNamespace, parsed.date.ifBlank { childGuardStatisticsDate() }), root.toString())
                    }
                }
            }
            applyOverview(snapshot)
            val cachedReports = withContext(Dispatchers.IO) {
                state.devices.mapNotNull { device ->
                    readCachedUsagePayload(device.summary.deviceId)?.let { payload ->
                        device.summary.deviceId to parseChildGuardUsageReport(payload)
                    }
                }
            }
            cachedReports.forEach { (uid, report) ->
                applyCachedReportToState(uid, report)
            }
            state = state.copy(error = "")
            refreshAggregateUsage(expected)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (expected == revision) state = state.copy(error = error.userMessage())
        } finally {
            if (expected == revision) state = state.copy(refreshing = false, loading = false)
        }
    }

    /**
     * 前台轮询仅刷新 Hub 已有的报告聚合，不读取路由器计划或运行时。
     */
    private suspend fun refreshAggregateUsage(expected: Long) {
        val date = childGuardStatisticsDate()
        offlineReportAttempts.keys.retainAll(state.devices.map { it.summary.deviceId }.toSet())
        for (device in state.devices.toList()) {
            if (expected != revision) return
            val uid = device.summary.deviceId
            val offline = device.presence?.online == false
            if (!offline) offlineReportAttempts.remove(uid)
            val attempt = offlineReportAttempts[uid]
            val sample = state.lastSampleAtEpoch ?: 0L
            if (offline && attempt?.first == date && (attempt.second == null || attempt.second == sample)) continue
            try {
                updateUsageFromReport(uid, expected)
                if (expected == revision && offline) offlineReportAttempts[uid] = date to null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (offline) {
                    if (expected == revision) offlineReportAttempts[uid] = date to sample
                    continue
                }
                // A tunnel/proxy recycled the idle socket: retry silently once on
                // a fresh connection instead of flashing a banner at the user.
                if (expected == revision && error.needsASilentRetry()) {
                    val settled = try {
                        updateUsageFromReport(uid, expected)
                        true
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        false
                    }
                    if (settled) continue
                }
                // One device's report missing must not light up the whole screen:
                // the numbers stay `--` and the card says it once.
                if (expected == revision) {
                    updateDevice(uid) { it.copy(usageError = error.reportReadMessage(), usage = it.usage?.copy(stale = true)) }
                }
            }
        }
    }

    /** 总览只写成员、身份、守护状态与在离线；统计数字一个都不碰。 */
    private fun applyOverview(snapshot: ChildGuardOverviewSnapshot, cacheRead: Boolean = false) {
        val previous = state.devices
        val available = previous.toMutableList()
        val matched = snapshot.devices.map { row ->
            val cached = available.firstOrNull { device ->
                device.summary.matchesChildGuardDevice(row.uid) ||
                    row.macs.any { mac -> device.summary.matchesChildGuardDevice(mac) }
            }
            cached?.let { available.remove(it) }
            (cached ?: newChildGuardDevice(row.uid, row.name, row.iconKey, row.macs)).copy(
                summary = (cached?.summary ?: row.summary).copy(
                    deviceId = row.uid,
                    // 新名字优先；路由器这一轮只给了占位串时，继承上一轮的真名字，
                    // 两者都没有才用 MAC 尾号 —— 名字不能随着轮询在两类回退间跳。
                    name = childGuardDisplayName(
                        listOf(row.name, cached?.summary?.name.orEmpty()), row.uid, row.macs
                    ),
                    iconKey = row.iconKey.ifBlank { cached?.summary?.iconKey.orEmpty() },
                    macAddresses = row.macs.ifEmpty { cached?.summary?.macAddresses ?: setOf(row.uid) },
                    isOnline = snapshot.presenceKnown && row.online,
                    status = if (row.blocked) GuardStatus.BLOCKED else cached?.summary?.status ?: GuardStatus.UNRESTRICTED,
                    blockedUntilEpoch = row.blockedUntilEpoch,
                    passUntilEpoch = row.passUntilEpoch
                ),
                presence = if (snapshot.presenceKnown) row.presence else null,
                schedule = row.schedule
            )
        }
        // 聚合里消失的设备是 Hub 确认过的离队成员才掉出列表；整个 devices
        // 字段缺失（旧 Hub / 降级 payload）时保留上一屏，绝不因为读不到就清空。
        val kept = if (snapshot.hasDeviceRows) matched else previous
        state = state.copy(
            devices = kept,
            masterEnabled = snapshot.masterEnabled ?: state.masterEnabled,
            masterKnown = snapshot.masterEnabled != null || state.masterKnown,
            generatedAtEpoch = snapshot.generatedAtEpoch ?: state.generatedAtEpoch,
            lastSampleAtEpoch = snapshot.lastSampleAtEpoch ?: state.lastSampleAtEpoch,
            stale = snapshot.stale,
            refreshing = if (cacheRead) state.refreshing else false,
            loading = false
        )
    }

    private fun usageCacheKey(deviceId: String, date: String): String =
        childGuardUsageCacheKey(cacheNamespace, childGuardDeviceKey(deviceId), date)

    override fun refresh() = refreshFrom(0)

    private fun refreshFrom(attempt: Int) {
        refreshJob?.cancel()
        val expected = revision
        state = state.copy(loading = state.devices.isEmpty(), error = "")
        refreshJob = scope.launch {
            try {
                val client = api
                val devices = withContext(Dispatchers.IO) { client.devices() }
                val caps = withContext(Dispatchers.IO) {
                    runCatching { client.capabilities() }.getOrDefault(state.capabilities)
                }
                if (expected != revision) return@launch
                state = state.copy(
                    devices = devices?.let { mergeChildGuardDeviceList(state.devices, it, caps) } ?: state.devices,
                    capabilities = caps, loading = false
                )
                // A single sequence avoids flooding the router with three calls per device at once.
                for (device in devices.orEmpty()) {
                    if (expected != revision) break
                    try { readDetails(device.summary.deviceId, expected) }
                    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (error: Exception) {
                        if (error.needsASilentRetry()) retryDetails(device.summary.deviceId, expected, 0)
                        else if (expected == revision) state = state.copy(error = error.userMessage())
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (error.needsASilentRetry()) {
                    // 上一轮还在路由器手里，或这一秒 DNS 没解析出来：留着当前这一屏，
                    // 几秒后自己再来一次，别把用户推到「再点一次刷新」。
                    state = state.copy(loading = false)
                    if (expected == revision && attempt < PENDING_READ_ATTEMPTS) {
                        delay(PENDING_READ_RETRY_MS)
                        refreshFrom(attempt + 1)
                    }
                } else if (expected == revision) {
                    state = state.copy(loading = false, error = error.userMessage())
                }
            }
        }
    }

    override fun ensureDevice(deviceId: String, name: String, iconKey: String, accentArgb: Int) {
        updateDevice(deviceId) { device ->
            device.copy(summary = device.summary.copy(
                name = name.ifBlank { device.summary.name },
                iconKey = iconKey.ifBlank { device.summary.iconKey },
                accentArgb = accentArgb
            ))
        }
    }

    override fun setMasterEnabled(enabled: Boolean) {
        mutate("*", { result -> result.exceptionOrNull()?.let { state = state.copy(error = it.userMessage()) } },
            recoverAdd = true, request = { api.setMasterEnabled(enabled) },
            hudText = if (enabled) "正在恢复上网计划…" else "正在暂停上网计划…",
            accepted = { result ->
                val confirmed = result.data()
                check(confirmed.has("masterEnabled") && !confirmed.isNull("masterEnabled")) {
                    "路由器尚未确认总开关，请更新探针后重试"
                }
                state = state.copy(masterEnabled = confirmed.getBoolean("masterEnabled"), masterKnown = true)
            })
    }

    override fun setDeviceBlocked(deviceId: String, blocked: Boolean, durationMinutes: Int?, onResult: (Result<Unit>) -> Unit) {
        val until = if (!blocked) 0L else durationMinutes?.takeIf { it > 0 }
            ?.let { System.currentTimeMillis() / 1000 + it * 60L } ?: 1L
        mutate(deviceId, onResult, request = {
            if (blocked) api.pauseDevice(resolveRouterUid(deviceId), until)
            else api.resumeDevice(resolveRouterUid(deviceId))
        }, hudText = if (blocked) "禁网中…" else "恢复中…", accepted = {
            updateDevice(deviceId) { d ->
                d.copy(
                    runtime = d.runtime.copy(paused = blocked, blockedUntilEpoch = until),
                    summary = d.summary.copy(blockedUntilEpoch = until,
                        status = if (blocked) GuardStatus.BLOCKED else guardStatus(false, d.plans))
                )
            }
        })
    }

    override fun setDevicePass(deviceId: String, preset: String, onResult: (Result<Unit>) -> Unit) {
        mutate(deviceId, onResult, request = { api.passDevice(resolveRouterUid(deviceId), preset) },
            hudText = "放行中…", accepted = { response ->
                // 路由器回的是它真正接受的绝对时间；界面只存这一个数，剩余分钟由卡片自己算。
                val until = response.data().optLong("passUntilEpoch", 0L)
                updateDevice(deviceId) { d ->
                    d.copy(
                        runtime = d.runtime.copy(passUntilEpoch = until),
                        summary = d.summary.copy(passUntilEpoch = until)
                    )
                }
            })
    }

    override fun setDeviceDailyLimit(deviceId: String, minutes: Int, onResult: (Result<Unit>) -> Unit) {
        val value = minutes.coerceIn(0, 24 * 60)
        mutate(deviceId, onResult,
            request = {
                try {
                    api.setDeviceDailyLimit(resolveRouterUid(deviceId), value)
                } catch (error: HubHttpException) {
                    // 老 Hub 没有这条路由，Flask 回的是 HTML，解析不出 error 字段，
                    // 直接抛到界面就是「HTTP 404: <!doctype html>…」。
                    val raw = error.message.orEmpty()
                    if (error.statusCode in listOf(404, 405) && raw.startsWith("HTTP ")) {
                        throw IllegalStateException("Hub 版本过旧，暂不支持每日时长，请先更新 Hub")
                    }
                    throw error
                }
            },
            hudText = if (value > 0) "保存每日时长…" else "取消每日时长…",
            accepted = { response ->
                // Hub 回的是落库后的值；界面只认它，不拿请求值自说自话。
                val saved = response.data().intOrNull("dailyLimitMinutes") ?: value
                updateDevice(deviceId) { d ->
                    val usage = d.usage ?: return@updateDevice d
                    d.copy(usage = usage.copy(dailyLimitMinutes = saved.takeIf { it > 0 }))
                }
            })
    }

    override fun savePlan(deviceId: String, plan: DeviceGuardPlan, onResult: (Result<Unit>) -> Unit) {
        if (plan.repeatDays.isEmpty()) {
            onResult(Result.failure(IllegalArgumentException("请至少选择一个重复日期")))
            return
        }
        val device = state.devices.firstOrNull { it.summary.matchesChildGuardDevice(deviceId) }
        mutate(deviceId, onResult, request = {
            if (plan.id.isBlank()) api.createPlan(resolveRouterUid(deviceId), plan,
                device?.summary?.macAddresses?.firstOrNull(), device?.summary?.name)
            else api.updatePlan(resolveRouterUid(deviceId), plan)
        }, hudText = "配置中…", accepted = { response ->
            val body = response.data().optJSONObject("plan") ?: response.data()
            val id = body.text("id", "planId", "policyId").ifBlank { plan.id }
            if (id.isNotBlank()) updateDevice(deviceId) { d ->
                val saved = plan.copy(id = id, configured = true)
                withPlans(d, d.plans.filterNot { it.id == saved.id } + saved)
            }
        })
    }

    override fun deletePlan(deviceId: String, planId: String, onResult: (Result<Unit>) -> Unit) =
        mutate(deviceId, onResult, request = { api.deletePlan(resolveRouterUid(deviceId), planId) },
            hudText = "删除中…",
            accepted = { updateDevice(deviceId) { withPlans(it, it.plans.filterNot { p -> p.id == planId }) } })

    override fun setPlanEnabled(deviceId: String, planId: String, enabled: Boolean, onResult: (Result<Unit>) -> Unit) =
        mutate(deviceId, onResult, request = { api.setPlanEnabled(resolveRouterUid(deviceId), planId, enabled) },
            hudText = "配置中…",
            accepted = { updateDevice(deviceId) { withPlans(it, it.plans.map { p -> if (p.id == planId) p.copy(enabled = enabled) else p }) } })

    override fun loadCandidates(onResult: (Result<List<ChildGuardDeviceCandidate>>) -> Unit) {
        scope.launch {
            try { onResult(Result.success(withContext(Dispatchers.IO) { api.candidates() })) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { onResult(Result.failure(error)) }
        }
    }

    override fun addGuardDevice(mac: String, name: String, onResult: (Result<Unit>) -> Unit) =
        mutate(mac, onResult, request = {
            val official = officialSync?.add(mac, name)
            api.addDevice(listOf(mac), name, official)
        },
            hudText = "加入中…", recoverAdd = true, accepted = { response ->
                val confirmedUid = response.data().text("uid")
                if (confirmedUid.isNotBlank() && state.devices.none { it.summary.matchesChildGuardDevice(mac) }) {
                    state = state.copy(devices = state.devices + newChildGuardDevice(confirmedUid, name, "unknown", setOf(mac)))
                }
            })

    override fun removeGuardDevice(uid: String, onResult: (Result<Unit>) -> Unit) =
        mutate(uid, onResult, request = {
            val macs = state.devices.firstOrNull { it.summary.matchesChildGuardDevice(uid) }?.summary?.macAddresses.orEmpty().toList()
            val official = officialSync?.remove(macs, uid)
            api.removeDevice(resolveRouterUid(uid), macs, official)
        },
            hudText = "解除中…", accepted = {
            state = state.copy(devices = state.devices.filterNot { it.summary.matchesChildGuardDevice(uid) })
        })

    override fun loadUsageReport(deviceId: String, onResult: (Result<Unit>) -> Unit) {
        expirePreviousDay()
        val expected = revision
        val uid = resolveRouterUid(deviceId)
        val running = usageJobs[uid]
        if (running?.isActive == true) {
            // 已有一次读取在飞：等它结束后再发这次请求，而不是把回调丢掉。
            // 丢掉回调会让「刷新」按钮和详情页一直等不到结果。
            scope.launch {
                running.join()
                loadUsageReport(deviceId, onResult)
            }
            return
        }
        usageJobs[uid] = scope.launch {
            setUsageLoading(uid, true)
            var cachedVisible = false
            try {
                cachedVisible = applyCachedUsage(uid)
                // Reports are Hub aggregates: never wait for router plans/runtime here.
                updateUsageFromReport(uid, expected)
                onResult(Result.success(Unit))
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (expected == revision) updateDevice(uid) {
                    // A cached report is already useful content. Keep it in place and
                    // avoid replacing the screen with a transient refresh warning.
                    it.copy(usageError = if (cachedVisible && error !is ChildUsageUnavailable) "" else error.reportReadMessage(),
                        usage = it.usage?.copy(stale = true))
                }
                onResult(Result.failure(error))
            } finally {
                setUsageLoading(uid, false)
            }
        }
    }

    /**
     * 「最近10天」点中某一天只要那一天的详情 —— 官方就是逐日详情，不是 10 天汇总，
     * 汇总会把「周三看了 2 小时抖音」摊成看不出顺序的一堆数字。缓存键本来就含日期，
     * 所以看过的天再点开零网络流量。
     */
    override fun loadDeviceSettings(deviceId: String) {
        val expected = revision
        val uid = resolveRouterUid(deviceId)
        scope.launch {
            try { readDetails(uid, expected) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (expected == revision) state = state.copy(error = error.userMessage())
            }
        }
    }

    override fun loadUsageForDate(deviceId: String, date: String, onResult: (Result<Unit>) -> Unit) {
        val uid = resolveRouterUid(deviceId)
        val expected = revision
        if (date.isBlank()) return
        updateDevice(uid) { current ->
            val prior = current.dayUsage?.takeIf { it.date == date }
            current.copy(dayUsage = prior?.copy(loading = true) ?: ChildGuardDayUsage(
                date, InternetUsageSummary(null, emptyList(), emptyList()), loading = true))
        }
        scope.launch {
            try {
                val cached = withContext(Dispatchers.IO) { readCachedReport(uid, date) }
                if (expected != revision) return@launch
                if (cached != null && !cached.isUsageUnavailable()) setDayUsage(uid, date, cached.today)
                if (cached != null && !cached.isUsageUnavailable() && date != childGuardStatisticsDate()) {
                    onResult(Result.success(Unit))
                    return@launch
                }
                val day = if (date == childGuardStatisticsDate()) {
                    // Today's full report owns its cache key, including the recent window.
                    updateUsageFromReport(uid, expected)?.takeUnless { it.isUsageUnavailable() }?.today
                } else {
                    val macs = state.devices.firstOrNull { it.summary.matchesChildGuardDevice(uid) }?.summary?.macAddresses.orEmpty()
                    withContext(Dispatchers.IO) {
                        val payload = api.usageReportPayload(uid, macs, date = date, days = 1)
                        val report = parseChildGuardUsageReport(payload)
                        requireUsageDate(report, date)
                        if (report.isUsageUnavailable()) throw ChildUsageUnavailable()
                        cache.write(usageCacheKey(uid, date), payload.toString())
                        report.today
                    }
                }
                if (expected != revision) return@launch
                setDayUsage(uid, date, day ?: throw ChildUsageUnavailable())
                onResult(Result.success(Unit))
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) {
                // 抓不到就把那一格留空、停掉转圈：列表页还在，用户没做错什么，
                // 不值得为一次逐日补读弹红色横幅。
                if (expected == revision) updateDevice(uid) { current ->
                    val slot = current.dayUsage
                    if (slot != null && slot.date == date) current.copy(dayUsage = slot.copy(loading = false))
                    else current
                }
                onResult(Result.failure(error))
            }
        }
    }

    private fun setDayUsage(uid: String, date: String, usage: InternetUsageSummary) {
        updateDevice(uid) { current ->
            val slot = current.dayUsage
            if (slot?.date != date) current
            else current.copy(dayUsage = ChildGuardDayUsage(date, usage))
        }
    }

    private suspend fun readDetails(uid: String, expected: Long) {
        if (state.devices.none { it.summary.matchesChildGuardDevice(uid) }) return
        try {
            updateUsageFromReport(uid, expected)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (expected == revision) updateDevice(uid) {
                it.copy(usageError = error.reportReadMessage(), usage = it.usage?.copy(stale = true))
            }
        }
        if (expected != revision) return
        val client = api
        val plans = withContext(Dispatchers.IO) { client.plans(uid) }
        val runtime = withContext(Dispatchers.IO) { client.runtime(uid) }
        if (expected != revision || uid in pending) return
        updateDevice(uid) { d ->
            withPlans(d, plans).copy(runtime = runtime, summary = d.summary.copy(
                status = guardStatus(runtime.paused, plans),
                blockedUntilEpoch = runtime.blockedUntilEpoch,
                passUntilEpoch = runtime.passUntilEpoch
            ))
        }
    }

    /**
     * 202 之后的自动补读：界面上不留红色横幅，也不让用户再点一次刷新。
     *
     * 次数封顶是故意的 —— 路由器真不在的时候，无限重试只会把 Hub 的队列填满
     * 同一台设备的同一条读命令。
     */
    private fun retryDetails(uid: String, expected: Long, attempt: Int) {
        if (attempt >= PENDING_READ_ATTEMPTS) return
        scope.launch {
            delay(PENDING_READ_RETRY_MS)
            if (expected != revision) return@launch
            try {
                readDetails(uid, expected)
                state = state.copy(error = "")
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (error.needsASilentRetry()) retryDetails(uid, expected, attempt + 1)
                else state = state.copy(error = error.userMessage())
            }
        }
    }

    /** 上网报告 payload 的唯一抓取入口；写入状态的一律是 `applyUsage`。 */
    internal suspend fun updateUsageFromReport(uid: String, expected: Long = revision): ChildGuardUsageReport? {
        // No time-based dedupe here: the same function serves foreground polling,
        // explicit refresh (loadUsageReport) and detail opening. A blanket window
        // would silently swallow a real refresh or a device coming back online.
        // Offline "settle once" is handled by offlineReportAttempts in the polling
        // caller, which is the only place that should throttle repeat reads.
        return usageLocks.computeIfAbsent(uid) { Mutex() }.withLock {
            if (expected != revision || uid in pending) return@withLock null
            val device = state.devices.firstOrNull { it.summary.matchesChildGuardDevice(uid) } ?: return@withLock null
            val date = childGuardStatisticsDate()
            val payload = withContext(Dispatchers.IO) {
                api.usageReportPayload(uid, device.summary.macAddresses,
                    date = date, days = USAGE_REPORT_WINDOW_DAYS)
            }
            if (expected != revision || uid in pending || date != childGuardStatisticsDate()) return@withLock null
            applyUsage(uid, date, payload, expected)
        }
    }

    /**
     * 报告 → 设备状态：全场唯一写统计数字的地方（实时抓取、缓存回放、显式刷新
     * 三条路都汇到这里），所以缓存回放和实况永远不会长成两副样子。
     */
    private suspend fun applyUsage(uid: String, date: String, payload: JSONObject, expected: Long): ChildGuardUsageReport? {
        val current = state.devices.firstOrNull { it.summary.matchesChildGuardDevice(uid) }?.usage?.takeIf { it.date == date }
        val report = withContext(Dispatchers.IO) {
            val parsed = parseChildGuardUsageReport(payload)
            requireUsageDate(parsed, date)
            val cached = readCachedReport(uid, date)
            val recentDates = parsed.recent.bars.filter { it.hasData }.mapTo(mutableSetOf()) { it.date }
            val missingHistory = cached?.recent?.bars.orEmpty().any { it.hasData && it.date != date && it.date !in recentDates }
            if ((parsed.isUsageUnavailable() && recentDates.isEmpty()) || missingHistory ||
                listOfNotNull(current, cached?.stats).any { !parsed.canReplace(it) }) throw ChildUsageUnavailable()
            cache.write(usageCacheKey(uid, date), payload.toString())
            parsed
        }
        if (expected != revision) return null
        updateDevice(uid) { it.withUsage(report) }
        return report
    }

    /**
     * 打开页面前先把当前连接下这台设备最近一份报告铺回去。缓存按连接/设备/日期
     * 分键，所以昨天那份只会以昨天的日期出现，不会冒充今天的实况。
     */
    private suspend fun applyCachedUsage(uid: String): Boolean {
        val report = withContext(Dispatchers.IO) {
            readCachedUsagePayload(uid)?.let(::parseChildGuardUsageReport)
        } ?: return false
        return applyCachedReportToState(uid, report)
    }

    private fun applyCachedReportToState(uid: String, report: ChildGuardUsageReport): Boolean {
        if (report.stats.date != childGuardStatisticsDate() ||
            (report.isUsageUnavailable() && !report.recent.bars.any { it.hasData })) return false
        var visible = false
        updateDevice(uid) { current ->
            visible = true
            if (current.usageDate == report.stats.date &&
                (current.usageReport != null || current.todayUsage.entries.isNotEmpty())) current
            else current.withUsage(report)
        }
        return visible
    }

    /** 找这台设备最近一份报告的原始 JSON；纯读，供 IO 线程调用。 */
    private fun readCachedUsagePayload(uid: String): JSONObject? {
        return readCachedUsagePayload(uid, childGuardStatisticsDate())
    }

    private fun readCachedUsagePayload(uid: String, date: String): JSONObject? =
        runCatching { cache.read(usageCacheKey(uid, date))?.let(::JSONObject) }.getOrNull()

    private fun readCachedReport(uid: String, date: String): ChildGuardUsageReport? =
        readCachedUsagePayload(uid, date)?.let(::parseChildGuardUsageReport)?.takeIf { it.stats.date == date }

    private fun setUsageLoading(uid: String, loading: Boolean) =
        updateDevice(uid) { d -> if (d.usageLoading == loading) d else d.copy(usageLoading = loading) }

    private fun expirePreviousDay() {
        val today = childGuardStatisticsDate()
        state = state.copy(devices = state.devices.map { device ->
            if (device.usageDate.isBlank() || device.usageDate == today) device else device.copy(
                todayUsage = InternetUsageSummary(null, emptyList(), emptyList()), usageReport = null,
                usage = device.usage?.copy(onlineMinutes = null, lateNightMinutes = null,
                    hasData = false, attention = ChildAttentionState.UNKNOWN, stale = true))
        })
    }

    private fun mutate(deviceId: String, onResult: (Result<Unit>) -> Unit,
        request: () -> JSONObject, accepted: (JSONObject) -> Unit, hudText: String = "正在同步…",
        recoverAdd: Boolean = false) {
        val uid = resolveRouterUid(deviceId)
        if (pending.isNotEmpty()) {
            onResult(Result.failure(IllegalStateException("正在同步上一项操作，请稍候")))
            return
        }
        if (!recoverAdd && uid in unresolvedCommands) {
            onResult(Result.failure(IllegalStateException("上一项加入操作仍待确认，请先核对结果")))
            return
        }
        revision++
        refreshJob?.cancel()
        pending.add(uid)
        state = state.copy(error = "", pendingHud = hudText, pendingDeviceIds = pending.toSet())
        scope.launch {
            try {
                val response = withTimeout(operationTimeoutMs) {
                    var commandId = unresolvedCommands[uid].takeIf { recoverAdd }
                    if (commandId == null) {
                        try { return@withTimeout withContext(Dispatchers.IO) { request() } }
                        catch (accepted: ChildGuardPendingException) {
                            check(accepted.commandId.isNotBlank()) { "操作已提交，稍后请核对结果" }
                            commandId = accepted.commandId
                            if (recoverAdd) unresolvedCommands[uid] = accepted.commandId
                        }
                    }
                    awaitCommand(commandId!!)
                }
                unresolvedCommands.remove(uid)
                accepted(response)
                clearPending(uid)
                refreshAfterMutation(uid, reconcileMembers = recoverAdd)
                onResult(Result.success(Unit))
            } catch (timeout: TimeoutCancellationException) {
                clearPending(uid)
                refreshAfterMutation(uid, reconcileMembers = recoverAdd)
                onResult(Result.failure(IllegalStateException("操作仍待确认，稍后会更新；再次点击只查询原操作")))
            } catch (cancelled: CancellationException) {
                clearPending(uid)
                onResult(Result.failure(IllegalStateException("已停止等待，请在原路由器核对操作结果")))
                throw cancelled
            } catch (error: Exception) {
                if (error is HubHttpException && error.statusCode in listOf(404, 409)) unresolvedCommands.remove(uid)
                clearPending(uid)
                refreshAfterMutation(uid, reconcileMembers = recoverAdd)
                state = state.copy(error = error.userMessage())
                onResult(Result.failure(error))
            }
        }
    }

    private suspend fun awaitCommand(commandId: String): JSONObject {
        while (true) {
            delay(commandPollMs)
            try {
                return withContext(Dispatchers.IO) { api.commandResult(commandId) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (stillRunning: ChildGuardPendingException) {
                // Same command, bounded by the operation's overall deadline.
            }
        }
    }

    private fun clearPending(uid: String) {
        pending.remove(uid)
        state = state.copy(
            pendingHud = if (pending.isEmpty()) "" else state.pendingHud,
            pendingDeviceIds = pending.toSet()
        )
    }

    /**
     * 写操作后要读回真实状态：单机只补这一台的细节，全设备开关才付得起整轮扇出。
     * `resolveRouterUid` 把 `*` 原样带回，所以这里只会用一次重刷。
     */
    private fun refreshAfterMutation(uid: String, reconcileMembers: Boolean = false) {
        if (uid == "*") {
            refreshOverview()
            return
        }
        val expected = revision
        scope.launch {
            try {
                if (reconcileMembers) {
                    val members = withTimeout(operationTimeoutMs) {
                        try { withContext(Dispatchers.IO) { api.devices() } }
                        catch (waiting: ChildGuardPendingException) {
                            parseConfirmedChildGuardDevices(awaitCommand(waiting.commandId))
                        }
                    }
                    if (expected != revision) return@launch
                    if (members != null) state = state.copy(devices = mergeChildGuardDeviceList(state.devices, members, state.capabilities))
                    // A real membership read confirms an add even if its original ack was lost.
                    if (members.orEmpty().any { it.summary.matchesChildGuardDevice(uid) }) unresolvedCommands.remove(uid)
                } else {
                    readDetails(uid, expected)
                }
            }
            catch (timeout: TimeoutCancellationException) {
                if (expected == revision) state = state.copy(error = "成员状态仍待确认，请稍后刷新")
            }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (expected == revision) state = state.copy(error = error.userMessage())
            } finally {
                if (expected == revision) refreshOverview()
            }
        }
    }

    private fun updateDevice(id: String, transform: (ChildInternetDeviceState) -> ChildInternetDeviceState) {
        state = state.copy(devices = state.devices.map {
            if (it.summary.matchesChildGuardDevice(id)) transform(it) else it
        })
    }

    private fun withPlans(device: ChildInternetDeviceState, plans: List<DeviceGuardPlan>) =
        device.copy(plans = plans,
            plan = plans.firstOrNull() ?: DeviceGuardPlan(categories = childInternetCatalogCategories()),
            summary = device.summary.copy(status = guardStatus(device.runtime.paused, plans)))

    private fun resolveRouterUid(id: String): String =
        state.devices.firstOrNull { it.summary.matchesChildGuardDevice(id) }?.summary?.deviceId
            ?.let(::childGuardDeviceKey) ?: childGuardDeviceKey(id)
}

internal fun guardStatus(blocked: Boolean, plans: List<DeviceGuardPlan>): GuardStatus = when {
    blocked -> GuardStatus.BLOCKED
    plans.any { it.enabled } -> GuardStatus.GUARDED
    else -> GuardStatus.UNRESTRICTED
}

internal fun ChildGuardUsageReport.isUsageUnavailable(): Boolean =
    source == "empty" && !stats.hasData && (stats.lastSampleAtEpoch ?: 0L) <= 0L

/**
 * 上网报告写入设备状态的唯一入口：缓存回放与实时抓取都走这里，
 * 所以同一份 payload 无论来自磁盘还是网络，界面长成一个样。
 */
internal fun ChildInternetDeviceState.withUsage(report: ChildGuardUsageReport): ChildInternetDeviceState {
    val currentDay = report.stats.date == report.currentDate
    return copy(
        todayUsage = if (currentDay) report.today else InternetUsageSummary(null, emptyList(), emptyList()),
        recentUsage = report.recent,
        usage = if (currentDay) report.stats else report.stats.copy(
            onlineMinutes = null, lateNightMinutes = null, hasData = false,
            attention = ChildAttentionState.UNKNOWN, stale = true),
        attentionEntries = report.attention,
        usageReport = report.traffic.takeIf { currentDay }, usageSource = report.source,
        usageError = if (report.isUsageUnavailable()) "今日统计暂不可用" else ""
    )
}

/** 总览/成员表里新出现的设备：只带身份，统计一律留空等上网报告来写。 */
internal fun newChildGuardDevice(
    uid: String, name: String, iconKey: String, macs: Set<String> = emptySet()
): ChildInternetDeviceState =
    ChildInternetDeviceState(
        summary = ProtectedDeviceSummary(
            deviceId = childGuardDeviceKey(uid),
            name = childGuardDisplayName(listOf(name), uid, macs),
            iconKey = iconKey.ifBlank { "unknown" },
            accentArgb = 0xFF64748B.toInt(),
            macAddresses = macs.ifEmpty { setOf(uid) },
            status = GuardStatus.UNRESTRICTED
        ),
        plan = DeviceGuardPlan(categories = childInternetCatalogCategories())
    )

/** Empty successful responses remove members; transport failures never call this merger. */
internal fun mergeChildGuardDeviceList(
    previous: List<ChildInternetDeviceState>, incoming: List<ChildInternetDeviceState>, caps: ChildGuardCapabilities
): List<ChildInternetDeviceState> = incoming.distinctBy { childGuardDeviceKey(it.summary.deviceId) }.map { raw ->
    val cached = previous.firstOrNull { it.summary.matchesChildGuardDevice(raw.summary.deviceId) }
    (cached ?: raw).copy(
        summary = raw.summary.copy(
            appManagementSupported = caps.appManagementSupported,
            experimentalAppControl = caps.appManagementSupported && isExperimentalAppControlDevice(raw.summary.iconKey),
            status = guardStatus(raw.summary.status == GuardStatus.BLOCKED, cached?.plans.orEmpty())
        ),
        // 统计数字、提醒与在离线都归原写入者，成员刷新只是不改它们。
        usage = cached?.usage,
        todayUsage = cached?.todayUsage ?: raw.todayUsage,
        recentUsage = cached?.recentUsage ?: raw.recentUsage,
        attentionEntries = cached?.attentionEntries ?: raw.attentionEntries,
        usageReport = cached?.usageReport ?: raw.usageReport,
        usageSource = cached?.usageSource ?: raw.usageSource,
        presence = cached?.presence ?: raw.presence,
        runtime = (cached?.runtime ?: raw.runtime).copy(paused = raw.summary.status == GuardStatus.BLOCKED,
            blockedUntilEpoch = raw.summary.blockedUntilEpoch,
            passUntilEpoch = raw.summary.passUntilEpoch)
    )
}

/** The sole Android location that knows the stable Hub paths, never raw UCI/sniffer fields. */
internal class ChildGuardHubApi(private val hub: ChildGuardTransport, routerId: String) {
    private val base = "/api/router/child-guard"
    private val routerQuery = "?router=${pathPart(routerId)}"
    fun capabilities() = parseChildGuardCapabilities(get("$base/capabilities$routerQuery"))
    fun devices() = parseConfirmedChildGuardDevices(get("$base/devices$routerQuery"))

    /**
     * 总览聚合。Hub 读的是 router_usage_minute 里已经算好的行，
     * 所以这个 GET 本身不会要求路由器重扫，可以放心 20 秒轮一次。
     */
    fun setMasterEnabled(enabled: Boolean) = write("$base/master$routerQuery", "POST", JSONObject().put("enabled", enabled))
    fun overview() = get("$base/overview$routerQuery")

    /** 202 之后的结果查询：路由器 ack 了才回 payload，还在处理就继续抛 pending。 */
    fun commandResult(commandId: String) = get("$base/command/${pathPart(commandId)}")
    fun plans(uid: String) = parseChildGuardPlans(get("$base/devices/${pathPart(uid)}/plans$routerQuery"))
    fun runtime(uid: String) = parseChildGuardRuntime(get("$base/devices/${pathPart(uid)}/runtime$routerQuery"), uid)
    fun createPlan(uid: String, plan: DeviceGuardPlan, deviceMac: String? = null, deviceName: String? = null) = write(
        "$base/devices/${pathPart(uid)}/plans$routerQuery", "POST", plan.toChildGuardJson().apply {
            deviceMac?.takeIf { it.isNotBlank() }?.let { put("deviceMac", it) }
            deviceName?.takeIf { it.isNotBlank() }?.let { put("deviceName", it) }
        }
    )
    fun updatePlan(uid: String, plan: DeviceGuardPlan) = write("$base/devices/${pathPart(uid)}/plans/${pathPart(plan.id)}$routerQuery", "PUT", plan.toChildGuardJson())
    fun deletePlan(uid: String, planId: String) = write("$base/devices/${pathPart(uid)}/plans/${pathPart(planId)}$routerQuery", "DELETE")
    fun setPlanEnabled(uid: String, planId: String, enabled: Boolean) = write("$base/devices/${pathPart(uid)}/plans/${pathPart(planId)}/enabled$routerQuery", "POST", JSONObject().put("enabled", enabled))
    /** 一台设备的所有计划一次写完：逐条发就是逐次固件 reload。 */
    fun setAllPlansEnabled(uid: String, enabled: Boolean) = write("$base/devices/${pathPart(uid)}/plans/enabled-all$routerQuery", "POST", JSONObject().put("enabled", enabled))
    fun pauseDevice(uid: String, untilEpoch: Long? = null) = write(
        "$base/devices/${pathPart(uid)}/pause$routerQuery",
        "POST",
        JSONObject().apply {
            if (untilEpoch != null && untilEpoch > 0) put("untilEpoch", untilEpoch)
        }
    )
    fun resumeDevice(uid: String) = write("$base/devices/${pathPart(uid)}/resume$routerQuery", "POST")
    /** 预设交给 Hub 换算：中继在路由器上算不出「今天还剩多久」。 */
    fun passDevice(uid: String, preset: String) = write(
        "$base/devices/${pathPart(uid)}/pass$routerQuery", "POST", JSONObject().put("preset", preset)
    )
    /** 每日时长上限只落在 Hub 的聚合库：0 用 DELETE 表达「不限」，不做 0 分钟的限额。 */
    fun setDeviceDailyLimit(uid: String, minutes: Int): JSONObject {
        val path = "$base/devices/${pathPart(uid)}/limit$routerQuery"
        return if (minutes > 0) write(path, "PUT", JSONObject().put("minutes", minutes))
        else write(path, "DELETE")
    }
    fun usage(uid: String) = get("$base/devices/${pathPart(uid)}/usage$routerQuery")
    fun candidates() = parseChildGuardCandidates(get("$base/devices/candidates$routerQuery"))
    fun addDevice(macs: List<String>, name: String? = null, official: OfficialNativeConfirmation? = null) = write(
        "$base/devices$routerQuery${if (official != null) "&sync=official" else ""}", "POST", JSONObject().apply {
            put("macs", JSONArray(macs))
            name?.takeIf { it.isNotBlank() }?.let { put("deviceName", it) }
            official?.let {
                put("cloudConfirmed", true)
                put("operationId", it.operationId)
                put("officialUid", it.officialUid)
                put("bindingVersion", it.bindingVersion)
            }
        })
    fun removeDevice(uid: String, macs: List<String> = emptyList(), official: OfficialNativeConfirmation? = null) = write(
        "$base/devices/${pathPart(uid)}${routerQuery}${if (official != null) "&sync=official" else ""}", "DELETE",
        JSONObject().apply {
            put("macs", JSONArray(macs.filter { it.matches(Regex("(?i)[0-9a-f]{2}(:[0-9a-f]{2}){5}")) }))
            official?.let {
                put("cloudConfirmed", true)
                put("operationId", it.operationId)
                put("officialUid", it.officialUid)
                put("officialUids", JSONArray(listOf(it.officialUid, uid)))
                put("bindingVersion", it.bindingVersion)
            }
        })

    /**
     * Official-style 上网统计. `macs` is passed straight through so the Hub can
     * answer from its own aggregate table without a router round-trip; the uid
     * is still sent so the Hub can resolve the device itself if it ever needs to.
     */
    fun usageReport(uid: String, macs: Set<String>, date: String? = null, days: Int = 1): ChildGuardUsageReport =
        parseChildGuardUsageReport(usageReportPayload(uid, macs, date, days))

    /** Raw payload, kept separate so the caller can cache it verbatim and re-parse on replay. */
    fun usageReportPayload(uid: String, macs: Set<String>, date: String? = null, days: Int = 1): JSONObject {
        val query = buildString {
            append(routerQuery)
            append("&days=").append(days.coerceAtLeast(1))
            date?.takeIf { it.isNotBlank() }?.let { append("&date=").append(pathPart(it)) }
            val macList = macs.filter { it.isNotBlank() }
            if (macList.isNotEmpty()) append("&macs=").append(pathPart(macList.joinToString(",")))
        }
        return get("$base/devices/${pathPart(uid)}/usage-report$query")
    }

    private fun get(path: String) = checked(hub.request(path, "GET", null))
    private fun write(path: String, method: String, body: JSONObject = JSONObject()) = checked(hub.request(path, method, body))
    private fun checked(root: JSONObject): JSONObject {
        if (root.has("ok") && !root.optBoolean("ok")) throw IllegalStateException(root.optString("message").ifBlank { root.optString("error") }.ifBlank { "儿童守护请求失败" })
        // Hub 等不到路由器 ack 会回 202 + commandId。这不是失败，也**不是**数据：
        // 拿它去 parse 会得到一份空计划/空 runtime，把屏幕上真实的那一屏擦掉。
        if (root.optBoolean("pending")) throw ChildGuardPendingException(root.optString("commandId"))
        return root
    }
}

internal fun DeviceGuardPlan.toChildGuardJson(): JSONObject = JSONObject().apply {
    if (id.isNotBlank()) put("id", id)
    put("name", "LabProbe")
    put("enabled", enabled)
    put("startTime", startTime)
    put("endTime", endTime)
    put("weekdays", JSONArray(repeatDays.sorted()))
    // Per-weekday windows, the shape the relay hands to the firmware timerange
    // list — this is what makes several rules on one weekday actually enforce.
    put("times", JSONObject().apply {
        repeatDays.sorted().forEach { day ->
            weekdayKey(day).takeIf { it.isNotBlank() }?.let { key ->
                put(key, JSONArray(listOf(JSONArray(listOf(startTime, endTime)))))
            }
        }
    })
    val applications = categories.filter { it.enabled }.flatMap { it.apps }.filter { it.selected && it.rdpiIds.isNotEmpty() }.map { app ->
        JSONObject().put("id", app.id).put("name", app.name).put("rdpiIds", JSONArray(app.rdpiIds.sorted()))
    }
    put("mode", if (applications.isEmpty()) "internet_window" else "app_allowlist")
    put("applications", JSONArray(applications))
}

private val WEEKDAY_KEYS = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

internal fun weekdayKey(day: Int): String = WEEKDAY_KEYS.getOrElse(day - 1) { "" }

internal fun weekdayNumber(key: String): Int = WEEKDAY_KEYS.indexOf(key.trim().lowercase(Locale.US)) + 1

/**
 * Reads the per-weekday `times` map back into the rule's repeat days and window.
 * Rules created by this app always carry exactly one window, so the first range
 * is the whole rule; anything richer still shows up as correct repeat days.
 */
internal fun parsePlanTimes(times: JSONObject?): Pair<Set<Int>, Pair<String, String>?>? {
    if (times == null) return null
    val days = mutableSetOf<Int>()
    var firstRange: Pair<String, String>? = null
    times.keys().forEach { key ->
        val day = weekdayNumber(key)
        if (day !in 1..7) return@forEach
        val ranges = times.optJSONArray(key) ?: return@forEach
        if (ranges.length() == 0) return@forEach
        days.add(day)
        val range = ranges.optJSONArray(0)
        val start = range?.optString(0).orEmpty()
        val end = range?.optString(1).orEmpty()
        if (firstRange == null && start.isNotBlank() && end.isNotBlank()) firstRange = start to end
    }
    if (days.isEmpty()) return null
    return days to firstRange
}

internal fun parseChildGuardCapabilities(root: JSONObject): ChildGuardCapabilities {
    val d = root.data()
    val childGuard = d.bool("available")
    val rdpi = d.bool("rdpiEnabled")
    return ChildGuardCapabilities(childGuard, rdpi, d.text("version"), d.bool("appControlSupported", default = childGuard && rdpi))
}

internal fun parseChildGuardDevices(root: JSONObject): List<ChildInternetDeviceState> =
    childGuardDeviceRows(root).map { row ->
        ChildInternetDeviceState(
            summary = row.summary,
            presence = row.presence,
            plan = DeviceGuardPlan(categories = childInternetCatalogCategories())
        )
    }

private fun childGuardMembershipConfirmed(root: JSONObject, rowCount: Int): Boolean {
    val rows = root.optJSONArray("devices") ?: return false
    return rows.length() == rowCount && (rowCount > 0 || root.optBoolean("membershipConfirmed"))
}

private fun parseConfirmedChildGuardDevices(root: JSONObject): List<ChildInternetDeviceState>? =
    parseChildGuardDevices(root).takeIf { childGuardMembershipConfirmed(root.data(), it.size) }

/**
 * `/child-guard/overview` 的一行。这里只承认成员、身份、禁网状态与在离线；
 * 今日分钟数、深夜分钟数、提醒都不写入共享状态——那是上网报告的数字，
 * 总览卡片从 `routerId|设备|日期` 的报告缓存里读它们。
 */
internal data class ChildGuardOverviewDevice(
    val uid: String,
    val macs: Set<String>,
    val name: String,
    val iconKey: String,
    val online: Boolean,
    val activeNow: Boolean?,
    val lastSeenAtEpoch: Long?,
    val blocked: Boolean,
    val blockedUntilEpoch: Long,
    val passUntilEpoch: Long,
    val updatedAtEpoch: Long?,
    /** Hub 本地算出来的此刻生效态；state 为空就是还没读过这台设备的计划。 */
    val schedule: ChildGuardSchedule = ChildGuardSchedule(),
    val accentArgb: Int
) {
    val summary: ProtectedDeviceSummary
        get() = ProtectedDeviceSummary(
            deviceId = childGuardDeviceKey(uid),
            name = name,
            iconKey = iconKey,
            accentArgb = accentArgb,
            status = if (blocked) GuardStatus.BLOCKED else GuardStatus.UNRESTRICTED,
            macAddresses = macs,
            isOnline = online,
            blockedUntilEpoch = blockedUntilEpoch,
            passUntilEpoch = passUntilEpoch
        )
    val presence: ChildGuardPresence
        get() = ChildGuardPresence(online, activeNow, lastSeenAtEpoch, updatedAtEpoch)
}

internal data class ChildGuardOverviewSnapshot(
    val devices: List<ChildGuardOverviewDevice>,
    val date: String = "",
    val generatedAtEpoch: Long? = null,
    val lastSampleAtEpoch: Long? = null,
    val stale: Boolean = false,
    /** Empty legacy reads are ambiguous. Hub explicitly marks confirmed empty directories. */
    val hasDeviceRows: Boolean = false,
    /** 换天后回放的聚合只剩名单：在离线一律不写，界面宁可不画徽章。 */
    val presenceKnown: Boolean = true,
    val masterEnabled: Boolean? = null
) {
    fun withoutPresence(): ChildGuardOverviewSnapshot = copy(presenceKnown = false)
}

internal fun parseChildGuardOverview(root: JSONObject): ChildGuardOverviewSnapshot {
    val d = root.data()
    val rows = childGuardDeviceRows(root)
    return ChildGuardOverviewSnapshot(
        devices = rows,
        date = d.text("date").ifBlank { d.text("statisticsDate") },
        generatedAtEpoch = d.longOrNull("generatedAt"),
        lastSampleAtEpoch = d.longOrNull("lastSampleAt"),
        stale = d.bool("stale", default = false),
        masterEnabled = if (d.has("masterEnabled") && !d.isNull("masterEnabled")) d.optBoolean("masterEnabled") else null,
        hasDeviceRows = childGuardMembershipConfirmed(d, rows.size)
    )
}

private fun childGuardDeviceRows(root: JSONObject): List<ChildGuardOverviewDevice> {
    val devices = root.data().optJSONArray("devices") ?: JSONArray()
    return (0 until devices.length()).mapNotNull { i ->
        val item = devices.optJSONObject(i) ?: return@mapNotNull null
        val id = item.text("uid", "id", "deviceId", "mac").ifBlank { return@mapNotNull null }
        val rawIconKey = item.text("iconKey", "deviceType", "type")
        val iconKey = normalizeDeviceTypeToken(rawIconKey).ifBlank { rawIconKey }
        val macs = item.stringSet("macs", "mac")
        val online = item.bool("online", default = false)
        ChildGuardOverviewDevice(
            uid = id,
            macs = macs,
            // 这里只留「路由器真给的名字」，占位串一律当没有：名字的回退要等到
            // applyOverview 手里有上一轮的真名可以继承时再做。
            name = childGuardRealName(
                listOf(
                    item.text("userDefinedName"),
                    item.text("recommendedName"),
                    item.text("name", "displayName"),
                    item.text("hostname")
                ), id
            ),
            iconKey = iconKey,
            online = online,
            // 缺 activeNow 就是不知道，绝不能拿在线顶替「正在上网」。
            activeNow = item.boolOrNull("activeNow"),
            lastSeenAtEpoch = item.longOrNull("lastSeenAt"),
            blocked = item.bool("blocked", "paused"),
            blockedUntilEpoch = item.longOrNull("blockedUntilEpoch") ?: 0L,
            passUntilEpoch = item.longOrNull("passUntilEpoch") ?: 0L,
            updatedAtEpoch = item.longOrNull("updatedAt"),
            schedule = ChildGuardSchedule(
                state = item.text("schedule"),
                planCount = item.optInt("planCount", 0),
                currentStart = item.optJSONObject("currentRange")?.text("start").orEmpty(),
                currentEnd = item.optJSONObject("currentRange")?.text("end").orEmpty(),
                nextChangeAtEpoch = item.longOrNull("nextChangeAtEpoch"),
                minutesToChange = item.intOrNull("minutesToChange"),
            ),
            accentArgb = item.optInt("accentArgb", 0xFF64748B.toInt())
        )
    }
}

internal fun parseChildGuardCandidates(root: JSONObject): List<ChildGuardDeviceCandidate> {
    val devices = root.optJSONArray("devices") ?: JSONArray()
    return (0 until devices.length()).mapNotNull { i ->
        val item = devices.optJSONObject(i) ?: return@mapNotNull null
        val mac = item.text("mac").ifBlank { return@mapNotNull null }
        ChildGuardDeviceCandidate(
            mac = mac,
            ip = item.text("ip"),
            hostname = item.text("hostname"),
            guarded = item.bool("guarded"),
            uid = item.text("uid"),
            name = item.text("name"),
            deviceType = item.text("deviceType", "devType", "type"),
            manufacturer = item.text("manufacturer", "manufacture", "vendor"),
            online = item.bool("online", default = false),
            connectType = item.text("connectType")
        )
    }
}

internal fun parseChildGuardPlans(root: JSONObject): List<DeviceGuardPlan> {
    val plans = root.data().optJSONArray("plans") ?: JSONArray()
    return (0 until plans.length()).mapNotNull { i ->
        val item = plans.optJSONObject(i) ?: return@mapNotNull null
        val id = item.text("id", "planId")
        val applications = item.optJSONArray("applications") ?: JSONArray()
        val allowedApps = (0 until applications.length()).mapNotNull { applications.optJSONObject(it)?.text("id", "appId")?.takeIf(String::isNotBlank) }.toSet()
        val rdpiIds = (0 until applications.length()).flatMap { applications.optJSONObject(it)?.stringSet("rdpiIds") ?: emptySet() }.toSet()
        val times = parsePlanTimes(item.optJSONObject("times"))
        DeviceGuardPlan(
            id = id, configured = id.isNotBlank(), enabled = item.bool("enabled", "enable"),
            startTime = times?.second?.first ?: item.text("startTime").ifBlank { "17:00" },
            endTime = times?.second?.second ?: item.text("endTime").ifBlank { "21:30" },
            repeatDays = times?.first ?: item.weekdaySet("weekdays", "repeatDays"),
            categories = childInternetCatalogCategories(rdpiIds, allowedApps)
        )
    }
}

internal fun parseChildGuardRuntime(root: JSONObject, fallbackUid: String = ""): ChildGuardRuntimeState {
    val d = root.data().optJSONObject("runtime") ?: root.data()
    val bound = d.stringSet("policyIds")
    val effect = d.text("effectPolicyId").takeUnless { it.equals("none", true) }
    return ChildGuardRuntimeState(d.text("uid").ifBlank { fallbackUid }, bound, effect, mapRuntimeEffectPolicy(effect, bound),
        paused = d.bool("blocked", "paused"), blockedUntilEpoch = d.optLong("blockedUntilEpoch", 0L),
        passUntilEpoch = d.optLong("passUntilEpoch", 0L))
}

/** The 上网统计 window. Matches the Hub's relay/Hub retention (10 days). */
internal const val USAGE_REPORT_WINDOW_DAYS = 10

/** 报告缓存的统计日：与 Hub 的 `date` 同为「路由器本地那一天」，换天自然读到新键。 */
internal fun childGuardStatisticsDate(zoneId: ZoneId = childGuardDefaultZone()): String =
    LocalDate.now(zoneId).toString()

internal fun childGuardDefaultZone(): ZoneId = ZoneId.systemDefault()

/**
 * 时段窗口按路由器本地时区切：`00:00–06:00` 是路由器那一侧的自然小时，
 * 手机在国内而路由器在海外时硬编码北京会把整条时间线搬走。Hub 带上
 * `timezone` 时以它为准，缺字段才退回设备本地时区。
 */
internal fun childGuardZone(payloadTimezone: String?): ZoneId =
    payloadTimezone?.takeIf { it.isNotBlank() }?.let { runCatching { ZoneId.of(it) }.getOrNull() }
        ?: childGuardDefaultZone()

internal data class ChildGuardUsageReport(
    val today: InternetUsageSummary,
    val currentDate: String = childGuardStatisticsDate(),
    val recent: InternetUsageSummary,
    val stats: ChildUsageStats,
    val attention: List<ParentAttentionEntry> = emptyList(),
    val source: String = "",
    /** 固件设备计数器口径的流量，Hub 未返回 traffic 块时为 null。 */
    val traffic: ChildDeviceUsageReport? = null,
    val coverageStatus: String = "",
    val hasReportShape: Boolean = true,
)

private class ChildUsageUnavailable : IllegalStateException("儿童上网统计暂不可用")

internal fun ChildGuardUsageReport.isUsageUnavailable(): Boolean =
    !hasReportShape || (!stats.hasData && (coverageStatus == "unavailable" ||
        (source == "empty" && coverageStatus != "no_record" && (stats.lastSampleAtEpoch ?: 0L) <= 0L)))

private fun requireUsageDate(report: ChildGuardUsageReport, date: String) {
    check(report.stats.date == date) { "报告日期不匹配，请稍后刷新" }
}

private fun ChildGuardUsageReport.canReplace(previous: ChildUsageStats): Boolean {
    if (previous.hasData && !stats.hasData) return false
    val sample = stats.lastSampleAtEpoch?.takeIf { it > 0L }
    val previousSample = previous.lastSampleAtEpoch?.takeIf { it > 0L }
    return sample == null || previousSample == null || sample >= previousSample
}

/**
 * Parses the Hub's usage report into the two summaries the report page renders.
 *
 * * 今日 — hour bars straight from `hourly[]` (no invented 24-slot frame), plus
 *   per-app rows from `apps[]`.
 * * 最近10天 — one bar per date the Hub actually returned in `range.days[]`.
 * * traffic — device counters (固件总数口径), independent of the app classification.
 *
 * Apps that earned no active time are dropped: a backgrounded app that only sent
 * heartbeats is not "used", and listing thirty of them as 0 分钟 would be noise.
 *
 * 这是全场唯一解析上网报告的地方：`onlineMinutes`、`lateNightMinutes`、提醒状态
 * 只从这里写出去，总览聚合永远只读，所以不会出现两个写入者互相覆盖。
 */
internal fun parseChildGuardUsageReport(root: JSONObject, todayLabel: String = "今天", now: Instant = Instant.now()): ChildGuardUsageReport {
    val d = root.data()
    val zone = childGuardZone(d.text("timezone", "tz").takeIf { it.isNotBlank() })
    val currentDate = now.atZone(zone).toLocalDate().toString()
    val date = d.text("date").ifBlank { currentDate }
    val coverage = d.optJSONObject("coverage")
    val hasRecords = childGuardHasRecords(d)
    // 没有记录就没有「零分钟」可言：整块退回未知，界面显示 `--` 而不是 0分钟。
    val todayBars = if (hasRecords) parseHourBars(d.optJSONArray("hourly")) else emptyList()
    val todayEntries = if (hasRecords) parseUsageEntries(d.optJSONArray("apps"), zone) else emptyList()
    val todayMinutes = if (hasRecords) d.intOrNull("onlineMinutes")?.coerceAtLeast(0) ?: 0 else null
    val lateNightMinutes = if (hasRecords) childGuardLateNightMinutes(d, todayBars) else null
    val attentionState = childGuardAttentionState(d, hasRecords, lateNightMinutes)

    val range = d.optJSONObject("range")
    val rangeDays = range?.optJSONArray("days") ?: JSONArray()
    val dayCount = rangeDays.length()
    val recentBars = (0 until dayCount).mapNotNull { index ->
        rangeDays.optJSONObject(index)?.takeIf { it.text("date").isNotBlank() }
            ?.let { childGuardDayBar(it, isToday = it.text("date") == currentDate, todayLabel = todayLabel, zone = zone) }
    }
    val recentEntries = parseUsageEntries(range?.optJSONArray("apps"), zone)
    val recentTotal = recentBars.filter { it.hasData }.takeIf { it.isNotEmpty() }?.sumOf { it.minutes }
    val stats = ChildUsageStats(
        date = date,
        onlineMinutes = todayMinutes,
        lateNightMinutes = lateNightMinutes,
        attention = attentionState,
        hasData = hasRecords,
        generatedAtEpoch = d.longOrNull("generatedAt"),
        lastSampleAtEpoch = d.longOrNull("lastSampleAt"),
        stale = d.bool("stale", default = false),
        // 只有 Hub 明确给出正数限额才算「真实限额」；0/负数当作没有限额。
        dailyLimitMinutes = (d.intOrNull("dailyLimitMinutes")
            ?: d.intOrNull("daily_limit_minutes")
            ?: d.optJSONObject("limit")?.intOrNull("minutes"))
            ?.takeIf { it > 0 }
    )
    return ChildGuardUsageReport(
        today = InternetUsageSummary(todayMinutes, todayBars, todayEntries),
        currentDate = currentDate,
        recent = InternetUsageSummary(recentTotal, recentBars, recentEntries),
        stats = stats,
        attention = childGuardAttentionEntries(stats, recentBars, parseLateNightWindows(d.optJSONArray("lateNightRanges"), zone)),
        source = d.text("source"),
        traffic = parseChildGuardTraffic(d.optJSONObject("traffic")),
        coverageStatus = coverage?.text("status")?.lowercase(Locale.ROOT).orEmpty(),
        hasReportShape = d.boolOrNull("hasData") != null || d.intOrNull("onlineMinutes") != null ||
            coverage != null || d.optJSONObject("traffic") != null,
    )
}

/** `coverage.status` 是 Hub 的官方口径：no_record/unavailable 就是没有记录，不是 0 分钟。 */
private fun childGuardHasRecords(d: JSONObject): Boolean {
    if (d.has("hasData") && !d.isNull("hasData")) return d.bool("hasData")
    val coverage = d.optJSONObject("coverage") ?: return d.intOrNull("onlineMinutes")?.let { it > 0 } ?: false
    if (coverage.has("hasRecords") && !coverage.isNull("hasRecords")) return coverage.bool("hasRecords")
    return coverage.text("status").let { it == "recorded" || it == "partial" }
}

/** 00:00–06:00 只认 Hub 的 `lateNightMinutes`；老 payload 才从 Hub 自己的小时桶求和。 */
private fun childGuardLateNightMinutes(d: JSONObject, todayBars: List<UsageBar>): Int? {
    d.intOrNull("lateNightMinutes")?.let { return it.coerceAtLeast(0) }
    val hours = d.optJSONArray("hourly") ?: return null
    if (hours.length() == 0) return null
    return todayBars.filter { it.hour in 0..5 }.sumOf { it.minutes }
}

private fun childGuardAttentionState(d: JSONObject, hasRecords: Boolean, lateNightMinutes: Int?): ChildAttentionState {
    val server = d.optJSONObject("attention")?.text("state")
        ?.takeIf { it.equals("none", true) || it.equals("notice", true) || it.equals("alert", true) || it.equals("unknown", true) }
    server?.let { return childGuardAttentionStateOf(it) }
    // 没记录 = 未知，绝不是「一切正常」。
    if (!hasRecords) return ChildAttentionState.UNKNOWN
    return if ((lateNightMinutes ?: 0) > 0) ChildAttentionState.ALERT else ChildAttentionState.NONE
}

internal fun childGuardAttentionStateOf(raw: String?): ChildAttentionState = when {
    raw.isNullOrBlank() -> ChildAttentionState.UNKNOWN
    raw.equals("none", true) -> ChildAttentionState.NONE
    raw.equals("notice", true) -> ChildAttentionState.NOTICE
    raw.equals("alert", true) -> ChildAttentionState.ALERT
    else -> ChildAttentionState.UNKNOWN
}

private fun parseHourBars(hourly: JSONArray?): List<UsageBar> {
    if (hourly == null || hourly.length() == 0) return emptyList()
    return (0 until hourly.length()).mapNotNull { i ->
        val row = hourly.optJSONObject(i) ?: return@mapNotNull null
        val hour = row.optInt("hour", -1)
        if (hour !in 0..23) return@mapNotNull null
        UsageBar(label = "${hour}点", minutes = row.optInt("minutes", 0).coerceAtLeast(0), hour = hour)
    }.sortedBy { it.hour }
}

private fun childGuardDayBar(day: JSONObject, isToday: Boolean, todayLabel: String, zone: ZoneId): UsageBar {
    val date = day.text("date")
    // `coverage: "no_record"` 的那天没有分钟数这回事；recorded 且 0 分钟才是真的「无上网记录」。
    val hasData = if (day.has("hasData") && !day.isNull("hasData")) day.bool("hasData")
    else day.text("coverage").isBlank() || day.text("coverage") == "recorded"
    return UsageBar(
        label = childUsageDayLabel(date, isToday = isToday, fallback = todayLabel),
        // 未记录的那天柱子画 0 高，明细行必须显示 `--`。
        minutes = if (hasData) day.intOrNull("onlineMinutes")?.coerceAtLeast(0) ?: 0 else 0,
        date = date,
        lateNightMinutes = if (hasData) day.intOrNull("lateNightMinutes")?.coerceAtLeast(0) else null,
        lateNightWindows = parseLateNightWindows(day.optJSONArray("lateNightRanges"), zone),
        hasData = hasData
    )
}

/**
 * 家长请注意只列服务器逐日返回的那几天：有记录才谈健康与否，
 * 没记录就是「暂无使用记录」，未知状态永远是 `--` / 数据同步中，不会写成「一切正常」。
 */
private fun childGuardAttentionEntries(
    stats: ChildUsageStats,
    days: List<UsageBar>,
    todayWindows: List<LateNightWindow>
): List<ParentAttentionEntry> {
    val history = days.filter { it.date.isNotBlank() && it.date != stats.date }
    val today = UsageBar(
        label = childUsageDayLabel(stats.date, isToday = stats.date == childGuardStatisticsDate(), fallback = "日期未知"),
        minutes = stats.onlineMinutes ?: 0,
        date = stats.date,
        lateNightMinutes = stats.lateNightMinutes,
        lateNightWindows = todayWindows.ifEmpty {
            history.firstOrNull { it.date == stats.date }?.lateNightWindows.orEmpty()
        },
        hasData = stats.hasData
    )
    return (listOf(today) + history).sortedByDescending { it.date }
        .map { day -> childGuardAttentionEntry(day.label, day) }
}

private fun childGuardAttentionEntry(label: String, day: UsageBar): ParentAttentionEntry {
    val minutes = day.lateNightMinutes
    val state = when {
        !day.hasData || minutes == null -> ChildAttentionState.UNKNOWN
        minutes > 0 -> ChildAttentionState.ALERT
        else -> ChildAttentionState.NONE
    }
    return ParentAttentionEntry(
        dayLabel = label,
        date = day.date,
        message = when (state) {
            ChildAttentionState.ALERT -> "【深夜上网】累计${formatLateNightDuration(minutes ?: 0)}"
            ChildAttentionState.NONE -> if (day.date == childGuardStatisticsDate()) "今日上网健康" else "未发现深夜上网"
            else -> "暂无使用记录"
        },
        normal = state == ChildAttentionState.NONE,
        hasData = day.hasData,
        windows = if (state == ChildAttentionState.ALERT) day.lateNightWindows else emptyList(),
        state = state
    )
}

/**
 * 分钟桶口径下每条 sessionRanges 就是一段连续活跃分钟：`endEpoch` 已是
 * 最后一个活跃分钟 +60（右开），所以区间直接照抄，时长只认 `minutes`，
 * 绝不用 end-start 或 activeSeconds 反推。不连续的分钟由 Hub 拆成多条。
 */
private fun parseUsageEntries(rows: JSONArray?, zone: ZoneId): List<InternetUsageEntry> {
    if (rows == null) return emptyList()
    // 一天之内的连续段，日期在标题上已经给过了；行内和弹窗都只留 HH:mm–HH:mm。
    val formatter = DateTimeFormatter.ofPattern("HH:mm").withZone(zone)
    return (0 until rows.length()).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        val app = row.text("app", "name").ifBlank { return@mapNotNull null }
        val minutes = row.optInt("minutes", 0).coerceAtLeast(0)
        if (minutes <= 0) return@mapNotNull null
        val ranges = row.optJSONArray("sessionRanges") ?: row.optJSONArray("ranges") ?: JSONArray()
        val sessions = (0 until ranges.length()).mapNotNull { i ->
            val range = ranges.optJSONObject(i) ?: return@mapNotNull null
            val start = range.optLong("startEpoch", 0L)
            val end = range.optLong("endEpoch", 0L)
            val runMinutes = range.optInt("minutes", 0).coerceAtLeast(0)
            if (start <= 0 || end <= start || runMinutes <= 0) return@mapNotNull null
            runCatching { AppUsageSession(
                formatter.format(Instant.ofEpochSecond(start)) + " – " +
                    formatter.format(Instant.ofEpochSecond(end)),
                formatChildDuration(runMinutes)
            ) }.getOrNull()
        }
        InternetUsageEntry(
            id = app,
            appName = app,
            iconKey = dashboardIconKey(app),
            durationMinutes = minutes,
            timeRange = if (sessions.size == 1) sessions.first().timeRange else "",
            count = row.optInt("sessions", 0).coerceAtLeast(0),
            sessions = sessions,
            hourlyMinutes = parseAppHourMinutes(row)
        )
    }
}

/**
 * 应用小时分布只能照抄 Hub 的 `apps[].hourlyMinutes`——那份是按分钟桶分摊出来的
 * 估算，不是逐应用测量，缺字段就没有这一列，绝不用总时长自己造。
 */
private fun parseAppHourMinutes(row: JSONObject): Map<Int, Int> {
    val minutes = LinkedHashMap<Int, Int>()
    when (val raw = row.opt("hourlyMinutes")) {
        is JSONArray -> (0 until raw.length()).forEach { i ->
            val item = raw.optJSONObject(i) ?: return@forEach
            val hour = item.optInt("hour", -1)
            if (hour in 0..23) minutes[hour] = item.optInt("minutes", 0).coerceAtLeast(0)
        }
        is JSONObject -> raw.keys().forEach { key ->
            val hour = key.toIntOrNull() ?: return@forEach
            if (hour in 0..23) minutes[hour] = raw.optInt(key, 0).coerceAtLeast(0)
        }
        else -> Unit
    }
    return minutes
}

/** 00:00–06:00 sessions, which 家长请注意 renders as concrete red time ranges. */
private fun parseLateNightWindows(rows: JSONArray?, zone: ZoneId): List<LateNightWindow> {
    if (rows == null) return emptyList()
    val formatter = DateTimeFormatter.ofPattern("HH:mm").withZone(zone)
    return (0 until rows.length()).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        val app = row.text("app", "name")
        val start = row.optLong("startEpoch", 0L)
        val end = row.optLong("endEpoch", 0L)
        val minutes = row.optInt("minutes", 0).coerceAtLeast(0)
        if (start <= 0L || end <= start || minutes <= 0) return@mapNotNull null
        runCatching {
            LateNightWindow(
                app = app,
                rangeText = formatter.format(Instant.ofEpochSecond(start)) + "–" +
                    formatter.format(Instant.ofEpochSecond(end)),
                minutes = minutes
            )
        }.getOrNull()
    }
}

/** 今天 / 昨天 / 周四 … for the 最近N天 bars. */

private fun childUsageDayLabel(isoDate: String, isToday: Boolean, fallback: String = "今天"): String {
    if (isToday) return fallback
    if (isoDate.isBlank()) return ""
    return runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate) ?: return@runCatching isoDate.takeLast(5)
        SimpleDateFormat("E", Locale.CHINA).format(parsed).removePrefix("星期")
    }.getOrDefault(isoDate.takeLast(5))
}

/** 设备总流量块；Hub 没发或全为零就不成立，返回 null 让卡片整体隐藏。 */
internal fun parseChildGuardTraffic(traffic: JSONObject?): ChildDeviceUsageReport? {
    if (traffic == null) return null
    val dailyArr = traffic.optJSONArray("daily") ?: JSONArray()
    val daily = (0 until dailyArr.length()).mapNotNull { i ->
        val item = dailyArr.optJSONObject(i) ?: return@mapNotNull null
        val date = item.optString("date", "")
        if (date.isBlank()) return@mapNotNull null
        DailyUsageItem(
            date = date,
            txBytes = item.optLong("txBytes", 0L),
            rxBytes = item.optLong("rxBytes", 0L),
            totalBytes = item.optLong("totalBytes", 0L)
        )
    }
    val report = ChildDeviceUsageReport(
        todayTxBytes = traffic.longOrNull("todayTxBytes") ?: traffic.optLong("txBytes", 0L),
        todayRxBytes = traffic.longOrNull("todayRxBytes") ?: traffic.optLong("rxBytes", 0L),
        todayTotalBytes = traffic.longOrNull("todayTotalBytes") ?: traffic.optLong("totalBytes", 0L),
        daily = daily
    )
    return report.takeIf { it.todayTotalBytes > 0L || it.todayTxBytes > 0L || it.todayRxBytes > 0L }
}
private fun JSONObject.data(): JSONObject = optJSONObject("data") ?: optJSONObject("capabilities") ?: this
/** 键不存在与值为 null 都算「服务器没说」，交给下面的 `*At` 返回 null。 */
private fun JSONObject.flag(key: String): Any? = if (!has(key) || isNull(key)) null else opt(key)
private fun boolAt(value: Any?): Boolean? = when (value) {
    is Boolean -> value
    is Number -> value.toInt() != 0
    is String -> value.trim().let { token ->
        if (token == "1" || token.equals("true", true)) true
        else if (token == "0" || token.equals("false", true)) false
        else null
    }
    else -> null
}
private fun intAt(value: Any?): Int? = when (value) {
    is Number -> value.toInt()
    is Boolean -> if (value) 1 else 0
    is String -> value.trim().toDoubleOrNull()?.toInt()
    else -> null
}
private fun longAt(value: Any?): Long? = when (value) {
    is Number -> value.toLong()
    is Boolean -> if (value) 1L else 0L
    is String -> value.trim().toDoubleOrNull()?.toLong()
    else -> null
}
private fun JSONObject.text(vararg keys: String): String = keys.firstNotNullOfOrNull { key -> flag(key)?.toString()?.trim()?.takeIf(String::isNotBlank) }.orEmpty()
private fun JSONObject.bool(vararg keys: String, default: Boolean = false): Boolean = keys.firstNotNullOfOrNull { boolAt(flag(it)) } ?: default
/** 缺字段与 0 是两回事：这三个 `*OrNull` 就是 §4 那条口径的落地点。 */
private fun JSONObject.boolOrNull(vararg keys: String): Boolean? = keys.firstNotNullOfOrNull { boolAt(flag(it)) }
private fun JSONObject.intOrNull(vararg keys: String): Int? = keys.firstNotNullOfOrNull { intAt(flag(it)) }
private fun JSONObject.longOrNull(vararg keys: String): Long? = keys.firstNotNullOfOrNull { longAt(flag(it)) }
private fun JSONObject.stringSet(vararg keys: String): Set<String> = keys.flatMap { key ->
    when (val v = opt(key)) { is JSONArray -> (0 until v.length()).mapNotNull { v.opt(it)?.toString()?.trim()?.takeIf(String::isNotBlank) }; is String -> v.split(',', ' ').map(String::trim).filter(String::isNotBlank); else -> emptyList() }
}.toSet()
private fun JSONObject.intSet(vararg keys: String): Set<Int> = keys.flatMap { key ->
    when (val v = opt(key)) { is JSONArray -> (0 until v.length()).mapNotNull { v.opt(it)?.toString()?.toIntOrNull() }; is String -> v.split(',', ' ').mapNotNull(String::toIntOrNull); else -> emptyList() }
}.toSet()
private fun JSONObject.weekdaySet(vararg keys: String): Set<Int> {
    val raw = keys.flatMap { key -> when (val value = opt(key)) {
        is JSONArray -> (0 until value.length()).mapNotNull { value.opt(it)?.toString()?.trim()?.lowercase() }
        is String -> value.split(',', ' ').map(String::trim).filter(String::isNotBlank).map { it.lowercase() }
        else -> emptyList()
    } }
    return raw.mapNotNull { it.toIntOrNull()?.takeIf { day -> day in 1..7 } ?: weekdayNumber(it).takeIf { day -> day in 1..7 } }.toSet()
}
private fun pathPart(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.toString()).replace("+", "%20")

/**
 * 反代（Lucky/nginx）超时回的是给浏览器看的一整页 HTML，它跟在 "HTTP 502: " 后面
 * 一起进了异常消息。这页东西对用户没有意义，还会把整屏撑坏，所以先剥掉再判。
 */
internal fun stripMarkupForDisplay(raw: String): String =
    raw.substringBefore('<').trim().trimEnd(':', ' ').trim()

private val httpStatusInText = Regex("""\bHTTP\s*(\d{3})\b""", RegexOption.IGNORE_CASE)

/** OkHttp 的自定义 DNS 解析不出来时，异常原文是「CustomDns@… returned no addresses for …」。 */
private val unresolvedHostText = Regex(
    "returned no addresses|unable to resolve host|name or service not known|no host found",
    RegexOption.IGNORE_CASE
)

internal fun Throwable.isUnresolvedHubHost(): Boolean =
    unresolvedHostText.containsMatchIn(message.orEmpty())

/** 公网穿透/反向代理回收空闲长连接时，OkHttp 复用旧连接会直接抛这些原文。 */
private val transientLinkText = Regex(
    "connection closed|connection reset|broken pipe|socket closed|stream was reset|" +
        "software caused connection abort|unexpected end of stream|eofexception|\\beof\\b",
    RegexOption.IGNORE_CASE
)

internal fun Throwable.isTransientHubLink(): Boolean =
    transientLinkText.containsMatchIn(message.orEmpty())

/** 值得「不报错、过几秒自己再试一次」的失败：路由器还在处理、DNS 打嗝、旧连接被回收。 */
internal fun Throwable.needsASilentRetry(): Boolean =
    this is ChildGuardPendingException || isUnresolvedHubHost() || isTransientHubLink()

internal fun Throwable.reportReadMessage(): String = when {
    this is java.net.SocketTimeoutException || this is java.io.InterruptedIOException ||
        message.orEmpty().contains("timeout", ignoreCase = true) ||
        message.orEmpty().contains("timed out", ignoreCase = true) -> "读取上网报告超时，请检查手机到 Hub 的连接"
    else -> userMessage()
}

internal fun Throwable.userMessage(): String {
    val raw = stripMarkupForDisplay(message.orEmpty())
    val lower = raw.lowercase()
    val status = (this as? HubHttpException)?.statusCode
        ?: httpStatusInText.find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    return when {
        isUnresolvedHubHost() -> "无法解析 Hub 域名，请检查手机网络或 DNS"
        "儿童上网统计暂不可用" in raw -> "儿童上网统计暂不可用，请稍后重试"
        status in 502..504 || "bad gateway" in lower || "gateway timeout" in lower ->
            "Hub 网关无响应，路由器可能还在处理，稍后自动重试"
        status == 500 || "internal server error" in lower -> "Hub 处理失败，请稍后重试"
        status == 404 || "not found" in lower -> "Hub 上找不到这台设备的守护数据"
        "timeout" in lower || "timed out" in lower -> "路由器响应超时，请检查路由器连接"
        status == 401 || "unauthorized" in lower || "bad hook token" in lower -> "身份凭证已失效，请重新连接 Hub"
        "connection refused" in lower || "failed to connect" in lower -> "无法连接 Hub，请检查网络"
        "stale command" in lower || "delivery timeout" in lower -> "路由器响应超时，请重试"
        // OkHttp 在连接被中途掐断时给的是这些英文（真机 2026-09-20 截图里就是
        // 「Software caused connection abort」「connection closed」原样糊在横幅上）。
        // 这类中断绝大多数发生在路由器还在写配置的窗口里，稍后自己会好。
        "software caused connection abort" in lower || "connection closed" in lower ||
            "connection reset" in lower || "broken pipe" in lower || "socket closed" in lower ||
            "stream was reset" in lower || "unexpected end of stream" in lower ||
            "eofexception" in lower || "canceled" in lower ->
            "和 Hub 的连接中断，路由器可能还在处理，稍后自动重试"
        "invalid plan id" in lower -> "计划标识无效"
        "invalid device uid" in lower -> "设备标识无效"
        "no router" in lower -> "未检测到关联路由器"
        raw.isBlank() -> "儿童守护请求失败"
        // 兜底也只说人话：英文异常原文对家长没有信息量，还会把横幅撑成一行代码。
        else -> if (raw.any { it.code > 127 }) raw.take(80) else "儿童守护请求失败，请稍后重试"
    }
}

internal fun childGuardDeviceKey(value: String): String {
    val trimmed = value.trim()
    val compact = trimmed.replace(Regex("[:.\\-\\s]"), "")
    return if (compact.length in setOf(12, 32) && compact.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
        if (compact.length == 32) compact.uppercase() else compact.lowercase()
    } else {
        trimmed
    }
}

internal fun sameChildGuardDevice(left: String, right: String): Boolean =
    childGuardDeviceKey(left).equals(childGuardDeviceKey(right), ignoreCase = true)

/** 中继在拿不到身份信息时回的就是这些占位串 —— 它们不是名字。 */
private val childGuardPlaceholderNames = listOf("受守护设备", "受保护设备", "LabProbe 设备", "未知设备")

/**
 * 设备名的最后一道，绝不把 32 位 UID 显示成名字：用户报的「设备名经常变成一长串
 * 字符」就是这条回退 —— 路由器那侧的名字偶尔是占位串，被拒绝后原代码拿 uid 顶上。
 * 有 MAC 就用它的尾号做区分，一个都没有才说「未命名设备」。
 */
internal fun childGuardDisplayName(
    candidates: List<String>,
    uid: String,
    macs: Set<String> = emptySet()
): String {
    val tail = macs.firstOrNull { it.length >= 5 }?.uppercase()?.takeLast(5)
    return childGuardRealName(candidates, uid)
        .ifBlank { if (tail != null) "未命名设备 · $tail" else "未命名设备" }
}

/** 路由器给的名字里第一个「像名字」的；一个都没有就回空串，由调用方决定怎么补。 */
internal fun childGuardRealName(candidates: List<String>, uid: String): String =
    candidates.map(String::trim).firstOrNull { candidate ->
        candidate.isNotBlank() &&
            childGuardPlaceholderNames.none { it.equals(candidate, ignoreCase = true) } &&
            !sameChildGuardDevice(candidate, uid)
    }.orEmpty()

internal fun ProtectedDeviceSummary.matchesChildGuardDevice(value: String): Boolean =
    sameChildGuardDevice(deviceId, value) || macAddresses.any { sameChildGuardDevice(it, value) }

/** Preview-only repository: it starts empty and only ever carries what the caller typed in. */
object FakeChildInternetRepository : ChildInternetRepository {
    override var state by mutableStateOf(
        ChildInternetOverviewState(false, emptyList(), ChildGuardCapabilities(true, true), loading = true)
    ); private set
    override fun refresh() = Unit
    override fun refreshOverview() = Unit
    override fun hydrateFromCache() = Unit
    override fun ensureDevice(deviceId: String, name: String, iconKey: String, accentArgb: Int) {
        if (state.devices.none { it.summary.deviceId == deviceId }) state = state.copy(devices = listOf(mockDevice(deviceId, name, iconKey, accentArgb)) + state.devices)
    }
    override fun setMasterEnabled(enabled: Boolean) { state = state.copy(masterEnabled = enabled) }
    override fun setDeviceBlocked(deviceId: String, blocked: Boolean, durationMinutes: Int?, onResult: (Result<Unit>) -> Unit) { state = state.copy(devices = state.devices.map { if (it.summary.deviceId == deviceId) it.copy(summary = it.summary.copy(status = if (blocked) GuardStatus.BLOCKED else GuardStatus.GUARDED)) else it }); onResult(Result.success(Unit)) }
    override fun setDevicePass(deviceId: String, preset: String, onResult: (Result<Unit>) -> Unit) { state = state.copy(devices = state.devices.map { if (it.summary.deviceId == deviceId) it.copy(summary = it.summary.copy(status = GuardStatus.GUARDED)) else it }); onResult(Result.success(Unit)) }
    override fun setDeviceDailyLimit(deviceId: String, minutes: Int, onResult: (Result<Unit>) -> Unit) { state = state.copy(devices = state.devices.map { if (it.summary.deviceId == deviceId) it.copy(usage = it.usage?.copy(dailyLimitMinutes = minutes.takeIf { m -> m > 0 })) else it }); onResult(Result.success(Unit)) }
    override fun savePlan(deviceId: String, plan: DeviceGuardPlan, onResult: (Result<Unit>) -> Unit) { val saved = plan.copy(id = plan.id.ifBlank { "preview-plan" }, configured = true, enabled = true); state = state.copy(devices = state.devices.map { if (it.summary.deviceId == deviceId) it.copy(plan = saved, plans = listOf(saved), summary = it.summary.copy(status = GuardStatus.GUARDED)) else it }); onResult(Result.success(Unit)) }
    override fun deletePlan(deviceId: String, planId: String, onResult: (Result<Unit>) -> Unit) { onResult(Result.success(Unit)) }
    override fun setPlanEnabled(deviceId: String, planId: String, enabled: Boolean, onResult: (Result<Unit>) -> Unit) { onResult(Result.success(Unit)) }
    override fun loadCandidates(onResult: (Result<List<ChildGuardDeviceCandidate>>) -> Unit) {
        onResult(Result.success(listOf(
            ChildGuardDeviceCandidate("aa:bb:cc:dd:ee:01", "192.168.1.101", "小明的手机", guarded = true, uid = "MOCK-PHONE", name = "华为 Mate60 手机"),
            ChildGuardDeviceCandidate("aa:bb:cc:dd:ee:02", "192.168.1.102", "iPad", guarded = false),
            ChildGuardDeviceCandidate("aa:bb:cc:dd:ee:03", "192.168.1.103", "客厅电视", guarded = false),
            ChildGuardDeviceCandidate("aa:bb:cc:dd:ee:04", "192.168.1.104", "书房电脑", guarded = false)
        )))
    }
    override fun addGuardDevice(mac: String, name: String, onResult: (Result<Unit>) -> Unit) {
        if (state.devices.none { it.summary.matchesChildGuardDevice(mac) }) {
            state = state.copy(devices = state.devices + mockDevice("candidate-$mac", name.ifBlank { "新设备" }, "phone", 0xFF2563EB.toInt()))
        }
        onResult(Result.success(Unit))
    }
    override fun removeGuardDevice(uid: String, onResult: (Result<Unit>) -> Unit) {
        state = state.copy(devices = state.devices.filterNot { it.summary.deviceId == uid })
        onResult(Result.success(Unit))
    }
    override fun loadUsageReport(deviceId: String, onResult: (Result<Unit>) -> Unit) = onResult(Result.success(Unit))
    override fun loadUsageForDate(deviceId: String, date: String, onResult: (Result<Unit>) -> Unit) =
        onResult(Result.success(Unit))
}

/** 乐观插入的设备只有身份字段：时长、深夜分钟、流量、提醒一律留空，等 Hub 的真实统计覆盖。 */
private fun mockDevice(id: String, name: String, icon: String, color: Int): ChildInternetDeviceState =
    ChildInternetDeviceState(
        summary = ProtectedDeviceSummary(id, name, icon, color, GuardStatus.UNRESTRICTED,
            appManagementSupported = true, experimentalAppControl = isExperimentalAppControlDevice(icon)),
        plan = DeviceGuardPlan(categories = childInternetCatalogCategories())
    )

/**
 * 可选应用清单来自路由器特征库的快照（`RdpiCatalogGenerated.kt`，由
 * `tools/gen_rdpi_catalog.py` 从 /usr/share/ndpi/db.default.json 生成）。
 * 只有特征库认得出的应用才可能被封，手写名单一定漏 —— 之前就是这样漏了
 * 抖音系列、QQ音乐和后来新增的米家那一批。
 */
internal fun childInternetCatalogCategories(allowedRdpiIds: Set<String>? = null, allowedAppIds: Set<String> = emptySet()) =
    rdpiCatalogCategories.map { (id, label) -> catalogCategory(id, label, allowedRdpiIds, allowedAppIds) }

private fun catalogCategory(id: String, label: String, allowed: Set<String>?, appIds: Set<String>): AppCategoryPlan {
    val baseEnabled = id in setOf("education", "media", "tools")
    val apps = rdpiCatalogApps.filter { it.categoryId == id }.mapIndexed { i, entry ->
        // 条目 id 用主特征编号而不是位置：目录会随固件增删，位置会变，编号不会。
        val selected = when {
            allowed == null -> baseEnabled || i < 2
            entry.name in appIds -> true
            else -> entry.indexes.any { it in allowed }
        }
        SelectableAppItem(
            id = entry.indexes.first(), name = entry.name, iconKey = dashboardIconKey(entry.name),
            selected = selected, rdpiIds = entry.indexes, note = entry.note
        )
    }
    return AppCategoryPlan(id, label, if (allowed == null) baseEnabled else apps.any { it.selected }, apps)
}

/** 界面名 -> 该应用全部 RDPI 编号；封禁要一次覆盖主特征和它的派生变体。 */
internal fun childInternetRdpiIds(name: String): Set<String> =
    rdpiCatalogApps.firstOrNull { it.name == name }?.indexes ?: emptySet()
/**
 * RDPI 中文名 -> 图标 key。内置图标包（assets/appicons）覆盖国内应用，
 * 其余回落 Homarr Dashboard Icons CDN（kebab-case 命名），两者都没有时用
 * 内置的"未识别应用图标"兜底，不再出现首字母色块。
 */
/** 派生名后缀（王者荣耀_login、优酷视频_weak_relation…）与主应用共用图标。 */
private val derivedAppNameSuffix = Regex("_(login|gaming|weak_relation|null_relation)$")

private fun dashboardIconKey(rawName: String): String {
    val name = rawName.replace(derivedAppNameSuffix, "")
    return when (name) {
    // 待补图：腾讯课堂 / 转转。
    // 没有内置图就不要写进映射表 —— 见 ChildInternetRepositoryTest.everyMappedIconKeyShipsBundledArtwork。
    "微信" -> "wechat"; "企业微信" -> "wecom"; "微信读书" -> "weread"; "微信视频号" -> "wechat-channels"
    "QQ" -> "qq"; "QQ音乐" -> "qq-music"; "QQ浏览器" -> "qq-browser"; "腾讯会议" -> "tencent-meeting"
    "腾讯视频" -> "tencent-video"; "哔哩哔哩" -> "bilibili"; "好看视频" -> "haokan-video"
    "抖音" -> "douyin"; "抖音系列" -> "douyin"; "快手" -> "kuaishou"; "小红书" -> "rednote"
    "爱奇艺" -> "iqiyi"; "优酷" -> "youku"; "优酷视频" -> "youku"; "芒果TV" -> "mango-tv"; "咪咕视频" -> "migu-video"
    "网易云音乐" -> "netease-music"; "酷我音乐" -> "kuwo-music"
    "喜马拉雅" -> "himalaya"; "喜马拉雅儿童" -> "himalaya"
    "百度" -> "baidu"; "百度贴吧" -> "baidu-tieba"; "贴吧" -> "baidu-tieba"; "百度网盘" -> "baidu-netdisk"; "百度地图" -> "baidu-map";
    "高德地图" -> "amap"; "腾讯地图" -> "tencent-map"; "夸克" -> "quark"; "UC浏览器" -> "uc-browser"
    "阿里云盘" -> "aliyunpan"; "迅雷" -> "xunlei"; "菜鸟" -> "cainiao"; "顺丰速运" -> "sf-express"; "顺丰速递" -> "sf-express"
    // 自建特征（rdpi 18-4-3-0）：官方库未明确归属的阿里基础设施流量。
    "阿里CDN" -> "alibaba"
    "微博" -> "weibo"; "知乎" -> "zhihu"; "豆瓣" -> "douban"; "Soul" -> "soul"
    "钉钉" -> "dingtalk"; "飞书" -> "feishu"; "WPS Office" -> "wps-office"
    "淘宝" -> "taobao"; "京东" -> "jingdong"; "拼多多" -> "pinduoduo"; "支付宝" -> "alipay"; "唯品会" -> "vipshop"
    "云闪付" -> "unionpay"
    "美团" -> "meituan"; "饿了么" -> "eleme"; "滴滴出行" -> "didi"
    "闲鱼" -> "goofish"; "得物" -> "dewu"
    "携程旅行" -> "ctrip"; "去哪儿旅行" -> "qunar"; "同程旅行" -> "tongcheng"; "马蜂窝" -> "mafengwo"
    "淘票票" -> "taopiaopiao"; "铁路12306" -> "railway-12306"; "大众点评" -> "dianping"
    // 应用商店走内置图标（用户提供的官方 logo），不依赖 CDN；
    // key 与官方特征库名一一对应。
    "华为应用商店" -> "huawei-app-store"; "小米应用商店" -> "xiaomi-app-store"
    "OPPO应用商店" -> "oppo-store"; "VIVO应用商店" -> "vivo-app-store"; "应用宝" -> "yyb"
    "酷安应用市场" -> "coolapk"; "酷安" -> "coolapk"; "App Store" -> "appstore"
    "Steam" -> "steam"; "Keep" -> "keep"; "虎扑" -> "hupu"; "IT之家" -> "ithome"; "雪球" -> "xueqiu"
    "番茄小说" -> "fanqie-novel"; "米游社" -> "mihoyo-bbs"; "瑞幸咖啡" -> "luckin"
    "王者荣耀" -> "honor-of-kings"; "中国建设银行" -> "ccb"; "今日头条" -> "toutiao"
    "豆包" -> "doubao"; "DeepSeek" -> "deepseek"
    // 儿童上网列表里会出现、但以前没有对应关系的应用：名字一律对齐 RDPI 特征库
    // 里的官方 name（中继按 `_` 截断派生名），否则落到 else 分支会变成中文 key，
    // 加载不到任何图。
    "微信支付" -> "wechat-pay"; "安全教育平台" -> "safety-education"
    "TP-LINK物联" -> "tp-link-iot"; "海尔智家" -> "haier-smart-home"
    "美的美居" -> "midea-meiju"; "小爱同学" -> "xiaoai"; "醒图" -> "xingtu"
    "西瓜视频" -> "xigua-video"; "番茄免费小说" -> "fanqie-novel"; "红果免费短剧" -> "hongguo-shortdrama"
    // 目录改成按特征库全量生成后新补的 logo。名字必须是库里的官方 name：
    // 快手在库里叫「快手系列」，写「快手」就永远匹配不上。
    "快手系列" -> "kuaishou"; "酷狗音乐" -> "kugou-music"; "微视" -> "tencent-weishi"
    "英雄联盟手游" -> "lol-mobile"; "搜狐视频" -> "sohu-video"; "百度翻译" -> "baidu-translate"
    "学习通" -> "xuexitong"; "中国银行" -> "bank-of-china"
    "多邻国" -> "duolingo"; "有道词典" -> "youdao-dict"; "YY" -> "yy"; "全球网测" -> "global-net-test"
    // 2026-09-21 补特征那一批：名字必须和下发到路由器的特征库 name 一字不差，
    // 否则界面上有图、列表里却是另一个应用。
    "UU远程" -> "uu-remote"; "360儿童卫士" -> "qihoo-kids-watch"
    "360智慧生活" -> "qihoo-smart-life"; "亲宝宝" -> "qinbaobao"
    // 「补充图标1」批次：这 11 款都在目录里，之前一张图都没有，全落到未识别图标。
    "TapTap" -> "taptap"; "中国农业银行" -> "abc-bank"; "中国工商银行" -> "icbc"
    "人人视频" -> "renren-video"; "使命召唤手游" -> "call-of-duty-mobile"
    "探探" -> "tantan"; "陌陌" -> "momo"; "花椒直播" -> "huajiao-live"
    "虎牙直播" -> "huya-live"; "苏宁易购" -> "suning"; "魅族应用商店" -> "meizu-app-store"
    "95美女秀" -> "95meinvxiu"; "PP视频" -> "pp-video"; "华为视频" -> "huawei-video"
    "南瓜电影" -> "pumpkin-film"; "瞩目" -> "zumu"
    "三角洲行动" -> "delta-force"; "山姆会员商店" -> "sams-club"; "菜鸟" -> "cainiao"
    "米家" -> "mijia"
    // 仓库里早就带着这些图，但一直没有名字映射，等于白装。
    "Kimi" -> "kimi"; "腾讯文档" -> "tencent-docs"; "金山文档" -> "kdocs"
    "美团外卖" -> "meituan-waimai"; "123云盘" -> "123pan"; "115网盘" -> "115-netdisk"
    // 两个私有云 App：特征库 2026-09-22 才补上（9-232-1-0 / 9-233-1-0），图配套。
    "绿联云" -> "ugreen-nas"; "飞牛私有云" -> "fnos"
    "爱回收" -> "aihuishou"; "不背单词" -> "bubei-danci"; "粉笔" -> "fenbi"
    "幕布" -> "mubu"; "i4Tools" -> "i4tools"; "Epic Games" -> "epic-games"
    "Xbox" -> "xbox"
    else -> name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "missing" }
    }
}
