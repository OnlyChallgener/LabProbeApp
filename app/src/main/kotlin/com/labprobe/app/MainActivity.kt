package com.labprobe.app

import com.labprobe.app.ui.design.LabActionIcons

import androidx.compose.foundation.interaction.MutableInteractionSource

import android.content.ClipData
import android.content.ContextWrapper
import android.app.Activity
import com.labprobe.app.feature.router.ipv6.Ipv6Screen
import com.labprobe.app.feature.assistant.AiFloatingPet
import com.labprobe.app.feature.assistant.AiApiClient
import com.labprobe.app.feature.assistant.AiNotifier
import com.labprobe.app.feature.assistant.AiNotice
import com.labprobe.app.feature.assistant.AiNotificationInboxStore
import com.labprobe.app.feature.assistant.planAiNotificationBatch
import com.labprobe.app.feature.assistant.AiSettingsStore
import com.labprobe.app.feature.assistant.AiSettingsScreen
import com.labprobe.app.feature.assistant.AiChatScreen
import com.labprobe.app.feature.assistant.AiUsageScreen
import com.labprobe.app.roaming.BssidSwitchEvent
import com.labprobe.app.roaming.RoamCandidateSnapshot
import com.labprobe.app.roaming.RoamImpactState
import com.labprobe.app.roaming.RoamPingAttempt
import com.labprobe.app.roaming.RoamProbeTarget
import com.labprobe.app.roaming.RoamWifiObservation
import com.labprobe.app.roaming.RoamingNetworkLayerEvent
import com.labprobe.app.roaming.RoamingProbeStats
import com.labprobe.app.roaming.RoamingSession
import com.labprobe.app.roaming.RoamingSessionInput
import com.labprobe.app.roaming.RoamingSessionSnapshot
import com.labprobe.app.roaming.RoamingWifiStats
import com.labprobe.app.roaming.WifiSampler
import com.labprobe.app.roaming.wifiBandOf
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.os.PowerManager
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.core.app.ActivityCompat
import android.net.Uri
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import com.labprobe.app.labCardCombinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.JSch
import com.jcraft.jsch.UIKeyboardInteractive
import com.jcraft.jsch.UserInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import org.json.JSONArray
import org.json.JSONObject
import android.graphics.Paint
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.FileDescriptor
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.net.URLEncoder
import java.util.Date
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlin.math.min

private const val DEFAULT_HUB = ""
private const val DEFAULT_DNS1 = "223.5.5.5"
private const val DEFAULT_DNS2 = "8.8.8.8"
private const val DEFAULT_TOKEN = ""
private val LAB_MENU_SURFACE = Color(0xFFF8FBFF)

// 首页专用视觉 token：保持页面渐变，但让卡片层级使用纯白、轻边框和较小圆角。
private val HomeCardShape = LabCoreSurface.CardShape
private val HomeSmallCardShape = LabCoreSurface.CompactShape
private val HomeInnerShape = LabCoreSurface.InnerShape
private val HomeCardBorder = LabCoreSurface.Border

object AppVersion {
    val NAME: String get() = BuildConfig.VERSION_NAME
    val CODE: Int get() = BuildConfig.VERSION_CODE
    const val GITHUB = "https://github.com/OnlyChallgener/LabProbeApp"
    val CHANGELOG: List<Pair<String, List<String>>>
        get() = listOf(
            "v$NAME build$CODE · 多 WAN、HTTPS 与官方账号测试版" to listOf(
                "统一 WAN 发现、逐线路网络详情、固件独立/叠加测速、NAT、原生 DDNS、端口映射及 UPnP 展示",
                "端口映射区分出接口与外部服务器 IP，防火墙读取固件完整接口列表，NAT 显示当前 WAN 类型",
                "新增 HTTPS 与证书独立页面，支持证书导入、更新、删除、到期提醒及事件同步",
                "修复 STUN 原生映射元数据回写、WireGuard 端点重试与握手状态误报",
                "官方账号继续支持内网 HTTP Hub；手机测速单方向封顶保持 10 秒，双 WAN 真机仍需验证"
            ),
            "v0.14.11 build355 · DDNS 与映射排版收尾" to listOf(
                "原生 DDNS 在固件不返回当前 IP 时显示真实最后更新时间，刷新失败保留缓存并不再误报连接异常",
                "手机测速单方向封顶调整为 10 秒",
                "STUN 同步显示骨架卡片不再白屏，路由器直连卡片补充简洁页脚",
                "IPv6 映射顶部统计缩小、筛选按钮收紧，外部标签与地址连续排列"
            ),
            "v0.14.10 build354 · 映射卡片与手机测速收尾" to listOf(
                "映射总览降低高度并补齐分隔线，卡片移除上行包/下行包，端口与地址连续展示",
                "STUN 卡片精简重复说明，UPnP 默认线路改为 AUTO/WAN 按钮，状态轮询降至 15/30 秒",
                "手机测速保存并恢复上次上下行曲线，单方向封顶调整为 8 秒",
                "Lucky 证书能力在切换连接和强制刷新后重新探测；原生 DDNS 进入页面时主动刷新"
            ),
            "v0.14.9 build353 · 映射、Webhook 与管理稳定性" to listOf(
                "IPv6 映射、端口映射与 UPnP 页面重设计：保留真实运行状态，五项运行统计常显，零值照实显示，缺失指标明确降级",
                "收藏夹按 IP、内部端口与传输协议精确匹配服务，同一台 NAS 上的 SSH、Lucky、Plex 不再互相覆盖",
                "Webhook 接收地址独立配置，HOOK_TOKEN 使用安全存储并默认掩码，不再回退使用 APP_TOKEN",
                "Lucky 证书下载、反代管理、DDNS 新固件适配与实时网速单位修正，提升异常恢复与数据一致性"
            ),
            "v0.14.8 build352 · 手机测速节点探测修正" to listOf(
                "节点预探测从裸 TCP 改为与实测完全相同的 HTTP 请求：只放 SYN 不放应用数据的节点会被直接淘汰，不会选中后立刻失败",
                "广州等节点在当前出口 TCP 能握手但 HTTP 不通时，自动换到真正可用的节点"
            ),
            "v0.14.7 build351 · 手机测速回归修复" to listOf(
                "手机测速完全走本机网络：节点发现不再跟着 Hub / 工作区变化重新拉取，也不使用路由器测速的任何前置状态",
                "节点只剩一个时自动补齐公共节点清单：服务端按出口推荐的节点仍排在最前，手动选择保留",
                "节点探测全部无响应时直接给出可操作的原因，失败状态留在页面上，不覆盖上次成绩",
                "单方向 15 秒封顶（含 2 秒预热），至少 8 秒有效采样；改为判断相邻 3 秒窗口均速是否还在明显变化，正常约 10–12 秒完成"
            ),
            "v0.14.6 build350 · 手机测速采样与停止逻辑" to listOf(
                "上行速率改按 1 秒滑动窗口计算：原先 250ms 字节差被内核发送缓冲的攒满/排空切成规律锯齿，峰值 178Mbps 明显高于均速就是这个采样口径造成的",
                "上行连接发送缓冲收窄到 64KB，让写入速度贴近真实链路吞吐，不丢真实网络波动",
                "上下行都按至少 8 秒有效采样判断停止，25 秒上限只算预热之后的时长；下载与上传各自独立计时",
                "预热 2 秒不画不入均速；正式段即使瞬时为 0 也照实记录，X 轴改用引擎实测有效时长",
                "仪表测速中显示实时速率，该方向结束后保留正式采样的均速，峰值单独显示"
            ),
            "v0.14.5 build349 · 测速时间轴校正" to listOf(
                "SSH 逐秒核对固件日志后确认：路由器每 100ms 上报一个速率点（每秒 10 个），之前按 1 点/秒换算导致时间轴每次轮询跳增十几秒",
                "80 点左右的曲线现在显示为约 8 秒，与实际单方向测速时长一致；APP 每秒轮询一次，时间轴也只前进 1 秒",
                "时间轴按完整采样窗口计算（N 个点覆盖 N × 间隔），整秒四舍五入显示"
            ),
            "v0.14.4 build348 · 测速曲线与隧道状态修正" to listOf(
                "测速曲线的 X 轴改用真实采样时钟：手机按 250ms 一点，不再拿点数推算秒数",
                "隐藏 Y 轴数字与竖线，改按 P90 自适应缩放并带过渡动画，孤立尖峰不再压平整条曲线",
                "绘图区去掉左侧预留宽度并加高，线宽降到 1.5dp，网格与面积填充同步减淡",
                "路由器侧曲线与仪表直接使用固件上报的原始序列，不在本地重采样",
                "手机测速仪表按阶段切换：下载中显示实时值，该段结束后转为均速并保留",
                "右上角路由器图片换成无线信号图标",
                "修复 WireGuard 已连上却显示未连接：进程被回收后按隧道服务是否还在把状态认回来",
                "儿童上网设备页「更新于 / 刷新」那行改成紧凑文本，去掉标签下的多余空白"
            ),
            "v0.14.3 build347 · 原生 DDNS 服务商补齐与瀑布式选择" to listOf(
                "新增 DDNS 记录时不再只给阿里云 / DNSPod / No-IP 三项：按设备能力判定表单类型，直接给出固件支持的 9 个服务商",
                "服务商改成就地展开的瀑布式下拉：选中项浅青底 + 勾选标记，其余项细线分隔",
                "LabProbe DDNS 的服务商选择同步换成同一种展开方式",
                "记录卡片按设备能力显示中文服务商名，不再出现 aliyun.com 这种原始串",
                "新固件的记录卡片记录类型显示 A / AAAA / TXT，不再是 IPv4 / IPv6"
            ),
            "v0.14.2 build346 · 儿童上网页排版收紧" to listOf(
                "顶栏补上居中的「儿童上网」标题，返回与添加按钮分列两侧",
                "顶部守护卡缩矮约三成：插画 104dp → 78dp，字号与内边距同步收紧",
                "今日总时长数字 27sp → 20sp，不再折行成「…分 / 钟」",
                "设备卡进度条右侧写明分母（默认 8小时，配了额度显示真实额度），进度条随之变短",
                "设备卡整体收紧：图标 40dp → 32dp，行距与内边距压到 4dp/8dp"
            ),
            "v0.14.1 build345 · 每日上网时长上限" to listOf(
                "上网计划页新增「每日上网时长」：可设 30 分钟到 6 小时，也可设回不限",
                "额度存在 Hub 侧，配了限额后设备卡按真实额度算百分比并显示分母",
                "只做记录与显示，不会自动断网；没配额度时进度条仍按 8 小时参考值折算",
                "没有排上网时段时也能设置额度，不会被空状态挡住入口"
            ),
            "v0.14.0 build344 · 儿童上网守护视觉升级" to listOf(
                "概览卡改为浅蓝渐变卡并加入儿童守护插画，在线 / 离线 / 待确认分开统计",
                "新增今日上网统计卡：今日总时长、较昨日变化与 24 小时分时段柱状图",
                "总时长与小时桶按各设备上网报告合并，柱状图之和恒等于今日总时长",
                "昨日缺少任一设备记录时不显示变化值，不用不完整数据编造对比",
                "全设备上网计划增加已开启 / 已暂停 / 正在同步状态标签"
            ),
            "v0.13.100 build343 · 连接稳定性与能力探测修复" to listOf(
                "儿童守护读取请求遇到旧连接被回收时自动换新连接重试，不再频繁提示「和 Hub 的连接中断」",
                "单台设备上网报告补抓失败只在设备卡片提示，不再点亮整屏红色横幅",
                "切换路由器后重新探测功能能力，不再沿用上一台的 WireGuard / DDNS / 防火墙显隐",
                "固件 DDNS 协议按设备隔离，切换路由器不会串用新固件表单",
                "DDNS 页在能力加载期间不再出现页签跳动"
            ),
            "v0.13.99 build342 · 复制格式与报告刷新修复" to listOf(
                "STUN 的 HTTPS 规则复制自动带 https://，可直接粘贴到浏览器",
                "未知服务类型不再显示无效快捷操作",
                "上网报告区分前台轮询与手动刷新，设备重新上线后能立即读到新数据",
                "全量单元测试 530 项通过"
            ),
            "v0.13.98 build341 · 固件 DDNS 适配与网速换算" to listOf(
                "路由器原生 DDNS 适配新固件：新增腾讯云 API3、花生壳、DynDNS、华为云等服务商",
                "固件 DDNS 支持 TXT 解析：可配置记录类型、DNS 托管域、区域、TXT 模板与外部端口",
                "按服务商能力开放 A / AAAA / TXT 记录类型，旧固件保持原有表单",
                "WireGuard、固件 DDNS、WEB 防火墙按设备探测能力显隐，接入时探测一次并持久化",
                "修复终端列表实时网速多 8 倍：bit/s 正确换算为 byte/s 后显示"
            ),
            "v0.13.97 build340 · 同步恢复与状态排版" to listOf(
                "完整同步增加总时限，避免弱网下长时间占用刷新",
                "上网报告区分未同步与当日暂无记录",
                "IPv4、IPv6 连接数移到路由器卡片下方，完整显示数值",
                "收紧上网报告与解除守护弹窗留白"
            )
        )
}

private val LabMaterialTypography: Typography = Typography(
    displayLarge = LabTypography.Metric.copy(fontSize = 48.sp, lineHeight = 52.sp),
    displayMedium = LabTypography.Metric,
    displaySmall = LabTypography.CompactMetric,
    headlineLarge = LabTypography.AppTitle,
    headlineMedium = LabTypography.PageTitle,
    headlineSmall = LabTypography.CardTitle,
    titleLarge = LabTypography.PageTitle,
    titleMedium = LabTypography.CardTitle,
    titleSmall = LabTypography.SectionTitle,
    bodyLarge = LabTypography.Body,
    bodyMedium = LabTypography.Body,
    bodySmall = LabTypography.Supporting,
    labelLarge = LabTypography.Button,
    labelMedium = LabTypography.Supporting,
    labelSmall = LabTypography.Caption
)

class MainActivity : ComponentActivity() {
    private var consumedNotificationKey: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = AppPrefs(this)
        // Router and Agent preload starts after the Hub confirms the active workspace.
        applyLabProbeSystemBars()
        consumedNotificationKey = savedInstanceState?.getString("consumed_notification_key")
        intent?.let { incoming ->
            if (savedInstanceState == null || incoming.dataString != consumedNotificationKey) {
                consumeNotificationIntent(incoming)
            }
        }
        setContent { LabProbeApp(prefs) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeNotificationIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("consumed_notification_key", consumedNotificationKey)
        super.onSaveInstanceState(outState)
    }

    private fun consumeNotificationIntent(incoming: Intent) {
        val notificationKey = incoming.dataString
        if (!notificationKey.isNullOrBlank() && notificationKey == consumedNotificationKey) return
        val requested = notificationRoute(incoming.getStringExtra("navigate_route"))
        val eventHubKey = incoming.getStringExtra("event_hub_key").orEmpty()
        val prefs = AppPrefs.current(this)
        val wrongEventHub = requested in setOf("events", "devices", "device_detail") && eventHubKey.isNotBlank() &&
            eventHubKey != eventNotificationScopeDigest("${prefs.hub.trimEnd('/')}#${prefs.token.trim()}")
        if (wrongEventHub) {
            Toast.makeText(this, "此通知来自其他 Hub，请切换到对应连接查看事件", Toast.LENGTH_LONG).show()
        } else if (requested != null) {
            AppNavigator.pendingAiNotice = if (requested == "ai_chat") {
                incoming.getStringExtra("ai_notice_content")?.let { content ->
                    AiNotice(
                        id = incoming.getStringExtra("ai_notice_id").orEmpty(),
                        title = incoming.getStringExtra("ai_notice_title").orEmpty(),
                        content = content,
                        hubKey = incoming.getStringExtra("ai_notice_hub_key").orEmpty(),
                    )
                }
            } else null
            AppNavigator.pendingDeviceMac = if (requested == "device_detail") {
                incoming.getStringExtra("device_mac")?.let(::cleanMac)?.takeIf(::isValidMac)
            } else null
            AppNavigator.pendingRoute = requested
        }
        consumedNotificationKey = notificationKey
        // Consumed extras must not reopen a notice when the Activity is recreated.
        listOf("navigate_route", "ai_notice_id", "ai_notice_title", "ai_notice_content", "ai_notice_hub_key", "event_hub_key", "device_mac")
            .forEach(incoming::removeExtra)
    }

}

/** Route requested from outside the composable tree (e.g. notification tap). */
object AppNavigator {
    var pendingRoute by mutableStateOf<String?>(null)
    var pendingAiNotice by mutableStateOf<AiNotice?>(null)
    var pendingDeviceMac by mutableStateOf<String?>(null)
}

internal fun notificationRoute(requested: String?): String? = requested?.takeIf {
    it in setOf("home", "devices", "device_detail", "events", "daily", "settings", "ai_chat")
}

/** Maps assistant clientAction route names to app route strings. */
private fun mapAssistantRoute(route: String): String = when (route) {
    "home", "network_health", "devices", "tools", "favorites", "settings", "ai_chat" -> route
    "health_score" -> "network_health"
    "router_status", "trend", "network_trend", "router_trend" -> "router_status"
    "router" -> "router_settings"
    "wireguard" -> "tool_wireguard"
    "stun" -> "tool_stun"
    "portmap" -> "tool_portmap"
    "ipv6" -> "tool_router_ipv6"
    "ddns" -> "tool_router_ddns"
    "nat" -> "tool_nat"
    "tcp_peak" -> "tool_tcp_peak"
    "wol" -> "wol"
    else -> "home"
}

fun Activity.applyLabProbeSystemBars() {
    // build116：固定浅色模式，页面背景绘制到状态栏后面，避免系统栏与页面出现硬分界线。
    runCatching { androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false) }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.rgb(248, 251, 255)
    }
    runCatching {
        val controller = androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            controller.isAppearanceLightNavigationBars = true
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        var flags = window.decorView.systemUiVisibility or android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            flags = flags or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        window.decorView.systemUiVisibility = flags
    }
}

class AppPrefs(context: Context, val workspaceId: String = DEFAULT_ROUTER_WORKSPACE_ID) {
    companion object {
        fun current(context: Context): AppPrefs = AppPrefs(context, RouterWorkspaceStore.activeWorkspaceId(context))

        private const val CAP_FINGERPRINT_KEY = "router.capabilities.fingerprint"
        private const val CAP_SNAPSHOT_KEY = "router.capabilities.snapshot"
    }

    internal val appContext: Context = context.applicationContext
    internal val context: Context get() = appContext
    private val globalSp: SharedPreferences = appContext.getSharedPreferences("labprobe", Context.MODE_PRIVATE)
    private val secureTokenStore = SecureTokenStore(context)
    private val secureHookTokenStore = SecureHookTokenStore(context)
    private val secureSshPasswordStore = SecureSshPasswordStore(context)
    private var scopedSpName = ""
    private var scopedSp: SharedPreferences? = null
    private var scopedTokenRoot = ""
    private var scopedTokenStore: SecureWorkspaceStringStore? = null
    private var scopedHookRoot = ""
    private var scopedHookStore: SecureWorkspaceStringStore? = null
    private var scopedSshRoot = ""
    private var scopedSshStore: SecureWorkspaceStringStore? = null

    private fun usesLegacyDefault(): Boolean = workspaceId == DEFAULT_ROUTER_WORKSPACE_ID

    private val globalHubRoot: String
        get() = normalizeHubBaseUrl(globalSp.getString("hub", DEFAULT_HUB) ?: DEFAULT_HUB)

    /**
     * 这个工作区绑在哪台 Hub 上 —— 从跨工作区表里查，不能从 `sp` 里查：
     * 文件名正是由它决定的，从 `sp` 读就成了「先知道文件才能知道开哪个文件」。
     */
    private val boundHubRoot: String
        get() {
            RouterWorkspaceStore.hubRootOf(appContext, workspaceId)
                .takeIf { it.isNotBlank() }?.let { return it }
            if (usesLegacyDefault()) return globalHubRoot
            // 非默认工作区绑定为空 = 没配过 Hub，绝不能回落全局 Hub：
            // 0.13.75 就是在这里把 BE72 的数据套进了 BE50 的壳。
            // 一次性迁移：旧版工作区文件名不含 hubRoot，从那里把 hub 读回来落绑定。
            val legacy = RouterWorkspaceStore.legacyFileHubRoot(appContext, workspaceId)
            if (legacy.isNotBlank()) RouterWorkspaceStore.bindHubRoot(appContext, workspaceId, legacy)
            return normalizeHubBaseUrl(legacy)
        }

    private val sp: SharedPreferences
        @Synchronized get() {
            if (usesLegacyDefault()) return globalSp
            val name = routerWorkspacePreferencesName(workspaceId, boundHubRoot)
            if (scopedSpName != name || scopedSp == null) {
                scopedSp = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)
                scopedSpName = name
            }
            return scopedSp!!
        }

    /** Scope the persisted capability snapshot to this router connection. */
    fun routerCapabilitiesFingerprint(): String = listOf(
        hub.trim().trimEnd('/'), token, workspaceId,
        RouterWorkspaceStore.connectionEpoch.toString()
    ).joinToString("|")

    @Synchronized
    fun loadRouterCapabilities(fingerprint: String): RouterCapabilities? {
        val prefs = sp
        if (prefs.getString(CAP_FINGERPRINT_KEY, "") != fingerprint) return null
        return RouterCapabilities.fromJson(prefs.getString(CAP_SNAPSHOT_KEY, null))
    }

    @Synchronized
    fun saveRouterCapabilities(fingerprint: String, capabilities: RouterCapabilities) {
        sp.edit()
            .putString(CAP_FINGERPRINT_KEY, fingerprint)
            .putString(CAP_SNAPSHOT_KEY, capabilities.toJson().toString())
            .apply()
    }

    @Synchronized
    private fun workspaceTokenStore(): SecureWorkspaceStringStore {
        val root = boundHubRoot
        if (scopedTokenStore == null || scopedTokenRoot != root) {
            scopedTokenStore = SecureWorkspaceStringStore(appContext, workspaceId, root, purpose = "hub_token")
            scopedTokenRoot = root
        }
        return scopedTokenStore!!
    }

    @Synchronized
    private fun workspaceHookTokenStore(): SecureWorkspaceStringStore {
        val root = boundHubRoot
        if (scopedHookStore == null || scopedHookRoot != root) {
            scopedHookStore = SecureWorkspaceStringStore(appContext, workspaceId, root, purpose = "hook_token")
            scopedHookRoot = root
        }
        return scopedHookStore!!
    }

    @Synchronized
    private fun workspaceSshStore(): SecureWorkspaceStringStore {
        val root = boundHubRoot
        if (scopedSshStore == null || scopedSshRoot != root) {
            scopedSshStore = SecureWorkspaceStringStore(appContext, workspaceId, root, purpose = "ssh_password")
            scopedSshRoot = root
        }
        return scopedSshStore!!
    }

    init {
        if (usesLegacyDefault()) {
            if (!sp.getBoolean("deprecated_hook_token_cleared_v1", false)) {
                clearDeprecatedHookToken(context)
                sp.edit().putBoolean("deprecated_hook_token_cleared_v1", true).apply()
            }
            val legacy = sp.getString("token", "").orEmpty().trim()
            if (legacy.isNotBlank() && secureTokenStore.get().isBlank()) secureTokenStore.set(legacy)
            if (sp.contains("token")) sp.edit().remove("token").apply()
            val legacySshPassword = sp.getString("ssh_password", "").orEmpty()
            if (legacySshPassword.isNotBlank() && secureSshPasswordStore.get().isBlank()) {
                secureSshPasswordStore.set(legacySshPassword)
            }
            if (sp.contains("ssh_password")) sp.edit().remove("ssh_password").apply()
        }
    }
    var hubRoot: String
        get() = if (usesLegacyDefault()) hubChannelRoot(globalHubRoot) else boundHubRoot
        set(v) {
            val clean = normalizeHubBaseUrl(v)
            if (usesLegacyDefault()) {
                if (clean != hubRoot) {
                    globalSp.edit().putString("hub", clean).apply()
                    RouterWorkspaceStore.hubConnectionChanged()
                }
            } else {
                RouterWorkspaceStore.bindHubRoot(appContext, workspaceId, clean)
            }
        }
    var routerHubId: String
        get() = when {
            usesLegacyDefault() -> sp.getString("router_hub_id_v1", "").orEmpty().ifBlank { hubChannelId(globalHubRoot) }
            workspaceId.startsWith("local_") -> sp.getString("router_hub_id_v1", "").orEmpty()
            else -> workspaceId
        }
        set(v) {
            if (usesLegacyDefault() || workspaceId.startsWith("local_"))
                sp.edit().putString("router_hub_id_v1", v.trim().lowercase(Locale.ROOT)).apply()
        }
    /**
     * 这个工作区在 Hub 那一侧的真实标识（列表行的 serverRouterId）。
     * 存它是为了校验能脱离「路由器叫什么名字」——名字会被用户改，通道身份不会。
     */
    var hubServerRouterId: String
        get() = sp.getString("hub_server_router_id_v1", "").orEmpty()
        set(v) = sp.edit().putString("hub_server_router_id_v1", v.trim()).apply()
    var hub: String
        get() {
            // 本机自建卡片代表一台独立 Hub：没填路由标识时就走根地址（单路由 Hub 就在根上）；
            // 填了就必须带上 /r/<id>，否则合并前端说不出这台卡片要哪一台，只会收到 400。
            if (workspaceId.startsWith("local_"))
                return withHubChannel(sp.getString("hub", "").orEmpty(), routerHubId)
            if (usesLegacyDefault()) {
                val explicitRoute = routerHubId
                if (explicitRoute.isNotBlank()) return withHubChannel(hubRoot, explicitRoute)
                val legacyId = RouterWorkspaceStore.legacyServerId(appContext, hubRoot)
                val currentId = RouterWorkspaceStore.serverDefaultId(appContext, hubRoot)
                RouterWorkspaceStore.confirmedBasePath(appContext, hubRoot, legacyId)?.let { path ->
                    return hubChannelRoot(hubRoot) + path
                }
                return if (legacyId.isNotBlank() && currentId.isNotBlank() && legacyId != currentId)
                    withHubChannel(hubRoot, legacyId) else hubRoot
            }
            val explicitHub = sp.getString("hub", "").orEmpty().trim()
            if (explicitHub.isNotBlank()) return withHubChannel(explicitHub, routerHubId)
            // 本机刚新建、还没绑定到任何服务端 routerId 的草稿：它没有可连的地址。
            // 让它继承全局 Hub 根地址的话，App 会拿着另一台路由的令牌往这个地址上打。
            if (workspaceId.startsWith("local_") && routerHubId.isBlank()) return ""
            return if (routerHubId.isNotBlank()) withHubChannel(hubRoot, routerHubId) else hubRoot
        }
        set(v) {
            // 存的一律是根地址：通道段由 routerHubId 在读的时候现拼，填两次不会叠成 /r/a/r/a。
            val clean = hubChannelRoot(v)
            sp.edit().putString("hub", clean).apply()
            if (usesLegacyDefault()) {
                hubRoot = clean
            }
        }
    /** Move a verified physical router onto its registered channel, retaining the old scope for rollback. */
    internal fun attachRegisteredRouter(root: String, serverId: String, managementToken: String) {
        require(workspaceId.startsWith("local_"))
        val oldHub = hub
        val oldToken = token
        val oldSsh = sshPassword
        val values = sp.all.toMap()
        val cleanRoot = hubChannelRoot(root)
        if (hubChannelRoot(hubRoot) != cleanRoot) {
            hubRoot = cleanRoot
            val editor = sp.edit()
            values.forEach { (key, value) ->
                when (value) {
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
            editor.commit()
        }
        hub = cleanRoot
        routerHubId = serverId.lowercase(java.util.Locale.ROOT)
        hubServerRouterId = routerHubId
        val nextToken = managementToken.ifBlank { oldToken }
        if (nextToken != token) token = nextToken
        if (oldSsh.isNotBlank() && oldSsh != sshPassword) sshPassword = oldSsh
        if (oldHub != hub && RouterWorkspaceStore.activeWorkspaceId(appContext) == workspaceId)
            RouterWorkspaceStore.hubConnectionChanged()
    }
    var token: String
        get() = if (usesLegacyDefault())
            secureTokenStore.get().ifBlank { DEFAULT_TOKEN }
            else workspaceTokenStore().get().ifBlank { sp.getString("token", "").orEmpty() }
        set(v) {
            val clean = v.trim()
            if (usesLegacyDefault()) {
                val changed = clean != token
                secureTokenStore.set(clean)
                if (changed) RouterWorkspaceStore.hubConnectionChanged()
            } else {
                workspaceTokenStore().set(clean)
                sp.edit().putString("token", clean).apply()
            }
        }
    var hookToken: String
        get() = if (usesLegacyDefault()) secureHookTokenStore.get() else workspaceHookTokenStore().get()
        set(v) {
            val clean = v.trim()
            if (usesLegacyDefault()) secureHookTokenStore.set(clean) else workspaceHookTokenStore().set(clean)
        }
    var hubDns: String
        get() = if (usesLegacyDefault()) {
            globalSp.getString("hub_dns", DEFAULT_DNS1) ?: DEFAULT_DNS1
        } else {
            sp.getString("hub_dns", globalSp.getString("hub_dns", DEFAULT_DNS1) ?: DEFAULT_DNS1) ?: DEFAULT_DNS1
        }
        set(v) {
            val clean = v.trim()
            sp.edit().putString("hub_dns", clean).apply()
            if (usesLegacyDefault()) {
                globalSp.edit().putString("hub_dns", clean).apply()
                RouterWorkspaceStore.hubConnectionChanged()
            }
        }
    var autoRefresh: String get() = "实时"
        set(v) = sp.edit().putString("auto_refresh", v).apply()
    var ignoredUpdateCode: Int get() = sp.getInt("ignored_update_code", 0)
        set(v) = sp.edit().putInt("ignored_update_code", v).apply()
    var lastUpdateCheckAt: Long get() = sp.getLong("last_update_check_at", 0L)
        set(v) = sp.edit().putLong("last_update_check_at", v).apply()
    var agentUpdateInfoJson: String get() = sp.getString("agent_update_info_v1", "") ?: ""
        set(v) = sp.edit().putString("agent_update_info_v1", v).apply()
    var agentUpdateMessage: String get() = sp.getString("agent_update_message_v1", "") ?: ""
        set(v) = sp.edit().putString("agent_update_message_v1", v).apply()

    var homeOrder: String get() = sp.getString("home_order", "score,mini,router,exit,vpn,devices,today") ?: "score,mini,router,exit,vpn,devices,today"
        set(v) = sp.edit().putString("home_order", v).apply()
    var toolSectionOrder: String get() = sp.getString("tool_section_order", "net,public,device") ?: "net,public,device"
        set(v) = sp.edit().putString("tool_section_order", v).apply()
    var privacyMode: Boolean get() = sp.getBoolean("privacy_mode", false)
        set(v) = sp.edit().putBoolean("privacy_mode", v).apply()
    var favoriteShortcutsJson: String get() = sp.getString("favorite_shortcuts_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("favorite_shortcuts_v1", v).apply()
    var favoriteSourceResetVersion: Int get() = sp.getInt("favorite_source_reset_version", 0)
        set(v) = sp.edit().putInt("favorite_source_reset_version", v).apply()
    var favoriteNetworkMode: String get() = sp.getString("favorite_network_mode", "lan") ?: "lan"
        set(v) = sp.edit().putString("favorite_network_mode", v).apply()
    /** WireGuard profile metadata only. Private keys are stored separately in Android Keystore. */
    var wireGuardProfilesJson: String get() = sp.getString("wireguard_profiles_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("wireguard_profiles_v1", v).apply()
    var wireGuardActiveProfileId: String get() = sp.getString("wireguard_active_profile_v1", "") ?: ""
        set(v) = sp.edit().putString("wireguard_active_profile_v1", v.trim()).apply()
    /** Router LAN IPv4 as reported by the Hub; used to derive the tunnel's home route. */
    var wgHomeLanIpv4: String get() = sp.getString("wg_home_lan_ipv4_v1", "") ?: ""
        set(v) = sp.edit().putString("wg_home_lan_ipv4_v1", v.trim()).apply()
    /** Offline fallback for the router-tunnel cleanup panel: last successful peer list. */
    var wgRouterPeersJson: String get() = sp.getString("wg_router_peers_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("wg_router_peers_v1", v).apply()
    var wgRouterPeersAt: Long get() = sp.getLong("wg_router_peers_at_v1", 0L)
        set(v) = sp.edit().putLong("wg_router_peers_at_v1", v).apply()
    var routerLanUrl: String get() = sp.getString("router_lan_url_v1", "") ?: ""
        set(v) = sp.edit().putString("router_lan_url_v1", v.trim()).apply()
    var routerWanUrl: String get() = sp.getString("router_wan_url_v1", "") ?: ""
        set(v) = sp.edit().putString("router_wan_url_v1", v.trim()).apply()
    var routerDisplayName: String get() = sp.getString("router_display_name_v1", "") ?: ""
        set(v) = sp.edit().putString("router_display_name_v1", v.trim()).apply()
    var routerUsername: String get() = sp.getString("router_username_v1", "admin") ?: "admin"
        set(v) = sp.edit().putString("router_username_v1", v.trim()).apply()
    var routerPassword: String get() = sp.getString("router_password_v1", "") ?: ""
        set(v) = sp.edit().putString("router_password_v1", v).apply()
    var routerPasswordConfigured: Boolean get() = routerPassword.isNotBlank() || sp.getBoolean("router_pwd_configured_v1", false)
        set(v) = sp.edit().putBoolean("router_pwd_configured_v1", v).apply()
    var certificateExpiryJson: String get() = sp.getString("certificate_expiry_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("certificate_expiry_v1", v).apply()
    var certificateReminderKeysJson: String get() = sp.getString("certificate_reminder_keys_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("certificate_reminder_keys_v1", v).apply()
    var certificateEventKeysJson: String get() = sp.getString("certificate_event_keys_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("certificate_event_keys_v1", v).apply()
    var webhookPortOverridesJson: String get() = sp.getString("webhook_port_overrides_v1", "{}") ?: "{}"
        set(v) = sp.edit().putString("webhook_port_overrides_v1", v).apply()
    var webhookRemarkOverridesJson: String get() = sp.getString("webhook_remark_overrides_v1", "{}") ?: "{}"
        set(v) = sp.edit().putString("webhook_remark_overrides_v1", v).apply()
    var webhookCustomEnabled: Boolean get() = sp.getBoolean("webhook_custom_enabled_v1", false)
        set(v) = sp.edit().putBoolean("webhook_custom_enabled_v1", v).apply()
    var webhookCustomUrl: String get() = sp.getString("webhook_custom_url_v1", "").orEmpty()
        set(v) = sp.edit().putString("webhook_custom_url_v1", sanitizeWebhookBaseUrl(v)).apply()
    /** Last good 儿童上网 usage payload per device uid, so the page opens with data instead of blank. */
    var childGuardUsageCacheJson: String get() = sp.getString("child_guard_usage_cache_v1", "{}") ?: "{}"
        set(v) = sp.edit().putString("child_guard_usage_cache_v1", v).apply()

    fun getWebhookPortOverride(key: String): String {
        return try {
            val obj = JSONObject(webhookPortOverridesJson)
            obj.optString(key.lowercase(Locale.getDefault()).trim(), "")
        } catch (_: Exception) { "" }
    }

    fun setWebhookPortOverride(key: String, port: String) {
        val cleanKey = key.lowercase(Locale.getDefault()).trim()
        if (cleanKey.isBlank()) return
        try {
            val obj = JSONObject(webhookPortOverridesJson)
            if (port.isBlank()) {
                obj.remove(cleanKey)
            } else {
                obj.put(cleanKey, port.trim())
            }
            webhookPortOverridesJson = obj.toString()
        } catch (_: Exception) {
            val obj = JSONObject()
            if (port.isNotBlank()) obj.put(cleanKey, port.trim())
            webhookPortOverridesJson = obj.toString()
        }
    }

    fun getWebhookRemarkOverride(key: String): String {
        return try {
            val obj = JSONObject(webhookRemarkOverridesJson)
            obj.optString(key.lowercase(Locale.getDefault()).trim(), "")
        } catch (_: Exception) { "" }
    }

    fun setWebhookRemarkOverride(key: String, remark: String) {
        val cleanKey = key.lowercase(Locale.getDefault()).trim()
        if (cleanKey.isBlank()) return
        try {
            val obj = JSONObject(webhookRemarkOverridesJson)
            if (remark.isBlank()) {
                obj.remove(cleanKey)
            } else {
                obj.put(cleanKey, remark.trim())
            }
            webhookRemarkOverridesJson = obj.toString()
        } catch (_: Exception) {
            val obj = JSONObject()
            if (remark.isNotBlank()) obj.put(cleanKey, remark.trim())
            webhookRemarkOverridesJson = obj.toString()
        }
    }

    var routerExitIpv4: String get() = sp.getString("router_exit_ipv4_v1", "") ?: ""
        set(v) = sp.edit().putString("router_exit_ipv4_v1", v.trim()).apply()

    /**
     * Hub 自报的局域网直连地址，作为常驻候选显示、用户删不掉。
     * 来源是 hub.py 的 /api/hub/reachability（容器 host 网络 + getsockname 选路）。
     */
    var hubLanUrl: String get() = sp.getString("hub_lan_url_v1", "") ?: ""
        set(v) = sp.edit().putString("hub_lan_url_v1", normalizeHubBaseUrl(v)).apply()
    var hubLanUpdatedAt: Long get() = sp.getLong("hub_lan_updated_at_v1", 0L)
        set(v) = sp.edit().putLong("hub_lan_updated_at_v1", v).apply()
    fun pinnedHubUrls(): List<String> = listOf(hubLanUrl).map(::normalizeHubBaseUrl).filter(String::isNotBlank)

    // Hub 这一档单独放宽：以前只有 3 条，用户加两个外网地址就把家里的局域网地址挤掉了，
    // 而局域网才是大多数时候能用的那一个。
    private fun historyLimit(key: String): Int = when {
        key.contains("ssh_cmd", true) -> 6
        key.equals("hub", true) -> 5
        else -> 3
    }
    private fun getHistory(key: String): List<String> = (sp.getString(key, "") ?: "").split("\n").map { it.trim() }.filter { it.isNotBlank() }.take(historyLimit(key))
    private fun putHistory(key: String, items: List<String>) { sp.edit().putString(key, items.distinct().take(historyLimit(key)).joinToString("\n")).apply() }
    fun history(key: String): List<String> {
        val values = getHistory("history_" + key)
        return if (key.equals("hub", true)) {
            // 常驻的局域网地址排最前，和用户手输的去重；最多 6 条（1 常驻 + 5 手输）。
            (pinnedHubUrls() + values.map(::normalizeHubBaseUrl))
                .filter(String::isNotBlank).distinct().take(6)
        } else values
    }
    fun isPinnedHubUrl(value: String): Boolean =
        normalizeHubBaseUrl(value) in pinnedHubUrls()
    fun addHistory(key: String, value: String) {
        val v = if (key.equals("hub", true)) normalizeHubBaseUrl(value) else value.trim()
        if (v.isBlank()) return
        val old = getHistory("history_" + key)
        val filtered = if (key.equals("hub", true)) {
            old.filter { normalizeHubBaseUrl(it) != v }
        } else {
            old.filter { it != v }
        }
        putHistory("history_" + key, listOf(v) + filtered)
    }
    fun removeHistory(key: String, value: String) {
        val target = if (key.equals("hub", true)) normalizeHubBaseUrl(value) else value
        // 常驻地址（Hub 自报的局域网地址）不是历史记录，删了下次还会被 Hub 报回来，
        // 界面上也不给删除按钮；这里再兜一道，免得别处误调。
        if (key.equals("hub", true) && target in pinnedHubUrls()) return
        putHistory(
            "history_" + key,
            getHistory("history_" + key).filter {
                if (key.equals("hub", true)) normalizeHubBaseUrl(it) != target else it != target
            }
        )
    }

    fun dnsQueryHistory(): List<DnsQueryHistory> {
        val arr = runCatching { JSONArray(sp.getString("dns_query_history", "[]") ?: "[]") }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            DnsQueryHistory(
                domain = o.optString("domain"),
                time = o.optString("time"),
                summary = o.optString("summary"),
                signature = o.optString("signature")
            )
        }.filter { it.domain.isNotBlank() && it.summary.isNotBlank() }.take(10)
    }

    fun addDnsQueryHistory(domain: String, records: List<DnsRecord>) {
        val d = domain.trim()
        if (d.isBlank() || records.isEmpty()) return
        val valid = records.filter { it.value.isNotBlank() && !it.value.startsWith("无记录") }
        if (valid.isEmpty()) return
        val signature = d + "|" + valid.map { it.type + ":" + it.value + ":" + it.operator }.distinct().sorted().joinToString(",")
        val old = dnsQueryHistory()
        if (old.any { it.signature == signature }) return
        val now = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        fun operatorText(op: String): String = op.replace(" · ", " ").trim()
        fun line(type: String): String? {
            val items = valid.filter { it.type == type }
            if (items.isEmpty()) return null
            return type + " " + items.joinToString(" / ") { r ->
                r.value + if (r.operator.isNotBlank()) " " + operatorText(r.operator) else ""
            }
        }
        val summary = listOfNotNull(line("A"), line("AAAA"), line("CNAME"), line("TXT")).joinToString("\n")
        if (summary.isBlank()) return
        val arr = JSONArray()
        (listOf(DnsQueryHistory(d, now, summary, signature)) + old).take(10).forEach { h ->
            arr.put(JSONObject().put("domain", h.domain).put("time", h.time).put("summary", h.summary).put("signature", h.signature))
        }
        sp.edit().putString("dns_query_history", arr.toString()).apply()
    }

    fun clearDnsQueryHistory() { sp.edit().putString("dns_query_history", "[]").apply() }

    fun phoneSpeedHistory(): List<PhoneSpeedHistoryEntry> {
        val arr = runCatching { JSONArray(sp.getString("phone_speed_history_v1", "[]") ?: "[]") }
            .getOrElse { JSONArray() }
        fun nullableDouble(row: JSONObject, key: String): Double? =
            if (row.has(key) && !row.isNull(key)) row.optDouble(key) else null
        fun doubles(row: JSONObject, key: String): List<Double> =
            row.optJSONArray(key)?.let { values -> (0 until values.length()).map { values.optDouble(it) } }.orEmpty()
        return (0 until arr.length()).mapNotNull { index ->
            val row = arr.optJSONObject(index) ?: return@mapNotNull null
            PhoneSpeedHistoryEntry(
                epoch = row.optLong("epoch"),
                nodeName = row.optString("nodeName"),
                network = row.optString("network"),
                protocol = row.optString("protocol"),
                downAvg = nullableDouble(row, "downAvg"),
                downPeak = nullableDouble(row, "downPeak"),
                upAvg = nullableDouble(row, "upAvg"),
                upPeak = nullableDouble(row, "upPeak"),
                latency = nullableDouble(row, "latency"),
                jitter = nullableDouble(row, "jitter"),
                loss = nullableDouble(row, "loss"),
                totalBytes = row.optLong("totalBytes"),
                durationMs = row.optLong("durationMs"),
                stable = row.optBoolean("stable"),
                message = row.optString("message"),
                samplesDown = doubles(row, "samplesDown"),
                samplesUp = doubles(row, "samplesUp"),
                downSpanMs = row.optLong("downSpanMs"),
                upSpanMs = row.optLong("upSpanMs"),
            )
        }.take(30)
    }

    fun addPhoneSpeedHistory(entry: PhoneSpeedHistoryEntry) {
        val arr = JSONArray()
        (listOf(entry) + phoneSpeedHistory()).take(30).forEach { row ->
            arr.put(
                JSONObject()
                    .put("epoch", row.epoch)
                    .put("nodeName", row.nodeName)
                    .put("network", row.network)
                    .put("protocol", row.protocol)
                    .put("downAvg", row.downAvg ?: JSONObject.NULL)
                    .put("downPeak", row.downPeak ?: JSONObject.NULL)
                    .put("upAvg", row.upAvg ?: JSONObject.NULL)
                    .put("upPeak", row.upPeak ?: JSONObject.NULL)
                    .put("latency", row.latency ?: JSONObject.NULL)
                    .put("jitter", row.jitter ?: JSONObject.NULL)
                    .put("loss", row.loss ?: JSONObject.NULL)
                    .put("totalBytes", row.totalBytes)
                    .put("durationMs", row.durationMs)
                    .put("stable", row.stable)
                    .put("message", row.message)
                    .put("samplesDown", JSONArray().also { values -> row.samplesDown.forEach(values::put) })
                    .put("samplesUp", JSONArray().also { values -> row.samplesUp.forEach(values::put) })
                    .put("downSpanMs", row.downSpanMs)
                    .put("upSpanMs", row.upSpanMs)
            )
        }
        sp.edit().putString("phone_speed_history_v1", arr.toString()).apply()
    }

    fun clearPhoneSpeedHistory() {
        sp.edit().putString("phone_speed_history_v1", "[]").apply()
    }

    var httpsAdminToken: String get() = sp.getString("https_admin_token_v1", "") ?: ""
        set(v) = sp.edit().putString("https_admin_token_v1", v.trim()).apply()
    var cacheStatus: String get() = sp.getString("cache_status", "") ?: ""
        set(v) = sp.edit().putString("cache_status", v).apply()
    var cacheRouterDashboard: String get() = sp.getString("cache_router_dashboard_v1", "") ?: ""
        set(v) = sp.edit().putString("cache_router_dashboard_v1", v).apply()
    var cacheVpnRowsJson: String get() = sp.getString("cache_home_vpn_rows_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("cache_home_vpn_rows_v1", v).apply()
    var cacheStunRowsJson: String get() = sp.getString("cache_home_stun_rows_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("cache_home_stun_rows_v1", v).apply()
    var cacheHomeRowsIdentity: String get() = sp.getString("cache_home_rows_identity_v1", "").orEmpty()
        set(v) = sp.edit().putString("cache_home_rows_identity_v1", v).apply()
    var cacheDevices: String get() = sp.getString("cache_devices", "") ?: ""
        set(v) = sp.edit().putString("cache_devices", v).apply()
    var cacheOnlineDevices: String get() = sp.getString("cache_online_devices", "") ?: ""
        set(v) = sp.edit().putString("cache_online_devices", v).apply()
    var cacheOfflineDevices: String get() = sp.getString("cache_offline_devices_v1", "") ?: ""
        set(v) = sp.edit().putString("cache_offline_devices_v1", v).apply()
    var offlineHiddenKeysJson: String get() = sp.getString("offline_hidden_keys_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("offline_hidden_keys_v1", v).apply()
    var cacheEvents: String get() = sp.getString("cache_events", "") ?: ""
        set(v) = sp.edit().putString("cache_events", v).apply()
    var verifiedHubBindingDigest: String get() = sp.getString("verified_hub_binding_v1", "").orEmpty()
        set(v) = sp.edit().putString("verified_hub_binding_v1", v).apply()
    var pendingHubIdentity: Boolean get() = sp.getBoolean("pending_hub_identity_v1", false)
        set(v) = sp.edit().putBoolean("pending_hub_identity_v1", v).apply()
    var pendingRouterSettings: Boolean get() = sp.getBoolean("pending_router_settings_v1", false)
        set(v) = sp.edit().putBoolean("pending_router_settings_v1", v).apply()
    val expectedHubRouterName: String get() = sp.getString("expected_hub_router_name_v1", routerDisplayName).orEmpty()

    /** Local persistence never depends on network success or the settings page lifetime. */
    fun saveConnectionSettings(address: String, appToken: String, dns: String, routeId: String,
                               router: RouterConfigUpdate?, expectedName: String) {
        val clean = validateHubTransportAddress(normalizeHubBaseUrl(address))
        val addressRoute = hubChannelId(clean)
        val settingRoute = routeId.trim().lowercase(Locale.ROOT)
        require(addressRoute.isBlank() || settingRoute.isBlank() || addressRoute == settingRoute) {
            "Hub 地址中的路由通道与路由标识不一致"
        }
        val effectiveRouteId = addressRoute.ifBlank { settingRoute }
        require(effectiveRouteId.isBlank() || validRouterWorkspaceId(effectiveRouteId)) { "Hub 路由标识无效" }
        // 令牌留空表示「这把钥匙不换」。工作区身份是按 hubRoot+路由标识 派生的，把一台
        // 独立 Hub 迁到合并前端时身份必然改变，此时逼用户重打一次令牌没有安全收益：钥匙
        // 没变，变的只是它挂在哪个键下。合并前端本来就接受任意一把 owner 级 APP 钥匙。
        val effectiveToken = appToken.trim().ifBlank { token }
        require(effectiveToken.isNotBlank()) { "请填写 APP Token" }
        val oldKey = HubConnectionRequests.key(workspaceId, hub, token)
        // 比根地址：hub 读出来带着 /r/<id>，用户填的是根地址，直接比会把"什么都没改"判成变更。
        val changed = hubChannelRoot(hub) != hubChannelRoot(clean) || token != effectiveToken ||
            hubDns != dns.trim() || routerHubId != effectiveRouteId
        // Keep the existing workspace storage when changing an access address.
        val storage = sp
        if (effectiveToken != token) {
            if (usesLegacyDefault()) secureTokenStore.set(effectiveToken) else workspaceTokenStore().set(effectiveToken)
        }
        val edit = storage.edit().putString("hub", hubChannelRoot(clean)).putString("hub_dns", dns.trim())
            .putString("router_hub_id_v1", effectiveRouteId)
            .putBoolean("pending_hub_identity_v1", changed || pendingHubIdentity)
            .putString("expected_hub_router_name_v1", expectedName)
        if (!usesLegacyDefault()) edit.putString("token", effectiveToken)
        if (router != null) {
            edit.putBoolean("pending_router_settings_v1", true)
                .putString("router_display_name_v1", router.name)
                .putString("router_username_v1", router.username)
                .putString("router_lan_url_v1", router.address)
            router.password?.let { edit.putString("router_password_v1", it) }
        }
        check(edit.commit()) { "设置保存失败，请重试" }
        HubConnectionRequests.cancel(oldKey, invalidate = changed)
        RouterWorkspaceStore.restoreSettingsAfterConnectionChange(workspaceId)
        RouterWorkspaceStore.hubConnectionChanged()
    }
    var routerFirmwareFamily: String get() = sp.getString("router_firmware_family_v1", "").orEmpty()
        set(v) = sp.edit().putString("router_firmware_family_v1", v).apply()

    fun clearHubSnapshotCache() {
        sp.edit()
            .remove("cache_status")
            .remove("cache_router_dashboard_v1")
            .remove("cache_home_vpn_rows_v1")
            .remove("cache_home_stun_rows_v1")
            .remove("cache_home_rows_identity_v1")
            .remove("cache_devices")
            .remove("cache_online_devices")
            .remove("cache_offline_devices_v1")
            .remove("cache_events")
            .remove("last_refresh")
            .remove("sync_revision_v1")
            .remove("last_full_sync_at_v1")
            .remove("sync_hub_v1")
            .apply()
    }
    // 一批键一次 apply：apply() 每次都会把整个 prefs 文件全量序列化落盘，
    // 五连写等于把多 MB 缓存盘 5 遍。
    fun writeSnapshotCaches(status: String?, devices: String, online: String, offline: String, events: String) {
        val editor = sp.edit()
        status?.let { editor.putString("cache_status", it) }
        editor.putString("cache_devices", devices)
            .putString("cache_online_devices", online)
            .putString("cache_offline_devices_v1", offline)
            .putString("cache_events", events)
            .apply()
    }
    var hiddenEventDatesJson: String get() = sp.getString("hidden_event_dates_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("hidden_event_dates_v1", v).apply()
    var eventNotificationBaselineReady: Boolean get() = sp.getBoolean("event_notification_baseline_ready", false)
        set(v) = sp.edit().putBoolean("event_notification_baseline_ready", v).apply()
    var wolDevicesJson: String get() = sp.getString("wol_devices_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("wol_devices_v1", v).apply()
    var deviceOverridesJson: String get() = sp.getString("device_overrides_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("device_overrides_v1", v).apply()
    var lastRefresh: String get() = sp.getString("last_refresh", "") ?: ""
        set(v) = sp.edit().putString("last_refresh", v).apply()
    var syncRevision: Long get() = sp.getLong("sync_revision_v1", 0L)
        set(v) = sp.edit().putLong("sync_revision_v1", v.coerceAtLeast(0L)).apply()
    var lastFullSyncAt: Long get() = sp.getLong("last_full_sync_at_v1", 0L)
        set(v) = sp.edit().putLong("last_full_sync_at_v1", v.coerceAtLeast(0L)).apply()
    var syncHub: String get() = normalizeHubBaseUrl(sp.getString("sync_hub_v1", "") ?: "")
        set(v) = sp.edit().putString("sync_hub_v1", normalizeHubBaseUrl(v)).apply()

    var pingHost: String get() = sp.getString("ping_host", "223.5.5.5") ?: "223.5.5.5"
        set(v) = sp.edit().putString("ping_host", v).apply()
    var pingCount: String get() = sp.getString("ping_count", "1000") ?: "1000"
        set(v) = sp.edit().putString("ping_count", v).apply()
    var pingInterval: String get() = sp.getString("ping_interval", "500") ?: "500"
        set(v) = sp.edit().putString("ping_interval", v).apply()
    var pingTimeout: String get() = sp.getString("ping_timeout", "自动") ?: "自动"
        set(v) = sp.edit().putString("ping_timeout", v).apply()
    var pingProtocol: String get() = sp.getString("ping_protocol", "ICMP") ?: "ICMP"
        set(v) = sp.edit().putString("ping_protocol", v).apply()
    var pingIpMode: String get() = sp.getString("ping_ip_mode", "IPv6优先") ?: "IPv6优先"
        set(v) = sp.edit().putString("ping_ip_mode", v).apply()
    var pingDnsMode: String get() = sp.getString("ping_dns_mode", "优先AAAA") ?: "优先AAAA"
        set(v) = sp.edit().putString("ping_dns_mode", v).apply()
    var pingPort: String get() = sp.getString("ping_port", "80") ?: "80"
        set(v) = sp.edit().putString("ping_port", v).apply()

    fun pingHistory(): List<PingHistoryEntry> {
        val raw = sp.getString("ping_history_v2", "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            PingHistoryEntry(
                id = o.optLong("id"),
                time = o.optString("time"),
                target = o.optString("target"),
                protocol = o.optString("protocol"),
                ipMode = o.optString("ipMode"),
                dnsMode = o.optString("dnsMode"),
                resolvedIp = o.optString("resolvedIp"),
                count = o.optInt("count"),
                sent = o.optInt("sent"),
                ok = o.optInt("ok"),
                loss = o.optInt("loss"),
                avg = if (o.has("avg") && !o.isNull("avg")) o.optInt("avg") else null,
                max = if (o.has("max") && !o.isNull("max")) o.optInt("max") else null,
                min = if (o.has("min") && !o.isNull("min")) o.optInt("min") else null,
                elapsedMs = o.optLong("elapsedMs"),
                rate = o.optDouble("rate"),
                bytes = raw.toByteArray().size
            )
        }.filter { it.target.isNotBlank() }.take(10)
    }

    fun pingHistoryBytes(): Int = (sp.getString("ping_history_v2", "[]") ?: "[]").toByteArray().size

    fun addPingHistory(entry: PingHistoryEntry) {
        val arr = JSONArray()
        (listOf(entry) + pingHistory()).take(10).forEach { h ->
            arr.put(JSONObject()
                .put("id", h.id)
                .put("time", h.time)
                .put("target", h.target)
                .put("protocol", h.protocol)
                .put("ipMode", h.ipMode)
                .put("dnsMode", h.dnsMode)
                .put("resolvedIp", h.resolvedIp)
                .put("count", h.count)
                .put("sent", h.sent)
                .put("ok", h.ok)
                .put("loss", h.loss)
                .put("avg", h.avg ?: JSONObject.NULL)
                .put("max", h.max ?: JSONObject.NULL)
                .put("min", h.min ?: JSONObject.NULL)
                .put("elapsedMs", h.elapsedMs)
                .put("rate", h.rate)
            )
        }
        sp.edit().putString("ping_history_v2", arr.toString()).apply()
    }

    fun clearPingHistory() { sp.edit().putString("ping_history_v2", "[]").apply() }

    var dnsDomain: String
        get() = sp.getString("dns_domain", "").orEmpty()
        set(v) = sp.edit().putString("dns_domain", v).apply()
    var dns1: String get() = sp.getString("dns1", DEFAULT_DNS1) ?: DEFAULT_DNS1
        set(v) = sp.edit().putString("dns1", v).apply()
    var dns2: String get() = sp.getString("dns2", DEFAULT_DNS2) ?: DEFAULT_DNS2
        set(v) = sp.edit().putString("dns2", v).apply()
    var dnsRecord: String get() = sp.getString("dns_record", "ALL") ?: "ALL"
        set(v) = sp.edit().putString("dns_record", v).apply()
    var dnsUseSystem: Boolean get() = sp.getBoolean("dns_use_system", false)
        set(v) = sp.edit().putBoolean("dns_use_system", v).apply()

    var tcpHost: String get() = sp.getString("tcp_host", "") ?: ""
        set(v) = sp.edit().putString("tcp_host", v).apply()
    var tcpPort: String get() = sp.getString("tcp_port", "58443") ?: "58443"
        set(v) = sp.edit().putString("tcp_port", v).apply()
    var tcpTimeout: String get() = sp.getString("tcp_timeout", "1000") ?: "1000"
        set(v) = sp.edit().putString("tcp_timeout", v).apply()
    var tcpPeakHost: String get() = sp.getString("tcp_peak_host_v1", "") ?: ""
        set(v) = sp.edit().putString("tcp_peak_host_v1", v.trim()).apply()
    var tcpPeakPort: String get() = sp.getString("tcp_peak_port_v1", "443") ?: "443"
        set(v) = sp.edit().putString("tcp_peak_port_v1", v.trim()).apply()
    var tcpPeakTarget: String get() = sp.getString("tcp_peak_target_v1", "10000") ?: "10000"
        set(v) = sp.edit().putString("tcp_peak_target_v1", v.trim()).apply()
    var tcpPeakCps: String get() = sp.getString("tcp_peak_cps_v1", "500") ?: "500"
        set(v) = sp.edit().putString("tcp_peak_cps_v1", v.trim()).apply()
    var tcpPeakHistoryJson: String get() = sp.getString("tcp_peak_history_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("tcp_peak_history_v1", v).apply()
    var tcpPeakPendingAiCommandJson: String get() = sp.getString("tcp_peak_ai_command_v1", "") ?: ""
        set(v) = sp.edit().putString("tcp_peak_ai_command_v1", v).apply()
    var tcpPeakExtremeMode: Boolean get() = sp.getBoolean("tcp_peak_extreme_v1", false)
        set(v) = sp.edit().putBoolean("tcp_peak_extreme_v1", v).apply()
    var tcpPeakHostHistoryJson: String get() = sp.getString("tcp_peak_host_history_v1", "[]") ?: "[]"
        set(v) = sp.edit().putString("tcp_peak_host_history_v1", v).apply()

    fun tcpPeakHostHistory(): List<String> = runCatching {
        val arr = JSONArray(tcpPeakHostHistoryJson)
        (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf(String::isNotEmpty) }
    }.getOrDefault(emptyList())

    fun addTcpPeakHostHistory(host: String) {
        val trimmed = host.trim()
        if (trimmed.isEmpty()) return
        val current = tcpPeakHostHistory().toMutableList()
        current.removeAll { it.equals(trimmed, ignoreCase = true) }
        current.add(0, trimmed)
        val limited = current.take(5)
        val arr = JSONArray().apply { limited.forEach { put(it) } }
        tcpPeakHostHistoryJson = arr.toString()
    }

    fun removeTcpPeakHostHistory(host: String) {
        val trimmed = host.trim()
        val current = tcpPeakHostHistory().toMutableList()
        current.removeAll { it.equals(trimmed, ignoreCase = true) }
        val arr = JSONArray().apply { current.forEach { put(it) } }
        tcpPeakHostHistoryJson = arr.toString()
    }
    var portProtocol: String get() = sp.getString("port_protocol", "TCP") ?: "TCP"
        set(v) = sp.edit().putString("port_protocol", v).apply()

    var natServer: String get() = sp.getString("nat_server", "stun.l.google.com") ?: "stun.l.google.com"
        set(v) = sp.edit().putString("nat_server", v.trim()).apply()
    var natPort: String get() = sp.getString("nat_port", "19302") ?: "19302"
        set(v) = sp.edit().putString("nat_port", v.trim()).apply()
    var natTimeout: String get() = sp.getString("nat_timeout", "1200") ?: "1200"
        set(v) = sp.edit().putString("nat_timeout", v.trim()).apply()
    var natIpMode: String get() = sp.getString("nat_ip_mode", "自动") ?: "自动"
        set(v) = sp.edit().putString("nat_ip_mode", v).apply()
    var natMode: String get() = sp.getString("nat_mode", "RFC5780") ?: "RFC5780"
        set(v) = sp.edit().putString("nat_mode", v).apply()

    var udpHost: String get() = sp.getString("udp_host", "stun.voip.aebc.com") ?: "stun.voip.aebc.com"
        set(v) = sp.edit().putString("udp_host", v.trim()).apply()
    var udpPort: String get() = sp.getString("udp_port", "3478") ?: "3478"
        set(v) = sp.edit().putString("udp_port", v.trim()).apply()
    var udpTimeout: String get() = sp.getString("udp_timeout", "1000") ?: "1000"
        set(v) = sp.edit().putString("udp_timeout", v.trim()).apply()
    var udpTemplate: String get() = sp.getString("udp_template", "STUN Binding") ?: "STUN Binding"
        set(v) = sp.edit().putString("udp_template", v).apply()
    var udpIpMode: String get() = sp.getString("udp_ip_mode", "自动") ?: "自动"
        set(v) = sp.edit().putString("udp_ip_mode", v).apply()

    fun natServers(mode: String): List<StunServerItem> {
        val key = if (mode == "RFC3489") "nat_servers_3489" else "nat_servers_5780"
        val fallback = if (mode == "RFC3489") listOf(StunServerItem("stun.miwifi.com", 3478)) else listOf(StunServerItem("stun.voip.aebc.com", 3478))
        val raw = sp.getString(key, null) ?: return fallback
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val h = o.optString("host").trim()
                val p = o.optInt("port", 3478).coerceIn(1, 65535)
                if (h.isBlank()) null else StunServerItem(h, p)
            }.ifEmpty { fallback }
        }.getOrDefault(fallback).take(10)
    }

    fun saveNatServers(mode: String, list: List<StunServerItem>) {
        val key = if (mode == "RFC3489") "nat_servers_3489" else "nat_servers_5780"
        val arr = JSONArray()
        list.distinctBy { it.host.lowercase(Locale.getDefault()) + ":" + it.port }.take(10).forEach { s ->
            arr.put(JSONObject().put("host", s.host).put("port", s.port))
        }
        sp.edit().putString(key, arr.toString()).apply()
    }

    fun addNatServer(mode: String, host: String, port: Int) {
        val h = host.trim()
        if (h.isBlank()) return
        saveNatServers(mode, listOf(StunServerItem(h, port.coerceIn(1, 65535))) + natServers(mode).filterNot { it.host.equals(h, true) && it.port == port })
    }

    fun deleteNatServer(mode: String, item: StunServerItem) {
        saveNatServers(mode, natServers(mode).filterNot { it.host.equals(item.host, true) && it.port == item.port })
    }

    fun resetNatServers(mode: String) {
        val key = if (mode == "RFC3489") "nat_servers_3489" else "nat_servers_5780"
        sp.edit().remove(key).apply()
    }

    fun natHistory(): List<NatHistoryEntry> {
        val raw = sp.getString("nat_history_v2", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                NatHistoryEntry(
                    id = o.optLong("id", i.toLong()),
                    time = o.optString("time"),
                    mode = o.optString("mode"),
                    server = o.optString("server"),
                    classicType = o.optString("classicType", "未知"),
                    confidence = o.optString("confidence", "低"),
                    mapped = o.optString("mapped"),
                    local = o.optString("local"),
                    ipv6 = o.optString("ipv6"),
                    operator = o.optString("operator"),
                    priority = o.optString("priority"),
                    elapsedMs = o.optLong("elapsedMs", 0L),
                    summary = o.optString("summary")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun addNatHistory(entry: NatHistoryEntry) {
        val arr = JSONArray()
        (listOf(entry) + natHistory()).distinctBy { it.id }.take(50).forEach { h ->
            arr.put(JSONObject()
                .put("id", h.id)
                .put("time", h.time)
                .put("mode", h.mode)
                .put("server", h.server)
                .put("classicType", h.classicType)
                .put("confidence", h.confidence)
                .put("mapped", h.mapped)
                .put("local", h.local)
                .put("ipv6", h.ipv6)
                .put("operator", h.operator)
                .put("priority", h.priority)
                .put("elapsedMs", h.elapsedMs)
                .put("summary", h.summary))
        }
        sp.edit().putString("nat_history_v2", arr.toString()).apply()
    }

    fun deleteNatHistory(id: Long) {
        val arr = JSONArray()
        natHistory().filterNot { it.id == id }.forEach { h ->
            arr.put(JSONObject()
                .put("id", h.id).put("time", h.time).put("mode", h.mode).put("server", h.server)
                .put("classicType", h.classicType).put("confidence", h.confidence).put("mapped", h.mapped)
                .put("local", h.local).put("ipv6", h.ipv6).put("operator", h.operator).put("priority", h.priority)
                .put("elapsedMs", h.elapsedMs).put("summary", h.summary))
        }
        sp.edit().putString("nat_history_v2", arr.toString()).apply()
    }

    fun clearNatHistory() { sp.edit().putString("nat_history_v2", "[]").apply() }

    var sshHost: String get() = sp.getString("ssh_host", "") ?: ""
        set(v) = sp.edit().putString("ssh_host", v).apply()
    var sshPort: String get() = sp.getString("ssh_port", "54133") ?: "54133"
        set(v) = sp.edit().putString("ssh_port", v).apply()
    var sshUser: String get() = sp.getString("ssh_user", "root") ?: "root"
        set(v) = sp.edit().putString("ssh_user", v).apply()
    var sshSavePass: Boolean get() = sp.getBoolean("ssh_save_pass", false)
        set(v) = sp.edit().putBoolean("ssh_save_pass", v).apply()
    var sshPassword: String get() = if (usesLegacyDefault())
        secureSshPasswordStore.get() else workspaceSshStore().get()
        set(v) {
            if (usesLegacyDefault()) secureSshPasswordStore.set(v)
            else workspaceSshStore().set(v)
            if (sp.contains("ssh_password")) sp.edit().remove("ssh_password").apply()
        }
    var sshCommand: String get() = sp.getString("ssh_cmd", "ip -6 neigh show") ?: "ip -6 neigh show"
        set(v) = sp.edit().putString("ssh_cmd", v).apply()

    fun sshResults(): List<SshResultEntry> {
        val raw = sp.getString("ssh_results_v1", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                SshResultEntry(
                    id = o.optLong("id", i.toLong()),
                    time = o.optString("time"),
                    host = o.optString("host"),
                    command = o.optString("command"),
                    output = o.optString("output")
                )
            }
        }.getOrDefault(emptyList()).take(30)
    }

    fun sshResultsStorageBytes(): Long = (sp.getString("ssh_results_v1", "[]") ?: "[]")
        .toByteArray(Charsets.UTF_8)
        .size
        .toLong()

    fun addSshResult(entry: SshResultEntry) {
        val arr = JSONArray()
        (listOf(entry) + sshResults()).distinctBy { it.id }.take(30).forEach { r ->
            arr.put(JSONObject()
                .put("id", r.id)
                .put("time", r.time)
                .put("host", r.host)
                .put("command", r.command)
                .put("output", r.output))
        }
        sp.edit().putString("ssh_results_v1", arr.toString()).apply()
    }

    fun deleteSshResult(id: Long) {
        val arr = JSONArray()
        sshResults().filterNot { it.id == id }.forEach { r ->
            arr.put(JSONObject()
                .put("id", r.id)
                .put("time", r.time)
                .put("host", r.host)
                .put("command", r.command)
                .put("output", r.output))
        }
        sp.edit().putString("ssh_results_v1", arr.toString()).apply()
    }

    fun clearSshResults() { sp.edit().putString("ssh_results_v1", "[]").apply() }

    var traceHost: String get() = sp.getString("trace_host", "") ?: ""
        set(v) = sp.edit().putString("trace_host", v.trim()).apply()
    var traceMaxHops: String get() = sp.getString("trace_max_hops", "16") ?: "16"
        set(v) = sp.edit().putString("trace_max_hops", v.trim()).apply()
    var traceTimeout: String get() = sp.getString("trace_timeout", "1200") ?: "1200"
        set(v) = sp.edit().putString("trace_timeout", v.trim()).apply()
    var traceIpMode: String get() = sp.getString("trace_ip_mode", "IPv6优先") ?: "IPv6优先"
        set(v) = sp.edit().putString("trace_ip_mode", v).apply()

    fun traceHistory(): List<TraceHistoryEntry> {
        val raw = sp.getString("trace_history_v1", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                TraceHistoryEntry(
                    id = o.optLong("id", i.toLong()),
                    time = o.optString("time"),
                    host = o.optString("host"),
                    ipMode = o.optString("ipMode"),
                    hops = o.optInt("hops", 0),
                    status = o.optString("status"),
                    output = o.optString("output")
                )
            }
        }.getOrDefault(emptyList()).take(15)
    }

    fun addTraceHistory(entry: TraceHistoryEntry) {
        val arr = JSONArray()
        (listOf(entry) + traceHistory()).distinctBy { it.id }.take(15).forEach { r ->
            arr.put(JSONObject()
                .put("id", r.id)
                .put("time", r.time)
                .put("host", r.host)
                .put("ipMode", r.ipMode)
                .put("hops", r.hops)
                .put("status", r.status)
                .put("output", r.output))
        }
        sp.edit().putString("trace_history_v1", arr.toString()).apply()
    }

    fun deleteTraceHistory(id: Long) {
        val arr = JSONArray()
        traceHistory().filterNot { it.id == id }.forEach { r ->
            arr.put(JSONObject()
                .put("id", r.id)
                .put("time", r.time)
                .put("host", r.host)
                .put("ipMode", r.ipMode)
                .put("hops", r.hops)
                .put("status", r.status)
                .put("output", r.output))
        }
        sp.edit().putString("trace_history_v1", arr.toString()).apply()
    }

    fun clearTraceHistory() { sp.edit().putString("trace_history_v1", "[]").apply() }

    fun roamingReports(): List<RoamingReport> {
        val raw = sp.getString("roaming_reports_v1", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val ev = o.optJSONArray("events")
                val switchArray = o.optJSONArray("switches")
                val networkArray = o.optJSONArray("networkEvents")
                RoamingReport(
                    id = o.optLong("id", i.toLong()),
                    time = o.optString("time"),
                    ssid = o.optString("ssid"),
                    targetMode = o.optString("targetMode"),
                    sampleMode = o.optString("sampleMode"),
                    durationSec = o.optInt("durationSec"),
                    sampleCount = o.optInt("sampleCount"),
                    gatewayMinMs = o.optNullableInt("gatewayMinMs"),
                    gatewayMaxMs = o.optNullableInt("gatewayMaxMs"),
                    gatewayAvgMs = o.optNullableInt("gatewayAvgMs"),
                    rssiBestDbm = o.optNullableInt("rssiBestDbm"),
                    rssiWorstDbm = o.optNullableInt("rssiWorstDbm"),
                    rssiAvgDbm = o.optNullableInt("rssiAvgDbm"),
                    speedMaxMbps = o.optNullableInt("speedMaxMbps"),
                    speedMinMbps = o.optNullableInt("speedMinMbps"),
                    speedAvgMbps = o.optNullableInt("speedAvgMbps"),
                    roamCount = o.optInt("roamCount"),
                    longestBreakMs = o.optNullableInt("longestBreakMs"),
                    lossNearRoam = o.optInt("lossNearRoam"),
                    stickyScore = o.optInt("stickyScore"),
                    bestCandidateGap = o.optNullableInt("bestCandidateGap"),
                    qualityScore = o.optInt("qualityScore"),
                    qualityLabel = o.optString("qualityLabel"),
                    conclusion = o.optString("conclusion"),
                    events = if (ev == null) emptyList() else (0 until ev.length()).map { idx -> ev.optString(idx) }.filter { it.isNotBlank() },
                    schemaVersion = o.optInt("schemaVersion", 1),
                    durationMs = o.optLong("durationMs", o.optInt("durationSec").toLong() * 1_000L),
                    longestObservationMs = o.optNullableLong("longestObservationMs"),
                    gatewayAttemptCount = o.optInt("gatewayAttemptCount"),
                    gatewayLossCount = o.optInt("gatewayLossCount"),
                    wanAttemptCount = o.optInt("wanAttemptCount"),
                    wanLossCount = o.optInt("wanLossCount"),
                    gatewayRoamLossCount = o.optInt("gatewayRoamLossCount", o.optInt("gatewayLossCount")),
                    wanRoamLossCount = o.optInt("wanRoamLossCount", o.optInt("wanLossCount")),
                    wanMinMs = o.optNullableInt("wanMinMs"),
                    wanMaxMs = o.optNullableInt("wanMaxMs"),
                    wanAvgMs = o.optNullableInt("wanAvgMs"),
                    gatewayRecoveryMaxMs = o.optNullableLong("gatewayRecoveryMaxMs"),
                    wanRecoveryMaxMs = o.optNullableLong("wanRecoveryMaxMs"),
                    networkDisconnectCount = o.optInt("networkDisconnectCount"),
                    wifiGapP95Ms = o.optNullableLong("wifiGapP95Ms"),
                    wifiGapMaxMs = o.optNullableLong("wifiGapMaxMs"),
                    impactWindowTruncated = o.optBoolean("impactWindowTruncated", false),
                    switches = if (switchArray == null) emptyList() else (0 until switchArray.length()).mapNotNull { idx ->
                        switchArray.optJSONObject(idx)?.let { RoamingSwitchReport.fromJson(it) }
                    },
                    networkEvents = if (networkArray == null) emptyList() else (0 until networkArray.length()).map { idx -> networkArray.optString(idx) }.filter { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList()).take(20)
    }

    fun addRoamingReport(report: RoamingReport) {
        val arr = JSONArray()
        (listOf(report) + roamingReports()).distinctBy { it.id }.take(20).forEach { r ->
            arr.put(r.toJson())
        }
        sp.edit().putString("roaming_reports_v1", arr.toString()).apply()
    }

    fun deleteRoamingReport(id: Long) {
        val arr = JSONArray()
        roamingReports().filterNot { it.id == id }.take(20).forEach { arr.put(it.toJson()) }
        sp.edit().putString("roaming_reports_v1", arr.toString()).apply()
    }

    fun clearRoamingReports() { sp.edit().putString("roaming_reports_v1", "[]").apply() }

    fun roamingReportsKb(): Int {
        val raw = sp.getString("roaming_reports_v1", "[]") ?: "[]"
        return ((raw.toByteArray(Charsets.UTF_8).size + 1023) / 1024).coerceAtLeast(1)
    }
}

data class DnsRecord(val value: String, val type: String, val source: String, val operator: String = "")
data class DnsQueryHistory(val domain: String, val time: String, val summary: String, val signature: String)
data class SshResultEntry(val id: Long, val time: String, val host: String, val command: String, val output: String)
data class TraceHistoryEntry(val id: Long, val time: String, val host: String, val ipMode: String, val hops: Int, val status: String, val output: String)
data class PingPoint(val index: Int, val ms: Int?, val text: String, val elapsedMs: Long)
data class PingRunResult(val points: List<PingPoint>, val elapsedMs: Long, val mode: String, val protocol: String = "ICMP", val resolvedIp: String = "")
data class PingBucket(val startMs: Long, val avgMs: Int?, val peakMs: Int?, val hasLoss: Boolean, val sampleCount: Int)
data class PingHistoryEntry(
    val id: Long,
    val time: String,
    val target: String,
    val protocol: String,
    val ipMode: String,
    val dnsMode: String,
    val resolvedIp: String,
    val count: Int,
    val sent: Int,
    val ok: Int,
    val loss: Int,
    val avg: Int?,
    val max: Int?,
    val min: Int?,
    val elapsedMs: Long,
    val rate: Double,
    val bytes: Int = 0
)

data class NetworkBrief(val transport: String, val hasV4: Boolean, val hasV6: Boolean)
data class NetworkProfile(
    val ipv4Exit: String,
    val ipv6Address: String,
    val natType: String,
    val operator: String,
    val localIp: String,
    val priority: String
)
data class StunServerItem(val host: String, val port: Int) { override fun toString(): String = "$host:$port" }
data class NatHistoryEntry(
    val id: Long,
    val time: String,
    val mode: String,
    val server: String,
    val classicType: String,
    val confidence: String,
    val mapped: String,
    val local: String,
    val ipv6: String,
    val operator: String,
    val priority: String,
    val elapsedMs: Long,
    val summary: String
)
data class StunEndpoint(val address: String, val port: Int) { override fun toString(): String = "$address:$port" }
data class StunResponse(
    val mapped: StunEndpoint?,
    val changed: StunEndpoint?,
    val other: StunEndpoint?,
    val source: StunEndpoint,
    val elapsedMs: Long
)
data class NatStep(val title: String, val status: String, val detail: String, val success: Boolean?)
data class NatRunResult(
    val title: String,
    val summary: String,
    val mapped: StunEndpoint?,
    val local: StunEndpoint?,
    val other: StunEndpoint?,
    val mappingBehavior: String,
    val filteringBehavior: String,
    val classicType: String,
    val confidence: String,
    val steps: List<NatStep>,
    val elapsedMs: Long,
    val serverUsed: String? = null
)

private const val FULL_SYNC_INTERVAL_MS = 5 * 60 * 1000L

data class HubSyncSnapshot(
    val revision: Long,
    val statusRoot: JSONObject,
    val watchedDevices: List<DeviceItem>,
    val onlineDevices: List<DeviceItem>,
    val offlineDevices: List<DeviceItem>,
    val events: List<EventItem>
)

data class HubSyncChanges(
    val revision: Long,
    val nextRevision: Long,
    val fullRequired: Boolean,
    val hasMore: Boolean,
    val changes: JSONArray
)

data class AgentUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val updateAvailable: Boolean,
    val state: String,
    val message: String,
    val lastSeenAt: String
)

private fun AgentUpdateInfo.toStoredJson(): String = JSONObject()
    .put("currentVersion", currentVersion)
    .put("latestVersion", latestVersion)
    .put("updateAvailable", updateAvailable)
    .put("state", state)
    .put("message", message)
    .put("lastSeenAt", lastSeenAt)
    .toString()

private fun storedAgentUpdateInfo(raw: String): AgentUpdateInfo? {
    if (raw.isBlank()) return null
    return runCatching {
        val root = JSONObject(raw)
        AgentUpdateInfo(
            currentVersion = root.optString("currentVersion", "未知"),
            latestVersion = root.optString("latestVersion", "未知"),
            updateAvailable = root.optBoolean("updateAvailable", false),
            state = root.optString("state", "idle"),
            message = root.optString("message", ""),
            lastSeenAt = root.optString("lastSeenAt", "")
        )
    }.getOrNull()
}

internal fun agentCleanupSummary(root: JSONObject): String {
    val bytes = root.optLong("reclaimedBytes", 0L).coerceAtLeast(0L)
    val rows = root.optJSONArray("cleanedItems") ?: JSONArray()
    val labels = buildList {
        for (index in 0 until rows.length()) {
            val item = rows.optJSONObject(index) ?: continue
            val name = item.optString("name").trim()
            val count = item.optInt("count", 0)
            if (name.isNotBlank()) add(if (count > 0) "$name（$count 项）" else name)
        }
    }
    val errors = root.optJSONArray("errors")?.length() ?: 0
    val headline = "清理完成 · 回收 ${formatBytesShort(bytes)}"
    val detail = if (labels.isEmpty()) "没有发现可清理的备份或临时日志" else "已清理：${labels.joinToString("、")}"
    return if (errors > 0) "$headline\n$detail · $errors 项未能删除" else "$headline\n$detail"
}

class HubSyncUnsupported(message: String) : RuntimeException(message)
class HubRevisionGap(message: String) : RuntimeException(message)
class HubHttpException(val statusCode: Int, message: String) : RuntimeException(message)
class HubAuthenticationException(val statusCode: Int, message: String) : RuntimeException(message)
open class HubRouterNoDataException(message: String = "Hub 在线，但没有路由器数据") : RuntimeException(message)
class HubRouterLoginException(message: String = "Hub 登录路由器失败") : RuntimeException(message)
class RouterStatusUnavailableException(message: String = "Hub 在线，但没有路由器数据") : HubRouterNoDataException(message)

// internal, not private: this file carries a second error table whose else-branch passed
// server codes straight to the card, and it must be reachable from tests.
internal fun appErrorZh(raw: String?, fallback: String = "请求失败"): String {
    val text = raw.orEmpty().trim()
    val lower = text.lowercase()
    return when {
        text.isBlank() -> fallback
        "router data is unavailable" in lower && "hub" in lower -> "控制数据暂未更新，已保留上次结果"
        "hub status" in lower && "waiting" in lower -> "正在连接 Hub，已保留上次结果"
        "timeout" in lower || "timed out" in lower -> "请求超时，请稍后重试"
        "unable to resolve" in lower || "unknown host" in lower || "dns" in lower -> "域名解析失败"
        "failed to connect" in lower || "connection refused" in lower -> "无法连接 Hub"
        // 合并前端的根路径缺通道身份：网关明确拒绝，就必须告诉他该做什么，
        // 否则用户唯一能猜的就是钥匙错了 —— 这正是这次踩到的。
        // 只有「切换路由器」选出的服务端卡片会真的带上 /r/<id>；设置页的「Hub 路由标识」
        // 框不参与请求地址拼接（basePath 没有请求侧消费者），指过去是误导。
        "multi_router_path_required" in lower ->
            "这台 Hub 把多台路由器合在同一个地址上，当前地址说不出要哪一台：请用「切换路由器」选到具体那一台"
        "unauthorized" in lower || "forbidden" in lower || "http 401" in lower || "http 403" in lower -> "Hub 认证失败"
        else -> text
    }
}

class AppState(private val prefs: AppPrefs, context: Context) {
    private val portMappingCache get() = PortMappingMemoryCache.forScope(prefs.hub, prefs.token)
    private val workspaceActivation = RouterWorkspaceStore.activationVersion()
    private fun ownsActiveWorkspace(): Boolean =
        RouterWorkspaceStore.isActive(prefs.workspaceId, workspaceActivation)

    private val appContext = context.applicationContext
    private val refreshMutex = Mutex()
    private val identityMutex = Mutex()
    private var identityRetryJob: Job? = null
    private var routerSettingsJob: Job? = null
    private val stateScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val foregroundRecoverySignals = Channel<Boolean>(Channel.CONFLATED)
    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheWriteMutex = Mutex()
    // WSS 帧的 JSON 解析专用单线程通道：路由器面板约每 2 秒一帧，几十到几百 KB，
    // 在主线程解析就是滑动掉帧与点击迟滞的源头；单通道保证帧序不乱。
    private val realtimeParseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private var eventNotificationSessionIdentity: String? = null
    private var startupPresenceReminderPending = true
    private val cacheWriteVersion = AtomicLong(0L)
    private var cachePersistJob: Job? = null
    private var liteRealtimeApi = LiteRealtimeApi(prefs)
    private val realtimeSmoother = RealtimeDisplaySmoother()
    internal val routerTrendSamples get() = realtimeSmoother.trendHistory.samples
    private var liteRenderJob: Job? = null
    private var realtimeFreshnessJob: Job? = null
    private var realtimeFirstFrameJob: Job? = null
    private var realtimeFallbackJob: Job? = null
    private var lastWssRouterRealtimeAt = 0L
    private var lastWssSampleEpochMs = 0L
    private var lastFallbackSampleEpochMs = 0L
    private var lastRouterSampleEpochMs = 0L
    private var wssConnectedAt = 0L
    private val realtimeFreshness = RealtimeFreshnessTracker()
    @Volatile private var realtimeSessionGeneration = 0L
    private fun ownsRealtimeSession(generation: Long, hub: String, token: String): Boolean =
        generation == realtimeSessionGeneration && prefs.hub == hub && prefs.token == token && ownsActiveWorkspace()
    @Volatile private var foregroundActive = true
    private val realtimeClient = HubRealtimeWebSocketClient(
        dnsProvider = { CustomDns(prefs.hubDns) },
        onState = stateFrame@{ next ->
            if (!ownsActiveWorkspace()) return@stateFrame
            val session = realtimeSessionGeneration
            val hub = prefs.hub
            val token = prefs.token
            stateScope.launch {
                if (!ownsRealtimeSession(session, hub, token)) return@launch
                mqttState = next
                when (next) {
                    HubRealtimeState.Connected -> {
                        mqttConnected = true
                        hubConnected = true
                        wssConnectedAt = SystemClock.elapsedRealtime()
                        if (!realtimeFallbackActive && !realtimeDataFresh) {
                            message = if (lastRouterRealtimeAt > 0L) "实时链路已连接，等待最新数据" else "实时链路已连接，等待首帧数据"
                        }
                        realtimeFirstFrameJob?.cancel()
                        realtimeFirstFrameJob = stateScope.launch {
                            val expected = lastWssRouterRealtimeAt
                            delay(20_000L)
                            if (foregroundActive && ownsActiveWorkspace() && mqttConnected &&
                                !realtimeFallbackActive && lastWssRouterRealtimeAt == expected) {
                                realtimeDataFresh = false
                                message = "Hub 已连接，等待路由器最新数据"
                            }
                        }
                    }
                    HubRealtimeState.Connecting -> {
                        realtimeFirstFrameJob?.cancel()
                        mqttConnected = false
                        wssConnectedAt = 0L
                        if (!realtimeFallbackActive) {
                            realtimeFreshnessJob?.cancel()
                            realtimeDataFresh = false
                            message = if (hubConnected) "正在连接实时链路，已保留上次数据" else "正在连接 Hub"
                        }
                    }
                    is HubRealtimeState.Reconnecting -> {
                        realtimeFirstFrameJob?.cancel()
                        mqttConnected = false
                        wssConnectedAt = 0L
                        if (!realtimeFallbackActive) {
                            realtimeFreshnessJob?.cancel()
                            realtimeDataFresh = false
                            message = if (hubConnected) "实时链路恢复中，已保留上次数据" else "正在连接 Hub"
                        }
                    }
                    HubRealtimeState.Disabled -> {
                        realtimeFirstFrameJob?.cancel()
                        realtimeFreshnessJob?.cancel()
                        mqttConnected = false
                        wssConnectedAt = 0L
                        message = if (hubConnected) "Hub 已连接，等待实时链路" else message
                    }
                }
            }
        },
        onRouterRealtime = routerFrame@{ raw ->
            if (!ownsActiveWorkspace()) return@routerFrame
            val receivedAt = SystemClock.elapsedRealtime()
            val session = realtimeSessionGeneration
            val hub = prefs.hub
            val token = prefs.token
            realtimeParseScope.launch {
                if (!foregroundActive || !ownsRealtimeSession(session, hub, token)) return@launch
                val root = runCatching { JSONObject(raw) }.getOrNull() ?: return@launch
                stateScope.launch {
                    if (!foregroundActive || !ownsRealtimeSession(session, hub, token)) return@launch
                    mqttConnected = true
                    val sampleEpoch = root.optLong("sampleEpochMs", 0L)
                    if (sampleEpoch < lastWssSampleEpochMs) return@launch
                    val sample = agedLiteRealtimeSample(root, SystemClock.elapsedRealtime() - receivedAt)
                    val freshnessEpoch = sample?.let {
                        recoveredWssFreshnessEpoch(it, lastWssSampleEpochMs, lastRouterSampleEpochMs)
                    }
                    if (freshnessEpoch == null || sample == null || !scheduleRealtimeFreshness(sample)) {
                        if (!realtimeFallbackActive) {
                            realtimeDataFresh = false
                            message = "Hub 已连接，等待路由器最新数据"
                        }
                        return@launch
                    }
                    // A repeated fresh sample after ready/calibration is still
                    // usable; it must not clear the healthy session state.
                    lastWssSampleEpochMs = sampleEpoch
                    realtimeSmoother.acceptRouter(sample)
                    routerDashboardError = ""
                    realtimeFallbackActive = false
                    realtimeDataFresh = true
                    lastRouterRealtimeAt = SystemClock.elapsedRealtime()
                    lastWssRouterRealtimeAt = lastRouterRealtimeAt
                    realtimeFirstFrameJob?.cancel()
                    message = "实时同步正常"
                }
            }
        },
        onDevicesRealtime = devicesFrame@{ raw ->
            if (!ownsActiveWorkspace()) return@devicesFrame
            val session = realtimeSessionGeneration
            val hub = prefs.hub
            val token = prefs.token
            realtimeParseScope.launch {
                if (!foregroundActive || !ownsRealtimeSession(session, hub, token)) return@launch
                val root = runCatching { JSONObject(raw) }.getOrNull() ?: return@launch
                stateScope.launch {
                    if (!foregroundActive || !ownsRealtimeSession(session, hub, token)) return@launch
                    realtimeSmoother.acceptDevices(root)
                }
            }
        },
        onDevicesSnapshot = snapshotFrame@{ raw ->
            if (!ownsActiveWorkspace()) return@snapshotFrame
            val session = realtimeSessionGeneration
            val hub = prefs.hub
            val token = prefs.token
            realtimeParseScope.launch {
                if (!foregroundActive || !ownsRealtimeSession(session, hub, token)) return@launch
                val frame = parseDevicesSnapshotFrame(raw) ?: return@launch
                stateScope.launch {
                    if (!foregroundActive || !ownsRealtimeSession(session, hub, token)) return@launch
                    acceptDevicesSnapshot(frame)
                }
            }
        },
        onTaskUpdate = { raw -> if (ownsActiveWorkspace()) RouterTaskRepositoryRegistry.get(prefs).acceptRealtime(raw) },
        onConfigUpdate = { raw -> if (ownsActiveWorkspace()) RouterRepositoryRegistry.get(prefs).acceptConfigRealtime(raw) },
        onAgentUpdate = { raw -> if (ownsActiveWorkspace()) AgentPresenceStoreRegistry.get(prefs).acceptRealtime(raw) },
        onRealtimeReady = realtimeReady@{ reconnect ->
            if (!ownsActiveWorkspace()) return@realtimeReady
            val session = realtimeSessionGeneration
            val hub = prefs.hub
            val token = prefs.token
            // WSS wins startup. Router settings preload starts only after Hub ready;
            // reconnect refresh is silent and limited to lightweight essentials.
            RouterRepositoryRegistry.get(prefs).onRealtimeReady(reconnect)
            stateScope.launch {
                if (ownsRealtimeSession(session, hub, token)) calibrateRealtimeCache()
            }
        }
    )
    var status by mutableStateOf<JSONObject?>(prefs.cacheStatus.takeIf { it.isNotBlank() }?.let { runCatching { JSONObject(it) }.getOrNull() })
    var deviceOverrides by mutableStateOf(parseDeviceOverrides(prefs.deviceOverridesJson))
    var devices by mutableStateOf(applyDeviceOverrides(parseDeviceArray(prefs.cacheDevices), deviceOverrides))
    var onlineDevices by mutableStateOf(applyDeviceOverrides(parseDeviceArray(prefs.cacheOnlineDevices), deviceOverrides))
    var offlineDevices by mutableStateOf(
        aggregateOfflineDevices(
            applyDeviceOverrides(parseDeviceArray(prefs.cacheOfflineDevices), deviceOverrides),
            onlineDevices,
            parseOfflineHiddenKeys(prefs.offlineHiddenKeysJson)
        )
    )
    var events by mutableStateOf(normalizeDeviceEvents(parseEvents(prefs.cacheEvents)))
    var hiddenEventDates by mutableStateOf(
        runCatching {
            val array = JSONArray(prefs.hiddenEventDatesJson)
            (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }.toSet()
        }.getOrDefault(emptySet())
    )
    var wolDevices by mutableStateOf(parseWolDevices(prefs.wolDevicesJson))
    var loading by mutableStateOf(false)
    var hubConnected by mutableStateOf(false)
    /** 已经记进「可用地址」的 Hub 地址，避免每次刷新都写一遍偏好。 */
    private var lastRememberedHubUrl = ""
    var mqttConnected by mutableStateOf(false)
    var realtimeDataFresh by mutableStateOf(false)
    var realtimeFallbackActive by mutableStateOf(false)
    var lastRouterRealtimeAt by mutableLongStateOf(0L)
    private var lastDevicesSnapshotEpoch = 0L
    var mqttState by mutableStateOf<HubRealtimeState>(HubRealtimeState.Disabled)
    var routerDashboard by mutableStateOf<JSONObject?>(
        prefs.cacheRouterDashboard.takeIf { it.isNotBlank() }?.let { runCatching { JSONObject(it) }.getOrNull() }
    )
    var routerCredentials by mutableStateOf<JSONObject?>(null)
    var routerDashboardError by mutableStateOf("")
    var message by mutableStateOf(if (prefs.lastRefresh.isBlank()) "等待刷新" else "最后成功：${prefs.lastRefresh}")
    var favoriteSyncVersion by mutableIntStateOf(if (prefs.syncWebhookFavoriteShortcuts(events) > 0) 1 else 0)

    init {
        portMappingCache.updateFromApp(devices, onlineDevices, offlineDevices)
        stateScope.launch {
            collectForegroundRecovery(
                foregroundRecoverySignals,
                startRealtime = { if (foregroundActive) startRealtime() },
                refresh = { forceFull -> refreshAll(forceFull = forceFull, silent = true) },
            )
        }
    }

    suspend fun refreshAll(forceHealth: Boolean = false, forceFull: Boolean = false, silent: Boolean = false) {
        if (!ownsActiveWorkspace() || !ensureHubIdentity()) return
        if (prefs.hub.isBlank()) {
            message = "Hub 地址为空，请先输入"
            return
        }
        // Repeated refreshes share the in-progress calibration, never a FIFO of
        // full snapshots. Realtime recovery has its own connection and cadence.
        if (!refreshMutex.tryLock()) return
        if (!silent) loading = true
        try {
            val api = HubApi(prefs)
            if (!hubConnected || forceHealth) {
                if (!silent) message = "正在连接 Hub..."
                try {
                    api.keepaliveWithRetry(1)
                    if (!ownsActiveWorkspace()) return
                    hubConnected = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (ownsActiveWorkspace()) {
                        hubConnected = false
                        if (!silent) message = "连接暂未恢复，已保留上次数据：${appErrorZh(error.message)}"
                    }
                    return
                }
            }
            val fullDue = forceFull || prefs.syncRevision <= 0L ||
                prefs.syncHub != prefs.hub ||
                System.currentTimeMillis() - prefs.lastFullSyncAt >= FULL_SYNC_INTERVAL_MS
            if (!silent) message = if (fullDue) "正在校准完整数据..." else "正在同步变化..."
            if (fullDue) syncFull(api, silent) else {
                try { syncIncremental(api, silent) }
                catch (_: HubRevisionGap) { syncFull(api, silent) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (!ownsActiveWorkspace()) return
            if (!silent) message = if (hubConnected)
                "Hub 已连接，数据同步暂时失败，已保留上次数据"
                else "连接暂未恢复，已保留上次数据：${appErrorZh(error.message)}"
            // Reconnect is scheduled by the realtime recovery loop; do not
            // hold the refresh lock through another five long network retries.
        } finally {
            if (!silent) loading = false
            refreshMutex.unlock()
        }
    }

    private class DevicesSnapshotFrame(val root: JSONObject, val fresh: List<DeviceItem>)

    /** 在 IO 通道做重活：整帧 JSON + 设备数组解析，一次 toString→再解析也不占主线程。 */
    private fun parseDevicesSnapshotFrame(raw: String): DevicesSnapshotFrame? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (!root.optBoolean("accepted", true) || !root.optBoolean("fullSnapshot", false)) return null
        val values = root.optJSONArray("devices") ?: return null
        return DevicesSnapshotFrame(root, applyDeviceOverrides(parseDeviceArray(values.toString()), deviceOverrides))
    }

    private fun acceptDevicesSnapshot(frame: DevicesSnapshotFrame) {
        val root = frame.root
        val epoch = root.optLong("sampleEpochMs", 0L)
        if (epoch > 0L && epoch <= lastDevicesSnapshotEpoch) return
        val fresh = frame.fresh
        val confirmedEmpty = root.optBoolean("confirmedEmpty", false)
        if (fresh.isEmpty() && onlineDevices.isNotEmpty() && !confirmedEmpty) return
        if (epoch > 0L) lastDevicesSnapshotEpoch = epoch

        // The full snapshot owns terminal identity, online time and traffic. The
        // compact devices frame only smooths instantaneous speed between snapshots.
        realtimeSmoother.acceptDevices(root)
        val previousOnline = onlineDevices
        val previousByMac = previousOnline.associateBy { cleanMac(it.mac) }
        val freshWithPreservedRates = fresh.map { item ->
            val existing = previousByMac[cleanMac(item.mac)]
            if (existing != null) {
                val merged = mergeDeviceSnapshot(existing, item)
                // Frequent WSS snapshots omit bulky IPv6 history. Keep metadata
                // already read from Hub for addresses still present in this sample.
                val previousIpv6 = merged.ipv6Candidates.associateBy { it.address.lowercase() }
                val ipv6Candidates = merged.ipv6Candidates.map { current ->
                    if (current.source == "ipv6List") previousIpv6[current.address.lowercase()] ?: current else current
                }
                merged.copy(
                    realtimeUploadBytes = existing.realtimeUploadBytes,
                    realtimeDownloadBytes = existing.realtimeDownloadBytes,
                    ipv6Candidates = ipv6Candidates,
                )
            } else {
                item
            }
        }
        val freshByMac = freshWithPreservedRates.associateBy { cleanMac(it.mac) }
        val disappeared = previousOnline
            .filterNot { old -> freshByMac.containsKey(cleanMac(old.mac)) }
            .map { old ->
                old.asOfflinePreservingUnknown().copy(
                    offlineAt = old.offlineAt.ifBlank { offlineNow() },
                    lastSeenAt = old.lastSeenAt.ifBlank { offlineNow() },
                )
            }
        val updatedWatched = devices.map { current ->
            val currentMac = cleanMac(current.mac)
            val currentFresh = freshByMac[currentMac] ?: return@map current
            mergeDeviceSnapshot(current, currentFresh)
        }

        if (freshWithPreservedRates != onlineDevices) onlineDevices = freshWithPreservedRates
        if (updatedWatched != devices) devices = updatedWatched
        refreshOfflineDevices(offlineDevices + disappeared, freshWithPreservedRates)
        portMappingCache.updateFromApp(devices, onlineDevices, offlineDevices)
        persistCachesAsync()
    }

    private suspend fun calibrateRealtimeCache() {
        if (!foregroundActive || !ownsActiveWorkspace() || prefs.hub.isBlank() || prefs.token.isBlank()) return
        if (mqttConnected && realtimeDataFresh) return
        val requestedHub = prefs.hub
        val requestedToken = prefs.token
        val requestedSession = realtimeSessionGeneration
        val api = liteRealtimeApi
        supervisorScope {
            val router = async { runCatching { api.routerReceived() }.getOrNull() }
            val devicesRuntime = async { runCatching { api.devices() }.getOrNull() }
            router.await()?.let { received ->
                if (!foregroundActive || !ownsRealtimeSession(requestedSession, requestedHub, requestedToken)) return@let
                val sample = agedLiteRealtimeSample(received.payload,
                    SystemClock.elapsedRealtime() - received.receivedAtElapsedMs) ?: return@let
                realtimeSmoother.acceptRouter(sample)
                routerDashboardError = ""
            }
            val devicesPayload = devicesRuntime.await()
            if (!foregroundActive || !ownsRealtimeSession(requestedSession, requestedHub, requestedToken)) return@supervisorScope
            devicesPayload?.let { realtimeSmoother.acceptDevices(it) }
            val now = SystemClock.elapsedRealtime()
            val nextOnline = realtimeSmoother.renderDevices(onlineDevices, now)
            if (nextOnline !== onlineDevices) onlineDevices = nextOnline
            val nextDevices = realtimeSmoother.renderDevices(devices, now)
            if (nextDevices !== devices) devices = nextDevices
        }
    }

    private fun startRealtimeRendering() {
        if (liteRenderJob?.isActive == true) return
        liteRenderJob = stateScope.launch {
            while (isActive) {
                if (foregroundActive && (mqttConnected || realtimeFallbackActive)) {
                    val now = SystemClock.elapsedRealtime()
                    realtimeSmoother.renderRouter(routerDashboard, now)?.let { routerDashboard = it }
                    val nextOnline = realtimeSmoother.renderDevices(onlineDevices, now)
                    if (nextOnline !== onlineDevices) onlineDevices = nextOnline
                    val nextDevices = realtimeSmoother.renderDevices(devices, now)
                    if (nextDevices !== devices) devices = nextDevices
                    delay(RealtimeDisplaySmoother.FRAME_INTERVAL_MS)
                } else {
                    realtimeSmoother.pause()
                    delay(1_000L)
                }
            }
        }
    }

    private fun pauseRealtimeRendering() {
        liteRenderJob?.cancel()
        liteRenderJob = null
        realtimeSmoother.pause()
    }

    internal suspend fun ensureHubIdentity(): Boolean = identityMutex.withLock {
        if (!ownsActiveWorkspace()) return@withLock false
        val requestedHub = prefs.hub
        val token = prefs.token
        val expectedId = prefs.hubServerRouterId
        val pendingAtStart = prefs.pendingHubIdentity
        val recoverSavedRoot = hubChannelId(requestedHub).isBlank() && requestedHub.isNotBlank() &&
            prefs.verifiedHubBindingDigest != workspaceDigest(requestedHub + "|" + token) &&
            ((validRouterWorkspaceId(expectedId) && expectedId != DEFAULT_ROUTER_WORKSPACE_ID) ||
                cachedRouterSerialNumber(prefs).isNotBlank())
        if (!pendingAtStart && !recoverSavedRoot) return@withLock true
        try {
            val dns = prefs.hubDns
            message = "设置已保存，正在校验新连接"
            // A cached gateway default is not an explicit selection for pending verification.
            val verificationUrl = if (prefs.routerHubId.isBlank()) hubChannelRoot(requestedHub) else requestedHub
            val (hub, config) = resolvePendingHubConfig(prefs, verificationUrl, token, expectedId)
            if (!ownsActiveWorkspace() || prefs.hub != requestedHub || prefs.token != token ||
                prefs.hubDns != dns || prefs.hubServerRouterId != expectedId || prefs.pendingHubIdentity != pendingAtStart
            ) return@withLock false
            val channel = hubChannelId(hub)
            val verifiedServerId = if (channel.isNotBlank() && expectedId == DEFAULT_ROUTER_WORKSPACE_ID) "" else expectedId
            check(config.name.isNotBlank() &&
                workspaceRouterIdMatches(verifiedServerId, config.routerId) &&
                (channel.isBlank() || channel.equals(config.routerId, ignoreCase = true)) &&
                workspaceMatchesRouterConfig(prefs.workspaceId,
                prefs.routerFirmwareFamily, prefs.expectedHubRouterName, prefs.expectedHubRouterName, config.name)) {
                "目标 Hub 与当前路由器不一致，请检查地址和令牌"
            }
            if (channel.isNotBlank() && prefs.routerHubId != channel) prefs.routerHubId = channel
            check(prefs.hub == hub) { "无法保存已确认的 Hub 路由通道" }
            if (channel.isNotBlank()) prefs.hubServerRouterId = config.routerId
            prefs.verifiedHubBindingDigest = workspaceDigest(hub + "|" + token)
            prefs.pendingHubIdentity = false
            message = "设置已保存，正在连接"
            RouterRepositoryRegistry.get(prefs).start()
            true
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            message = "设置已保存，连接待恢复：${appErrorZh(error.message)}"
            false
        }
    }

    suspend fun startRealtime() {
        if (prefs.hub.isBlank() || prefs.token.isBlank()) return
        if (!ensureHubIdentity()) {
            if (identityRetryJob?.isActive != true) identityRetryJob = stateScope.launch {
                repeat(3) { attempt ->
                    delay(if (attempt == 0) 3_000L else 10_000L)
                    if (!ownsActiveWorkspace() || !foregroundActive) return@launch
                    if (ensureHubIdentity()) {
                        startRealtime()
                        launch { refreshAll(forceFull = true, silent = true) }
                        return@launch
                    }
                }
            }
            return
        }
        startRealtimeRendering()
        startRealtimeFallback()
        realtimeClient.start(prefs.hub, prefs.token)
        stateScope.launch { calibrateRealtimeCache() }
        if (prefs.pendingRouterSettings && routerSettingsJob?.isActive != true) routerSettingsJob = stateScope.launch {
            try {
                val saved = HubApi(prefs).putRouterConfig(RouterConfigUpdate(prefs.routerDisplayName,
                    prefs.routerUsername, prefs.routerLanUrl, prefs.routerPassword.takeIf(String::isNotBlank)))
                if (ownsActiveWorkspace()) {
                    prefs.pendingRouterSettings = false
                    prefs.routerPasswordConfigured = saved.passwordConfigured
                    message = "设置已保存，路由器配置已同步"
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { if (ownsActiveWorkspace()) message = "设置已保存，路由器配置待同步：${appErrorZh(error.message)}" }
        }
    }

    private fun startRealtimeFallback() {
        if (realtimeFallbackJob?.isActive == true) return
        realtimeFallbackJob = stateScope.launch {
            while (isActive) {
                delay(2_000L)
                if (!foregroundActive || prefs.hub.isBlank() || prefs.token.isBlank()) continue
                val now = SystemClock.elapsedRealtime()
                if (mqttConnected && lastWssRouterRealtimeAt == 0L && wssConnectedAt > 0L &&
                    now - wssConnectedAt < 20_000L
                ) continue
                if (!realtimeFallbackActive && realtimeDataFresh) continue
                val wssBeforeRequest = lastWssRouterRealtimeAt
                val requestedHub = prefs.hub
                val requestedToken = prefs.token
                val requestedSession = realtimeSessionGeneration
                val received = runCatching { liteRealtimeApi.routerReceived() }.getOrNull()
                val router = received?.let {
                    agedLiteRealtimeSample(it.payload, SystemClock.elapsedRealtime() - it.receivedAtElapsedMs)
                }
                if (!foregroundActive || !ownsRealtimeSession(requestedSession, requestedHub, requestedToken)) continue
                if (mqttConnected && lastWssRouterRealtimeAt != wssBeforeRequest) continue
                if (router != null && router.optLong("sampleEpochMs") >= lastRouterSampleEpochMs &&
                    usableLiteRealtimeSample(router, lastFallbackSampleEpochMs) && scheduleRealtimeFreshness(router)) {
                    lastFallbackSampleEpochMs = router.optLong("sampleEpochMs")
                    realtimeSmoother.acceptRouter(router)
                    routerDashboardError = ""
                    hubConnected = true
                    realtimeFallbackActive = true
                    realtimeDataFresh = true
                    lastRouterRealtimeAt = SystemClock.elapsedRealtime()
                    message = "实时数据由备用链路更新"
                    val devices = runCatching { liteRealtimeApi.devices() }.getOrNull()
                    if (foregroundActive && ownsRealtimeSession(requestedSession, requestedHub, requestedToken) &&
                        realtimeFallbackActive && devices != null) {
                        realtimeSmoother.acceptDevices(devices)
                    }
                } else if (realtimeFallbackActive && now - lastRouterRealtimeAt >= 10_000L) {
                    realtimeDataFresh = false
                    message = "路由器数据暂未更新，已保留上次结果"
                }
            }
        }
    }

    private fun scheduleRealtimeFreshness(sample: JSONObject): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (!realtimeFreshness.accept(sample.optLong("sampleEpochMs"), remainingLiteRealtimeFreshnessMs(sample), now)) return false
        lastRouterSampleEpochMs = realtimeFreshness.epoch
        val sampleEpochMs = lastRouterSampleEpochMs
        val deadline = realtimeFreshness.deadlineElapsedMs
        realtimeFreshnessJob?.cancel()
        realtimeFreshnessJob = stateScope.launch {
            // Main.immediate must suspend before the caller sets its fresh flags,
            // even if a one-millisecond budget elapsed during dispatch.
            delay(realtimeFreshness.remainingMs(SystemClock.elapsedRealtime()).coerceAtLeast(1L))
            if (foregroundActive && ownsActiveWorkspace() && lastRouterSampleEpochMs == sampleEpochMs &&
                realtimeFreshness.deadlineElapsedMs == deadline && !realtimeFreshness.isFresh(SystemClock.elapsedRealtime())) {
                realtimeDataFresh = false
                message = "路由器数据暂未更新，已保留上次结果"
            }
        }
        return realtimeFreshness.isFresh(SystemClock.elapsedRealtime())
    }

    suspend fun refreshRouterDashboard(silent: Boolean = true) {
        if (prefs.hub.isBlank() || prefs.token.isBlank()) return
        val requestedHub = prefs.hub
        val requestedToken = prefs.token
        val previous = routerDashboard
        runCatching { HubApi(prefs).getRouterDashboard() }
            .onSuccess { latest ->
                if (!ownsActiveWorkspace() || prefs.hub != requestedHub || prefs.token != requestedToken) return@onSuccess
                routerDashboard = mergeRouterDashboardSnapshot(routerDashboard ?: previous, latest)
                routerDashboard?.let { prefs.cacheRouterDashboard = it.toString() }
                routerDashboardError = ""
            }
            .onFailure { failure ->
                if (!ownsActiveWorkspace() || prefs.hub != requestedHub || prefs.token != requestedToken) return@onFailure
                if (routerDashboard == null && previous != null) {
                    routerDashboard = previous
                    routerDashboardError = ""
                } else {
                    routerDashboardError = appErrorZh(failure.message, "Hub 暂时无法获取路由器状态")
                    if (!silent) message = routerDashboardError
                }
            }
    }

    suspend fun requestRouterDashboardRefresh(): Long {
        val requestedHub = prefs.hub
        val requestedToken = prefs.token
        val previous = routerDashboard
        val nonce = HubApi(prefs).requestRouterDashboardRefresh()
        repeat(4) {
            delay(350L)
            if (!ownsActiveWorkspace() || prefs.hub != requestedHub || prefs.token != requestedToken) return nonce
            val latest = runCatching { HubApi(prefs).getRouterDashboard() }.getOrNull()
            if (!ownsActiveWorkspace() || prefs.hub != requestedHub || prefs.token != requestedToken) return nonce
            if (latest != null) {
                routerDashboard = mergeRouterDashboardSnapshot(routerDashboard ?: previous, latest)
                routerDashboard?.let { prefs.cacheRouterDashboard = it.toString() }
                routerDashboardError = ""
                if (latest.optLong("refreshCompletedNonce", 0L) >= nonce) return nonce
            }
        }
        if (ownsActiveWorkspace() && prefs.hub == requestedHub && prefs.token == requestedToken &&
            routerDashboard == null && previous != null) routerDashboard = previous
        return nonce
    }

    suspend fun refreshRouterCredentials(silent: Boolean = true) {
        if (prefs.hub.isBlank() || prefs.token.isBlank()) return
        val requestedHub = prefs.hub
        val requestedToken = prefs.token
        runCatching { HubApi(prefs).getRouterCredentials() }
            .onSuccess { if (ownsActiveWorkspace() && prefs.hub == requestedHub && prefs.token == requestedToken) routerCredentials = it }
            .onFailure { if (!silent && ownsActiveWorkspace() && prefs.hub == requestedHub && prefs.token == requestedToken) message = "路由器账号信息刷新失败：${it.message}" }
    }

    suspend fun requestRouterCredentialsRefresh(): Long {
        val requestedHub = prefs.hub
        val requestedToken = prefs.token
        val nonce = HubApi(prefs).requestRouterCredentialsRefresh()
        repeat(8) {
            delay(650L)
            if (!ownsActiveWorkspace() || prefs.hub != requestedHub || prefs.token != requestedToken) return nonce
            val latest = runCatching { HubApi(prefs).getRouterCredentials() }.getOrNull()
            if (!ownsActiveWorkspace() || prefs.hub != requestedHub || prefs.token != requestedToken) return nonce
            if (latest != null) {
                routerCredentials = latest
                if (latest.optLong("refreshCompletedNonce", 0L) >= nonce && !latest.optBoolean("stale", true)) return nonce
            }
        }
        return nonce
    }

    fun stopRealtime() {
        identityRetryJob?.cancel()
        identityRetryJob = null
        realtimeSessionGeneration += 1L
        realtimeFreshness.reset()
        wssConnectedAt = 0L
        realtimeClient.stop()
        realtimeFallbackJob?.cancel()
        realtimeFallbackJob = null
        realtimeFallbackActive = false
        realtimeFirstFrameJob?.cancel()
        realtimeFirstFrameJob = null
        pauseRealtimeRendering()
        realtimeFreshnessJob?.cancel()
        realtimeFreshnessJob = null
        mqttConnected = false
        realtimeDataFresh = false
        mqttState = HubRealtimeState.Disabled
    }

    fun setForeground(active: Boolean) {
        if (active && !foregroundActive) startupPresenceReminderPending = true
        foregroundActive = active
        if (!active) stopRealtime()
    }

    fun requestForegroundRecovery(forceFull: Boolean = false) {
        foregroundRecoverySignals.trySend(forceFull)
    }

    fun networkChanged() {
        if (!ownsActiveWorkspace()) return
        HubConnectionRequests.cancel(HubConnectionRequests.key(prefs.workspaceId, prefs.hub, prefs.token), invalidate = false)
        stopRealtime()
        requestForegroundRecovery(forceFull = true)
    }

    fun close() {
        realtimeClient.close()
        pauseRealtimeRendering()
        foregroundRecoverySignals.close()
        cacheScope.cancel()
        realtimeParseScope.cancel()
        stateScope.cancel()
    }

    private suspend fun syncFull(api: HubApi, silent: Boolean) {
        try {
            val snapshot = api.getSyncSnapshot()
            if (!ownsActiveWorkspace()) return
            applyFullSnapshot(snapshot, silent)
            prefs.syncRevision = snapshot.revision
            prefs.syncHub = prefs.hub
            prefs.lastFullSyncAt = System.currentTimeMillis()
        } catch (unsupported: HubSyncUnsupported) {
            fetchLegacyData(api, silent)
            prefs.syncRevision = 0L
            prefs.syncHub = prefs.hub
            prefs.lastFullSyncAt = System.currentTimeMillis()
        }
    }

    private fun applyFullSnapshot(snapshot: HubSyncSnapshot, silent: Boolean) {
        val previousEventKeys = events.mapTo(mutableSetOf(), ::eventNotificationIdentity)
        val online = applyDeviceOverrides(
            mergeIpv6NeighborsFromStatus(snapshot.statusRoot, retainDeviceModels(onlineDevices, snapshot.onlineDevices)),
            deviceOverrides
        )
        val watched = applyDeviceOverrides(mergeIpv6NeighborsFromStatus(snapshot.statusRoot, snapshot.watchedDevices), deviceOverrides)
        val normalizedEvents = normalizeDeviceEvents(snapshot.events)
        val disappeared = onlineDevices
            .filterNot { old -> online.any { cleanMac(it.mac) == cleanMac(old.mac) } }
            .map { old -> old.copy(online = false, offlineAt = old.offlineAt.ifBlank { offlineNow() }, lastSeenAt = old.lastSeenAt.ifBlank { offlineNow() }) }
        val archivedOffline = reconcileOfflineDevicesWithNormalizedEvents(
            applyDeviceOverrides(snapshot.offlineDevices + disappeared, deviceOverrides),
            normalizedEvents,
            online
        )
        val merged = preserveFollowedDeviceSnapshots(
            base = mergeDeviceCache(archivedOffline.filter { it.followedOverride == true }, mergeDeviceCache(devices, watched)),
            previous = devices,
            online = online,
            overrides = deviceOverrides
        )
        val statusChanged = status?.toString() != snapshot.statusRoot.toString()
        val devicesChanged = devices != merged
        val onlineChanged = onlineDevices != online
        val eventsChanged = events != normalizedEvents
        val offlineChanged = refreshOfflineDevices(archivedOffline, online)
        if (statusChanged) status = snapshot.statusRoot
        if (devicesChanged) devices = merged
        if (onlineChanged) onlineDevices = online
        if (eventsChanged) events = normalizedEvents
        portMappingCache.updateFromApp(devices, onlineDevices, offlineDevices)
        finishSuccessfulSync(previousEventKeys, dataChanged = statusChanged || devicesChanged || onlineChanged || offlineChanged || eventsChanged, silent = silent)
    }

    private suspend fun syncIncremental(api: HubApi, silent: Boolean) {
        val previousEventKeys = events.mapTo(mutableSetOf(), ::eventNotificationIdentity)
        var cursor = prefs.syncRevision
        var pageCount = 0
        var changed = false
        while (pageCount++ < 12) {
            val page = api.getSyncChanges(cursor)
            if (!ownsActiveWorkspace()) return
            if (page.fullRequired) throw HubRevisionGap("Hub 要求完整校准")
            var expected = cursor + 1L
            for (index in 0 until page.changes.length()) {
                val change = page.changes.optJSONObject(index) ?: continue
                val sequence = change.optLong("sequence", change.optLong("revision", -1L))
                if (sequence != expected) throw HubRevisionGap("增量序号中断：期望 $expected，收到 $sequence")
                changed = applyChange(change) || changed
                cursor = sequence
                expected++
            }
            if (page.changes.length() == 0 && page.nextRevision != cursor) {
                throw HubRevisionGap("增量游标不一致")
            }
            if (!page.hasMore) {
                if (cursor != page.revision) {
                    // Hub may have advanced while this page was in flight; request the next page.
                    continue
                }
                break
            }
        }
        if (pageCount > 12) throw HubRevisionGap("增量页数超过安全上限")
        prefs.syncRevision = cursor
        if (changed) {
            val currentStatus = status
            if (currentStatus != null) {
                val online = applyDeviceOverrides(mergeIpv6NeighborsFromStatus(currentStatus, onlineDevices), deviceOverrides)
                val watched = applyDeviceOverrides(mergeIpv6NeighborsFromStatus(currentStatus, devices), deviceOverrides)
                if (online != onlineDevices) onlineDevices = online
                if (watched != devices) devices = watched
            }
        }
        finishSuccessfulSync(previousEventKeys, dataChanged = changed, silent = silent)
    }

    private fun applyChange(change: JSONObject): Boolean {
        val entity = change.optString("entity")
        val operation = change.optString("operation")
        val key = change.optString("key")
        val payload = change.optJSONObject("payload")
        when (entity) {
            "status" -> {
                if (payload == null) return false
                val root = JSONObject().put("ok", true).put("data", payload)
                if (status?.toString() == root.toString()) return false
                status = root
                return true
            }
            "device", "online_device" -> {
                val source = if (entity == "device") devices else onlineDevices
                val removedOnline = if (entity == "online_device" && operation == "delete") {
                    source.firstOrNull { cleanMac(it.mac).equals(cleanMac(key), ignoreCase = true) }
                } else null
                val updated = if (operation == "delete") {
                    source.filterNot { cleanMac(it.mac).equals(cleanMac(key), ignoreCase = true) }
                } else {
                    val parsed = payload?.let { parseDeviceArray(JSONArray().put(it).toString()).firstOrNull() } ?: return false
                    val fixed = applyDeviceOverrides(listOf(parsed), deviceOverrides).first()
                    var found = false
                    val next = source.map {
                        if (cleanMac(it.mac).equals(cleanMac(fixed.mac), ignoreCase = true)) {
                            found = true
                            mergeDeviceSnapshot(it, fixed)
                        } else it
                    }.toMutableList()
                    if (!found) next += fixed
                    next
                }
                if (updated == source) return false
                if (entity == "device") {
                    devices = preserveFollowedDeviceSnapshots(
                        base = updated,
                        previous = devices + offlineDevices,
                        online = onlineDevices,
                        overrides = deviceOverrides
                    )
                } else {
                    onlineDevices = updated
                    val archived = removedOnline?.asOfflinePreservingUnknown()?.copy(
                        offlineAt = removedOnline.offlineAt.ifBlank { offlineNow() },
                        lastSeenAt = removedOnline.lastSeenAt.ifBlank { offlineNow() }
                    )
                    refreshOfflineDevices(if (archived == null) offlineDevices else offlineDevices + archived, updated)
                }
                return true
            }
            "event" -> {
                val updated = if (operation == "delete") {
                    val id = key.toIntOrNull()
                    events.filterNot { if (id != null) it.id == id else eventNotificationIdentity(it) == key }
                } else {
                    val parsed = payload?.let { parseEvents(JSONArray().put(it).toString()).firstOrNull() } ?: return false
                    normalizeDeviceEvents(listOf(parsed) + events.filterNot { it.id > 0 && it.id == parsed.id })
                }
                if (updated == events) return false
                events = updated
                refreshOfflineDevices(
                    reconcileOfflineDevicesWithNormalizedEvents(offlineDevices, events, onlineDevices),
                    onlineDevices
                )
                return true
            }
        }
        return false
    }

    private fun finishSuccessfulSync(previousEventKeys: Set<String>, dataChanged: Boolean, silent: Boolean) {
        if (dataChanged) {
            val webhookFavoriteChanges = prefs.syncWebhookFavoriteShortcuts(events)
            val currentData = status?.optJSONObject("data") ?: status
            val currentNas = currentData?.optJSONObject("nas")
            val currentRouter = currentData?.optJSONObject("router")
            val currentNasV6 = safeNasIpv6ForUi(currentNas, currentRouter)
            val liveVpnRows = buildVpnRowsForHome(currentData, currentNasV6, events)
            val liveFavoriteChanges = prefs.syncHomeVpnFavoriteShortcuts(liveVpnRows)
            if (webhookFavoriteChanges + liveFavoriteChanges > 0) favoriteSyncVersion++
        }
        CertificateReminderCenter.notifyDue(appContext, prefs)
        val notificationIdentity = "${prefs.hub.trimEnd('/')}#${prefs.token.trim()}"
        val silentBaseline = eventNotificationSessionIdentity != notificationIdentity
        eventNotificationSessionIdentity = notificationIdentity
        val notifyLatestPresenceOnOpen = startupPresenceReminderPending
        startupPresenceReminderPending = false
        if (dataChanged || silentBaseline || notifyLatestPresenceOnOpen) {
            val followedDeviceMacs = deviceOverrides.asSequence()
                .filter { it.followedOverride == true }
                .map { cleanMac(it.mac) }
                .filter(::isValidMac)
                .toSet()
            val notificationEvents = applyEventDeviceNames(
                if (silentBaseline) events.toList()
                else events.filter { eventNotificationIdentity(it) !in previousEventKeys },
                devices + onlineDevices + offlineDevices,
                deviceOverrides,
            )
            val startupPresenceEvents = if (notifyLatestPresenceOnOpen) {
                applyEventDeviceNames(
                    events.toList(),
                    devices + onlineDevices + offlineDevices,
                    deviceOverrides,
                )
            } else emptyList()
            cacheScope.launch {
                try {
                    if (notificationIdentity == "${prefs.hub.trimEnd('/')}#${prefs.token.trim()}") {
                        if (dataChanged || silentBaseline) {
                            EventNotificationCenter.notifyNewEvents(
                                appContext, notificationEvents,
                                hubIdentity = notificationIdentity, silentBaseline = silentBaseline,
                                followedDeviceMacs = followedDeviceMacs,
                            )
                        }
                        if (notifyLatestPresenceOnOpen) {
                            EventNotificationCenter.notifyLatestFollowedPresenceOnOpen(
                                appContext, startupPresenceEvents,
                                hubIdentity = notificationIdentity,
                                followedDeviceMacs = followedDeviceMacs,
                            )
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Notification permission/channel changes must not crash the data/UI sync.
                }
            }
        }
        prefs.eventNotificationBaselineReady = true
        if (dataChanged) {
            persistCachesAsync()
        }
        prefs.lastRefresh = nowClock()
        hubConnected = true
        // 只有真连上过的地址才配进下拉列表。
        rememberWorkingHubUrl()
        if (!silent) message = "刷新成功：${prefs.lastRefresh}"
    }

    /** 把当前正在工作的 Hub 地址记进「可用地址」，每个地址只写一次。 */
    private fun rememberWorkingHubUrl() {
        val url = normalizeHubBaseUrl(prefs.hub)
        if (url.isBlank() || url == lastRememberedHubUrl) return
        lastRememberedHubUrl = url
        prefs.addHistory("hub", url)
    }

    private fun persistCachesAsync() {
        val version = cacheWriteVersion.incrementAndGet()
        val statusText = status?.toString()
        val deviceSnapshot = devices.toList()
        val onlineSnapshot = onlineDevices.toList()
        val offlineSnapshot = offlineDevices.toList()
        val eventSnapshot = events.toList()
        cachePersistJob?.cancel()
        cachePersistJob = cacheScope.launch {
            delay(2_000L)
            if (!ownsActiveWorkspace()) return@launch
            val devicesText = JSONArray(deviceSnapshot.map { it.toJson() }).toString()
            val onlineText = JSONArray(onlineSnapshot.map { it.toJson() }).toString()
            val offlineText = JSONArray(offlineSnapshot.map { it.toJson() }).toString()
            val eventsText = JSONArray(eventSnapshot.map { it.toJson() }).toString()
            cacheWriteMutex.withLock {
                if (version != cacheWriteVersion.get()) return@withLock
                prefs.writeSnapshotCaches(statusText, devicesText, onlineText, offlineText, eventsText)
            }
        }
    }

    private fun refreshOfflineDevices(archived: List<DeviceItem>, online: List<DeviceItem> = onlineDevices): Boolean {
        val hidden = parseOfflineHiddenKeys(prefs.offlineHiddenKeysJson)
        val onlineKeys = online.map(::offlineDeviceIdentity).toSet()
        val retainedHidden = hidden - onlineKeys
        if (retainedHidden != hidden) prefs.offlineHiddenKeysJson = offlineHiddenKeysJson(retainedHidden)
        val next = aggregateOfflineDevices(applyDeviceOverrides(archived, deviceOverrides), online, retainedHidden)
        if (next == offlineDevices) return false
        offlineDevices = next
        return true
    }

    fun dismissOfflineDevice(device: DeviceItem) {
        val key = offlineDeviceIdentity(device)
        val hidden = parseOfflineHiddenKeys(prefs.offlineHiddenKeysJson) + key
        prefs.offlineHiddenKeysJson = offlineHiddenKeysJson(hidden)
        offlineDevices = offlineDevices.filterNot { offlineDeviceIdentity(it) == key }
        persistCachesAsync()
    }

    private suspend fun fetchLegacyData(api: HubApi, silent: Boolean) {
        val previousEventKeys = events.mapTo(mutableSetOf(), ::eventNotificationIdentity)
        val (stRoot, deviceLists, rawEvents) = coroutineScope {
            val statusRequest = async { api.getStatus() }
            val watchedRequest = async { api.getDevices(false) }
            val onlineRequest = async { api.getDevices(true) }
            val eventsRequest = async { api.getEvents() }
            Triple(statusRequest.await(), watchedRequest.await() to onlineRequest.await(), eventsRequest.await())
        }
        val devWatched = deviceLists.first
        val devOnline = deviceLists.second
        val evs = normalizeDeviceEvents(rawEvents)
        val statusChanged = status?.toString() != stRoot.toString()
        val devOnlineWithIpv6 = applyDeviceOverrides(
            mergeIpv6NeighborsFromStatus(stRoot, retainDeviceModels(onlineDevices, devOnline)),
            deviceOverrides
        )
        val devWatchedWithIpv6 = applyDeviceOverrides(mergeIpv6NeighborsFromStatus(stRoot, devWatched), deviceOverrides)
        val mergedDevices = preserveFollowedDeviceSnapshots(
            base = mergeDeviceCache(
                offlineDevices.filter { it.followedOverride == true },
                mergeDeviceCache(devices, devWatchedWithIpv6)
            ),
            previous = devices,
            online = devOnlineWithIpv6,
            overrides = deviceOverrides
        )
        val devicesChanged = devices != mergedDevices
        val onlineChanged = onlineDevices != devOnlineWithIpv6
        val disappeared = onlineDevices
            .filterNot { old -> devOnlineWithIpv6.any { cleanMac(it.mac) == cleanMac(old.mac) } }
            .map { old -> old.asOfflinePreservingUnknown().copy(offlineAt = old.offlineAt.ifBlank { offlineNow() }, lastSeenAt = old.lastSeenAt.ifBlank { offlineNow() }) }
        val offlineChanged = refreshOfflineDevices(
            reconcileOfflineDevicesWithNormalizedEvents(offlineDevices + disappeared, evs, devOnlineWithIpv6),
            devOnlineWithIpv6
        )
        val eventsChanged = events != evs
        if (statusChanged) status = stRoot
        if (devicesChanged) devices = mergedDevices
        if (onlineChanged) onlineDevices = devOnlineWithIpv6
        if (eventsChanged) events = evs
        portMappingCache.updateFromApp(devices, onlineDevices, offlineDevices)
        finishSuccessfulSync(previousEventKeys, dataChanged = statusChanged || devicesChanged || onlineChanged || offlineChanged || eventsChanged, silent = silent)
    }

    suspend fun clearForDifferentHub() {
        refreshMutex.withLock {
            cacheWriteVersion.incrementAndGet()
            cachePersistJob?.cancel()
            stopRealtime()
            realtimeSmoother.reset()
            status = null
            devices = emptyList()
            onlineDevices = emptyList()
            offlineDevices = emptyList()
            events = emptyList()
            routerDashboard = null
            routerCredentials = null
            routerDashboardError = ""
            prefs.clearHubSnapshotCache()
            portMappingCache.updateFromApp(devices, onlineDevices, offlineDevices)
        }
    }

    fun markHubChanged() {
        stopRealtime()
        liteRealtimeApi = LiteRealtimeApi(prefs)
        hubConnected = false
        lastRouterRealtimeAt = 0L
        lastWssRouterRealtimeAt = 0L
        lastWssSampleEpochMs = 0L
        lastFallbackSampleEpochMs = 0L
        lastRouterSampleEpochMs = 0L
        prefs.syncRevision = 0L
        prefs.lastFullSyncAt = 0L
        prefs.syncHub = ""
        message = "Hub 设置已变更 · 正在自动连接"
    }

    fun markHubSavedWithoutConnectionChange() {
        message = when {
            realtimeFallbackActive && realtimeDataFresh -> "实时数据由备用链路更新"
            realtimeDataFresh -> "实时同步正常"
            mqttConnected -> if (lastRouterRealtimeAt > 0L) "Hub 已连接，等待路由器最新数据" else "实时链路已连接，等待首帧数据"
            hubConnected -> "Hub 已连接，实时链路恢复中"
            else -> "Hub 设置已保存，等待自动连接"
        }
    }

    fun saveDeviceOverride(
        mac: String,
        remark: String,
        typeInput: String,
        wolEnabledOverride: Boolean?,
        followedOverride: Boolean? = null
    ) {
        val clean = cleanMac(mac)
        if (!isValidMac(clean)) {
            message = "MAC 地址无效，未保存设备备注"
            return
        }
        val normalizedType = normalizeDeviceTypeToken(typeInput).ifBlank { typeInput.trim() }
        val previous = deviceOverrides.firstOrNull { it.mac.equals(clean, ignoreCase = true) }
        val item = DeviceOverrideConfig(
            mac = clean,
            remark = remark.trim(),
            typeId = normalizedType,
            followedOverride = followedOverride ?: previous?.followedOverride,
            wolEnabledOverride = wolEnabledOverride,
            updatedAt = System.currentTimeMillis()
        )
        deviceOverrides = (listOf(item) + deviceOverrides.filterNot { it.mac.equals(clean, ignoreCase = true) }).take(200)
        prefs.deviceOverridesJson = deviceOverridesToJson(deviceOverrides)
        devices = applyDeviceOverrides(devices, deviceOverrides)
        onlineDevices = applyDeviceOverrides(onlineDevices, deviceOverrides)
        offlineDevices = applyDeviceOverrides(offlineDevices, deviceOverrides)
        if (item.followedOverride == true) {
            val snapshot = (onlineDevices + devices + offlineDevices).firstOrNull { cleanMac(it.mac) == clean }
            if (snapshot != null) {
                devices = listOf(snapshot) + devices.filterNot { it.mac.equals(clean, ignoreCase = true) }
            }
        }
        persistCachesAsync()
        message = "已保存设备备注：${item.remark.ifBlank { clean }}"
    }

    fun deleteDeviceOverride(mac: String) {
        val clean = cleanMac(mac)
        deviceOverrides = deviceOverrides.filterNot { it.mac.equals(clean, ignoreCase = true) }
        prefs.deviceOverridesJson = deviceOverridesToJson(deviceOverrides)
        devices = devices.map { d ->
            if (d.mac.equals(clean, ignoreCase = true)) d.copy(followedOverride = null) else d
        }
        onlineDevices = onlineDevices.map { d ->
            if (d.mac.equals(clean, ignoreCase = true)) d.copy(followedOverride = null) else d
        }
        offlineDevices = offlineDevices.map { d ->
            if (d.mac.equals(clean, ignoreCase = true)) d.copy(followedOverride = null) else d
        }
        persistCachesAsync()
        message = "已删除设备本地设置"
    }

    suspend fun wakeDevice(ctx: Context, device: DeviceItem): String {
        val mac = device.mac
        if (!isValidMac(mac)) throw RuntimeException("MAC 地址无效，无法 WOL")
        var lastError: Throwable? = null
        if (prefs.hub.isNotBlank()) {
            runCatching {
                val resp = HubApi(prefs).sendWol(mac)
                val msg = resp.optString("message").ifBlank { "Hub 已发送 WOL" }
                message = msg
                return msg
            }.onFailure { lastError = it }
        }
        val sent = sendWakeOnLanLocal(ctx, mac)
        val msg = if (sent > 0) "已发送 WOL 魔术包 · $sent 个广播地址" else "WOL 发送失败"
        message = msg
        if (sent <= 0) throw RuntimeException(lastError?.message ?: msg)
        return msg
    }

    suspend fun wakeMac(ctx: Context, mac: String): String {
        val clean = cleanMac(mac)
        if (!isValidMac(clean)) throw RuntimeException("MAC 地址无效，无法 WOL")
        val device = (onlineDevices + devices).firstOrNull { it.mac.equals(clean, ignoreCase = true) } ?: DeviceItem(
            name = clean,
            mac = clean,
            online = false,
            ip = "",
            ssid = "",
            band = "",
            rssi = "",
            rxrate = "",
            onlineSince = "",
            offlineAt = "",
            onlineDurationText = "",
            lastSeenAt = "",
            wolMode = "on"
        )
        return wakeDevice(ctx, device)
    }

    fun addOrUpdateWolDevice(item: WolDeviceConfig, syncDeviceOverride: Boolean = true) {
        val clean = cleanMac(item.mac)
        if (!isValidMac(clean)) {
            message = "MAC 地址无效，未保存 WOL 设备"
            return
        }
        val fixed = item.copy(mac = clean, id = item.id.ifBlank { clean }, typeId = normalizeDeviceTypeToken(item.typeId).ifBlank { item.typeId.ifBlank { "desktop" } }, updatedAt = System.currentTimeMillis())
        wolDevices = (listOf(fixed) + wolDevices.filterNot { it.mac.equals(clean, ignoreCase = true) }).take(80)
        prefs.wolDevicesJson = wolDevicesToJson(wolDevices)
        // 设备弹层自己已经按用户原文写过 override 了；这里再写一次会把清空成空的
        // 备注回填成设备名，还会把「关注」开关冲掉。
        if (syncDeviceOverride) saveDeviceOverride(clean, fixed.remark, fixed.typeId, fixed.enabled)
        message = "已保存 WOL 设备：${fixed.remark.ifBlank { fixed.mac }}"
    }

    fun toggleWolDevice(mac: String, enabled: Boolean) {
        val clean = cleanMac(mac)
        wolDevices = wolDevices.map { if (it.mac.equals(clean, ignoreCase = true)) it.copy(enabled = enabled, updatedAt = System.currentTimeMillis()) else it }
        prefs.wolDevicesJson = wolDevicesToJson(wolDevices)
        message = if (enabled) "已启用 WOL" else "已关闭 WOL"
    }

    fun deleteWolDevice(mac: String) {
        val clean = cleanMac(mac)
        wolDevices = wolDevices.filterNot { it.mac.equals(clean, ignoreCase = true) }
        prefs.wolDevicesJson = wolDevicesToJson(wolDevices)
        message = "已删除 WOL 设备"
    }

    suspend fun deleteEvent(event: EventItem) {
        if (event.id <= 0) { events = events.filterNot { it == event }; return }
        events = events.filterNot { it.id == event.id }
        message = "已删除事件，可通过刷新同步最新记录"
        withContext(Dispatchers.IO) {
            runCatching { HubApi(prefs).deleteEvent(event.id) }
            val currentEvents = events
            prefs.cacheEvents = JSONArray(currentEvents.map { it.toJson() }).toString()
        }
    }

    fun hideEventDay(date: String) {
        if (date.isBlank()) return
        hiddenEventDates = hiddenEventDates + date
        prefs.hiddenEventDatesJson = JSONArray(hiddenEventDates.sorted()).toString()
        message = "已删除 $date 的记录，每日总结不受影响"
    }
}


@Composable
fun LabProbeApp(initialPrefs: AppPrefs) {
    val context = LocalContext.current
    val rootPrefs = remember(context) {
        if (initialPrefs.workspaceId == DEFAULT_ROUTER_WORKSPACE_ID) initialPrefs
        else AppPrefs(context, DEFAULT_ROUTER_WORKSPACE_ID)
    }
    val scope = rememberCoroutineScope()
    val connectionEpoch = RouterWorkspaceStore.connectionEpoch
    var workspaceId by remember {
        val rows = loadVisibleRouterWorkspaces(context, rootPrefs.hubRoot,
            RouterWorkspaceStore.cachedList(context, rootPrefs.hubRoot))
        val restored = RouterWorkspaceStore.restoreActive(context, rootPrefs.hubRoot, rows)
        RouterConnectionStore.reset()
        mutableStateOf(restored)
    }
    var workspaces by remember { mutableStateOf(loadVisibleRouterWorkspaces(context, rootPrefs.hubRoot,
        RouterWorkspaceStore.cachedList(context, rootPrefs.hubRoot))) }
    var listingConfirmed by remember { mutableStateOf(false) }
    var listLoading by remember { mutableStateOf(false) }
    var listError by remember { mutableStateOf("") }
    var showPicker by remember { mutableStateOf(false) }
    var showAddRouter by remember { mutableStateOf(false) }
    var editingWorkspace by remember { mutableStateOf<RouterWorkspace?>(null) }
    // 本机改过路由器名字之后要重算显示出来的那一列 —— 偏好不是 State，读不出变化。
    var workspaceNamesEpoch by remember { mutableIntStateOf(0) }
    var workspaceCountsMap by remember { mutableStateOf<Map<String, WorkspaceDeviceCounts?>>(emptyMap()) }
    fun switchWorkspace(id: String) {
        // A stale picker action must not silently select another card instead.
        val target = id.takeIf { requested ->
            validRouterWorkspaceId(requested) && workspaces.any { it.routerId == requested }
        } ?: return
        if (target == workspaceId) return
        val row = workspaces.firstOrNull { it.routerId == target } ?: return
        val nextPrefs = AppPrefs(context, target)
        // 通道身份跟着这次选择落盘：之后的校验比 routerId，不再只比路由器叫什么。
        nextPrefs.hubServerRouterId = row.serverRouterId
        workspaceTokenForSwitch(
            targetHasOwnToken = nextPrefs.token.isNotBlank(),
            hubIsMultiChannel = hubIsMultiChannel(workspaces) &&
                hubChannelRoot(nextPrefs.hubRoot) == hubChannelRoot(rootPrefs.hubRoot),
            currentToken = AppPrefs(context, workspaceId).token,
        ).takeIf(String::isNotBlank)?.let { nextPrefs.token = it }
        RouterWorkspaceStore.activate(context, rootPrefs.hubRoot, target)
        RouterConnectionStore.reset()
        workspaceId = target
        showPicker = false
    }

    suspend fun loadWorkspaces() {
        val requestedEpoch = RouterWorkspaceStore.connectionEpoch
        val requestedHubRoot = rootPrefs.hubRoot
        listLoading = true
        listError = ""
        val result = runCatching { RouterWorkspaceApi(context, rootPrefs).list() }
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        if (RouterWorkspaceStore.connectionEpoch != requestedEpoch || rootPrefs.hubRoot != requestedHubRoot) return
        result
            .onSuccess { rows ->
                val visible = loadVisibleRouterWorkspaces(context, requestedHubRoot, rows, registryConfirmed = true)
                val resolvedId = registeredWorkspaceSelection(context, requestedHubRoot, visible, workspaceId)
                workspaces = preserveSelectedRouterWorkspace(
                    visible, resolvedId,
                    workspaces.firstOrNull { it.routerId == workspaceId },
                )
                if (resolvedId != workspaceId) switchWorkspace(resolvedId)
                listingConfirmed = true
            }
            .onFailure { failure ->
                if (!listingConfirmed) {
                    workspaces = preserveSelectedRouterWorkspace(
                        loadVisibleRouterWorkspaces(context, requestedHubRoot,
                            RouterWorkspaceStore.cachedList(context, requestedHubRoot)), workspaceId,
                        workspaces.firstOrNull { it.routerId == workspaceId },
                    )
                }
                listError = "路由器列表暂不可用：${uiMessageZh(failure.message)}"
            }
        listLoading = false
    }

    LaunchedEffect(showPicker, workspaces, connectionEpoch) {
        if (showPicker) {
            scope.launch { loadWorkspaces() }
            while (true) {
                val ids = workspaces.map { it.routerId }
                workspaceCountsMap = withContext(Dispatchers.Default) {
                    ids.associateWith { workspaceDeviceCounts(context, it) }
                }
                delay(2_000L)
            }
        }
    }
    val visibleWorkspaces = remember(workspaces, workspaceNamesEpoch, connectionEpoch, workspaceCountsMap) {
        workspaces.map { item ->
            val localCounts = workspaceCountsMap[item.routerId] ?: workspaceDeviceCounts(context, item.routerId)
            item.withLocalRouterName(context).copy(
                deviceCount = item.deviceCount ?: localCounts?.deviceCount,
                onlineDeviceCount = item.onlineDeviceCount ?: localCounts?.onlineDeviceCount,
                followedOnlineCount = localCounts?.followedOnlineCount ?: item.followedOnlineCount,
            )
        }
    }

    LaunchedEffect(connectionEpoch) {
        RouterConnectionStore.reset()
        workspaces = preserveSelectedRouterWorkspace(
            loadVisibleRouterWorkspaces(context, rootPrefs.hubRoot,
                RouterWorkspaceStore.cachedList(context, rootPrefs.hubRoot)), workspaceId,
            workspaces.firstOrNull { it.routerId == workspaceId },
        )
        listingConfirmed = false
        listError = ""
        showPicker = false
        loadWorkspaces()
    }

    val prefs = remember(context, workspaceId, connectionEpoch) { AppPrefs(context, workspaceId) }
    // 路由器列表只是「还有谁可以切」的元数据。默认路由器有自己的本地令牌和缓存，
    // 足够直接开跑 —— 让 /api/routers 慢、404 或只有多路由 Hub 才有这个接口时，
    // 首页陪着转圈是不可接受的。
    LaunchedEffect(prefs) {
        if (workspaces.none { it.routerId == workspaceId && it.localDraft && prefs.token.isBlank() }) {
            AgentUpdateCoordinator.bind(prefs)
            RouterRepositoryRegistry.get(prefs).start()
        }
    }
    val currentWorkspace = visibleWorkspaces.firstOrNull { it.routerId == workspaceId }
        ?: defaultRouterWorkspace().withLocalRouterName(context)
    if (showPicker) {
        RouterWorkspacePickerDialog(
            workspaces = visibleWorkspaces,
            selectedId = workspaceId,
            listingConfirmed = listingConfirmed,
            loading = listLoading,
            error = listError,
            onSelect = ::switchWorkspace,
            onEdit = { editingWorkspace = it },
            onAdd = { showPicker = false; showAddRouter = true },
            onRefresh = { scope.launch { loadWorkspaces() } },
            onDismiss = { showPicker = false },
        )
    }
    if (showAddRouter) AddRouterWorkspaceDialog(
        onDismiss = { showAddRouter = false },
        onAdd = { name ->
            val clean = name.trim()
            val item = LocalRouterWorkspaceRegistry.add(context, rootPrefs.hubRoot, clean)
            val newPrefs = AppPrefs(context, item.routerId)
            newPrefs.routerDisplayName = clean
            newPrefs.routerUsername = "admin"
            workspaces = loadVisibleRouterWorkspaces(context, rootPrefs.hubRoot,
                RouterWorkspaceStore.cachedList(context, rootPrefs.hubRoot))
            showAddRouter = false
            switchWorkspace(item.routerId)
        },
    )
    editingWorkspace?.let { target ->
        RouterWorkspaceEditDialog(
            target = target,
            hubRoot = rootPrefs.hubRoot,
            onDismiss = { editingWorkspace = null },
            onNameSaved = { workspaceNamesEpoch++ },
            onDeleted = {
                editingWorkspace = null
                showPicker = false
                workspaces = workspaces.filterNot { it.routerId == target.routerId }
                val next = workspaceSelectionAfterDeletion(workspaceId, target.routerId, workspaces)
                if (next != workspaceId) switchWorkspace(next)
                workspaceNamesEpoch++
                scope.launch { loadWorkspaces() }
            },
            onSetDefault = {
                if (setRouterWorkspaceStartupDefault(context, rootPrefs, target)) {
                    val rows = runCatching { RouterWorkspaceApi(context, rootPrefs).list() }
                        .getOrElse { RouterWorkspaceStore.cachedList(context, rootPrefs.hubRoot) }
                    workspaces = preserveSelectedRouterWorkspace(
                        loadVisibleRouterWorkspaces(context, rootPrefs.hubRoot, rows), workspaceId,
                        workspaces.firstOrNull { it.routerId == workspaceId },
                    )
                }
            },
        )
    }
    val connectionInitialRoute = remember(workspaceId, connectionEpoch) {
        if (RouterWorkspaceStore.consumeSettingsRestore(workspaceId)) "settings" else
            if (workspaceId != DEFAULT_ROUTER_WORKSPACE_ID && (prefs.token.isBlank() || prefs.hub.isBlank())) "settings" else "home"
    }
    key(workspaceId, RouterWorkspaceStore.activationVersion()) {
        LabProbeWorkspaceApp(
            prefs = prefs,
            routerWorkspace = currentWorkspace,
            workspaces = visibleWorkspaces,
            onOpenRouterWorkspaces = { showPicker = true },
            initialRoute = connectionInitialRoute,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LabProbeWorkspaceApp(
    prefs: AppPrefs,
    routerWorkspace: RouterWorkspace,
    workspaces: List<RouterWorkspace>,
    onOpenRouterWorkspaces: () -> Unit,
    initialRoute: String,
) {
    var route by rememberSaveable { mutableStateOf(initialRoute) }
    LaunchedEffect(initialRoute) {
        if (initialRoute == "settings") route = "settings"
    }
    var selectedDeviceMac by rememberSaveable { mutableStateOf<String?>(null) }
    var childInternetReturnRoute by rememberSaveable { mutableStateOf("device_detail") }
    var childInternetOverviewReturnRoute by rememberSaveable { mutableStateOf("devices") }
    var childInternetOverviewOriginMac by rememberSaveable { mutableStateOf<String?>(null) }
    var toolReturnRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var nestedToolReturnRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsReturnRoute by rememberSaveable { mutableStateOf("home") }
    var dailyReturnRoute by rememberSaveable { mutableStateOf("events") }
    var aiChatReturnRoute by rememberSaveable { mutableStateOf("home") }
    var aiSettingsReturnRoute by rememberSaveable { mutableStateOf("home") }
    var favoritesReturnRoute by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(AppNavigator.pendingRoute) {
        AppNavigator.pendingRoute?.let { requested ->
            val requestedDeviceMac = AppNavigator.pendingDeviceMac
            AppNavigator.pendingRoute = null
            AppNavigator.pendingDeviceMac = null
            if (notificationRoute(requested) != null) {
                if (requested == "daily" && route != "daily") dailyReturnRoute = route
                if (requested == "ai_chat" && route != "ai_chat") aiChatReturnRoute = route
                if (requested == "settings" && route != "settings") settingsReturnRoute = route
                if (requested == "device_detail") {
                    val mac = requestedDeviceMac?.let(::cleanMac)?.takeIf(::isValidMac)
                    if (mac == null) {
                        route = "devices"
                        return@let
                    }
                    selectedDeviceMac = mac
                }
                route = requested
            }
        }
    }
    var autoRefresh by remember { mutableStateOf("实时") }
    val context = LocalContext.current
    val state = remember { AppState(prefs, context) }
    // Preview/test code may opt into FakeChildInternetRepository explicitly;
    // the installed app always uses the Hub-backed implementation.
    val childInternetRepository = remember(prefs, prefs.hub, prefs.token) { RealChildInternetRepository(prefs) }
    val scope = rememberCoroutineScope()
    var appForeground by remember { mutableStateOf(true) }
    val diagnosisProbes = remember(state, prefs) { DiagnosisProbes(context.applicationContext, prefs, state) }
    var diagnosisProgress by remember { mutableStateOf(DiagnosisProgress()) }
    var diagnosisJob by remember { mutableStateOf<Job?>(null) }
    fun startDiagnosis() {
        if (diagnosisJob?.isCompleted == false) return
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val initialNetwork = manager?.activeNetwork
        val initialHub = prefs.hub
        val initialToken = prefs.token
        diagnosisProgress = DiagnosisProgress(running = true)
        diagnosisJob = scope.launch {
            try {
                DiagnosisRunner().run(probe = { check ->
                    fun requireSameNetwork() {
                        if (manager?.activeNetwork != initialNetwork || prefs.hub != initialHub || prefs.token != initialToken) {
                            throw CancellationException("诊断期间网络或 Hub 配置已切换")
                        }
                    }
                    requireSameNetwork()
                    diagnosisProbes.check(check).also { requireSameNetwork() }
                }) { diagnosisProgress = it }
            } catch (cancelled: CancellationException) {
                diagnosisProgress = diagnosisProgress.copy(running = false, current = null, cancelled = true)
                throw cancelled
            }
        }
    }
    LaunchedEffect(appForeground) {
        if (!appForeground) diagnosisJob?.cancel()
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) CertificateReminderCenter.notifyDue(context, prefs)
    }
    val darkHealth = false
    LaunchedEffect(darkHealth) {
        context.findActivity()?.let { activity ->
            activity.applyLabProbeSystemBars()
            if (darkHealth) {
                val bars = androidx.core.view.WindowInsetsControllerCompat(activity.window, activity.window.decorView)
                bars.isAppearanceLightStatusBars = false
                bars.isAppearanceLightNavigationBars = false
                activity.window.navigationBarColor = android.graphics.Color.rgb(16, 23, 31)
            }
        }
    }
    // Save every AI notice in a Hub-scoped inbox before advancing the cursor.
    // System banners remain separate from chat messages and model context.
    LaunchedEffect(prefs.hub, prefs.token) {
        val aiStore = AiSettingsStore(context)
        val aiClient = AiApiClient(aiStore, prefs.hub, prefs.token, appPrefs = prefs)
        if (prefs.hub.isBlank()) return@LaunchedEffect
        var baselinePending = true
        while (isActive) {
            try {
                val cursor = withContext(Dispatchers.IO) { aiStore.lastNotificationId(aiClient.identity) }
                val rows = aiClient.notifications(cursor)
                ensureActive()
                if (aiClient.identity != "${prefs.hub.trimEnd('/')}#${prefs.token.trim()}") break
                val batch = planAiNotificationBatch(cursor, baselinePending, rows)
                val inserted = withContext(Dispatchers.IO) {
                    val inbox = AiNotificationInboxStore(context)
                    try { inbox.save(aiClient.identity, batch.rows) } finally { inbox.close() }
                }
                // A failed local write must leave the cursor untouched, so the next poll retries.
                val saved = withContext(Dispatchers.IO) {
                    aiStore.saveLastNotificationId(aiClient.identity, batch.cursor)
                }
                ensureActive()
                if (aiClient.identity != "${prefs.hub.trimEnd('/')}#${prefs.token.trim()}") break
                if (saved) {
                    baselinePending = batch.baselinePending
                    val insertedIds = inserted.mapTo(mutableSetOf()) { it.id }
                    batch.alertRows.filter { it.id.toString() in insertedIds }.forEach { row ->
                        withContext(Dispatchers.IO) {
                            AiNotifier.notifyAssistantMessage(
                                context, row.title, row.content, route = "ai_chat",
                                notificationId = row.id, hubIdentity = aiClient.identity,
                                alreadyStored = true,
                            )
                        }
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                // A later poll recovers; notification delivery must not affect chat state.
            }
            delay(15_000)
        }
    }
    DisposableEffect(context) {
        val activity = context.findActivity() as? ComponentActivity
        var startedOnce = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    val wasForeground = appForeground
                    appForeground = true
                    state.setForeground(true)
                    if (startedOnce && (!wasForeground || event == Lifecycle.Event.ON_RESUME)) {
                        state.requestForegroundRecovery(forceFull = false)
                    }
                    startedOnce = true
                }
                Lifecycle.Event.ON_STOP -> {
                    appForeground = false
                    state.setForeground(false)
                }
                else -> Unit
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        var seenNetwork = false
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (seenNetwork && appForeground) {
                    scope.launch {
                        state.networkChanged()
                        diagnosisJob?.cancel()
                        if (diagnosisProgress.result != null) diagnosisProgress = DiagnosisProgress()
                    }
                }
                seenNetwork = true
            }
            override fun onLost(network: Network) {
                if (manager?.activeNetwork == null || manager?.activeNetwork == network) scope.launch {
                    diagnosisJob?.cancel()
                    if (diagnosisProgress.result != null) diagnosisProgress = DiagnosisProgress()
                }
            }
        }
        runCatching { manager?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { manager?.unregisterNetworkCallback(callback) } }
    }
    var latestUpdate by remember { mutableStateOf<GitHubUpdateInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateChecking by remember { mutableStateOf(false) }
    var ignoredUpdateCode by remember { mutableStateOf(prefs.ignoredUpdateCode) }
    var downloadUi by remember { mutableStateOf(UpdateDownloadUi()) }
    var showUpdateBar by remember { mutableStateOf(false) }
    var backgroundUpdateRequested by remember { mutableStateOf(false) }
    var installAfterDownload by remember { mutableStateOf(false) }
    var updateDownloadJob by remember { mutableStateOf<Job?>(null) }
    fun pendingUpdate(): Boolean = latestUpdate?.let { it.hasUpdate && ignoredUpdateCode != it.versionCode } == true
    fun openGithub(info: GitHubUpdateInfo? = latestUpdate) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info?.htmlUrl?.takeIf { it.isNotBlank() } ?: AppVersion.GITHUB))) }
    }
    fun cancelUpdateDownload(resetUi: Boolean = true) {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        installAfterDownload = false
        backgroundUpdateRequested = false
        showUpdateBar = false
        if (resetUi) downloadUi = UpdateDownloadUi()
    }
    fun startUpdateDownload(info: GitHubUpdateInfo?, installAfter: Boolean) {
        val target = info ?: return
        updateDownloadJob?.cancel()
        installAfterDownload = installAfter
        backgroundUpdateRequested = !installAfter
        showUpdateBar = !installAfter
        val job = scope.launch {
            val runningJob = coroutineContext[Job]
            downloadUi = UpdateDownloadUi(phase = "downloading", total = target.apkSize)
            runCatching {
                downloadUpdateApk(context, target) { progress -> downloadUi = progress }
            }.onSuccess { file ->
                downloadUi = UpdateDownloadUi(phase = "done", downloaded = file.length(), total = target.apkSize, filePath = file.absolutePath)
                if (installAfterDownload) installApk(context, file)
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) {
                    downloadUi = UpdateDownloadUi()
                } else {
                    downloadUi = UpdateDownloadUi(phase = "error", total = target.apkSize, error = e.message ?: e.javaClass.simpleName)
                }
            }
            if (updateDownloadJob == runningJob) updateDownloadJob = null
        }
        updateDownloadJob = job
    }

    LaunchedEffect(Unit) {
        EventNotificationCenter.ensureChannel(context)
        CertificateReminderCenter.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        CertificateReminderCenter.notifyDue(context, prefs)
        // Establish Hub-native WSS and HTTP sync independently. Identity
        // verification is shared by the existing identity mutex.
        launch { state.startRealtime() }
        launch { state.refreshAll(forceFull = true) }
        delay(1500L)
        updateChecking = true
        runCatching { fetchGithubLatestInfo() }
            .onSuccess { info ->
                latestUpdate = info
                prefs.lastUpdateCheckAt = System.currentTimeMillis()
                if (info.hasUpdate && prefs.ignoredUpdateCode != info.versionCode) showUpdateDialog = true
            }
        updateChecking = false
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(FULL_SYNC_INTERVAL_MS)
            if (appForeground) state.refreshAll(forceFull = true, silent = true)
        }
    }
    DisposableEffect(state) {
        onDispose { state.close() }
    }
    DisposableEffect(childInternetRepository) {
        onDispose { childInternetRepository.close() }
    }

    val light = lightColorScheme(
        primary = LabV2.Primary,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDCEAFF),
        onPrimaryContainer = LabV2.Ink,
        secondary = LabV2.Primary,
        tertiary = LabV2.Amber,
        background = LabV2.BackgroundMid,
        surface = Color.White,
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color.White,
        surfaceContainerLow = Color(0xFFFAFCFF),
        surfaceContainerLowest = Color.White,
        surfaceTint = Color.Transparent,
        surfaceVariant = LabV2.FieldSoft,
        outline = LabV2.BorderStrong,
        onSurface = LabV2.Ink,
        onSurfaceVariant = LabV2.InkMuted,
        error = LabV2.Red
    )

    MaterialTheme(colorScheme = light, typography = LabMaterialTypography) {
        val mainRoutes = listOf("home", "devices", "tools", "router_tools", "events", "favorites")
        val navTitles = listOf("首页", "设备", "工具", "路由", "记录", "收藏")
        val navIcons = listOf(Icons.Rounded.Dashboard, Icons.Rounded.Devices, Icons.Rounded.Build, Icons.Rounded.Router, Icons.Rounded.History, Icons.Rounded.Star)
        val normalized = when {
            route.startsWith("tool_") -> toolReturnRoute?.takeIf { it in mainRoutes } ?: "tools"
            route == "daily" -> dailyReturnRoute.takeIf { it in mainRoutes } ?: "events"
            route == "health_score" || route == "network_health" -> "home"
            route == "router_status" -> "home"
            route == "router_settings" -> "home"
            route == "wol" -> "devices"
            route == "device_traffic" || route == "device_detail" -> "devices"
            route == "child_internet_overview" || route == "child_internet_device" || route == "child_internet_picker" -> childInternetReturnRoute.takeIf { it in mainRoutes } ?: "devices"
            route == "settings" -> settingsReturnRoute.takeIf { it in mainRoutes } ?: "home"
            route == "ai_settings" || route == "ai_chat" || route == "ai_usage" -> "home"
            else -> route
        }
        val selected = mainRoutes.indexOf(normalized).let { if (it < 0) 0 else it }
        val navigate: (String) -> Unit = { target ->
            if (target.startsWith("tool_")) toolReturnRoute = when {
                route == "router_settings" -> "router_settings"
                route in mainRoutes -> route
                else -> normalized
            }
            if (target == "child_internet_overview" && route != "device_detail") {
                childInternetReturnRoute = if (route in mainRoutes) route else "devices"
                childInternetOverviewReturnRoute = childInternetReturnRoute
                childInternetOverviewOriginMac = null
            }
            if (target == "settings") settingsReturnRoute = if (route in mainRoutes) route else "home"
            if (target == "daily") dailyReturnRoute = if (route in mainRoutes) route else normalized
            if (target == "ai_settings") aiSettingsReturnRoute = route
            if (target == "ai_chat") aiChatReturnRoute = route
            route = target
        }
        val saveableStateHolder = rememberSaveableStateHolder()
        val backFromTool: () -> Unit = {
            val current = route
            var destination = when (current) {
                "tool_nat_history" -> "tool_nat"
                "tool_ssh_history" -> "tool_ssh"
                else -> toolReturnRoute ?: if (current == "tool_router_webhook") "router_settings" else "tools"
            }
            if (destination == current) {
                destination = nestedToolReturnRoute ?: if (current == "tool_router_webhook") "router_settings" else "tools"
            }
            route = destination
            toolReturnRoute = if (destination == "tool_portmap" || destination == "tool_stun" || destination == "tool_router_webhook") {
                nestedToolReturnRoute
            } else {
                null
            }
            nestedToolReturnRoute = null
        }
        BackHandler(route.startsWith("tool_") || route == "daily" || route == "health_score" || route == "network_health" || route == "router_status" || route == "router_settings" || route == "wol" || route == "devices" || route == "device_traffic" || route == "device_detail" || route == "child_internet_overview" || route == "child_internet_device" || route == "child_internet_picker" || route == "settings" || route == "https_certificates" || route == "ai_settings" || route == "ai_chat" || route == "ai_usage") {
            if (route.startsWith("tool_")) {
                backFromTool()
            } else {
                route = when (route) {
                    "daily" -> dailyReturnRoute
                    "health_score", "network_health" -> "home"
                    "router_status" -> "home"
                    "router_settings" -> "home"
                    "wol" -> "home"
                    "devices" -> "home"
                    "device_traffic" -> "devices"
                    "device_detail" -> "devices"
                    "child_internet_overview" -> {
                        childInternetOverviewOriginMac?.let { selectedDeviceMac = it }
                        childInternetOverviewReturnRoute
                    }
                    "child_internet_device" -> childInternetReturnRoute
                    "child_internet_picker" -> "child_internet_overview"
                    "settings" -> settingsReturnRoute
                    "https_certificates" -> "settings"
                    "ai_settings" -> aiSettingsReturnRoute
                    "ai_chat" -> aiChatReturnRoute
                    "ai_usage" -> "ai_settings"
                    else -> "home"
                }
            }
        }

        val topNav: @Composable () -> Unit = {
            OneUiTopNav(navTitles, navIcons, selected, themeAware = false) { route = mainRoutes[it] }
        }

        var pageSwipeOffset by remember { mutableStateOf(0f) }
        val primaryPageSwipeModifier = if (route in mainRoutes && route != "events") {
            Modifier.pointerInput(route, selected) {
                detectHorizontalDragGestures(
                    onDragStart = { pageSwipeOffset = 0f },
                    onDragCancel = { pageSwipeOffset = 0f },
                    onDragEnd = {
                        val threshold = 72.dp.toPx()
                        val nextIndex = when {
                            pageSwipeOffset <= -threshold && selected < mainRoutes.lastIndex -> selected + 1
                            pageSwipeOffset >= threshold && selected > 0 -> selected - 1
                            else -> selected
                        }
                        if (nextIndex != selected) route = mainRoutes[nextIndex]
                        pageSwipeOffset = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (!change.isConsumed) pageSwipeOffset += dragAmount
                    }
                )
            }
        } else Modifier
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { pad ->
            Box(Modifier.fillMaxSize().then(if (darkHealth) Modifier.background(Color(0xFF10171F)) else Modifier.appBackground())) {
                // 儿童上网设备页的顶部是一条渐变蓝带，官方把它一直铺到状态栏。宿主这里
                // 吃了 safeDrawing 的顶部 inset，页面就永远画不到那条带子上面 —— 只对
                // 这一个路由让开顶部，页面自己用 statusBarsPadding 撑内容。
                val pageInsets = if (route == "child_internet_device") {
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                } else WindowInsets.safeDrawing
                Box(Modifier.fillMaxSize().padding(pad).windowInsetsPadding(pageInsets)) {
                    AnimatedContent(
                        targetState = route,
                        modifier = Modifier.fillMaxSize().then(primaryPageSwipeModifier),
                        label = "route",
                        transitionSpec = {
                            val initialIndex = mainRoutes.indexOf(initialState)
                            val targetIndex = mainRoutes.indexOf(targetState)
                            if (initialIndex >= 0 && targetIndex >= 0 && initialIndex != targetIndex) {
                                val forward = targetIndex > initialIndex
                                val nudge = 28
                                val slideIn = slideInHorizontally(
                                    animationSpec = tween(180, easing = FastOutSlowInEasing)
                                ) { if (forward) nudge else -nudge } + fadeIn(tween(180))
                                val slideOut = slideOutHorizontally(
                                    animationSpec = tween(140, easing = FastOutSlowInEasing)
                                ) { if (forward) -nudge / 2 else nudge / 2 } + fadeOut(tween(140))
                                slideIn togetherWith slideOut
                            } else {
                                val isReturningToMain = targetState in mainRoutes && initialState !in mainRoutes
                                // 返回路由设置 = 从其子页(tool_*)退回;从一级页正向进入时走前进动画
                                val isReturningToRouterSettings = targetState == "router_settings" && initialState.startsWith("tool_")
                                val isReturningToTools = targetState == "tools"
                                val isReturningToDevices = targetState == "devices" && (initialState == "device_detail" || initialState == "device_traffic" || initialState == "child_internet_overview")
                                val isReturningFromChildInternet = initialState == "child_internet_device" && targetState == childInternetReturnRoute
                                val isReturningFromPicker = initialState == "child_internet_picker" && targetState == "child_internet_overview"
                                val isBackward = isReturningToMain || isReturningToRouterSettings || isReturningToTools || isReturningToDevices || isReturningFromChildInternet || isReturningFromPicker

                                if (isBackward) {
                                    val slideIn = slideInHorizontally(
                                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                                    ) { -it / 5 } + fadeIn(tween(120))
                                    val slideOut = slideOutHorizontally(
                                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                                    ) { it }
                                    slideIn togetherWith slideOut
                                } else {
                                    val slideIn = slideInHorizontally(
                                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                                    ) { it }
                                    val slideOut = slideOutHorizontally(
                                        animationSpec = tween(220, easing = FastOutSlowInEasing)
                                    ) { -it / 5 } + fadeOut(tween(120))
                                    slideIn togetherWith slideOut
                                }
                            }
                        }
                    ) { r ->
                        saveableStateHolder.SaveableStateProvider(r) {
                            val routeIsDark = r == "health_score" || r == "network_health"
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .then(if (routeIsDark) Modifier.background(Color(0xFF10171F)) else Modifier.appBackground())
                            ) {
                                LabMaterialReferenceTheme(r) { when (r) {
                        "home" -> HomeScreen(prefs, state, autoRefresh, { autoRefresh = it; prefs.autoRefresh = it }, { scope.launch { state.refreshAll() } }, navigate, topNav, pendingUpdate(), onUpdateFound = { info -> latestUpdate = info; showUpdateDialog = true }, childInternet = childInternetRepository, routerWorkspace = routerWorkspace, onOpenRouterWorkspaces = onOpenRouterWorkspaces) { showUpdateDialog = true }
                        "health_score", "network_health" -> NetworkHealthScreen(
                            prefs = prefs,
                            state = state,
                            progress = diagnosisProgress,
                            onStart = ::startDiagnosis,
                            onCancel = { diagnosisJob?.cancel() },
                            onBack = { route = "home" }
                        )
                        "router_status" -> RouterStatusScreen(prefs, state, onBack = { route = "home" }, onOpenDevices = { route = "devices" })
                        "router_settings" -> RouterSettingsScreen(prefs, onBack = { route = "home" }) { target -> navigate(target) }
                        "wol" -> WolDetailScreen(state) { route = "home" }
                        "devices" -> DevicesScreen(state, topNav, onOpenTraffic = { route = "device_traffic" }, onOpenDetails = { mac -> selectedDeviceMac = mac; route = "device_detail" })
                        "device_traffic" -> TodayTrafficScreen(state) { route = "devices" }
                        "device_detail" -> DeviceDetailScreen(
                            state = state,
                            deviceMac = selectedDeviceMac,
                            onBack = { route = "devices" },
                            onOpenChildInternet = { childInternetReturnRoute = "device_detail"; route = "child_internet_device" },
                            onOpenChildInternetOverview = {
                                childInternetOverviewOriginMac = selectedDeviceMac
                                childInternetOverviewReturnRoute = "device_detail"
                                route = "child_internet_overview"
                            },
                            onOpenPortMap = { toolReturnRoute = "device_detail"; route = "tool_portmap" },
                            onOpenSsh = { toolReturnRoute = "device_detail"; route = "tool_ssh" },
                            childInternetRepository = childInternetRepository
                        )
                        "child_internet_overview" -> {
                            val allDevices = remember(state.devices, state.onlineDevices, state.offlineDevices) {
                                mergeSharedDeviceState(state.offlineDevices + state.devices, state.onlineDevices)
                            }
                            ChildInternetOverviewScreen(
                                onBack = {
                                    childInternetOverviewOriginMac?.let { selectedDeviceMac = it }
                                    route = childInternetOverviewReturnRoute
                                },
                                repository = childInternetRepository,
                                devices = allDevices,
                                onAddDevice = { route = "child_internet_picker" },
                                onOpenDevice = { deviceId ->
                                    selectedDeviceMac = deviceId
                                    childInternetReturnRoute = "child_internet_overview"
                                    route = "child_internet_device"
                                }
                            )
                        }
                        "child_internet_picker" -> {
                            val allDevices = remember(state.devices, state.onlineDevices, state.offlineDevices) {
                                mergeSharedDeviceState(state.offlineDevices + state.devices, state.onlineDevices)
                            }
                            ChildInternetDevicePickerScreen(
                                repository = childInternetRepository,
                                devices = allDevices,
                                onBack = { route = "child_internet_overview" }
                            )
                        }
                        "child_internet_device" -> ChildInternetDeviceScreen(
                            state = state,
                            deviceId = selectedDeviceMac,
                            repository = childInternetRepository,
                            onBack = { route = childInternetReturnRoute }
                        )
                        "tools" -> ToolsHomeScreen(prefs, topNav) {
                            toolReturnRoute = null
                            if (it == "ai_settings") aiSettingsReturnRoute = "tools"
                            route = it
                        }
                        "router_tools" -> RouterToolsScreen(prefs, topNav) { target -> navigate(target) }
                        "events" -> EventsScreen(state, { scope.launch { state.refreshAll(forceFull = true) } }, { dailyReturnRoute = "events"; route = "daily" }, topNav)
                        "daily" -> DailyScreen(prefs) { route = dailyReturnRoute }
                        "favorites" -> FavoritesScreen(
                            prefs = prefs,
                            syncVersion = state.favoriteSyncVersion,
                            topNav = topNav,
                            onBack = if (favoritesReturnRoute != null) {
                                {
                                    val target = favoritesReturnRoute ?: "home"
                                    favoritesReturnRoute = null
                                    route = target
                                }
                            } else null,
                            onOpenDns = { toolReturnRoute = "favorites"; route = "tool_dns" },
                            onOpenPortMapping = { toolReturnRoute = "favorites"; route = "tool_portmap" },
                            onOpenSettings = { settingsReturnRoute = "favorites"; route = "settings" },
                            onOpenSsh = { host, port ->
                                prefs.sshHost = host
                                prefs.sshPort = port.toString()
                                toolReturnRoute = "favorites"
                                route = "tool_ssh"
                            },
                            onOpenWireGuard = { toolReturnRoute = "favorites"; route = "tool_wireguard" },
                            onBeforeOpenShortcut = {}
                        )
                        "settings" -> SettingsScreen(
                            prefs = prefs,
                            routerWorkspace = routerWorkspace,
                            state = state,
                            autoRefresh = autoRefresh,
                            onAuto = { autoRefresh = it; prefs.autoRefresh = it },
                            onBack = { route = settingsReturnRoute },
                            onOpenAi = { aiSettingsReturnRoute = "settings"; route = "ai_settings" },
                            onOpenOfficialAccount = { route = "official_account" },
                            onOpenHttpsCertificates = { route = "https_certificates" },
                        )
                        "official_account" -> OfficialAccountScreen(
                            prefs = prefs,
                            workspaces = workspaces,
                            onBack = { route = "settings" },
                        )
                        "https_certificates" -> HubHttpsCertificateScreen(
                            prefs = prefs,
                            onBack = { route = "settings" },
                        )
                        "ai_settings" -> AiSettingsScreen(
                            context,
                            prefs.hub,
                            prefs.token,
                            onBack = { route = aiSettingsReturnRoute },
                            onChat = {
                                if (aiSettingsReturnRoute != "ai_chat") aiChatReturnRoute = aiSettingsReturnRoute
                                route = "ai_chat"
                            },
                            onUsage = { route = "ai_usage" }
                        )
                        "ai_chat" -> AiChatScreen(
                            context,
                            prefs = prefs,
                            onBack = { route = aiChatReturnRoute },
                            onNavigate = { route = mapAssistantRoute(it) },
                            onRefreshData = { scope.launch { state.refreshAll(forceFull = true) } },
                            onOpenSettings = { aiSettingsReturnRoute = "ai_chat"; route = "ai_settings" },
                            diagnosisProgress = diagnosisProgress,
                            onStartDiagnosis = { route = "network_health"; startDiagnosis() },
                        )
                        "ai_usage" -> AiUsageScreen(context, onBack = { route = "ai_settings" })
                        "tool_ping" -> PingScreen(prefs, backFromTool)
                        "tool_dns" -> DnsScreen(prefs, backFromTool)
                        "tool_port" -> PortProbeScreen(prefs, backFromTool)
                        "tool_udp" -> UdpProbeScreen(prefs, backFromTool, resolveRouterExitIpv4(state.status).ifBlank { prefs.routerExitIpv4 })
                        "tool_trace" -> TraceScreen(prefs, backFromTool)
                        "tool_nat" -> NatScreen(prefs, backFromTool) { route = "tool_nat_history" }
                        "tool_nat_history" -> NatHistoryScreen(prefs) { route = "tool_nat" }
                        "tool_ssh" -> SshScreen(prefs, backFromTool) { route = "tool_ssh_history" }
                        "tool_ssh_history" -> SshHistoryScreen(prefs) { route = "tool_ssh" }
                        "tool_ipv6" -> Ipv6TestScreen(prefs, backFromTool)
                        "tool_roam" -> WifiRoamingScreen(prefs, backFromTool)
                        "tool_mtu" -> MtuScreen(prefs, backFromTool)
                        "tool_dns_quality" -> DnsQualityScreen(prefs, backFromTool)
                        "tool_tcp_peak" -> TcpPeakConnectionsScreen(prefs, backFromTool)
                        "tool_network_speedtest" -> NetworkSpeedTestScreen(prefs, backFromTool)
                        "tool_portmap" -> MappingAndUpnpScreen(
                            prefs,
                            backFromTool,
                            deviceState = state,
                            onOpenSsh = { host, port ->
                                prefs.sshHost = host
                                prefs.sshPort = port.toString()
                                nestedToolReturnRoute = toolReturnRoute
                                toolReturnRoute = "tool_portmap"
                                route = "tool_ssh"
                            },
                            onOpenWireGuard = {
                                nestedToolReturnRoute = toolReturnRoute
                                toolReturnRoute = "tool_portmap"
                                route = "tool_wireguard"
                            },
                            onOpenFavorites = {
                                favoritesReturnRoute = "tool_portmap"
                                route = "favorites"
                            },
                        )
                        "tool_stun" -> StunPenetrationScreen(
                            prefs,
                            backFromTool,
                            onOpenSsh = { host, port ->
                                prefs.sshHost = host
                                prefs.sshPort = port.toString()
                                nestedToolReturnRoute = toolReturnRoute
                                toolReturnRoute = "tool_stun"
                                route = "tool_ssh"
                            },
                            onOpenWireGuard = {
                                nestedToolReturnRoute = toolReturnRoute
                                toolReturnRoute = "tool_stun"
                                route = "tool_wireguard"
                            },
                        )
                        "tool_wireguard" -> WireGuardScreen(prefs, backFromTool)
                        "tool_router_ddns" -> RouterDdnsScreen(prefs, backFromTool)
                        "tool_router_firewall" -> RouterFirewallScreen(prefs, backFromTool)
                        "tool_router_diag" -> RouterDiagnosticScreen(prefs, backFromTool)
                        "tool_router_nat" -> RouterNatDiagnosticScreen(prefs, backFromTool)
                        "tool_router_beta" -> RouterBetaUpgradeScreen(prefs, backFromTool)
                        "tool_rdpi" -> RdpiSignatureStudioScreen(prefs, backFromTool)
                        "tool_router_ipv6" -> Ipv6Screen(prefs, backFromTool)
                        "tool_router_webhook" -> RouterWebhookScreen(
                            prefs = prefs,
                            status = state.status,
                            events = state.events,
                            onBack = backFromTool,
                            onTestPort = { host, port ->
                                prefs.tcpHost = host
                                prefs.tcpPort = port
                                nestedToolReturnRoute = toolReturnRoute
                                toolReturnRoute = "tool_router_webhook"
                                route = "tool_port"
                            },
                            onTestUdp = { host, port, template ->
                                prefs.udpHost = host
                                prefs.udpPort = port
                                prefs.udpTemplate = template
                                nestedToolReturnRoute = toolReturnRoute
                                toolReturnRoute = "tool_router_webhook"
                                route = "tool_udp"
                            }
                        )
                        "tool_router_login" -> RouterHubStatusScreen(prefs, backFromTool, onOpenSettings = { route = "settings" })
                            else -> HomeScreen(prefs, state, autoRefresh, { autoRefresh = it; prefs.autoRefresh = it }, { scope.launch { state.refreshAll() } }, navigate, topNav, pendingUpdate(), onUpdateFound = { info -> latestUpdate = info; showUpdateDialog = true }, childInternet = childInternetRepository, routerWorkspace = routerWorkspace, onOpenRouterWorkspaces = onOpenRouterWorkspaces) { showUpdateDialog = true }
                            } }
                            }
                        }
                    }
                    val assistantRoutes = setOf("ai_settings", "ai_chat", "ai_usage")
                    AiFloatingPet(
                        visible = route !in assistantRoutes &&
                            LocalWindowInfo.current.isWindowFocused &&
                            !showUpdateDialog &&
                            !showUpdateBar
                    ) {
                        aiChatReturnRoute = route
                        route = "ai_chat"
                    }
                }
                if (showUpdateDialog && latestUpdate != null) {
                    UpdateDialogCard(
                        info = latestUpdate!!,
                        state = downloadUi,
                        checking = updateChecking,
                        onDismiss = {
                            if (downloadUi.phase != "downloading" || backgroundUpdateRequested) {
                                showUpdateDialog = false
                            }
                        },
                        onImmediate = { startUpdateDownload(latestUpdate, true) },
                        onBackground = {
                            if (downloadUi.phase == "downloading") {
                                installAfterDownload = false
                                backgroundUpdateRequested = true
                                showUpdateBar = true
                                showUpdateDialog = false
                            } else {
                                showUpdateDialog = false
                                startUpdateDownload(latestUpdate, false)
                            }
                        },
                        onIgnore = { cancelUpdateDownload(); latestUpdate?.let { prefs.ignoredUpdateCode = it.versionCode; ignoredUpdateCode = it.versionCode }; showUpdateDialog = false },
                        onCancel = { cancelUpdateDownload(); showUpdateDialog = false },
                        onGithub = { openGithub() },
                        onInstall = { downloadUi.filePath.takeIf { it.isNotBlank() }?.let { installApk(context, File(it)) } },
                        onRetry = { startUpdateDownload(latestUpdate, installAfterDownload) }
                    )
                }
                if (showUpdateBar && backgroundUpdateRequested && downloadUi.phase != "idle") {
                    Box(Modifier.align(Alignment.BottomCenter).zIndex(8f)) {
                        UpdateFloatingBar(
                            state = downloadUi,
                            onShow = { showUpdateDialog = true },
                            onHide = { showUpdateBar = false },
                            onCancel = { cancelUpdateDownload() },
                            onInstall = { downloadUi.filePath.takeIf { it.isNotBlank() }?.let { installApk(context, File(it)) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Modifier.appBackground(): Modifier = labV2PageBackground()

@Composable
fun ScreenShell(
    title: String,
    subtitle: String,
    action: (@Composable RowScope.() -> Unit)? = null,
    topNav: (@Composable () -> Unit)? = null,
    unifiedTypography: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .appBackground()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LabV2.PageHorizontal, vertical = LabV2.PageTop),
        verticalArrangement = Arrangement.spacedBy(LabV2.SectionGap)
    ) {
        CompactPageHeader(
            title = title,
            subtitle = subtitle,
            action = action,
            titleStyle = LabTypography.PageTitle.takeIf { unifiedTypography },
            subtitleStyle = LabTypography.Supporting.takeIf { unifiedTypography }
        )
        topNav?.invoke()
        content()
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
fun DetailShell(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    compactHeader: Boolean = false,
    unifiedTypography: Boolean = false,
    showHeader: Boolean = true,
    action: (@Composable RowScope.() -> Unit)? = null,
    sectionGap: Dp = LabV2.SectionGap,
    titleStyleOverride: androidx.compose.ui.text.TextStyle? = null,
    subtitleStyleOverride: androidx.compose.ui.text.TextStyle? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .appBackground()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LabV2.PageHorizontal, vertical = LabV2.PageTop),
        verticalArrangement = Arrangement.spacedBy(sectionGap)
    ) {
        if (showHeader) {
            CompactPageHeader(
                title = title,
                subtitle = subtitle,
                onBack = onBack,
                action = action,
                compactTitle = compactHeader,
                titleStyle = titleStyleOverride ?: LabTypography.PageTitle.takeIf { unifiedTypography },
                subtitleStyle = subtitleStyleOverride ?: LabTypography.Supporting.takeIf { unifiedTypography }
            )
        }
        content()
        Spacer(Modifier.height(2.dp))
    }

}

@Composable
fun OneUiTopNav(titles: List<String>, icons: List<ImageVector>, selected: Int, themeAware: Boolean = false, onSelect: (Int) -> Unit) {
    val techBlue = Color(0xFF0284C7)
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    val navContent: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            titles.forEachIndexed { i, t ->
                val active = i == selected
                val itemShape = RoundedCornerShape(12.dp)
                val itemModifier = Modifier
                    .height(36.dp)
                    .weight(1f)
                    .then(
                        if (active && !polished) Modifier.shadow(
                            elevation = 2.dp,
                            shape = itemShape,
                            clip = false,
                            ambientColor = LabV2.ShadowAmbient,
                            spotColor = LabV2.ShadowSpot
                        ) else Modifier
                    )
                Surface(
                    onClick = { onSelect(i) },
                    shape = itemShape,
                    color = if (active) {
                        if (polished) polishColors.surfaceInset
                        else if (themeAware) MaterialTheme.colorScheme.surfaceContainerHigh
                        else Color(0xFFF8FBFF)
                    } else Color.Transparent,
                    shadowElevation = 0.dp,
                    border = if (active && !polished) androidx.compose.foundation.BorderStroke(1.dp, techBlue.copy(alpha = .14f)) else null,
                    modifier = itemModifier
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icons[i],
                            contentDescription = t,
                            tint = if (active) {
                                if (polished) polishColors.accent else techBlue
                            } else if (polished) {
                                polishColors.inkMuted
                            } else if (themeAware) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF64748B),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
    if (polished) {
        Box(Modifier.fillMaxWidth().labFrostedSurface(HomeCardShape), contentAlignment = Alignment.Center) {
            navContent()
        }
    } else {
        Surface(
            color = if (themeAware) MaterialTheme.colorScheme.surface else Color.White,
            shape = HomeCardShape,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = if (themeAware) null else androidx.compose.foundation.BorderStroke(1.dp, HomeCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            navContent()
        }
    }
}

@Composable
fun ExpressiveCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    headerAction: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
    iconKey: String = "",
    compactTitle: Boolean = false,
    titleFontSize: androidx.compose.ui.unit.TextUnit? = null,
    coreSurface: Boolean = false,
    titleMaxLines: Int = 1,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardContent: @Composable ColumnScope.() -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (iconKey.isNotBlank()) {
                // Device artwork stays exactly as the existing device icon system.
                LabMiniDeviceIcon(iconKey, accent, sizeDp = 40)
                Spacer(Modifier.width(10.dp))
            } else if (icon != null) {
                LabV2ToolIcon(icon, accent, size = 38)
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = titleFontSize ?: if (coreSurface) {
                        if (compactTitle) LabTypography.SectionTitle.fontSize else LabTypography.CardTitle.fontSize
                    } else if (compactTitle) 14.2.sp else 15.5.sp,
                    lineHeight = if (coreSurface) {
                        if (compactTitle) LabTypography.SectionTitle.lineHeight else LabTypography.CardTitle.lineHeight
                    } else androidx.compose.ui.unit.TextUnit.Unspecified,
                    fontWeight = if (coreSurface) FontWeight.SemiBold else FontWeight.Black,
                    color = LabV2.Ink,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        fontSize = if (coreSurface) LabTypography.Supporting.fontSize else 10.5.sp,
                        lineHeight = if (coreSurface) LabTypography.Supporting.lineHeight else 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LabV2.InkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (headerAction != null) {
                Spacer(Modifier.width(8.dp))
                headerAction.invoke(this)
            }
        }
        content()
    }
    if (coreSurface) {
        LabCoreCard(modifier = modifier, content = cardContent)
    } else {
        LabV2Card(modifier = modifier, content = cardContent)
    }
}

@Composable
fun PillButton(text: String, icon: ImageVector? = null, enabled: Boolean = true, accent: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, shape = LabV2.ButtonShape, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)) {
        if (icon != null) { Icon(icon, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, style = LabTypography.Button, maxLines = 1)
    }
}

@Composable
fun InfoRow(label: String, value: String?, copyable: Boolean = false) {
    val ctx = LocalContext.current
    val text = value?.takeIf { it.isNotBlank() } ?: "未获取"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(76.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (copyable && value?.isNotBlank() == true) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { copy(ctx, value) }, verticalAlignment = Alignment.CenterVertically) {
                Text(text, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
            }
        } else {
            Text(text, Modifier.weight(1f), color = if (value.isNullOrBlank()) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f) else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun InfoRowVisible(label: String, value: String?, copyable: Boolean = false) {
    if (!value.isNullOrBlank()) InfoRow(label, value, copyable)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryDropdown(keyName: String, prefs: AppPrefs, onPick: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    val items = remember(tick, keyName) { prefs.history(keyName) }
    Box {
        IconButton(onClick = { expanded = true }, enabled = items.isNotEmpty(), modifier = Modifier.size(30.dp)) {
            Icon(Icons.Rounded.ArrowDropDown, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = .68f))
        }
        LabDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = LabPopupShapes.Menu,
            containerColor = LAB_MENU_SURFACE,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Text(
                if (keyName == "hub") "可用地址" else "最近使用",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha=.52f)
            )
            items.forEach { item ->
                val pinned = keyName == "hub" && prefs.isPinnedHubUrl(item)
                // 紧凑：一行一条，地址占满、右侧只放类型角标或删除，不撑到 56dp 高。
                LabDropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                item, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (pinned) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "局域网",
                                    fontSize = 9.5.sp, fontWeight = FontWeight.Bold,
                                    color = LabV2.Primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(LabV2.Primary.copy(alpha = .10f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            if (!pinned) Text("删除", modifier = Modifier.padding(start = 8.dp).clickable { prefs.removeHistory(keyName, item); tick++ },
                                fontSize = 11.sp, color = LabV2.InkMuted)
                        }
                    },
                    onClick = { onPick(item); expanded = false },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 1.dp),
                    modifier = Modifier.heightIn(min = 34.dp),
                    colors = MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.onSurface)
                )
            }
        }
    }
}

@Composable
fun labOutlinedColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = LabV2.Field,
    unfocusedContainerColor = LabV2.Field,
    disabledContainerColor = LabV2.FieldSoft,
    focusedBorderColor = LabV2.Primary.copy(alpha = 0.72f),
    unfocusedBorderColor = LabV2.BorderStrong.copy(alpha = 0.78f),
    focusedTextColor = LabV2.Ink,
    unfocusedTextColor = LabV2.Ink,
    cursorColor = LabV2.Primary
)

@Composable
fun CompactHistoryInput(label: String, hint: String, value: String, onValueChange: (String) -> Unit, historyKey: String, prefs: AppPrefs, keyboardType: KeyboardType = KeyboardType.Text) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(48.dp), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.70f), fontSize = 11.5.sp, maxLines = 1)
        CompactTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = hint,
            trailingIcon = { HistoryDropdown(historyKey, prefs) { onValueChange(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun CompactLabeledInput(label: String, hint: String, value: String, onValueChange: (String) -> Unit, keyboardType: KeyboardType = KeyboardType.Text) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(48.dp), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.70f), fontSize = 11.5.sp, maxLines = 1)
        CompactTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = hint,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompactSelectInput(label: String, value: String, options: List<String>, onChange: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(48.dp), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.70f), fontSize = 11.5.sp, maxLines = 1)
        CompactDropdown(value = value, options = options, onSelect = onChange, modifier = Modifier.weight(1f))
    }
}


private val ParamFieldHeight = 48.dp
private val ParamFieldRadius = 15.dp

@Composable
fun ParamFrame(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    Surface(
        modifier = modifier.height(ParamFieldHeight).then(if (onClick != null) Modifier.clip(RoundedCornerShape(ParamFieldRadius)).clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(ParamFieldRadius),
        color = LabV2.Field,
        border = androidx.compose.foundation.BorderStroke(1.dp, LabV2.BorderStrong.copy(alpha = .78f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            content = content
        )
    }
}

@Composable
fun TinyParamInput(label: String, value: String, onValueChange: (String) -> Unit, keyboardType: KeyboardType = KeyboardType.Number, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f),
            maxLines = 1,
            modifier = Modifier.padding(start = 2.dp)
        )
        ParamFrame(Modifier.fillMaxWidth()) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 13.8.sp,
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun TinyParamSelect(label: String, value: String, options: List<String>, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                label,
                fontSize = 10.6.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f),
                maxLines = 1,
                modifier = Modifier.padding(start = 2.dp)
            )
            ParamFrame(modifier = Modifier.fillMaxWidth(), onClick = { expanded = true }) {
                Text(
                    value + "ms",
                    fontSize = 13.8.sp,
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    null,
                    Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f)
                )
            }
        }
        LabDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = LabPopupShapes.Menu,
            containerColor = LAB_MENU_SURFACE,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp
        ) {
            options.forEach { option ->
                LabDropdownMenuItem(
                    text = { Text(option + "ms", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Default) },
                    onClick = { onChange(option); expanded = false },
                    leadingIcon = if (option == value) ({ Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) }) else null
                )
            }
        }
    }
}


@Composable
fun FieldIconBox(icon: ImageVector, accent: Color = Color(0xFF2563EB)) {
    Box(
        Modifier.size(28.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = .11f)),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, Modifier.size(16.dp), tint = accent) }
}

@Composable
fun CompactIconHistoryInput(label: String, hint: String, value: String, onValueChange: (String) -> Unit, historyKey: String, prefs: AppPrefs, icon: ImageVector, keyboardType: KeyboardType = KeyboardType.Text) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(50.dp), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.70f), fontSize = 11.4.sp, maxLines = 1)
        CompactTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = hint,
            leadingIcon = { FieldIconBox(icon) },
            trailingIcon = { HistoryDropdown(historyKey, prefs) { onValueChange(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun TinyParamInputIcon(label: String, value: String, onValueChange: (String) -> Unit, icon: ImageVector, keyboardType: KeyboardType = KeyboardType.Number, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, fontSize = 9.8.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f), maxLines = 1, modifier = Modifier.padding(start = 2.dp))
        ParamFrame(Modifier.fillMaxWidth()) {
            FieldIconBox(icon)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = LocalTextStyle.current.copy(fontSize = 12.7.sp, fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun TinyParamSelectIcon(label: String, value: String, options: List<String>, onChange: (String) -> Unit, icon: ImageVector, modifier: Modifier = Modifier, suffix: String = "") {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontSize = 10.4.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f), maxLines = 1, modifier = Modifier.padding(start = 2.dp))
            ParamFrame(modifier = Modifier.fillMaxWidth(), onClick = { expanded = true }) {
                FieldIconBox(icon)
                Text(
                    value + suffix,
                    fontSize = 13.0.sp,
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f))
            }
        }
        LabDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, shape = LabPopupShapes.Menu, containerColor = LAB_MENU_SURFACE, tonalElevation = 0.dp, shadowElevation = 10.dp) {
            options.forEach { option ->
                LabDropdownMenuItem(
                    text = { Text(option + suffix, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Default) },
                    onClick = { onChange(option); expanded = false },
                    leadingIcon = if (option == value) ({ Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = Color(0xFF2563EB)) }) else null
                )
            }
        }
    }
}


@Composable
fun TinyHistoryParamInputIcon(label: String, hint: String, value: String, onValueChange: (String) -> Unit, historyKey: String, prefs: AppPrefs, icon: ImageVector, keyboardType: KeyboardType = KeyboardType.Text, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 10.6.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f), maxLines = 1, modifier = Modifier.padding(start = 2.dp))
        ParamFrame(Modifier.fillMaxWidth()) {
            FieldIconBox(icon)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = LocalTextStyle.current.copy(fontSize = 13.8.sp, fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.weight(1f)
            )
            HistoryDropdown(historyKey, prefs) { onValueChange(it) }
        }
    }
}

@Composable
fun TinyInfoParam(label: String, value: String, icon: ImageVector, accent: Color, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 10.6.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f), maxLines = 1, modifier = Modifier.padding(start = 2.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().height(ParamFieldHeight),
            shape = RoundedCornerShape(ParamFieldRadius),
            color = accent.copy(alpha = .08f),
            border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = .12f))
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FieldIconBox(icon, accent)
                Text(value, fontSize = 12.7.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.70f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun LabeledInput(label: String, hint: String, value: String, onValueChange: (String) -> Unit, keyboardType: KeyboardType = KeyboardType.Text, password: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(58.dp), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.70f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        CompactTextField(value = value, onValueChange = onValueChange, placeholder = hint, visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None, keyboardOptions = KeyboardOptions(keyboardType = keyboardType), modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectInput(label: String, value: String, options: List<String>, onChange: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(58.dp), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.70f), fontSize = 12.sp, maxLines = 1)
        CompactDropdown(value = value, options = options, onSelect = onChange, modifier = Modifier.weight(1f))
    }
}

@Composable
fun VersionBadge(hasUpdate: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.clickable { onClick() }) {
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.72f),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.90f)),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Text(
                "v${AppVersion.NAME}",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF2563EB),
                maxLines = 1
            )
        }
        if (hasUpdate) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444))
                    .border(1.dp, Color.White, CircleShape)
            )
        }
    }
}


data class GitHubUpdateInfo(
    val tag: String,
    val name: String,
    val body: String,
    val versionCode: Int,
    val htmlUrl: String,
    val apkName: String,
    val apkUrl: String,
    val apkSize: Long,
    val apkSha256: String = "",
    val fallbackApkUrl: String = ""
) {
    val hasUpdate: Boolean get() = versionCode > AppVersion.CODE
    val isRepositoryOlder: Boolean get() = versionCode in 1 until AppVersion.CODE
}

data class UpdateDownloadUi(
    val phase: String = "idle",
    val downloaded: Long = 0L,
    val total: Long = 0L,
    val speedBytes: Long = 0L,
    val filePath: String = "",
    val error: String = "",
    val slow: Boolean = false
) {
    val percent: Int get() = if (total <= 0L) 0 else ((downloaded * 100L / total).coerceIn(0L, 100L)).toInt()
}

private fun parseReleaseBuildCode(tag: String, name: String): Int {
    val text = "$tag $name"
    Regex("build[-_ ]?(\\d+)", RegexOption.IGNORE_CASE).find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    Regex("[._-](\\d+)$").find(tag)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
    return 0
}

internal fun formatBytesShort(bytes: Long): String = when {
    bytes <= 0L -> "未知"
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun formatSpeed(bytesPerSec: Long): String = when {
    bytesPerSec <= 0L -> "0 KB/s"
    bytesPerSec >= 1_000_000L -> String.format(Locale.US, "%.2f MB/s", bytesPerSec / 1_000_000.0)
    else -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1_000.0)
}

private fun updatePackageLine(info: GitHubUpdateInfo): String {
    val size = info.apkSize.takeIf { it > 0L }?.let { " · ${formatBytesShort(it)}" }.orEmpty()
    return "更新包：${info.apkName.ifBlank { "未提供" }}$size"
}

private fun updateStateLine(info: GitHubUpdateInfo): String = when {
    info.hasUpdate -> "发现新版本：${info.name}"
    info.isRepositoryOlder -> "更新仓版本低于当前 APP：${info.name} / 当前 v${AppVersion.NAME}"
    else -> "当前已是最新版本：${info.name}"
}

private fun updateHttpClient() = OkHttpClient.Builder()
    .connectTimeout(6, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .build()

/** Converts manifest/release-note variants to readable text; never exposes raw JSON to UI. */
internal fun normalizeReleaseNotes(root: JSONObject): String {
    fun valueText(value: Any?): String {
        return when (value) {
            is JSONArray -> (0 until value.length()).mapNotNull { index -> valueText(value.opt(index)).takeIf { it.isNotBlank() } }.joinToString("\n")
            is JSONObject -> {
                val preferred = listOf("text", "content", "body", "message", "description", "notes", "items", "changes", "features", "fixes")
                    .asSequence().mapNotNull { key -> value.opt(key)?.let(::valueText) }.firstOrNull { it.isNotBlank() }
                preferred ?: value.keys().asSequence()
                    .filterNot { it in setOf("version", "versionName", "versionCode", "downloadUrl", "sha256", "sizeBytes") }
                    .mapNotNull { key -> valueText(value.opt(key)).takeIf { it.isNotBlank() } }
                    .joinToString("\n")
            }
            null, JSONObject.NULL -> ""
            is String -> {
                val text = value.trim()
                when {
                    text.startsWith("{") -> runCatching { valueText(JSONObject(text)) }.getOrDefault("")
                    text.startsWith("[") -> runCatching { valueText(JSONArray(text)) }.getOrDefault("")
                    else -> cleanApiText(text)
                }
            }
            else -> cleanApiText(value.toString())
        }
    }
    val keys = listOf("releaseNotes", "release_notes", "changelog", "notes", "body", "message")
    return keys.asSequence().mapNotNull { key -> root.opt(key)?.let(::valueText) }
        .map { it.trim() }.firstOrNull { it.isNotBlank() && !it.trim().matches(Regex("^[\\[{].*[\\]}]$", RegexOption.DOT_MATCHES_ALL)) }
        .orEmpty()
}

private fun fetchLuckyUpdateInfo(client: OkHttpClient): GitHubUpdateInfo {
    val req = Request.Builder()
        .url(UpdateRepository.APP_MANIFEST)
        .header("User-Agent", "Labprobe/${AppVersion.NAME}")
        .build()
    client.newCall(req).execute().use { resp ->
        val text = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) error("Lucky HTTP ${resp.code}")
        val json = runCatching { JSONObject(text) }.getOrElse { error("Lucky update.json 无效") }
        val versionCode = json.optInt("versionCode", 0)
        val versionName = json.optString("versionName").trim()
        val downloadUrl = json.optString("downloadUrl").trim()
        if (versionCode <= 0 || versionName.isBlank() || !downloadUrl.startsWith("http")) {
            error("Lucky update.json 缺少有效版本或下载地址")
        }
        val sha256 = json.optString("sha256").trim().lowercase(Locale.ROOT)
        if (sha256.isNotBlank() && !sha256.matches(Regex("[0-9a-f]{64}"))) error("Lucky update.json 的 sha256 无效")
        val changelog = normalizeReleaseNotes(json)
        val apkName = Uri.parse(downloadUrl).lastPathSegment.orEmpty().ifBlank { "LabProbeApp-v$versionName.apk" }
        return GitHubUpdateInfo(
            tag = versionName,
            name = "v$versionName",
            body = changelog,
            versionCode = versionCode,
            htmlUrl = AppVersion.GITHUB,
            apkName = apkName,
            apkUrl = downloadUrl,
            apkSize = json.optLong("sizeBytes", 0L).coerceAtLeast(0L),
            apkSha256 = sha256,
            fallbackApkUrl = json.optString("fallbackUrl").trim()
        )
    }
}

private fun fetchGitHubReleaseInfo(client: OkHttpClient): GitHubUpdateInfo {
    val req = Request.Builder()
        .url("https://api.github.com/repos/OnlyChallgener/LabProbeApp/releases/latest")
        .header("User-Agent", "Labprobe/${AppVersion.NAME}")
        .build()
    client.newCall(req).execute().use { resp ->
        val bodyText = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
            if (resp.code == 404) error("未找到 GitHub Release，请先发布 Release 并上传 APK")
            error("GitHub HTTP ${resp.code}")
        }
        val json = JSONObject(bodyText)
        val tag = json.optString("tag_name", "")
        val name = json.optString("name", tag.ifBlank { "未知版本" })
        val body = normalizeReleaseNotes(json)
        val htmlUrl = json.optString("html_url", AppVersion.GITHUB)
        val assets = json.optJSONArray("assets") ?: JSONArray()
        var apkName = ""
        var apkUrl = ""
        var apkSize = 0L
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val n = a.optString("name")
            if (n.endsWith(".apk", ignoreCase = true)) {
                apkName = n
                apkUrl = a.optString("browser_download_url")
                apkSize = a.optLong("size", 0L)
                break
            }
        }
        if (apkUrl.isBlank()) error("最新 Release 没有 APK 附件")
        return GitHubUpdateInfo(tag, name, body, parseReleaseBuildCode(tag, name), htmlUrl, apkName, apkUrl, apkSize)
    }
}

suspend fun fetchGithubLatestInfo(): GitHubUpdateInfo = withContext(Dispatchers.IO) {
    val client = updateHttpClient()
    runCatching { fetchLuckyUpdateInfo(client) }
        .getOrElse { fetchGitHubReleaseInfo(client) }
}

suspend fun checkGithubLatestSummary(): String = withContext(Dispatchers.IO) {
    runCatching {
        val info = fetchGithubLatestInfo()
        "${updateStateLine(info)}\n${updatePackageLine(info)}"
    }.getOrElse { e ->
        "检测失败：${e.message ?: e.javaClass.simpleName}"
    }
}

suspend fun downloadUpdateApk(context: Context, info: GitHubUpdateInfo, onProgress: (UpdateDownloadUi) -> Unit): File = withContext(Dispatchers.IO) {
    val dir = File(context.getExternalFilesDir(null) ?: context.cacheDir, "updates").apply { mkdirs() }
    val file = File(dir, info.apkName.ifBlank { "LabProbe-update-${info.versionCode}.apk" })
    fun fileSha256(target: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        target.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
    fun verify(target: File, expectedSize: Long) {
        if (expectedSize > 0L && target.length() != expectedSize) {
            error("文件大小校验失败：${formatBytesShort(target.length())} / ${formatBytesShort(expectedSize)}")
        }
        if (info.apkSha256.isNotBlank() && !fileSha256(target).equals(info.apkSha256, ignoreCase = true)) {
            error("SHA256 校验失败，已禁止安装")
        }
    }
    if (file.exists() && (info.apkSize > 0L || info.apkSha256.isNotBlank()) && (info.apkSize <= 0L || file.length() == info.apkSize)) {
        val cachedValid = runCatching { verify(file, info.apkSize) }.isSuccess
        if (!cachedValid) file.delete()
    }
    if (file.exists()) {
        onProgress(UpdateDownloadUi(phase = "done", downloaded = file.length(), total = info.apkSize, filePath = file.absolutePath))
        return@withContext file
    }
    val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
    val urls = listOf(info.apkUrl, info.fallbackApkUrl).map { it.trim() }.filter { it.startsWith("http") }.distinct()
    var lastError: Throwable? = null
    for (url in urls) {
        if (!currentCoroutineContext().isActive) throw kotlinx.coroutines.CancellationException("下载已取消")
        val tmp = File(dir, file.name + ".part")
        tmp.delete()
        try {
            val req = Request.Builder().url(url).header("User-Agent", "Labprobe/${AppVersion.NAME}").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body ?: error("响应为空")
                val responseSize = body.contentLength().coerceAtLeast(0L)
                val total = if (info.apkSize > 0L) info.apkSize else responseSize
                val buf = ByteArray(64 * 1024)
                var downloaded = 0L
                val start = SystemClock.elapsedRealtime().coerceAtLeast(1L)
                var lastEmit = 0L
                body.byteStream().use { input ->
                    FileOutputStream(tmp).use { output ->
                        while (true) {
                            if (!currentCoroutineContext().isActive) throw kotlinx.coroutines.CancellationException("下载已取消")
                            val n = input.read(buf)
                            if (!currentCoroutineContext().isActive) throw kotlinx.coroutines.CancellationException("下载已取消")
                            if (n < 0) break
                            output.write(buf, 0, n)
                            downloaded += n
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastEmit >= 250L || (total > 0 && downloaded >= total)) {
                                val elapsed = (now - start).coerceAtLeast(1L)
                                val speed = downloaded * 1000L / elapsed
                                onProgress(UpdateDownloadUi("downloading", downloaded, total, speed, slow = elapsed > 12_000L && speed in 1L until 45_000L))
                                lastEmit = now
                            }
                        }
                    }
                }
                verify(tmp, if (info.apkSize > 0L) info.apkSize else responseSize)
                if (file.exists()) file.delete()
                if (!tmp.renameTo(file)) {
                    tmp.copyTo(file, overwrite = true)
                    tmp.delete()
                }
                onProgress(UpdateDownloadUi(phase = "done", downloaded = file.length(), total = total, filePath = file.absolutePath))
                return@withContext file
            }
        } catch (error: Throwable) {
            tmp.delete()
            if (error is kotlinx.coroutines.CancellationException) throw error
            lastError = error
        }
    }
    error("下载失败：${lastError?.message ?: "没有可用下载地址"}")
}

fun installApk(context: Context, file: File) {
    if (!file.exists() || file.length() <= 0L) {
        Toast.makeText(context, "安装失败：APK 文件不存在", Toast.LENGTH_SHORT).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "安装失败：${it.message ?: it.javaClass.simpleName}", Toast.LENGTH_LONG).show() }
}

@Composable
fun VersionInfoDialog(onDismiss: () -> Unit, onUpdateFound: (GitHubUpdateInfo) -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var updateText by remember { mutableStateOf("") }
    LabCompactAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppVersion.GITHUB))) }
                onDismiss()
            }) { Text("GitHub", fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭", fontWeight = FontWeight.Bold) } },
        title = { Text("极客网探 · 版本 ${AppVersion.NAME} build ${AppVersion.CODE}", fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        scope.launch {
                            checking = true
                            updateText = "正在检测 Lucky 更新仓..."
                            runCatching { fetchGithubLatestInfo() }
                                .onSuccess { info ->
                                    if (info.hasUpdate) {
                                        checking = false
                                        onDismiss()
                                        onUpdateFound(info)
                                    } else {
                                        updateText = "${updateStateLine(info)}\n${updatePackageLine(info)}"
                                        checking = false
                                    }
                                }
                                .onFailure { e ->
                                    updateText = "检测失败：${e.message ?: e.javaClass.simpleName}"
                                    checking = false
                                }
                        }
                    },
                    enabled = !checking,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(17.dp), tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text(if (checking) "检测中..." else "检测更新", fontWeight = FontWeight.SemiBold, color = Color.White)
                }
                if (updateText.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF2563EB).copy(alpha = .08f), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = .12f))) {
                        Text(updateText, Modifier.fillMaxWidth().padding(12.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .78f), lineHeight = 17.sp)
                    }
                }
                AppVersion.CHANGELOG.forEach { (title, items) ->
                    Text(title, fontWeight = FontWeight.Black, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                    items.take(5).forEach { item ->
                        Text("• $item", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .72f), lineHeight = 17.sp)
                    }
                }
            }
        },
        shape = RoundedCornerShape(30.dp),
        containerColor = LAB_POPUP_SURFACE,
        tonalElevation = 0.dp
    )

}


@Composable
fun UpdateDialogCard(
    info: GitHubUpdateInfo,
    state: UpdateDownloadUi,
    checking: Boolean,
    onDismiss: () -> Unit,
    onImmediate: () -> Unit,
    onBackground: () -> Unit,
    onCancel: () -> Unit,
    onIgnore: () -> Unit,
    onGithub: () -> Unit,
    onInstall: () -> Unit,
    onRetry: () -> Unit
) {
    LabCompactAlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(30.dp),
        containerColor = LAB_POPUP_SURFACE,
        tonalElevation = 0.dp,
        title = { Text(if (info.hasUpdate) "发现新版本" else "版本更新", fontWeight = FontWeight.Black, fontSize = 21.sp) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFF2563EB).copy(alpha = .08f), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = .12f))) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(info.name, fontSize = 15.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                        Text("当前 build ${AppVersion.CODE} → 最新 build ${info.versionCode}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .70f))
                        Text("安装包：${info.apkName} · ${formatBytesShort(info.apkSize)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .70f))
                    }
                }
                if (info.body.isNotBlank()) {
                    Text("更新内容", fontSize = 13.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                    Text(info.body.lineSequence().filter { it.isNotBlank() }.take(10).joinToString("\n"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .72f), lineHeight = 17.sp)
                }
                if (state.phase != "idle") {
                    val total = if (state.total > 0) state.total else info.apkSize
                    Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF14B8A6).copy(alpha = .08f), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF14B8A6).copy(alpha = .12f))) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            val status = when (state.phase) {
                                "downloading" -> "下载中 ${state.percent}% · ${formatSpeed(state.speedBytes)}"
                                "done" -> "下载完成 · ${formatBytesShort(state.downloaded)}"
                                "error" -> "下载失败"
                                else -> "准备下载"
                            }
                            Text(status, fontSize = 12.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                            if (state.phase == "downloading") LinearProgressIndicator(progress = { state.percent / 100f }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)), color = Color(0xFF2563EB), trackColor = Color(0xFF2563EB).copy(alpha = .12f))
                            if (state.phase == "downloading") Text("${formatBytesShort(state.downloaded)} / ${formatBytesShort(total)}", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f))
                            if (state.slow) Text("下载网速偏慢，建议切换代理网络后重试。", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = Color(0xFFF59E0B))
                            if (state.error.isNotBlank()) Text(state.error, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444), lineHeight = 16.sp)
                            if (state.phase == "downloading") Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = onCancel, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("取消更新", fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state.phase == "done" && state.filePath.isNotBlank()) {
                    Button(onClick = onInstall, shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))) { Text("安装", fontWeight = FontWeight.SemiBold) }
                } else if (state.phase == "error") {
                    Button(onClick = onRetry, shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))) { Text("重新下载", fontWeight = FontWeight.SemiBold) }
                } else {
                    Button(onClick = onImmediate, enabled = state.phase != "downloading" && !checking, shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))) { Text("立即更新", fontWeight = FontWeight.SemiBold) }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onIgnore, enabled = info.hasUpdate) { Text("忽略本版", fontWeight = FontWeight.Bold) }
                TextButton(onClick = onBackground, enabled = state.phase != "done") { Text("后台下载", fontWeight = FontWeight.Bold) }
                TextButton(onClick = onGithub) { Text("GitHub", fontWeight = FontWeight.Bold) }
            }
        }
    )
}

@Composable
fun UpdateFloatingBar(state: UpdateDownloadUi, onShow: () -> Unit, onHide: () -> Unit, onCancel: () -> Unit, onInstall: () -> Unit) {
    if (state.phase == "idle") return
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .98f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = .14f)),
        shadowElevation = 6.dp
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SystemUpdateAlt, null, Modifier.size(18.dp), tint = Color(0xFF2563EB))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val text = when (state.phase) {
                    "downloading" -> "正在后台下载 ${state.percent}% · ${formatSpeed(state.speedBytes)}"
                    "done" -> "更新包已下载，点击安装"
                    "error" -> "下载失败：${state.error.ifBlank { "未知错误" }}"
                    else -> "准备下载更新"
                }
                Text(text, fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (state.phase == "downloading") LinearProgressIndicator(progress = { state.percent / 100f }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(99.dp)), color = Color(0xFF2563EB), trackColor = Color(0xFF2563EB).copy(alpha = .12f))
            }
            Spacer(Modifier.width(8.dp))
            if (state.phase == "downloading") TextButton(onClick = onCancel) { Text("取消", fontWeight = FontWeight.SemiBold) } else if (state.phase == "done" && state.filePath.isNotBlank()) TextButton(onClick = onInstall) { Text("安装", fontWeight = FontWeight.SemiBold) } else TextButton(onClick = onShow) { Text("详情", fontWeight = FontWeight.SemiBold) }
            IconButton(onClick = onHide, modifier = Modifier.size(30.dp)) { Icon(Icons.Rounded.Close, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f)) }
        }
    }
}

@Composable
fun HomeRefreshMenuButton(autoRefresh: String, loading: Boolean, onRefresh: () -> Unit, onAuto: (String) -> Unit) {
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    Box {
        Surface(
            shape = HomeCardShape,
            color = if (polished) polishColors.surfaceRaised else Color.White,
            shadowElevation = if (polished) 1.dp else 2.dp,
            tonalElevation = 0.dp,
            border = if (polished) null else androidx.compose.foundation.BorderStroke(1.dp, HomeCardBorder)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp))
                        .clickable(enabled = !loading) { onRefresh() }
                        .padding(start = 13.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LabRefreshIcon(loading, Modifier.size(17.dp), Color(0xFF2563EB))
                    Spacer(Modifier.width(6.dp))
                    Text(if (loading) "刷新中" else "刷新", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                }
                Box(
                    Modifier
                        .height(24.dp)
                        .width(1.dp)
                        .background(Color(0xFFE2E8F0))
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp))
                        .padding(start = 8.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WifiTethering, null, Modifier.size(15.dp), tint = Color(0xFF2563EB))
                    Spacer(Modifier.width(3.dp))
            Text("实时", style = LabTypography.CompactButton.copy(color = Color(0xFF2563EB)), maxLines = 1)
                }
            }
        }
    }
}

/**
 * 首页的 WireGuard 通栏开关。
 *
 * 和系统磁贴共用 [toggleWireGuardShortcut]，所以两处不会一边能连一边不能连。失败时只把
 * 原因写在这一行里，**不自动跳页** —— 用户抱怨过"点一下没反应突然跳走"。
 */
@Composable
private fun HomeWireGuardQuickRow(prefs: AppPrefs, onOpenPage: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var handshaked by remember { mutableStateOf(false) }
    var statsAvailable by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            val tunnelState = wireGuardShortcutState(context, prefs)
            running = tunnelState.tunnelUp
            handshaked = tunnelState.handshaked
            statsAvailable = tunnelState.statsAvailable
            // 本地读隧道统计，不碰网络；等握手时读得勤一点，免得状态停在「握手中」。
            delay(if (tunnelState.tunnelUp && !tunnelState.handshaked && tunnelState.statsAvailable) 2_000L else 8_000L)
        }
    }
    CompactListCard(coreSurface = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LabV2ToolIcon(Icons.Rounded.VpnKey, LabV2.Primary, size = 34, muted = !handshaked)
            Spacer(Modifier.width(10.dp))
            Column(
                Modifier.weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenPage
                    )
            ) {
                Text("WireGuard", style = LabTypography.CardTitle.copy(color = LabV2.Ink))
                // 状态小字配状态图标：转圈=还在连，绿勾=真握上手，红叉=刚才那次失败。
                // 图标槽固定 14dp，免得文字在有无图标之间跳位。
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                        when {
                            busy || (running && !handshaked && statsAvailable) -> CircularProgressIndicator(
                                Modifier.size(13.dp), strokeWidth = 2.dp, color = LabV2.Amber
                            )
                            handshaked || (running && !statsAvailable) -> Icon(Icons.Rounded.CheckCircle, null, Modifier.size(14.dp), tint = LabV2.Green)
                            hint.isNotBlank() -> Icon(Icons.Rounded.Cancel, null, Modifier.size(14.dp), tint = LabV2.Red)
                            else -> Icon(Icons.Rounded.HourglassEmpty, "等待连接", Modifier.size(14.dp), tint = LabV2.InkMuted)
                        }
                    }
                    Text(
                        when {
                            busy -> "正在切换…"
                            handshaked -> "已连接"
                            running && !statsAvailable -> "已连接"
                            running -> "隧道已起，等待握手"
                            hint.isNotBlank() -> hint
                            else -> "未连接"
                        },
                        style = LabTypography.Supporting.copy(color = LabV2.InkMuted),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Switch(
                checked = running,
                enabled = !busy,
                onCheckedChange = {
                    if (busy) return@Switch
                    busy = true
                    hint = ""
                    scope.launch {
                        when (val outcome = toggleWireGuardShortcut(context, prefs)) {
                            is WireGuardShortcutResult.Connected -> running = true
                            is WireGuardShortcutResult.Disconnected -> running = false
                            is WireGuardShortcutResult.Failed -> {
                                running = false
                                hint = outcome.message
                            }
                            WireGuardShortcutResult.NeedsSetup -> {
                                running = false
                                hint = "还没有可用的 WireGuard 配置，点进来添加"
                            }
                            is WireGuardShortcutResult.NeedsPermission -> {
                                running = false
                                hint = "需要系统 VPN 授权，点进来完成"
                            }
                        }
                        busy = false
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = LabV2.Primary)
            )
        }
    }
}

@Composable
fun HomeScreen(prefs: AppPrefs, state: AppState, autoRefresh: String, onAuto: (String) -> Unit, onRefresh: () -> Unit, onNavigate: (String) -> Unit, topNav: @Composable () -> Unit, hasPendingUpdate: Boolean = false, onUpdateFound: (GitHubUpdateInfo) -> Unit = {}, childInternet: ChildInternetRepository? = null, routerWorkspace: RouterWorkspace = defaultRouterWorkspace(), onOpenRouterWorkspaces: () -> Unit = {}, onUpdateClick: () -> Unit = {}) {
    var showVersion by remember { mutableStateOf(false) }
    var privacyMode by remember { mutableStateOf(prefs.privacyMode) }
    var homeOrder by remember { mutableStateOf(normalizeHomeOrder(prefs.homeOrder)) }
    fun saveHomeOrder(newOrder: List<String>) {
        val n = normalizeHomeOrder(newOrder.joinToString(","))
        homeOrder = n
        prefs.homeOrder = n.joinToString(",")
    }
    val data = (state.status?.optJSONObject("data") ?: state.status)
    val nas = data?.optJSONObject("nas")
    val router = data?.optJSONObject("router")
    val nasV6 = safeNasIpv6ForUi(nas, router)
    val homeWans = remember(state.routerDashboard) {
        onlineRouterWans(state.routerDashboard ?: JSONObject())
    }
    val homeCacheIdentity = remember(prefs.hubRoot, prefs.workspaceId, prefs.token) {
        workspaceDigest(prefs.hubRoot + "|" + prefs.workspaceId + "|" + prefs.token)
    }
    val liveVpnRows = remember(state.status, nasV6, state.events, routerWorkspace.wireguardSupported) {
        buildVpnRowsForHome(data, nasV6, state.events, routerWorkspace.wireguardSupported, webhookOnly = true)
    }
    var cachedVpnRows by remember(homeCacheIdentity) {
        mutableStateOf(if (prefs.cacheHomeRowsIdentity == homeCacheIdentity) decodeHomeVpnRows(prefs.cacheVpnRowsJson) else emptyList())
    }
    LaunchedEffect(liveVpnRows, data != null, homeCacheIdentity) {
        if (data != null) {
            cachedVpnRows = liveVpnRows
            withContext(Dispatchers.IO) {
                prefs.cacheHomeRowsIdentity = homeCacheIdentity
                prefs.cacheVpnRowsJson = encodeHomeVpnRows(liveVpnRows)
            }
        }
    }
    val vpnRows = if (data != null) liveVpnRows else cachedVpnRows
    val homeVpnStunRows = remember(vpnRows) { buildHomeVpnStunRows(emptyList(), vpnRows) }
    LaunchedEffect(state.status) {
        val resolved = resolveRouterExitIpv4(state.status)
        if (resolved.isNotBlank() && resolved != prefs.routerExitIpv4) {
            prefs.routerExitIpv4 = resolved
        }
    }
    // 连上 Hub 就问一次「家里该用哪个地址」，值变了才落盘。局域网地址因此不会被用户
    // 加几个外网地址就挤掉，也不用他手输。
    LaunchedEffect(state.hubConnected) {
        if (!state.hubConnected) return@LaunchedEffect
        val lan = HubApi(prefs).getReachability()?.optString("lan").orEmpty().trim()
        if (lan.isNotBlank() && normalizeHubBaseUrl(lan) != prefs.hubLanUrl) {
            prefs.hubLanUrl = lan
            prefs.hubLanUpdatedAt = System.currentTimeMillis()
        }
    }

    val onlineCount = state.onlineDevices.size
    val exitOk = !cleanApiText(nas?.optString("exitIpv4")).isBlank() ||
        !cleanApiText(nas?.optString("exitIpv6")).isBlank() ||
        !cleanApiText(router?.optString("exitIpv4")).isBlank()
    val wanHealthLabel = wanHealthStatusLabel(homeWans)
    val vpnOk = homeVpnStunRows.isNotEmpty()
    val hubOk = prefs.hub.isNotBlank() && state.hubConnected
    val score = networkScore(hubOk, exitOk, vpnOk, onlineCount, state.events)
    val homeGradient = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xFFEAF5FF),
                Color(0xFFF5FAFF),
                Color(0xFFFBFDFF),
                Color.White
            )
        )
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .then(if (LabMaterialPolish.enabled) Modifier else Modifier.background(homeGradient))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("极客网探", style = LabTypography.AppTitle, maxLines = 1)
                    Spacer(Modifier.width(8.dp))
                    VersionBadge(hasUpdate = hasPendingUpdate) { if (hasPendingUpdate) onUpdateClick() else showVersion = true }
                }
                    Surface(
                        modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onOpenRouterWorkspaces),
                        color = Color(0xFFE7F3FB),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Router, null, Modifier.size(14.dp), tint = Color(0xFF1978A8))
                            Spacer(Modifier.width(5.dp))
                            Text("当前路由器：${routerWorkspace.name}", style = LabTypography.Caption, color = LabV2.Ink, maxLines = 1)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.KeyboardArrowDown, "切换路由器", Modifier.size(15.dp), tint = Color(0xFF1978A8))
                        }
                    }
            }
            HomeRefreshMenuButton(
                autoRefresh = autoRefresh,
                loading = state.loading,
                onRefresh = onRefresh,
                onAuto = onAuto
            )
        }

        topNav()

        if (showVersion) VersionInfoDialog(onDismiss = { showVersion = false }, onUpdateFound = onUpdateFound)

        homeOrder.forEach { cardKey ->
            key(cardKey) {
                HomeReorderableCard(
                    cardKey = cardKey,
                    order = homeOrder,
                    onOrder = { saveHomeOrder(it) }
                ) {
                    when (cardKey) {
                    "score" -> HealthScoreCard(
                        score = score,
                        hubOk = hubOk,
                        exitOk = exitOk,
                        vpnOk = vpnOk,
                        wolCount = state.wolDevices.count { it.enabled },
                        lastRefresh = prefs.lastRefresh,
                        message = state.message,
                        wanStatusText = wanHealthLabel,
                        exitLabel = if (wanHealthLabel == "全部线路异常") "异常" else if (wanHealthLabel == "部分线路异常") "部分异常" else null,
                        onNavigate = onNavigate
                    )
                    "mini" -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HomeChildGuardMiniCard(
                                guard = childInternet,
                                onClick = { onNavigate("child_internet_overview") },
                                modifier = Modifier.weight(1f)
                            )
                            HomeDdnsMiniCard(
                                prefs = prefs,
                                onClick = { onNavigate("tool_router_ddns") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // 通栏开关放在这两张卡下面：在外面连不回 Hub 时，WireGuard 是唯一
                        // 自助的入站路径（家庭宽带在 CGNAT 后面），所以它要在首页一步可点。
                        // WireGuard 快捷入口按固件探测能力显隐（接入时探一次并持久化）。
                        // 能力未探到时沿用工作区标志，避免刚接入瞬间闪隐。
                        val repository = remember(prefs.hub, prefs.token, prefs.hubDns, prefs.workspaceId, RouterWorkspaceStore.connectionEpoch) {
                            RouterRepositoryRegistry.get(prefs)
                        }
                        val capabilityResource by repository.capabilities.collectAsState()
                        val wireguardAvailable = capabilityResource.value?.wireguard
                            ?: (routerWorkspace.wireguardSupported && !isWorkspaceBe50(prefs, routerWorkspace.model, routerWorkspace.name))
                        if (wireguardAvailable) {
                            HomeWireGuardQuickRow(prefs = prefs, onOpenPage = { onNavigate("tool_wireguard") })
                        }
                    }
                    "exit" -> HealthExitCard(
                        nas = nas,
                        router = router,
                        wans = homeWans,
                        hasWanInventory = state.routerDashboard?.optJSONArray("wans") != null,
                        privacyMode = privacyMode,
                        onClick = { onNavigate("tool_ping") },
                        onIconClick = { onNavigate("tool_portmap") }
                    )
                    "router" -> RouterSettingsHomeCard(isBe50 = isWorkspaceBe50(prefs, routerWorkspace.model, routerWorkspace.name)) { onNavigate("router_settings") }
                    "vpn", "stun" -> {
                        if (homeVpnStunRows.isNotEmpty()) {
                            HealthStunCard(
                                rows = homeVpnStunRows,
                                title = if (vpnRows.isNotEmpty()) "VPN / STUN" else "STUN 穿透",
                                privacyMode = privacyMode,
                                onTogglePrivacy = {
                                    privacyMode = !privacyMode
                                    prefs.privacyMode = privacyMode
                                },
                                onClick = { onNavigate("tool_stun") },
                                onNavigate = onNavigate,
                                prefs = prefs,
                                showWanLabels = homeWans.size > 1,
                            )
                        }
                    }
                    "devices" -> HealthDevicesCard(state) { onNavigate("devices") }
                    "today" -> HealthTodayCard(prefs, state, prefs.lastRefresh) { onNavigate("daily") }
                    }
                }
            }
        }
    }
    }
}

fun routerWan6Rows(router: JSONObject?): List<Pair<String, String>> {
    val rows = mutableListOf<Pair<String, String>>()
    val arr = router?.optJSONArray("wan6List")
        ?: router?.optJSONArray("router_wan6_list")
        ?: router?.optJSONArray("routerWan6List")
    if (arr != null) {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val ip = cleanApiText(o.optString("ip", o.optString("address", o.optString("value"))))
            if (ip.isBlank() || rows.any { it.second == ip }) continue
            val name = cleanApiText(o.optString("name")).ifBlank {
                if (rows.isEmpty()) "路由 WAN6" else "路由 WAN6 ${rows.size + 1}"
            }
            rows += name to ip
        }
    }
    if (rows.isEmpty()) {
        val ip = cleanApiText(router?.optString("wanIpv6"))
            .ifBlank { cleanApiText(router?.optString("routerWan6")) }
        if (ip.isNotBlank()) rows += "路由 WAN6" to ip
    }
    return rows
}

fun primaryRouterWan6(router: JSONObject?): String = routerWan6Rows(router).firstOrNull()?.second.orEmpty()

fun safeNasIpv6ForUi(nas: JSONObject?, router: JSONObject?): String {
    // NAS IPv6 必须按 Hub/NAS 本机探测结果显示。
    // 即使它和路由 WAN6 相同，也不能隐藏；WireGuard 也依赖这个字段生成 [NAS IPv6]:51820。
    // 路由 WAN6 和 NAS IPv6 是两个独立展示字段，防止 buildfix30 误删 NAS 出口。
    return cleanApiText(nas?.optString("exitIpv6"))
}

fun resolveRouterExitIpv4(status: JSONObject?): String {
    val data = status?.optJSONObject("data") ?: status
    val router = data?.optJSONObject("router")
    val nas = data?.optJSONObject("nas")
    return cleanApiText(router?.optString("exitIpv4"))
        .ifBlank { cleanApiText(router?.optString("wanIpv4")) }
        .ifBlank { cleanApiText(router?.optString("wan4")) }
        .ifBlank { cleanApiText(nas?.optString("exitIpv4")) }
        .ifBlank { cleanApiText(data?.optString("exitIpv4")) }
}

fun buildVpnRowsForHome(
    data: JSONObject?,
    nasV6: String,
    events: List<EventItem>,
    wireguardSupported: Boolean = true,
    webhookOnly: Boolean = false,
): List<Pair<String, String>> {
    val rows = mutableListOf<Pair<String, String>>()
    fun addVpnRow(labelRaw: String?, addrRaw: String?) {
        val addr = cleanApiText(addrRaw)
        if (addr.isBlank()) return
        val label = vpnServiceLabel(webhookDisplayText(cleanApiText(labelRaw).ifBlank { "STUN" }))
        val sameLabelIndex = rows.indexOfFirst { it.first.equals(label, ignoreCase = true) }
        if (sameLabelIndex >= 0) {
            rows[sameLabelIndex] = label to addr
            return
        }
        if (rows.none { it.second == addr }) rows += label to addr
    }

    if (!webhookOnly && wireguardSupported) {
        val wg = cleanApiText(data?.optJSONObject("wireguard")?.optString("publicAddress"))
            .ifBlank { if (nasV6.isNotBlank()) "[$nasV6]:51820" else "" }
        addVpnRow("WireGuard", wg)
    }

    val addressLists = if (webhookOnly) {
        listOfNotNull(data?.optJSONArray("vpnStunAddresses"), data?.optJSONArray("vpnAddresses"))
    } else {
        listOfNotNull(data?.optJSONArray("vpnStunAddresses") ?: data?.optJSONArray("vpnAddresses"))
    }
    addressLists.forEach { list ->
        for (i in 0 until list.length()) {
            val o = list.optJSONObject(i) ?: continue
            addVpnRow(o.optString("name", o.optString("service")), o.optString("address", o.optString("stun")))
        }
    }
    if (webhookOnly) return rows

    val vpnObj = data?.optJSONObject("vpn")
    if (vpnObj != null) {
        val keys = vpnObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val obj = vpnObj.optJSONObject(key)
            val label = cleanApiText(obj?.optString("name")).ifBlank { key }
            val addr = cleanApiText(obj?.optString("address"))
                .ifBlank { cleanApiText(obj?.optString("stun")) }
            addVpnRow(label, addr)
        }
    }

    val luckyObj = data?.optJSONObject("luckyStun")
    val luckyDirect = when (val raw = data?.opt("luckyStun")) {
        is String -> cleanApiText(raw)
        else -> cleanApiText(luckyObj?.optString("address"))
            .ifBlank { cleanApiText(luckyObj?.optString("stun")) }
    }
    val luckyLabel = cleanApiText(luckyObj?.optString("name")).ifBlank { "Lucky" }
    addVpnRow(luckyLabel, luckyDirect)

    val stunObj = data?.optJSONObject("stun")
    addVpnRow(cleanApiText(stunObj?.optString("name")).ifBlank { "STUN" }, cleanApiText(stunObj?.optString("publicAddress"))
        .ifBlank { cleanApiText(stunObj?.optString("address")) })

    if (rows.size <= 1) {
        events.asSequence()
            .filter { e ->
                val n = (e.name + " " + e.title + " " + e.type).lowercase(Locale.getDefault())
                n.contains("openvpn") || n.contains("lucky") || n.contains("easytier") || n.contains("wireguard") || n.contains("stun")
            }
            .forEach { e ->
                val rawName = cleanApiText(e.name).ifBlank {
                    cleanApiText(e.title)
                        .replace("STUN 地址变化", "")
                        .replace("地址变化", "")
                        .trim()
                }
                val addr = cleanApiText(e.newValue).ifBlank { cleanApiText(e.ip) }
                addVpnRow(rawName.ifBlank { "STUN" }, addr)
            }
    }
    return rows
}

data class HomeStunRow(
    val label: String,
    val endpoint: String,
    val serviceType: String = "",
    val id: String = "",
    val source: String = "",
    val wanId: String = "",
    val target: String = "",
    val fresh: Boolean? = null,
)

fun buildStunRowsForHome(data: JSONObject?, stunRules: List<StunRule>?): List<HomeStunRow> {
    val rows = linkedMapOf<String, HomeStunRow>()
    fun addStunRow(row: HomeStunRow) {
        val addr = cleanApiText(row.endpoint)
        if (addr.isBlank() || addr.startsWith("0.0.0.0") || addr.startsWith("127.0.0.1")) return
        val label = cleanApiText(row.label).ifBlank { "STUN 穿透" }
        val inferredType = cleanApiText(row.serviceType).ifBlank {
            when {
                label.contains("HTTPS", ignoreCase = true) -> "HTTPS"
                label.contains("HTTP", ignoreCase = true) -> "HTTP"
                label.contains("WireGuard", ignoreCase = true) -> "WIREGUARD"
                label.contains("SSH", ignoreCase = true) -> "SSH"
                label.contains("RDP", ignoreCase = true) -> "RDP"
                else -> "CUSTOM"
            }
        }
        val id = cleanApiText(row.id)
        val key = if (id.isNotBlank()) "${row.source}:$id" else
            "${row.source}:${label.lowercase(Locale.ROOT)}:$inferredType:${cleanApiText(row.target)}:${row.wanId}"
        rows[key] = row.copy(endpoint = addr, label = label, serviceType = inferredType)
    }

    if (stunRules != null) {
        stunRules.filter { it.enabled }.forEach { rule ->
            val endpoint = rule.runtime.publicEndpoint
                .ifBlank { rule.addresses.public.endpoint }
                .ifBlank { formatServiceHostPort(rule.addresses.public.host, rule.addresses.public.port) }
            addStunRow(
                HomeStunRow(
                    label = stunRuleTitle(rule),
                    endpoint = endpoint,
                    serviceType = rule.serviceType,
                    id = rule.id,
                    source = "api",
                    wanId = rule.wanId,
                    target = "${rule.targetIpv4}:${rule.targetPort}",
                    fresh = rule.ready,
                )
            )
        }
        return rows.values.toList()
    }

    val array = data?.optJSONArray("stunRules")
    if (array != null) {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (!obj.optBoolean("enabled", true)) continue
            val runtime = obj.optJSONObject("runtime")
            val addresses = obj.optJSONObject("addresses")
            val publicObj = addresses?.optJSONObject("public")
            val endpoint = cleanApiText(runtime?.optString("publicEndpoint"))
                .ifBlank { cleanApiText(publicObj?.optString("endpoint")) }
                .ifBlank { cleanApiText(obj.optString("publicEndpoint")) }
                .ifBlank { formatServiceHostPort(publicObj?.optString("host").orEmpty(), publicObj?.optInt("port") ?: 0) }
            val serviceType = cleanApiText(obj.optString("serviceType"))
            val name = cleanApiText(obj.optString("name")).ifBlank {
                if (serviceType.isNotBlank()) "$serviceType 穿透" else "STUN 穿透"
            }
            addStunRow(
                HomeStunRow(
                    label = name,
                    endpoint = endpoint,
                    serviceType = serviceType,
                    id = obj.optString("id"),
                    source = "status",
                    wanId = obj.optString("wanId"),
                    target = "${obj.optString("targetIpv4")}:${obj.optInt("targetPort")}",
                )
            )
        }
    }

    val singleStun = data?.optJSONObject("stun")
    val singleSource = singleStun?.optString("source").orEmpty()
    if (!singleSource.contains("webhook", ignoreCase = true) && singleStun != null) {
        val addr = cleanApiText(singleStun.optString("publicAddress"))
            .ifBlank { cleanApiText(singleStun.optString("address")) }
        addStunRow(
            HomeStunRow(
                label = cleanApiText(singleStun.optString("name")).ifBlank { "STUN 穿透" },
                endpoint = addr,
                serviceType = cleanApiText(singleStun.optString("serviceType")),
                id = singleStun.optString("id"),
                source = "status-single",
                wanId = singleStun.optString("wanId"),
                target = "${singleStun.optString("targetIpv4")}:${singleStun.optInt("targetPort")}",
            )
        )
    }
    return rows.values.toList()
}

fun buildHomeVpnStunRows(stunRows: List<HomeStunRow>, vpnRows: List<Pair<String, String>>): List<HomeStunRow> {
    val rows = stunRows.toMutableList()
    vpnRows.forEach { (label, endpoint) ->
        val serviceType = when {
            label.contains("HTTPS", ignoreCase = true) -> "HTTPS"
            label.contains("HTTP", ignoreCase = true) -> "HTTP"
            label.contains("WireGuard", ignoreCase = true) -> "WIREGUARD"
            label.contains("SSH", ignoreCase = true) -> "SSH"
            label.contains("RDP", ignoreCase = true) -> "RDP"
            else -> "CUSTOM"
        }
        if (rows.none { it.endpoint == endpoint && it.serviceType.equals(serviceType, true) }) {
            rows += HomeStunRow(label, endpoint, serviceType, source = "vpn")
        }
    }
    return rows
}

fun encodeHomeStunRows(rows: List<HomeStunRow>): String = JSONArray().apply {
    rows.forEach { row ->
        if (row.label.isNotBlank() && row.endpoint.isNotBlank()) {
            put(
                JSONObject()
                    .put("label", row.label)
                    .put("endpoint", row.endpoint)
                    .put("serviceType", row.serviceType)
                    .put("id", row.id)
                    .put("source", row.source)
                    .put("wanId", row.wanId)
                    .put("target", row.target)
                    .put("fresh", row.fresh ?: JSONObject.NULL)
            )
        }
    }
}.toString()

fun decodeHomeStunRows(raw: String): List<HomeStunRow> = runCatching {
    val array = JSONArray(raw.ifBlank { "[]" })
    (0 until array.length()).mapNotNull { index ->
        val item = array.optJSONObject(index) ?: return@mapNotNull null
        val label = cleanApiText(item.optString("label"))
        val endpoint = cleanApiText(item.optString("endpoint", item.optString("address")))
        if (label.isBlank() || endpoint.isBlank()) null else HomeStunRow(
            label = label,
            endpoint = endpoint,
            serviceType = cleanApiText(item.optString("serviceType")),
            id = cleanApiText(item.optString("id")),
            source = cleanApiText(item.optString("source")),
            wanId = cleanApiText(item.optString("wanId")),
            target = cleanApiText(item.optString("target")),
            fresh = if (item.has("fresh") && !item.isNull("fresh")) item.optBoolean("fresh") else null,
        )
    }.distinctBy { "${it.source}:${it.id}:${it.label}:${it.target}:${it.wanId}" }
}.getOrDefault(emptyList())

fun encodeHomeVpnRows(rows: List<Pair<String, String>>): String = JSONArray().apply {
    rows.forEach { (label, address) ->
        if (label.isNotBlank() && address.isNotBlank()) {
            put(JSONObject().put("label", label).put("address", address))
        }
    }
}.toString()

fun decodeHomeVpnRows(raw: String): List<Pair<String, String>> = runCatching {
    val array = JSONArray(raw.ifBlank { "[]" })
    (0 until array.length()).mapNotNull { index ->
        val item = array.optJSONObject(index) ?: return@mapNotNull null
        val label = cleanApiText(item.optString("label"))
        val address = cleanApiText(item.optString("address"))
        if (label.isBlank() || address.isBlank()) null else label to address
    }.distinctBy { it.first.lowercase(Locale.getDefault()) }
}.getOrDefault(emptyList())

internal fun onlineRouterWans(root: JSONObject): List<RouterWanUi> =
    parseRouterWans(root)
        .filter { it.configured && it.enabled && it.online }
        .sortedWith(compareBy<RouterWanUi> { wanOrderRank(it.wanId) }.thenBy { it.wanId })

internal fun wanHealthStatusLabel(wans: List<RouterWanUi>): String =
    if (wans.count { it.online } > 1) "全部正常" else ""

fun networkScore(hubOk: Boolean, exitOk: Boolean, vpnOk: Boolean, onlineCount: Int, events: List<EventItem>): Int {
    var score = 64
    if (hubOk) score += 12
    if (exitOk) score += 10
    if (vpnOk) score += 7
    if (onlineCount > 0) score += 5
    val recentBad = events.take(8).count { it.type.contains("ddns", true) || it.type.contains("offline", true) }
    score -= recentBad.coerceAtMost(4) * 2
    return score.coerceIn(0, 99)
}

@Composable
fun OneUiSegmentBar() {
    Surface(
        shape = HomeCardShape,
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, HomeCardBorder),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(5.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
            val items = listOf(Icons.Rounded.Dashboard, Icons.Rounded.Devices, Icons.Rounded.Build, Icons.Rounded.Router, Icons.Rounded.History)
            items.forEachIndexed { idx, icon ->
                val selected = idx == 0
                Box(
                    Modifier
                        .height(40.dp)
                        .weight(1f)
                        .clip(HomeInnerShape)
                        .background(if (selected) Color(0xFFF7FAFD) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = if (selected) Color(0xFF0F172A) else Color(0xFF64748B), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
fun HealthCard(
    modifier: Modifier = Modifier,
    verticalPadding: Dp = 15.dp,
    shape: androidx.compose.ui.graphics.Shape = HomeCardShape,
    content: @Composable ColumnScope.() -> Unit
) {
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = if (polished) polishColors.surface else Color.White,
        tonalElevation = 0.dp,
        shadowElevation = if (polished) 1.dp else 2.dp,
        border = if (polished) null else androidx.compose.foundation.BorderStroke(1.dp, HomeCardBorder)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = verticalPadding), content = content)
    }
}

@Composable
private fun HealthScoreHeroGlow(color: Color) {
    val scorePulse = rememberInfiniteTransition(label = "homeScoreGlow")
    val scoreGlowAlpha = scorePulse.animateFloat(
        initialValue = .15f,
        targetValue = .30f,
        animationSpec = infiniteRepeatable(tween(2100), repeatMode = RepeatMode.Reverse),
        label = "homeScoreGlowAlpha"
    )
    val scoreGlowScale = scorePulse.animateFloat(
        initialValue = .99f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(2100), repeatMode = RepeatMode.Reverse),
        label = "homeScoreGlowScale"
    )
    Canvas(
        Modifier
            .size(184.dp)
            .graphicsLayer {
                scaleX = scoreGlowScale.value
                scaleY = scoreGlowScale.value
            }
    ) {
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to Color.Transparent,
                0.50f to Color.Transparent,
                0.64f to color.copy(alpha = scoreGlowAlpha.value * .20f),
                0.78f to color.copy(alpha = scoreGlowAlpha.value * .46f),
                1.00f to Color.Transparent
            )
        )
    }
}

@Composable
internal fun RouterHeroGlow() {
    val pulse = rememberInfiniteTransition(label = "routerGlow")
    val glowAlpha = pulse.animateFloat(
        initialValue = .28f,
        targetValue = .64f,
        animationSpec = infiniteRepeatable(tween(2200), repeatMode = RepeatMode.Reverse),
        label = "routerGlowAlpha"
    )
    val glowScale = pulse.animateFloat(
        initialValue = 1.00f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(2200), repeatMode = RepeatMode.Reverse),
        label = "routerGlowScale"
    )
    Canvas(
        Modifier
            .size(320.dp)
            .graphicsLayer {
                scaleX = glowScale.value
                scaleY = glowScale.value
            }
    ) {
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to LabV2.Green.copy(alpha = glowAlpha.value * .30f),
                0.46f to LabV2.Green.copy(alpha = glowAlpha.value * .22f),
                0.78f to LabV2.Green.copy(alpha = glowAlpha.value * .10f),
                1.00f to Color.Transparent
            )
        )
    }
}

@Composable
fun HealthScoreCard(score: Int, hubOk: Boolean, exitOk: Boolean, vpnOk: Boolean, wolCount: Int, lastRefresh: String, message: String, wanStatusText: String = "", exitLabel: String? = null, onNavigate: (String) -> Unit) {
    val scoreColor = if (score >= 85) LabV2.Green else if (score >= 70) LabV2.Amber else LabV2.Red
    val scoreLabel = if (score >= 85) "优秀" else if (score >= 70) "良好" else "待优化"
    val shape = HomeCardShape
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    val cardContent: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(124.dp).clip(CircleShape).clickable { onNavigate("health_score") }, contentAlignment = Alignment.Center) {
                    if (!polished) HealthScoreHeroGlow(scoreColor)
                    HealthScoreGauge(score, 112.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "网络健康得分",
                            Modifier.weight(1f),
                            style = LabTypography.CardTitle,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (polished) polishColors.ink else Color(0xFF0B1320),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                        Spacer(Modifier.width(5.dp))
                        Surface(shape = HomeInnerShape, color = scoreColor.copy(alpha = .10f)) {
                            Row(Modifier.padding(horizontal = 7.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Rounded.VerifiedUser, null, Modifier.size(13.dp), tint = scoreColor)
                                Text(scoreLabel, style = LabTypography.Caption.copy(fontWeight = FontWeight.SemiBold), color = scoreColor)
                            }
                        }
                    }
                    Text(
                        uiMessageZh(message).replace("刷新成功：", "最后刷新 ").ifBlank { lastRefresh.ifBlank { "等待同步" } },
                        style = LabTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                        color = if (polished) polishColors.inkMuted else LabV2.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (wanStatusText.isNotBlank()) {
                        Text(
                            wanStatusText,
                            style = LabTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                            color = when (wanStatusText) {
                                "全部正常" -> LabV2.Green
                                "部分线路异常" -> LabV2.Amber
                                else -> LabV2.Red
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    HealthStatePill(
                        icon = Icons.Rounded.PowerSettingsNew,
                        label = "WOL",
                        value = "$wolCount 台",
                        color = LabV2.Green,
                        trailing = Icons.Rounded.ChevronRight,
                        onClick = { onNavigate("wol") }
                    )
                    HealthStatePill(
                        icon = Icons.Rounded.Summarize,
                        label = "今日总结",
                        value = "查看详情",
                        color = LabV2.Primary,
                        trailing = Icons.Rounded.ChevronRight,
                        onClick = { onNavigate("daily") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                HealthShortcutTile(Icons.Rounded.Router, "Hub", if (hubOk) "就绪" else "未连", if (hubOk) LabV2.Green else LabV2.Red, Modifier.weight(1f)) { onNavigate("settings") }
                HealthShortcutTile(Icons.Rounded.Public, "出口", exitLabel ?: if (exitOk) "正常" else "无数据", if (exitLabel == "异常") LabV2.Red else if (exitLabel == "部分异常") LabV2.Amber else if (exitOk) LabV2.Cyan else LabV2.InkMuted, Modifier.weight(1f)) { onNavigate("router_status") }
                HealthShortcutTile(Icons.Rounded.Terminal, "SSH", "进入", Color(0xFF64748B), Modifier.weight(1f)) { onNavigate("tool_ssh") }
            }
        }
    }
    if (polished) {
        Box(Modifier.fillMaxWidth().labFrostedSurface(shape, elevation = 3.dp)) {
            cardContent()
        }
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = Color.White,
            tonalElevation = 0.dp,
            shadowElevation = 2.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, HomeCardBorder)
        ) {
            cardContent()
        }
    }
}

private fun agentUpdateUiError(raw: String?): String {
    val text = raw.orEmpty().trim()
    val lower = text.lowercase()
    return when {
        text.isBlank() -> "更新检查失败，已保留上次结果"
        "502" in lower || "<!doctype" in lower || "<html" in lower -> "更新源暂不可用，Hub 已保留上次版本信息"
        "timeout" in lower || "timed out" in lower -> "更新检查超时，Hub 将继续在后台重试"
        "404" in lower -> "Hub 版本过旧，请先更新 Hub 后再检查 Agent"
        else -> "更新检查失败：${text.take(120)}"
    }
}



@Composable
fun WolDetailScreen(state: AppState, onBack: () -> Unit) = DetailShell("WOL", "远程唤醒设备", onBack, unifiedTypography = true) {
    WolManagementPanel(state)
}

@Composable
private fun HealthStatePill(icon: ImageVector, label: String, value: String, color: Color, trailing: ImageVector, onClick: (() -> Unit)? = null) {
    val pillShape = HomeInnerShape
    val modifier = if (onClick == null) Modifier else Modifier.clip(pillShape).clickable { onClick() }
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    Surface(modifier = modifier, shape = pillShape, color = if (polished) polishColors.surfaceInset else Color.White, border = if (polished) null else androidx.compose.foundation.BorderStroke(1.dp, HomeCardBorder)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(color.copy(alpha = .11f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(16.dp), tint = color)
            }
            Spacer(Modifier.width(7.dp))
            Text("$label：", fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.Ink, maxLines = 1)
            Text(value, Modifier.weight(1f), fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (trailing == Icons.Rounded.ChevronRight) LabNavigationIndicator()
            else Icon(trailing, null, Modifier.size(16.dp), tint = color)
        }
    }
}

@Composable
private fun HealthShortcutTile(icon: ImageVector, label: String, value: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    Surface(onClick = onClick, modifier = modifier, shape = HomeInnerShape, color = if (polished) polishColors.surfaceInset else Color.White, border = if (polished) null else androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = .18f))) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(if (polished) color.copy(alpha = .10f) else Color.White.copy(alpha = .88f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(19.dp), tint = color)
            }
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight, fontWeight = FontWeight.SemiBold, color = LabV2.Ink, maxLines = 1)
                Text(value, fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun HealthScoreGauge(score: Int, size: Dp = 96.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val stroke = if (size > 100.dp) 12.dp.toPx() else 11.dp.toPx()
            drawArc(
                color = Color(0xFFE2EAF3),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = if (score >= 85) LabV2.Green else if (score >= 70) LabV2.Amber else LabV2.Red,
                startAngle = 135f,
                sweepAngle = 270f * (score.coerceIn(0, 100) / 100f),
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(score.toString(), style = if (size > 100.dp) LabTypography.Metric else LabTypography.CompactMetric)
        Text(if (score >= 85) "健康" else if (score >= 70) "良好" else "待优化", style = LabTypography.Micro.copy(color = if (score >= 85) LabV2.Green else LabV2.InkMuted))
        }
    }
}

@Composable
fun HealthCompactState(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, Modifier.weight(1f), fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted, maxLines = 1)
        Text(value, fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
    }
}

@Composable
fun WeeklyMiniBars(score: Int) {
    Canvas(Modifier.width(112.dp).height(76.dp)) {
        val barW = 9.dp.toPx()
        val gap = 8.dp.toPx()
        val base = size.height - 14.dp.toPx()
        val maxH = 52.dp.toPx()
        val values = listOf(score - 11, score - 7, score - 4, score - 2, score - 5, score, score - 1).map { it.coerceIn(35, 98) }
        values.forEachIndexed { i, v ->
            val x = i * (barW + gap)
            val h = maxH * (v / 100f)
            drawLine(Color(0xFFE8EEF7), Offset(x + barW / 2, base), Offset(x + barW / 2, base - maxH), strokeWidth = barW, cap = StrokeCap.Round)
            drawLine(if (i >= 5) Color(0xFF22C55E) else Color(0xFF93C5FD), Offset(x + barW / 2, base), Offset(x + barW / 2, base - h), strokeWidth = barW, cap = StrokeCap.Round)
        }
        drawCircle(Color(0xFF3B82F6), radius = 5.dp.toPx(), center = Offset(6 * (barW + gap) + barW / 2, base - maxH * (values.last() / 100f)))
    }
}

@Composable
fun HealthStatusBadge(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    Surface(modifier = modifier.heightIn(min = 54.dp), shape = RoundedCornerShape(15.dp), color = if (polished) polishColors.surfaceInset else Color.White, border = if (polished) null else androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = .18f)), tonalElevation = 0.dp, shadowElevation = 0.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = LabTypography.Micro.copy(color = LabV2.InkMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, fontSize = LabTypography.Value.fontSize, lineHeight = LabTypography.Value.lineHeight, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun HealthMiniCard(
    title: String,
    value: String,
    unit: String,
    icon: ImageVector,
    glyph: RouterGlyph? = null,
    accent: Color,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val shape = HomeSmallCardShape
    val cardModifier = if (onClick != null) modifier.clip(shape).clickable(onClick = onClick) else modifier
    HealthCard(cardModifier, verticalPadding = 11.dp, shape = shape) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(HomeInnerShape).background(accent.copy(alpha = .10f)), contentAlignment = Alignment.Center) {
                if (glyph != null) {
                    RouterGlyphIcon(glyph, accent, Modifier.size(19.dp))
                } else {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(19.dp))
                }
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.Bold, color = Color(0xFF0B1320), maxLines = 1)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(value, style = LabTypography.HomeMiniMetric)
                    Spacer(Modifier.width(3.dp))
                    Text(unit, fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted, modifier = Modifier.padding(bottom = 4.dp))
                }
                Text(subtitle, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.Medium, color = LabV2.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun HealthSectionTitle(title: String, subtitle: String?, icon: ImageVector, accent: Color, onIconClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val iconModifier = if (onIconClick != null) {
            Modifier.size(36.dp).clip(HomeInnerShape).background(accent.copy(alpha = .10f)).clickable { onIconClick() }
        } else {
            Modifier.size(36.dp).clip(HomeInnerShape).background(accent.copy(alpha = .10f))
        }
        Box(iconModifier, contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = LabTypography.CardTitle.copy(color = Color(0xFF0B1320), fontWeight = FontWeight.ExtraBold), maxLines = 2, overflow = TextOverflow.Clip)
            if (!subtitle.isNullOrBlank()) Text(subtitle, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.Medium, color = LabV2.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun HealthDataRow(label: String, value: String?, accent: Color = Color(0xFF0F172A)) {
    HealthDataRowDisplay(label, value, value, accent)
}

@Composable
fun HealthDataRowDisplay(label: String, realValue: String?, displayValue: String?, accent: Color = Color(0xFF0F172A)) {
    val ctx = LocalContext.current
    val real = cleanApiText(realValue)
    val display = cleanApiText(displayValue)
    if (real.isBlank() && display.isBlank()) return
    val shown = display.ifBlank { real }
    val polished = LabMaterialPolish.enabled
    val mayWrap = !polished && (shown.length > 22 || shown.contains('\n'))
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = real.isNotBlank()) { copy(ctx, real) }
            .padding(vertical = 3.dp),
        verticalAlignment = if (mayWrap) Alignment.Top else Alignment.CenterVertically
    ) {
        Text(
            label,
            Modifier.width(94.dp).then(if (mayWrap) Modifier.padding(top = 2.dp) else Modifier),
            style = LabTypography.Value.copy(fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            shown,
            modifier = Modifier.weight(1f).then(if (polished) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
            style = LabTypography.ValueStrong.copy(
                color = accent,
                fontFamily = FontFamily.Default
            ),
            maxLines = if (polished) 1 else 2,
            softWrap = !polished,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
internal fun HealthExitCard(nas: JSONObject?, router: JSONObject?, privacyMode: Boolean, onClick: () -> Unit = {}, onIconClick: (() -> Unit)? = null, wans: List<RouterWanUi> = emptyList(), hasWanInventory: Boolean = false) {
    HealthCard(Modifier.clip(HomeCardShape)) {
        HealthSectionTitle("出口与路由", "NAS 出口、路由 WAN 地址，点地址复制。", Icons.Rounded.Public, Color(0xFF0EA5E9), onIconClick = onIconClick)
        val nasIpv6 = safeNasIpv6ForUi(nas, router)
        val wan6Rows = if (wans.isEmpty() && !hasWanInventory) routerWan6Rows(router) else emptyList()
        val addressRows = buildList {
            cleanApiText(nas?.optString("exitIpv4")).takeIf { it.isNotBlank() }?.let { add("NAS IPv4" to it) }
            add("NAS IPv6" to nasIpv6)
            if (wans.size > 1) {
                wans.forEach { wan ->
                    val name = wan.displayName.ifBlank { wan.wanId.uppercase(Locale.ROOT) }
                    if (wan.publicIpv4.isNotBlank()) add("$name 公网 IPv4" to wan.publicIpv4)
                    if (wan.ipv4.isNotBlank()) add("$name 接口 IPv4" to wan.ipv4)
                    if (wan.publicIpv6.isNotBlank()) add("$name 公网 IPv6" to wan.publicIpv6)
                    if (wan.ipv6.isNotBlank()) add("$name 接口 IPv6" to wan.ipv6)
                    if (wan.online && wan.publicIpv4.isBlank() && wan.ipv4.isBlank() && wan.publicIpv6.isBlank() && wan.ipv6.isBlank()) {
                        add(name to "暂无地址")
                    }
                }
            } else {
                wan6Rows.forEach { (label, value) -> add((if (wan6Rows.size <= 1) "路由 WAN6" else label) to value) }
                if (wan6Rows.isEmpty()) {
                    wans.firstOrNull()?.ipv6?.takeIf { it.isNotBlank() }?.let { add("路由 WAN6" to it) }
                }
            }
        }.filter { it.second.isNotBlank() }
        Spacer(Modifier.height(9.dp))
        addressRows.forEachIndexed { index, (label, value) ->
            if (index > 0) Spacer(Modifier.height(3.dp))
            HealthDataRowDisplay(label, value, maskAddressForUi(value, privacyMode))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HealthStunCard(
    rows: List<HomeStunRow>,
    privacyMode: Boolean,
    onTogglePrivacy: () -> Unit,
    onClick: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    prefs: AppPrefs? = null,
    title: String = "STUN 穿透",
    showWanLabels: Boolean = false,
) {
    val context = LocalContext.current
    HealthCard(Modifier.clip(HomeCardShape).clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(HomeInnerShape)
                    .background(LabV2.Cyan.copy(alpha = .10f))
                    .clickable { onTogglePrivacy() },
                contentAlignment = Alignment.Center
            ) {
                Icon(if (privacyMode) Icons.Rounded.VisibilityOff else Icons.Rounded.AltRoute, null, tint = LabV2.Cyan, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = LabTypography.CardTitle.copy(color = Color(0xFF0B1320), fontWeight = FontWeight.ExtraBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (privacyMode) "隐私模式已开启，点击左侧图标恢复显示。" else "NAT 穿透端点，点击卡片进入管理。", fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.Medium, color = LabV2.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            LabNavigationIndicator()
        }
        Spacer(Modifier.height(13.dp))
        val displayRows = rows
        displayRows.forEachIndexed { idx, row ->
            val serviceType = row.serviceType.ifBlank {
                when {
                    row.label.contains("HTTPS", ignoreCase = true) -> "HTTPS"
                    row.label.contains("HTTP", ignoreCase = true) -> "HTTP"
                    row.label.contains("WireGuard", ignoreCase = true) -> "WIREGUARD"
                    row.label.contains("SSH", ignoreCase = true) -> "SSH"
                    row.label.contains("RDP", ignoreCase = true) -> "RDP"
                    else -> "CUSTOM"
                }
            }
            val copyText = stunAddressForCopy(serviceType, row.endpoint)
            val displayEndpoint = maskAddressForUi(row.endpoint, privacyMode)
            val shape = RoundedCornerShape(10.dp)
            val mayWrap = displayEndpoint.length > 22 || displayEndpoint.contains('\n')

            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .labCardCombinedClickable(
                        onClick = {
                            val target = serviceQuickAccessTarget(serviceType, row.endpoint)
                            copy(context, copyText)
                            if (target != null) {
                                launchServiceQuickAccess(
                                    context = context,
                                    target = target,
                                    onOpenSsh = { host, port ->
                                        prefs?.sshHost = host
                                        prefs?.sshPort = port.toString()
                                        onNavigate("tool_ssh")
                                    },
                                    onOpenWireGuard = { onNavigate("tool_wireguard") }
                                )
                            } else {
                                toast(context, "已复制 $copyText")
                            }
                        },
                        onLongClick = {
                            copy(context, copyText)
                            toast(context, "已复制 $copyText")
                        }
                    )
                    .padding(vertical = 3.dp),
                verticalAlignment = if (mayWrap) Alignment.Top else Alignment.CenterVertically
            ) {
                Text(
                    row.label + if (showWanLabels && row.wanId.isNotBlank()) " · ${row.wanId.uppercase(Locale.ROOT)}" else "",
                    Modifier.width(94.dp).then(if (mayWrap) Modifier.padding(top = 2.dp) else Modifier),
                    style = LabTypography.Value.copy(fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    displayEndpoint,
                    modifier = Modifier.weight(1f),
                    style = LabTypography.ValueStrong.copy(
                        color = Color(0xFF0F172A),
                        fontFamily = FontFamily.Default
                    ),
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Clip
                )
            }
            if (idx != displayRows.lastIndex) Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
fun HealthStunCard(
    rows: List<Pair<String, String>>,
    privacyMode: Boolean,
    onTogglePrivacy: () -> Unit,
    onClick: () -> Unit = {}
) {
    HealthStunCard(
        rows = rows.map { HomeStunRow(it.first, it.second) },
        privacyMode = privacyMode,
        onTogglePrivacy = onTogglePrivacy,
        onClick = onClick
    )
}

@Composable
fun HealthVpnCard(rows: List<Pair<String, String>>, privacyMode: Boolean, onTogglePrivacy: () -> Unit, onClick: () -> Unit = {}) {
    HealthStunCard(rows = rows, privacyMode = privacyMode, onTogglePrivacy = onTogglePrivacy, onClick = onClick)
}

@Composable
fun HealthDevicesCard(state: AppState, onClick: () -> Unit = {}) {
    val visibleDevices = remember(state.devices, state.onlineDevices, state.offlineDevices) {
        followedDeviceList(mergeSharedDeviceState(state.devices + state.offlineDevices, state.onlineDevices)).take(4)
    }
    HealthCard(Modifier.clip(HomeCardShape).clickable { onClick() }) {
        HealthSectionTitle("关注终端", "在线状态、信号与最后离线信息。", Icons.Rounded.Devices, Color(0xFFF59E0B))
        Spacer(Modifier.height(12.dp))
        if (visibleDevices.isEmpty()) {
            Text("暂无关注终端。", color = LabV2.InkMuted, fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold)
        }
        visibleDevices.forEachIndexed { idx, d ->
            HealthDeviceLine(d)
            if (idx != visibleDevices.lastIndex) Spacer(Modifier.height(11.dp))
        }
    }
}

@Composable
fun HealthDeviceLine(d: DeviceItem) {
    val presence = d.effectivePresenceState()
    val accent = when (presence) {
        DEVICE_PRESENCE_ONLINE -> Color(0xFF16A34A)
        DEVICE_PRESENCE_OFFLINE -> Color(0xFFEF4444)
        else -> Color(0xFF64748B)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(accent))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(deviceDisplayName(d), fontSize = LabTypography.SectionTitle.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val info = listOf(d.ip, d.ssid, d.band, d.rxrate).map { cleanApiText(it) }.filter { it.isNotBlank() }.joinToString(" · ")
            Text(info.ifBlank {
                when (presence) {
                    DEVICE_PRESENCE_ONLINE -> "在线信息待刷新"
                    DEVICE_PRESENCE_OFFLINE -> "暂无历史详情"
                    else -> "连接状态待确认"
                }
            }, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.Medium, color = LabV2.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val third = when (presence) {
                DEVICE_PRESENCE_ONLINE -> listOfNotNull(
                    cleanApiText(d.onlineDurationText).takeIf { it.isNotBlank() }?.let { "在线 ${formatDurationText(it)}" },
                    cleanApiText(d.onlineSince).takeIf { it.isNotBlank() }?.let { "上线 $it" }
                ).joinToString(" · ")
                DEVICE_PRESENCE_OFFLINE -> listOfNotNull(
                    cleanApiText(d.offlineAt).takeIf { it.isNotBlank() }?.let { "离线 $it" },
                    cleanApiText(d.rssi).takeIf { it.isNotBlank() }?.let { "最后信号 ${if (it.endsWith("dBm")) it else it + "dBm"}" }
                ).joinToString(" · ")
                else -> cleanApiText(d.lastSeenAt).takeIf { it.isNotBlank() }?.let { "最后观察 $it" }.orEmpty()
            }
            if (third.isNotBlank()) Text(third, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.Medium, color = Color(0xFF94A3B8), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = .10f), tonalElevation = 0.dp) {
        Text(d.presenceLabel(), Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = accent, fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold)
        }
    }
}

data class HomeDailySnapshot(
    val up: Int,
    val down: Int,
    val vpn: Int,
    val ddns: Int,
    val hasNote: Boolean,
    val source: String
)

fun eventMatchesDate(time: String, date: String): Boolean {
    val t = cleanApiText(time)
    return t.startsWith(date) || t.contains(date)
}

fun homeDailyFromEvents(events: List<EventItem>, date: String, source: String = "本地事件缓存"): HomeDailySnapshot {
    val todayEvents = normalizeDeviceEvents(events).filter { eventMatchesDate(it.time, date) }
    val up = todayEvents.count { it.type == "device_online" }
    val down = todayEvents.count { it.type == "device_offline" }
    val vpn = todayEvents.count {
        val t = (it.type + " " + it.title + " " + it.name).lowercase(Locale.getDefault())
        t.contains("vpn") || t.contains("stun") || t.contains("wireguard") || t.contains("openvpn") || t.contains("lucky")
    }
    val ddns = todayEvents.count { it.type.contains("ddns", ignoreCase = true) || it.title.contains("DDNS", ignoreCase = true) }
    return HomeDailySnapshot(up, down, vpn, ddns, false, source)
}

fun homeDailyFromApi(root: JSONObject, date: String, fallback: HomeDailySnapshot): HomeDailySnapshot {
    val daily = root.optJSONObject("daily") ?: root
    val summary = daily.optJSONObject("summary") ?: JSONObject()
    val note = cleanApiText(daily.optString("note"))
    return HomeDailySnapshot(
        // 设备上线/下线统一使用 APP 本地规范化事件，避免 Hub 旧缓存重复离线继续影响首页。
        up = fallback.up,
        down = fallback.down,
        vpn = summary.optInt("vpnChanges", fallback.vpn),
        ddns = summary.optInt("ddnsChanges", fallback.ddns),
        hasNote = note.isNotBlank(),
        source = "已同步每日总结 $date · 设备统计已本地去重"
    )
}

fun localDailyDeviceSummary(events: List<EventItem>, date: String): JSONArray {
    val arr = JSONArray()
    val today = normalizeDeviceEvents(events).filter { eventMatchesDate(it.time, date) && (it.type == "device_online" || it.type == "device_offline") }
    val grouped = today.groupBy { eventDeviceKey(it).ifBlank { it.name.ifBlank { it.title } } }
    grouped.values.sortedBy { it.firstOrNull()?.name ?: it.firstOrNull()?.title ?: "" }.forEach { list ->
        val latest = list.maxByOrNull { parseEventMillis(it.time) ?: 0L } ?: return@forEach
        val name = latest.name.ifBlank { latest.title.removeSuffix(" 上线").removeSuffix(" 离线") }.ifBlank { "未知终端" }
        val online = list.count { it.type == "device_online" }
        val offline = list.count { it.type == "device_offline" }
        val totalOnlineSeconds = list.filter { it.type == "device_offline" }.mapNotNull { parseDurationSeconds(it.onlineDurationText) }.sum()
        arr.put(JSONObject()
            .put("name", name)
            .put("online", online)
            .put("offline", offline)
            .put("onlineDurationText", if (totalOnlineSeconds > 0) formatDurationMs(totalOnlineSeconds * 1000L) else latest.onlineDurationText)
            .put("lastIp", latest.ip)
            .put("lastSignal", listOfNotNull(
                latest.rssi.takeIf { it.isNotBlank() }?.let { "$it dBm" },
                latest.band.takeIf { it.isNotBlank() },
                latest.rxrate.takeIf { it.isNotBlank() }
            ).joinToString(" "))
        )
    }
    return arr
}

@Composable
fun HealthTodayCard(prefs: AppPrefs, state: AppState, lastRefresh: String, onClick: () -> Unit = {}) {
    val today = todayDateString()
    val fallback = remember(state.events, today) { homeDailyFromEvents(state.events, today) }
    var snapshot by remember(today, prefs.hub, prefs.token) { mutableStateOf(fallback) }

    LaunchedEffect(fallback) {
        snapshot = fallback
    }
    LaunchedEffect(today, prefs.hub, prefs.token, lastRefresh) {
        if (prefs.hub.isBlank()) return@LaunchedEffect
        val remote = kotlinx.coroutines.withTimeoutOrNull(2_500L) {
            runCatching { HubApi(prefs).getDaily(today) }.getOrNull()
        }
        if (remote != null) {
            snapshot = homeDailyFromApi(remote, today, fallback)
        } else if (snapshot == fallback) {
            snapshot = fallback.copy(source = "本地事件缓存")
        }
    }

    val syncLabel = if (snapshot.source.startsWith("已同步")) "实时同步" else "本地缓存"
    val syncColor = if (syncLabel == "实时同步") Color(0xFF16A34A) else Color(0xFF64748B)
    HealthCard(Modifier.clip(HomeCardShape).clickable { onClick() }, verticalPadding = 10.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(HomeInnerShape).background(Color(0xFF2563EB).copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.CalendarMonth, null, tint = Color(0xFF2563EB), modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("今日概览", fontSize = LabTypography.CardTitle.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.Ink, maxLines = 1)
                Text("设备、VPN 与 DDNS 今日变化", fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.Medium, color = LabV2.InkMuted, maxLines = 1)
            }
            Surface(shape = RoundedCornerShape(99.dp), color = syncColor.copy(alpha = .10f)) {
                Text(syncLabel, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = LabTypography.Caption.fontSize, lineHeight = LabTypography.Caption.lineHeight, fontWeight = FontWeight.SemiBold, color = syncColor)
            }
        }
        Spacer(Modifier.height(9.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HealthStatusBadge("设备上线", "${snapshot.up} 次", Color(0xFF16A34A), Modifier.weight(1f))
            HealthStatusBadge("设备下线", "${snapshot.down} 次", Color(0xFFEF4444), Modifier.weight(1f))
            HealthStatusBadge("VPN-STUN", "${snapshot.vpn} 次", LabV2.Cyan, Modifier.weight(1f))
        }
        Spacer(Modifier.height(7.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HealthStatusBadge("DDNS", "${snapshot.ddns} 次", Color(0xFF0EA5E9), Modifier.weight(1f))
            HealthStatusBadge("备注", if (snapshot.hasNote) "1 条" else "0 条", Color(0xFF64748B), Modifier.weight(1f))
        }
    }
}

@Composable
fun HomeReorderableCard(cardKey: String, order: List<String>, onOrder: (List<String>) -> Unit, content: @Composable () -> Unit) {
    var dragging by remember(cardKey) { mutableStateOf(false) }
    var dragY by remember(cardKey) { mutableStateOf(0f) }
    val scale by animateFloatAsState(if (dragging) 0.986f else 1f, animationSpec = tween(90), label = "home-card-scale")
    val thresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    fun commitOrder() {
        val current = order.indexOf(cardKey)
        if (current < 0) return
        val steps = (dragY / thresholdPx).roundToInt().coerceIn(-current, order.lastIndex - current)
        if (steps == 0) return
        val next = order.toMutableList()
        val item = next.removeAt(current)
        next.add((current + steps).coerceIn(0, next.size), item)
        onOrder(next)
    }

    Box(
        Modifier
            .fillMaxWidth()
            .zIndex(if (dragging) 5f else 0f)
            // 这里只做位移和缩放，不再给整张 Box 加阴影。
            // 整张 Box 是 fillMaxWidth 的矩形，给它加 shadow 会在拖拽时露出方形阴影和底部长横杠。
            .offset { IntOffset(0, if (dragging) dragY.roundToInt() else 0) }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (dragging) 0.985f else 1f
                shadowElevation = 0f
                clip = false
            }
            .pointerInput(cardKey, order) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragging = true; dragY = 0f },
                    onDragEnd = {
                        commitOrder()
                        dragging = false
                        dragY = 0f
                    },
                    onDragCancel = { dragging = false; dragY = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragY += dragAmount.y
                    }
                )
            }
    ) {
        // 不再包一层额外阴影/裁剪层，直接移动原卡片内容。
        // 原卡片本身已经是圆角 Surface；额外 fillMaxWidth 阴影会变成方形灰块。
        Box(Modifier.fillMaxWidth()) {
            content()
        }
        if (dragging) {
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.96f),
                shadowElevation = 4.dp
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.OpenWith, null, Modifier.size(15.dp), tint = Color(0xFF2563EB))
                    Spacer(Modifier.width(5.dp))
                    Text("拖动排序", fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = Color(0xFF2563EB))
                }
            }
        }
    }
}


@Composable
fun StatusCard(prefs: AppPrefs, state: AppState, autoRefresh: String, onAuto: (String) -> Unit) {
    ExpressiveCard("状态总览", uiMessageZh(state.message), Icons.Rounded.Dashboard, Color(0xFF2D63D8)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill("Hub", if (prefs.hub.isBlank()) "未设" else if (state.hubConnected) "就绪" else "待连", Color(0xFF2D63D8))
            StatusPill("终端", "${state.onlineDevices.size} 在线", Color(0xFFF59E0B))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(0.95f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("同步", fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                Text(if (state.realtimeFallbackActive && state.realtimeDataFresh) "备用链路更新中" else if (state.realtimeDataFresh) "实时数据正常" else if (state.mqttConnected) (if (state.lastRouterRealtimeAt > 0L) "数据暂未更新" else "等待首帧") else "实时未连接", fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, color = if (state.realtimeDataFresh) LabV2.Green else if (state.mqttConnected) LabV2.Amber else LabV2.InkMuted)
            }
            Text("最后成功 ${prefs.lastRefresh.ifBlank { "-" }}", fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold, maxLines = 1, color = LabV2.InkMuted)
        }
    }
}

@Composable
fun ExitCard(nas: JSONObject?, router: JSONObject?) {
    ExpressiveCard("出口与路由", "NAS 出口、路由 WAN6，点地址复制。", Icons.Rounded.Public, Color(0xFF0EA5E9)) {
        InfoRowVisible("NAS IPv4", nas?.optString("exitIpv4"), true)
        InfoRowVisible("NAS IPv6", safeNasIpv6ForUi(nas, router), true)
        val wan6Rows = routerWan6Rows(router)
        wan6Rows.forEach { (label, value) ->
            InfoRowVisible(if (wan6Rows.size <= 1) "路由 WAN6" else label, value, true)
        }
    }
}

@Composable
fun VpnCard(rows: List<Pair<String, String>>) {
    ExpressiveCard("VPN / STUN 地址", null, Icons.Rounded.VpnKey, LabV2.Cyan) {
        rows.forEach { (label, value) -> InfoRowVisible(label, value, true) }
    }
}

fun vpnServiceLabel(key: String): String = when (key.lowercase(Locale.getDefault())) {
    "lucky", "lucky_stun" -> "Lucky"
    "wg", "wireguard" -> "WireGuard"
    "openvpn", "open_vpn" -> "OpenVPN"
    "easytier", "easy_tier" -> "EasyTier"
    else -> key.replace('_', ' ').replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
}

@Composable
fun DevicesHomeCard(state: AppState) {
    val shared = remember(state.devices, state.onlineDevices, state.offlineDevices) {
        mergeSharedDeviceState(state.devices + state.offlineDevices, state.onlineDevices)
    }
    val followed = remember(shared) { followedDeviceList(shared) }
    ExpressiveCard("关注终端", "在线时长、下线发现时间精确到秒。", Icons.Rounded.Devices, Color(0xFFF59E0B)) {
        if (followed.isEmpty()) Text("暂无关注终端。", color = LabV2.InkMuted, fontSize = LabTypography.Value.fontSize)
        followed.take(4).forEach { DeviceLine(it, details = true) }
    }
}

@Composable
fun StatusPill(label: String, value: String, color: Color) {
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = .12f)) {
        Text("$label $value", Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = color, fontWeight = FontWeight.SemiBold, fontSize = LabTypography.Supporting.fontSize, maxLines = 1)
    }
}

@Composable
fun DevicesScreen(state: AppState, topNav: @Composable () -> Unit, onOpenTraffic: () -> Unit, onOpenDetails: (String) -> Unit) {
    var mode by rememberSaveable { mutableStateOf("watch") }
    val list = when (mode) {
        "online" -> state.onlineDevices
        "offline" -> state.offlineDevices
        "wol" -> emptyList()
        else -> remember(state.devices, state.onlineDevices, state.offlineDevices) {
            followedDeviceList(mergeSharedDeviceState(state.devices + state.offlineDevices, state.onlineDevices))
        }
    }
    val wolCount = remember(state.wolDevices) { state.wolDevices.count { it.enabled } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = LabV2.PageHorizontal, vertical = LabV2.PageTop),
        verticalArrangement = Arrangement.spacedBy(LabV2.SectionGap)
    ) {
        item {
            CompactPageHeader(
                "设备",
                "设备识别 · IPv6 · WOL 唤醒",
                titleStyle = LabTypography.PageTitle,
                subtitleStyle = LabTypography.Supporting
            )
        }
        item { topNav() }
        item {
            val syncChipBlue = Color(0xFF0284C7)
            val syncChipColors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                selectedContainerColor = syncChipBlue.copy(alpha = .12f),
                selectedLabelColor = syncChipBlue,
                selectedLeadingIconColor = syncChipBlue
            )
            val syncSummary = when (mode) {
                "wol" -> "WOL 设备 · $wolCount 台"
                "online" -> "在线 ${list.size} 台 · WOL $wolCount"
                "offline" -> "离线 ${list.size} 台 · WOL $wolCount"
                else -> "关注设备 ${list.size} 台 · WOL $wolCount"
            }
            ExpressiveCard(
                "终端同步",
                syncSummary,
                Icons.Rounded.Devices,
                Color(0xFFF59E0B),
                modifier = if (LabMaterialPolish.enabled) Modifier else Modifier.shadow(
                    4.dp,
                    LabCoreSurface.CardShape,
                    clip = false,
                    ambientColor = LabV2.ShadowAmbient,
                    spotColor = LabV2.ShadowSpot
                ),
                coreSurface = true,
                headerAction = {
                    Text(
                        state.message,
                        color = LabV2.InkFaint,
                        fontSize = LabTypography.Supporting.fontSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(selected = mode == "watch", onClick = { mode = "watch" }, label = { Text("关注", fontSize = LabTypography.Supporting.fontSize) }, shape = RoundedCornerShape(10.dp), colors = syncChipColors)
                    FilterChip(selected = mode == "online", onClick = { mode = "online" }, label = { Text("在线", fontSize = LabTypography.Supporting.fontSize) }, shape = RoundedCornerShape(10.dp), colors = syncChipColors)
                    FilterChip(selected = mode == "offline", onClick = { mode = "offline" }, label = { Text("离线", fontSize = LabTypography.Supporting.fontSize) }, shape = RoundedCornerShape(10.dp), colors = syncChipColors)
                    FilterChip(selected = mode == "wol", onClick = { mode = "wol" }, label = { Text("WOL", fontSize = LabTypography.Supporting.fontSize) }, shape = RoundedCornerShape(10.dp), colors = syncChipColors)
                    FilterChip(selected = false, onClick = onOpenTraffic, label = { Text("今日流量", fontSize = LabTypography.Supporting.fontSize) }, leadingIcon = { Icon(Icons.Rounded.DataUsage, null, modifier = Modifier.size(15.dp)) }, shape = RoundedCornerShape(10.dp), colors = syncChipColors)
                }
            }
        }
        if (mode == "wol") {
            item { WolManagementPanel(state) }
        } else {
            items(list, key = { d -> if (mode == "offline") offlineDeviceIdentity(d) else cleanMac(d.mac).ifBlank { d.name } }) { d ->
                DeviceSmartCard(
                    state = state,
                    d = d,
                    onOpenDetails = { onOpenDetails(d.mac) },
                    onDelete = if (mode == "offline") ({ state.dismissOfflineDevice(d) }) else null
                )
            }
        }
        item { Spacer(Modifier.height(2.dp)) }
    }
}

private data class TodayTrafficRankItem(
    val device: DeviceItem,
    val uploadBytes: Long,
    val downloadBytes: Long
) {
    val totalBytes: Long get() = uploadBytes + downloadBytes
}

@Composable
fun TodayTrafficScreen(state: AppState, onBack: () -> Unit) = DetailShell(
    title = "今日流量",
    subtitle = "今日设备上网用量排名",
    onBack = onBack,
    unifiedTypography = true
) {
    var descending by remember { mutableStateOf(true) }
    val traffic = remember(state.devices, state.onlineDevices) {
        mergeSharedDeviceState(state.devices, state.onlineDevices)
            .map { device ->
                TodayTrafficRankItem(
                    device = device,
                    uploadBytes = parseDeviceTrafficBytes(device.todayUpload),
                    downloadBytes = parseDeviceTrafficBytes(device.todayDownload)
                )
            }
            .filter { item -> item.device.todayUpload.isNotBlank() || item.device.todayDownload.isNotBlank() }
            .sortedByDescending(TodayTrafficRankItem::totalBytes)
    }
    val totalUpload = remember(traffic) { traffic.sumOf(TodayTrafficRankItem::uploadBytes) }
    val totalDownload = remember(traffic) { traffic.sumOf(TodayTrafficRankItem::downloadBytes) }
    val totalTraffic = totalUpload + totalDownload
    val ranked = remember(traffic, descending) {
        traffic.mapIndexed { index, item -> (index + 1) to item }
            .let { rankedItems -> if (descending) rankedItems else rankedItems.asReversed() }
    }

    TodayTrafficSummaryCard(
        uploadBytes = totalUpload,
        downloadBytes = totalDownload,
        onlineCount = traffic.count { it.device.online }
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .97f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = .84f)),
        shadowElevation = 1.dp
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("今日设备上网流量占比排行榜", fontSize = LabTypography.CardTitle.fontSize, lineHeight = LabTypography.CardTitle.lineHeight, fontWeight = FontWeight.SemiBold)
                    Text("按设备今日上传与下载总量统计", fontSize = LabTypography.Caption.fontSize, lineHeight = LabTypography.Caption.lineHeight, fontWeight = FontWeight.SemiBold, color = LabV2.InkFaint)
                }
                TrafficSortButton("升序", selected = !descending) { descending = false }
                Spacer(Modifier.width(4.dp))
                TrafficSortButton("降序", selected = descending) { descending = true }
            }

            if (ranked.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 34.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF14B8A6).copy(alpha = .10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DataUsage, null, tint = Color(0xFF14B8A6), modifier = Modifier.size(25.dp))
                    }
                    Text("暂无今日流量数据", fontWeight = FontWeight.SemiBold, fontSize = LabTypography.SectionTitle.fontSize)
                    Text("刷新终端数据后会自动生成用量排名", color = LabV2.InkFaint, fontSize = LabTypography.Supporting.fontSize)
                }
            } else {
                ranked.forEachIndexed { index, rankedItem ->
                    TodayTrafficRankRow(
                        rank = rankedItem.first,
                        item = rankedItem.second,
                        share = if (totalTraffic > 0L) rankedItem.second.totalBytes.toFloat() / totalTraffic.toFloat() else 0f
                    )
                    if (index < ranked.lastIndex) {
                        HorizontalDivider(color = LabV2.InkFaint)
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayTrafficSummaryCard(uploadBytes: Long, downloadBytes: Long, onlineCount: Int) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .97f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = .84f)),
        shadowElevation = 1.dp
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(54.dp).clip(RoundedCornerShape(20.dp)).background(
                    Brush.linearGradient(listOf(Color(0xFF0F766E).copy(alpha = .15f), Color(0xFF14B8A6).copy(alpha = .06f)))
                ),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF123B4A)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.DataUsage, null, tint = Color(0xFF5EEAD4), modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("今日设备上网总流量", fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                    Spacer(Modifier.weight(1f))
                    Surface(shape = RoundedCornerShape(99.dp), color = Color(0xFF22C55E).copy(alpha = .11f)) {
                        Text("$onlineCount 台在线", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = Color(0xFF16A34A), fontSize = LabTypography.Caption.fontSize, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("下载/", fontSize = LabTypography.Value.fontSize, color = Color(0xFF0EA5E9), fontWeight = FontWeight.SemiBold)
                    Text(
                        formatTraffic(downloadBytes),
                        fontSize = LabTypography.CardTitle.fontSize,
                        lineHeight = LabTypography.CardTitle.lineHeight,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.width(1.dp).height(18.dp).background(LabV2.InkFaint))
                    Spacer(Modifier.width(10.dp))
                    Text("上传/", fontSize = LabTypography.Value.fontSize, color = Color(0xFF22C55E), fontWeight = FontWeight.SemiBold)
                    Text(
                        formatTraffic(uploadBytes),
                        fontSize = LabTypography.CardTitle.fontSize,
                        lineHeight = LabTypography.CardTitle.lineHeight,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun TrafficSortButton(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(99.dp), color = if (selected) Color(0xFF14B8A6).copy(alpha = .12f) else Color.Transparent) {
        Text(
            text,
            Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            color = if (selected) Color(0xFF0F9F93) else LabV2.InkFaint,
            fontWeight = FontWeight.SemiBold,
            fontSize = LabTypography.Supporting.fontSize
        )
    }
}

@Composable
private fun TodayTrafficRankRow(rank: Int, item: TodayTrafficRankItem, share: Float) {
    val device = item.device
    val profile = remember(device) { inferDeviceProfile(device) }
    val progress by animateFloatAsState(share.coerceIn(0f, 1f), label = "trafficShare")
    val percent = (share.coerceIn(0f, 1f) * 100f).roundToInt()
    val rankColor = when (rank) {
        1 -> Color(0xFFF59E0B)
        2 -> Color(0xFF94A3B8)
        3 -> Color(0xFFF97316)
        else -> Color(0xFF14B8A6)
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            modifier = Modifier.size(30.dp),
            shape = CircleShape,
            color = rankColor.copy(alpha = if (rank <= 3) .16f else .08f),
            border = BorderStroke(1.dp, rankColor.copy(alpha = .16f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(rank.toString(), color = rankColor, fontSize = LabTypography.Value.fontSize, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.width(7.dp))
        LabMiniDeviceIcon(profile.iconKey, profile.accent, sizeDp = 37)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    device.remark.ifBlank { device.name.ifBlank { device.mac } },
                    Modifier.weight(1f),
                    fontSize = LabTypography.SectionTitle.fontSize,
                    lineHeight = LabTypography.SectionTitle.lineHeight,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(6.dp))
                val devicePresence = device.effectivePresenceState()
                val statusColor = if (devicePresence == DEVICE_PRESENCE_ONLINE) Color(0xFF16A34A) else Color(0xFF64748B)
                Surface(shape = RoundedCornerShape(99.dp), color = statusColor.copy(alpha = .11f)) {
                    Text(
                        device.presenceLabel(),
                        Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        color = statusColor,
                        fontSize = LabTypography.Caption.fontSize,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ArrowDownward, null, tint = Color(0xFF0EA5E9), modifier = Modifier.size(13.dp))
                Text(formatTraffic(item.downloadBytes), fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                Spacer(Modifier.width(7.dp))
                Icon(Icons.Rounded.ArrowUpward, null, tint = Color(0xFF22C55E), modifier = Modifier.size(13.dp))
                Text(formatTraffic(item.uploadBytes), fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
            }
            Text(
                if (device.todayOnlineDate == java.time.LocalDate.now().toString()) {
                    cleanApiText(device.todayOnlineDurationText).takeIf { it.isNotBlank() }
                        ?.let { "今日在线：${formatDurationText(it)}" }
                        ?: device.todayOnlineDurationSec.takeIf { it > 0L }
                            ?.let { "今日在线：${formatDurationMs(it * 1000L)}" }
                        ?: "今日在线：0分"
                } else "今日在线：0分",
                fontSize = LabTypography.Caption.fontSize,
                lineHeight = LabTypography.Caption.lineHeight,
                fontWeight = FontWeight.SemiBold,
                color = LabV2.InkFaint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(Color(0xFFE8EEF4))) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth(progress).clip(CircleShape).background(
                            Brush.horizontalGradient(listOf(Color(0xFF5EEAD4), Color(0xFF2DD4BF)))
                        )
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text("$percent%", modifier = Modifier.width(29.dp), color = LabV2.InkMuted, fontSize = LabTypography.Caption.fontSize, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}


@Composable
fun DeviceSmartCard(state: AppState, d: DeviceItem, onOpenDetails: () -> Unit = {}, onDelete: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var editingDevice by remember { mutableStateOf(false) }
    // Type inference and WOL advice use identity fields, independent of live Wi-Fi telemetry.
    val profile = remember(
        d.name, d.remark, d.manualType, d.manufacture, d.devModel, d.devType, d.osType,
        d.hostName, d.wolMode, d.wolEnabledOverride
    ) { inferDeviceProfile(d) }
    val wifi = remember(d.ssid, d.band, d.rssi, d.rxrate, d.connectType) { hasWifiInfo(d) }
    val connection = remember(d.ssid, d.band, d.connectType) {
        val type = normalizeConnectType(d.connectType)
        when {
            wifi && type == "wireless" && cleanApiText(d.band).isNotBlank() -> cleanApiText(d.band) + " Wi-Fi"
            wifi -> "无线连接"
            type == "wire" -> "有线连接"
            else -> "接入方式未知"
        }
    }
    val wolManaged = remember(d.mac, state.wolDevices) { state.wolDevices.any { it.enabled && it.mac.equals(d.mac, ignoreCase = true) } }
    ExpressiveCard(
        title = deviceDisplayName(d),
        subtitle = listOf(profile.label, connection, d.mac).filter { it.isNotBlank() }.joinToString(" · "),
        icon = profile.icon,
        accent = profile.accent,
        iconKey = profile.iconKey,
        coreSurface = true,
        titleMaxLines = 2,
        headerAction = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                androidx.compose.material3.Surface(onClick = { editingDevice = true }, modifier = Modifier.size(28.dp), shape = CircleShape, color = DEVICE_ICON_ACCENT.copy(alpha = .11f)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Edit, "编辑设备", tint = DEVICE_ICON_ACCENT, modifier = Modifier.size(15.dp)) }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(LabActionIcons.Delete, "移除离线设备", tint = LabV2.Red, modifier = Modifier.size(15.dp)) }
                    }
                }
                Surface(shape = RoundedCornerShape(99.dp), color = if (d.online) Color(0xFFDCFCE7) else Color(0xFFF1F5F9)) {
                    Text(d.presenceLabel(), Modifier.padding(horizontal = 9.dp, vertical = 4.dp), color = if (d.online) Color(0xFF16A34A) else Color(0xFF64748B), fontSize = LabTypography.Supporting.fontSize, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        modifier = Modifier
            .then(
                if (LabMaterialPolish.enabled) Modifier else Modifier.shadow(
                    4.dp,
                    LabCoreSurface.CardShape,
                    clip = false,
                    ambientColor = LabV2.ShadowAmbient,
                    spotColor = LabV2.ShadowSpot
                )
            )
            .clip(LabCoreSurface.CardShape)
            .labCardCombinedClickable(onClick = onOpenDetails, onLongClick = onOpenDetails)
    ) {
        DeviceSmartInfo(d, wifi)
        if (d.isConfirmedOffline() && wolManaged) {
            Row(
                Modifier.fillMaxWidth().height(34.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = androidx.compose.foundation.BorderStroke(1.dp, DEVICE_INFO_CARD_BORDER)
                ) {
                    Box(Modifier.fillMaxSize().padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
                        Text(
                            "已加入 WOL 管理 · 点击唤醒发送魔术包",
                            color = LabV2.InkMuted,
                            fontSize = LabTypography.Supporting.fontSize,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Button(
                    onClick = {
                        if (busy) return@Button
                        busy = true
                        scope.launch {
                            val msg = runCatching { state.wakeDevice(ctx, d) }.getOrElse { "WOL失败：${it.message}" }
                            toast(ctx, msg)
                            busy = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2563EB),
                        disabledContainerColor = Color(0xFF94A3B8)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Icon(Icons.Rounded.Bolt, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (busy) "发送中" else "唤醒", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
    if (editingDevice) {
        DeviceOverrideEditDialog(
            device = d,
            state = state,
            onDismiss = { editingDevice = false }
        )
    }
}

@Composable
private fun DeviceSmartInfo(d: DeviceItem, wifi: Boolean) {
    val ip4 = cleanApiText(d.ip).ifBlank { cleanApiText(d.lastKnownIp()) }.ifBlank { "--" }
    val v6Pick = remember(d.ipv6, d.ipv6Candidates) { d.pickIpv6() }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (wifi) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DeviceMiniMetric("IPv4", ip4, Icons.Rounded.Public, Color(0xFF2563EB), Modifier.weight(1f), copyValue = cleanApiText(d.ip), allowScroll = true)
                val v6Full = v6Pick.best.orEmpty()
                val v6Text = v6Full.takeIf { it.isNotBlank() }?.let(::shortIpv6) ?: "--"
                DeviceMiniMetric("IPv6", v6Text, Icons.Rounded.SettingsEthernet, Color(0xFF06B6D4), Modifier.weight(1f), copyValue = v6Full, allowScroll = true)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val radio = listOf(d.ssid, d.band, d.rxrate).map { cleanApiText(it) }.filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "--" }
                DeviceMiniMetric("链路", radio, Icons.Rounded.Wifi, Color(0xFF22C55E), Modifier.weight(1f), copyValue = radio.takeIf { it != "--" }.orEmpty(), allowScroll = true)
                val signal = cleanApiText(d.rssi).takeIf { it.isNotBlank() }?.let { if (it.endsWith("dBm")) it else "${it}dBm" } ?: "--"
                DeviceMiniMetric("信号", signal, Icons.Rounded.WifiTethering, Color(0xFF64748B), Modifier.weight(1f), copyValue = signal.takeIf { it != "--" }.orEmpty(), allowScroll = true, valueColor = deviceSignalValueColor(d.rssi))
            }
            DeviceRealtimeStatusBar(d)
            DeviceTodayTrafficBar(d)
            DeviceFooterLine(d = d, showTime = true)
        } else {
            WiredDeviceInfo(d = d, ip4 = ip4, ipv6Pick = v6Pick)
        }
    }
}

private fun DeviceItem.lastKnownIp(): String = ip

@Composable
fun WiredDeviceInfo(d: DeviceItem, ip4: String, ipv6Pick: Ipv6PickResult) {
    val v6Full = ipv6Pick.best.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DeviceMiniMetric("IPv4", ip4, Icons.Rounded.Public, Color(0xFF2563EB), Modifier.weight(1f), copyValue = cleanApiText(d.ip), allowScroll = true)
            DeviceMiniMetric("MAC", d.mac.ifBlank { "--" }, Icons.Rounded.SettingsEthernet, Color(0xFF64748B), Modifier.weight(1f), copyValue = d.mac, allowScroll = true)
        }
        DeviceMiniMetric(
            label = "IPv6",
            value = v6Full.ifBlank { "--" },
            icon = Icons.Rounded.SettingsEthernet,
            color = Color(0xFF06B6D4),
            modifier = Modifier.fillMaxWidth(),
            copyValue = v6Full,
            allowScroll = true
        )
        DeviceRealtimeStatusBar(d)
        DeviceTodayTrafficBar(d)
        DeviceFooterLine(d = d, showTime = false)
    }
}

private fun formatRealtimeRate(bytesPerSecond: Long): String {
    val safe = bytesPerSecond.coerceAtLeast(0L)
    val bitsPerSecond = safe * 8.0
    return if (bitsPerSecond < 1_000_000.0) {
        String.format(Locale.US, "%.0f Kbps", bitsPerSecond / 1_000.0)
    } else {
        String.format(Locale.US, "%.2f Mbps", bitsPerSecond / 1_000_000.0)
    }
}

@Composable
fun DeviceRealtimeStatusBar(d: DeviceItem) {
    if (!d.online) return
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Speed, null, Modifier.size(15.dp), tint = Color(0xFF2563EB))
        Spacer(Modifier.width(5.dp))
        Text("实时", fontSize = LabTypography.Caption.fontSize, fontWeight = FontWeight.Medium, color = LabV2.InkMuted)
        Spacer(Modifier.width(8.dp))
        Text("↑${formatRealtimeRate(d.realtimeUploadBytes)}", fontSize = LabTypography.Caption.fontSize, fontWeight = FontWeight.SemiBold, color = Color(0xFFF59E0B), maxLines = 1)
        Spacer(Modifier.width(8.dp))
        Text("↓${formatRealtimeRate(d.realtimeDownloadBytes)}", fontSize = LabTypography.Caption.fontSize, fontWeight = FontWeight.SemiBold, color = Color(0xFF06B6D4), maxLines = 1)
        Spacer(Modifier.width(16.dp))
        Text("连接 ${d.connectionCount.coerceAtLeast(0)}", fontSize = LabTypography.Caption.fontSize, fontWeight = FontWeight.Medium, color = LabV2.InkMuted, maxLines = 1)
    }
}

@Composable
fun DeviceTodayTrafficBar(d: DeviceItem) {
    val upload = cleanApiText(d.todayUpload)
    val download = cleanApiText(d.todayDownload)
    if (upload.isBlank() && download.isBlank()) return

    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "今日流量",
                modifier = Modifier.width(64.dp),
                fontSize = LabTypography.Caption.fontSize,
                fontWeight = FontWeight.Medium,
                color = LabV2.InkMuted,
                maxLines = 1,
            )
            DeviceTrafficDirection(
                label = "上行",
                value = upload.ifBlank { "--" },
                icon = Icons.Rounded.ArrowUpward,
                color = Color(0xFFF59E0B),
                modifier = Modifier.weight(1f),
            )
        }
        DeviceTrafficDirection(
            label = "下行",
            value = download.ifBlank { "--" },
            icon = Icons.Rounded.ArrowDownward,
            color = Color(0xFF06B6D4),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DeviceTrafficDirection(label: String, value: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(20.dp).clip(RoundedCornerShape(8.dp)).background(LabCoreSurface.Inner), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
        }
        Spacer(Modifier.width(5.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = LabTypography.Caption.fontSize, lineHeight = LabTypography.Caption.lineHeight, fontWeight = FontWeight.Medium, color = LabV2.InkFaint, maxLines = 1)
            Text(value, fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight, fontWeight = FontWeight.SemiBold, color = if (value == "--") LabV2.InkFaint else LabV2.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun DeviceFooterLine(d: DeviceItem, showTime: Boolean) {
    val timeText = if (showTime) {
        if (d.online) {
            listOfNotNull(
                cleanApiText(d.onlineDurationText).takeIf { it.isNotBlank() }?.let { "在线 ${formatDurationText(it)}" },
                cleanApiText(d.onlineSince).takeIf { it.isNotBlank() }?.let { "上线 $it" }
            ).joinToString(" · ")
        } else {
            listOfNotNull(
                cleanApiText(d.offlineAt).takeIf { it.isNotBlank() }?.let { "离线 $it" },
                cleanApiText(d.lastSeenAt).takeIf { it.isNotBlank() }?.let { "最后 $it" }
            ).joinToString(" · ")
        }
    } else ""

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (timeText.isNotBlank()) {
            Text(
                timeText,
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                color = LabV2.InkMuted,
                fontSize = LabTypography.Supporting.fontSize,
                lineHeight = LabTypography.Supporting.lineHeight,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}


@Composable
fun DeviceMiniMetric(label: String, value: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier, copyValue: String = "", allowScroll: Boolean = false, valueColor: Color? = null) {
    val ctx = LocalContext.current
    Row(modifier.clickable(enabled = copyValue.isNotBlank()) { copy(ctx, copyValue) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(RoundedCornerShape(8.dp)).background(LabCoreSurface.Inner), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = LabTypography.Caption.fontSize, lineHeight = LabTypography.Caption.lineHeight, fontWeight = FontWeight.Medium, color = LabV2.InkFaint, maxLines = 1)
                val textModifier = if (allowScroll && value != "--") Modifier.horizontalScroll(rememberScrollState()) else Modifier
                Text(value, modifier = textModifier, fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight, fontWeight = FontWeight.SemiBold, color = if (value == "--") LabV2.InkFaint else valueColor ?: LabV2.Ink, maxLines = 1, overflow = if (allowScroll) TextOverflow.Clip else TextOverflow.Ellipsis)
            }
    }
}

private fun deviceSignalValueColor(raw: String): Color {
    val dbm = Regex("-?\\d+").find(cleanApiText(raw))?.value?.toIntOrNull() ?: return Color(0xFF334155)
    return when {
        dbm <= -85 -> Color(0xFFDC2626)
        dbm <= -70 -> Color(0xFFF59E0B)
        else -> Color(0xFF334155)
    }
}


@Composable
fun DeviceOverrideEditDialog(device: DeviceItem, state: AppState, onDismiss: () -> Unit) {
    LabDeviceEditSheet(device = device, state = state, onDismiss = onDismiss)
}

@Composable
fun DeviceLine(d: DeviceItem, details: Boolean = false) {
    val presence = d.effectivePresenceState()
    val presenceColor = when (presence) {
        DEVICE_PRESENCE_ONLINE -> Color(0xFF16A34A)
        DEVICE_PRESENCE_OFFLINE -> Color(0xFFEF4444)
        else -> Color(0xFF64748B)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(presenceColor))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(deviceDisplayName(d), fontWeight = FontWeight.SemiBold, fontSize = LabTypography.SectionTitle.fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val mainInfo = listOf(d.ip, d.ssid, d.band, d.rxrate).map { cleanApiText(it) }.filter { it.isNotBlank() }.joinToString(" · ")
            val mainFallback = when (presence) {
                DEVICE_PRESENCE_ONLINE -> "在线信息待刷新"
                DEVICE_PRESENCE_OFFLINE -> "离线 · 暂无历史详情"
                else -> "连接状态待确认"
            }
            Text(mainInfo.ifBlank { mainFallback }, color = LabV2.InkMuted, fontSize = LabTypography.Supporting.fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (details) {
                val parts = when (presence) {
                    DEVICE_PRESENCE_ONLINE -> listOfNotNull(
                        cleanApiText(d.onlineDurationText).takeIf { it.isNotBlank() }?.let { "在线 ${formatDurationText(it)}" },
                        cleanApiText(d.onlineSince).takeIf { it.isNotBlank() }?.let { "上线 $it" }
                    )
                    DEVICE_PRESENCE_OFFLINE -> listOfNotNull(
                        cleanApiText(d.offlineAt).takeIf { it.isNotBlank() }?.let { "离线 $it" },
                        cleanApiText(d.rssi).takeIf { it.isNotBlank() }?.let { "最后信号 ${if (it.endsWith("dBm")) it else it + "dBm"}" }
                    )
                    else -> listOfNotNull(
                        cleanApiText(d.lastSeenAt).takeIf { it.isNotBlank() }?.let { "最后观察 $it" }
                    )
                }
                val stateText = parts.joinToString(" · ").ifBlank { d.presenceLabel() }
                Text(stateText, color = LabV2.InkFaint, fontSize = LabTypography.Supporting.fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(d.presenceLabel(), color = presenceColor, fontWeight = FontWeight.Bold, fontSize = LabTypography.Value.fontSize)
    }
}

@Composable
fun ToolsHomeScreen(prefs: AppPrefs, topNav: @Composable () -> Unit, open: (String) -> Unit) = ScreenShell("工具箱", "长按功能卡可调整分组顺序", topNav = topNav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf(detectNetworkProfile(ctx, prefs)) }

    fun profileOwnerTarget(p: NetworkProfile): String {
        val v4 = cleanApiText(p.ipv4Exit)
        val v6 = cleanApiText(p.ipv6Address)
        return when {
            v4.isNotBlank() && v4 !in listOf("未测", "未知") && !isPrivateOrLocalIp(v4) -> v4
            v6.isNotBlank() && v6 !in listOf("未见", "未知") && !isPrivateOrLocalIp(v6) -> v6
            else -> ""
        }
    }

    fun reloadNetworkProfile(forceCarrier: Boolean = true) {
        val base = detectNetworkProfile(ctx, prefs)
        val target = profileOwnerTarget(base)
        profile = if (forceCarrier && target.isNotBlank()) base.copy(operator = "识别中") else base
        if (forceCarrier && target.isNotBlank()) {
            scope.launch {
                val owner = withContext(Dispatchers.IO) {
                    runCatching { operatorLookup(target, prefs) }.getOrElse { inferOperatorFast(target, detectNetworkBrief(ctx).transport) }
                }.ifBlank { inferOperatorFast(target, detectNetworkBrief(ctx).transport) }
                // 只更新运营商，不覆盖刷新过程中可能更新过的地址/NAT。
                profile = profile.copy(operator = owner)
            }
        }
    }

    LaunchedEffect(prefs.hub, prefs.token) {
        reloadNetworkProfile(forceCarrier = true)
    }

    Surface(
        onClick = { open("ai_settings") },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFF2FAFD),
        border = BorderStroke(1.dp, LabV2.Cyan.copy(alpha = .32f)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LabV2ToolIcon(Icons.Rounded.SmartToy, LabV2.Cyan, size = 38, muted = true)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("AI 助手", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = LabV2.Ink)
                Text("对话、设备查询与确认操作", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = LabV2.InkMuted)
            }
            LabNavigationIndicator(description = "打开 AI 助手")
        }
    }

    ToolStatusCard("网络状态", "本机接口 · 最近 NAT / 延迟结果", Icons.Rounded.Public, Color(0xFF2563EB)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("当前网络", fontSize = 13.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = { reloadNetworkProfile(forceCarrier = true) },
                shape = CircleShape,
                color = Color(0xFF0284C7).copy(alpha = .10f),
                modifier = Modifier.size(34.dp)
            ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Refresh, null, tint = Color(0xFF2563EB), modifier = Modifier.size(18.dp)) } }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NetworkStatusTile(
                    "IPv4出口", profile.ipv4Exit, Icons.Rounded.Public, Color(0xFF2563EB), Modifier.weight(1f),
                    onIconClick = { open("tool_dns") },
                    onValueClick = { copy(ctx, profile.ipv4Exit) }
                )
                NetworkStatusTile(
                    "IPv6地址", profile.ipv6Address, Icons.Rounded.SettingsEthernet, Color(0xFF06B6D4), Modifier.weight(1f),
                    onIconClick = { open("tool_dns") },
                    onValueClick = { copy(ctx, profile.ipv6Address) },
                    scrollableValue = true
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NetworkStatusTile(
                    "NAT类型",
                    profile.natType,
                    Icons.Rounded.Router,
                    LabV2.Cyan,
                    Modifier.weight(1f),
                    clickable = true,
                    onClick = { open("tool_nat") }
                )
                NetworkStatusTile("运营商", profile.operator, Icons.Rounded.CellTower, Color(0xFF0EA5E9), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NetworkStatusTile("本地IP", profile.localIp, Icons.Rounded.Devices, Color(0xFF64748B), Modifier.weight(1f))
                NetworkStatusTile("优先级", profile.priority, Icons.Rounded.Timeline, Color(0xFFF59E0B), Modifier.weight(1f))
            }
        }
    }
    val toolSections = remember {
        mapOf(
            "net" to listOf(
                ToolMosaicItem("延迟测试", Icons.Rounded.Speed, LabV2.Green, "tool_ping"),
                ToolMosaicItem("端口测试", Icons.Rounded.SettingsEthernet, LabV2.Primary, "tool_port"),
                ToolMosaicItem("路由追踪", Icons.Rounded.Route, LabV2.Purple, "tool_trace"),
                ToolMosaicItem("UDP 探测", Icons.Rounded.DataUsage, LabV2.Amber, "tool_udp")
            ),
            "public" to listOf(
                ToolMosaicItem("DNS 查询", Icons.Rounded.Dns, LabV2.Primary, "tool_dns"),
                ToolMosaicItem("IPv6 检测", Icons.Rounded.Public, LabV2.Purple, "tool_ipv6"),
                ToolMosaicItem("NAT 类型", Icons.Rounded.Router, LabV2.Green, "tool_nat"),
                ToolMosaicItem("DNS 质量", Icons.Rounded.FactCheck, Color(0xFF2FA36B), "tool_dns_quality")
            ),
            "device" to listOf(
                ToolMosaicItem("WiFi 漫游", Icons.Rounded.Wifi, Color(0xFF2A85DE), "tool_roam"),
                ToolMosaicItem("MTU / PMTU", Icons.Rounded.CompareArrows, LabV2.Green, "tool_mtu"),
                ToolMosaicItem("SSH 终端", Icons.Rounded.Terminal, Color(0xFF52647A), "tool_ssh"),
                ToolMosaicItem("WOL 唤醒", Icons.Rounded.PowerSettingsNew, LabV2.Primary, "wol")
            )
        )
    }
    var toolOrder by remember { mutableStateOf(normalizeToolSectionOrder(prefs.toolSectionOrder)) }
    fun saveToolOrder(newOrder: List<String>) {
        val normalized = normalizeToolSectionOrder(newOrder.joinToString(","))
        toolOrder = normalized
        prefs.toolSectionOrder = normalized.joinToString(",")
    }

    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(120)),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        toolOrder.forEach { key ->
            val items = toolSections[key] ?: return@forEach
            ReorderableToolSection(
                sectionKey = key,
                order = toolOrder,
                onOrder = ::saveToolOrder
            ) {
                ToolMosaicSection(title = toolSectionTitle(key), items = items, open = open)
            }
        }
    }
}

@Composable
private fun ToolStatusCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, LabV2.Border)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabV2ToolIcon(icon, accent, size = 34, muted = true)
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = LabV2.Ink, maxLines = 1)
                    Text(subtitle, fontSize = 10.3.sp, fontWeight = FontWeight.Medium, color = LabV2.InkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            content()
        }
    }
}

@Composable
fun ReorderableToolSection(sectionKey: String, order: List<String>, onOrder: (List<String>) -> Unit, content: @Composable () -> Unit) {
    var dragging by remember(sectionKey) { mutableStateOf(false) }
    var dragY by remember(sectionKey) { mutableStateOf(0f) }
    val scale by animateFloatAsState(if (dragging) 0.982f else 1f, animationSpec = tween(180), label = "tool-section-scale")
    val thresholdPx = with(LocalDensity.current) { 138.dp.toPx() }

    fun commitOrder() {
        val current = order.indexOf(sectionKey)
        if (current < 0) return
        val steps = (dragY / thresholdPx).roundToInt().coerceIn(-current, order.lastIndex - current)
        if (steps == 0) return
        val next = order.toMutableList()
        val item = next.removeAt(current)
        next.add((current + steps).coerceIn(0, next.size), item)
        onOrder(next)
    }

    Box(
        Modifier
            .fillMaxWidth()
            .zIndex(if (dragging) 6f else 0f)
            .offset { IntOffset(0, if (dragging) dragY.roundToInt() else 0) }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (dragging) 0.992f else 1f
                clip = false
            }
            .pointerInput(sectionKey, order) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragging = true; dragY = 0f },
                    onDragEnd = {
                        commitOrder()
                        dragging = false
                        dragY = 0f
                    },
                    onDragCancel = { dragging = false; dragY = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragY += dragAmount.y
                    }
                )
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .labCardHeldHalo(dragging)
        ) { content() }
        if (dragging) {
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.98f),
                shadowElevation = 5.dp
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.OpenWith, null, tint = Color(0xFF1677F2), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("长按换位", fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color(0xFF1677F2))
                }
            }
        }
    }
}

@Composable
fun NetworkStatusTile(
    label: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    clickable: Boolean = false,
    onClick: () -> Unit = {},
    onIconClick: (() -> Unit)? = null,
    onValueClick: (() -> Unit)? = null,
    scrollableValue: Boolean = false
) {
    val shape = RoundedCornerShape(14.dp)
    val m = if (clickable) modifier.clip(shape).clickable { onClick() } else modifier
    Surface(
        modifier = m.height(56.dp),
        shape = shape,
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, LabV2.Border)
    ) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            val iconModifier = Modifier.size(26.dp).clip(RoundedCornerShape(9.dp)).background(color.copy(alpha = .075f)).let { base ->
                if (onIconClick != null) base.clickable { onIconClick() } else base
            }
            Box(iconModifier, contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(8.dp))
            val valueModifier = Modifier.weight(1f).let { base -> if (onValueClick != null) base.clip(RoundedCornerShape(8.dp)).clickable { onValueClick() } else base }
            Column(valueModifier) {
                Text(label, fontSize = 10.2.sp, fontWeight = FontWeight.Medium, color = LabV2.InkMuted, maxLines = 1)
                val textModifier = if (scrollableValue) Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()) else Modifier
                Text(value.ifBlank { "未知" }, modifier = textModifier, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = if (scrollableValue) TextOverflow.Clip else TextOverflow.Ellipsis)
            }
        }
    }
}

data class ToolMosaicItem(
    val title: String,
    val icon: ImageVector,
    val color: Color,
    val route: String
)

fun toolSectionTitle(key: String): String = when (key) {
    "net" -> "网络检测"
    "public" -> "解析与公网"
    else -> "设备与链路"
}

@Composable
fun ToolMosaicSection(title: String, items: List<ToolMosaicItem>, open: (String) -> Unit) {
    if (items.size < 4) return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, LabV2.Border)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LabV2.Ink)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items.take(4).forEach { item ->
                    ToolMosaicTile(item = item, modifier = Modifier.weight(1f)) { open(item.route) }
                }
            }
        }
    }
}

@Composable
fun ToolMosaicTile(item: ToolMosaicItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .clip(shape)
            .background(Color.White)
            .border(1.dp, LabV2.Border, shape)
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LabV2ToolIcon(item.icon, item.color, size = 36, muted = true)
        Spacer(Modifier.height(5.dp))
        Text(
            item.title,
            fontSize = 10.2.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            color = LabV2.Ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
fun ToolEntry(title: String, subtitle: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    ExpressiveCard(
        title = title,
        subtitle = subtitle,
        icon = icon,
        accent = color,
        headerAction = { LabNavigationIndicator() },
        modifier = Modifier.clip(RoundedCornerShape(30.dp)).clickable { onClick() }
    ) { }
}

@Composable
fun PingScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("延迟测试", "ICMP / TCP / HTTP · IPv4 / IPv6 · 真实时间轴", onBack) { PingTool(prefs) }
@Composable
fun DnsScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("DNS 解析", "双 DNS 备选与运营商识别", onBack) { DnsTool(prefs) }
@Composable
fun PortProbeScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("端口测试", "TCP Connect · Telnet 同类 · IPv4 / IPv6", onBack) { TcpTool(prefs) }

@Composable
fun UdpProbeScreen(prefs: AppPrefs, onBack: () -> Unit, routerExitIpv4: String = prefs.routerExitIpv4) = DetailShell("UDP 探测", "STUN / DNS / NTP · 无响应不等于关闭", onBack) { UdpTool(prefs, routerExitIpv4) }
@Composable
fun TraceScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("路由追踪", "Traceroute · 追踪域名经过的 IP", onBack) { TraceTool(prefs) }
@Composable
fun NatScreen(prefs: AppPrefs, onBack: () -> Unit, openHistory: () -> Unit) = DetailShell("NAT 检测", "RFC5780 行为发现 · RFC3489 TEST 1-4", onBack) { NatTool(prefs, openHistory) }

@Composable
fun NatHistoryScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("NAT 记录", "最近 50 条 · 左滑删除", onBack) { NatHistoryTool(prefs) }
@Composable
fun SshScreen(prefs: AppPrefs, onBack: () -> Unit, openHistory: () -> Unit) =
    DetailShell("SSH 命令", "二级页面执行，返回工具页", onBack, compactHeader = true, unifiedTypography = true) { SshTool(prefs, openHistory) }

@Composable
fun SshHistoryScreen(prefs: AppPrefs, onBack: () -> Unit) =
    DetailShell("执行记录", "三级页面 · 最多 30 条 · 左滑删除", onBack, compactHeader = true) { SshHistoryTool(prefs) }

@Composable
fun SpeedTemplateScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("峰值外网测速", "测到峰值即停 · 公网模板", onBack) { SpeedTemplateTool(prefs) }
@Composable
fun LanSpeedScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("局域网测速", "手机到路由器 / NAS 吞吐", onBack) { LanSpeedTool(prefs) }
@Composable
fun LoadLatencyScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("负载延迟", "下载满载时同步 Ping", onBack) { LoadLatencyTool(prefs) }
@Composable
fun Ipv6TestScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("IPv6 可用性", "公网出口 / 双栈 / AAAA / ASN", onBack) { Ipv6TestTool(prefs) }
@Composable
fun WifiRoamingScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("无线漫游", "RSSI / AP切换 / 网关延迟", onBack) {
    WifiRoamingToolEmergencyStable(prefs)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiRoamingToolEmergencyStable(prefs: AppPrefs) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val wifiSampler = remember(ctx) { WifiSampler(ctx) }
    var running by remember { mutableStateOf(false) }
    var stopping by remember { mutableStateOf(false) }
    var samples by remember { mutableStateOf<List<WifiSample>>(emptyList()) }
    var session by remember { mutableStateOf<RoamingSession?>(null) }
    var sessionSnapshot by remember { mutableStateOf(RoamingSessionSnapshot(sessionId = 0L, running = false)) }
    var candidateObservation by remember { mutableStateOf(RoamCandidateSnapshot()) }
    var status by remember { mutableStateOf("等待测试") }
    var targetMode by remember { mutableStateOf("路由器+外网") }
    var wanTarget by remember { mutableStateOf("223.5.5.5") }
    var sampleMode by remember { mutableStateOf("Ping 250ms") }
    var sampleMs by remember { mutableStateOf("250") }
    var timeoutMs by remember { mutableStateOf("1000") }
    var enableCandidateScan by remember { mutableStateOf(false) }
    var candidateScanMode by remember { mutableStateOf("关闭") }
    var sessionTargetMode by remember { mutableStateOf("路由器+外网") }
    var sessionSampleMode by remember { mutableStateOf("Ping 250ms") }
    var sessionStickyEnabled by remember { mutableStateOf(false) }
    var candidateCacheText by remember { mutableStateOf("候选 AP：未启用") }
    var job by remember { mutableStateOf<Job?>(null) }
    var showCurrentSummary by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var selectedHistoryReport by remember { mutableStateOf<RoamingReport?>(null) }
    var reportHistory by remember { mutableStateOf<List<RoamingReport>>(emptyList()) }
    var reportHistoryKb by remember { mutableStateOf(1) }

    val interval = sampleMs.toIntOrNull()?.coerceIn(100, 5000) ?: when (sampleMode) {
        "Ping 100ms" -> 100
        "Ping 500ms" -> 500
        else -> 250
    }
    val timeout = timeoutMs.toIntOrNull()?.coerceIn(300, 5000) ?: 1000
    val candidateScanIntervalMs = when (candidateScanMode) {
        "高频1s" -> 1000L
        "标准3s" -> 3000L
        "低频5s" -> 5000L
        else -> Long.MAX_VALUE
    }
    val latest = samples.lastOrNull()
    val validSamples = remember(samples) { samples.filter { it.rssi > -120 && it.bssid.isNotBlank() && it.bssid != "02:00:00:00:00:00" } }
    val measuredSwitches = sessionSnapshot.switches
    val pingAttempts = sessionSnapshot.pingAttempts
    val roamCount = measuredSwitches.size
    val wifiSwitchCount = remember(validSamples) { validSamples.zipWithNext().count { it.first.ssid.isNotBlank() && it.second.ssid.isNotBlank() && it.first.ssid != it.second.ssid } }
    fun lossRateOf(stats: RoamingProbeStats): String = if (stats.attemptedCount == 0) "--" else {
        String.format(Locale.US, "%.1f%%", stats.lossCount * 100.0 / stats.attemptedCount)
    }
    val stickyEnabled = enableCandidateScan && candidateScanMode != "关闭"
    val configLocked = running || stopping
    val resultTargetMode = if (sessionSnapshot.sessionId != 0L) sessionTargetMode else targetMode
    val resultSampleMode = if (sessionSnapshot.sessionId != 0L) sessionSampleMode else sampleMode
    val resultStickyEnabled = if (sessionSnapshot.sessionId != 0L) sessionStickyEnabled else stickyEnabled
    val stickyScore = remember(samples, resultStickyEnabled, sessionSnapshot.wifiStats) {
        if (!resultStickyEnabled) 0
        else if (sessionSnapshot.wifiStats.weakDurationMs > 0L) {
            ((sessionSnapshot.wifiStats.stickyDurationMs * 100.0 / sessionSnapshot.wifiStats.weakDurationMs).roundToInt()).coerceIn(0, 100)
        } else calculateStickyScore(samples, -70, 10)
    }
    val events = remember(samples, resultStickyEnabled, measuredSwitches, sessionSnapshot.networkEvents) {
        buildProductionRoamingEventChain(
            samples = samples,
            switches = measuredSwitches,
            networkEvents = sessionSnapshot.networkEvents,
            weakThreshold = -70,
            candidateGap = if (resultStickyEnabled) 10 else 999,
            stickyDurationMs = 3_000L,
            highLatencyMs = 150,
            lossTrigger = 2
        )
    }
    val quality = remember(samples, events, stickyScore, resultTargetMode, pingAttempts, sessionSnapshot.gatewayStats, sessionSnapshot.wanStats) {
        buildRoamingQuality(
            samples, events, stickyScore, resultTargetMode, pingAttempts,
            sessionSnapshot.gatewayStats, sessionSnapshot.wanStats
        )
    }
    val currentReport = remember(samples, events, quality, resultTargetMode, resultSampleMode, stickyScore, measuredSwitches, pingAttempts, sessionSnapshot.networkEvents, sessionSnapshot.gatewayStats, sessionSnapshot.wanStats, sessionSnapshot.wifiStats) {
        if (samples.isEmpty()) null else buildRoamingReport(
            samples, events, quality, resultTargetMode, resultSampleMode, stickyScore,
            measuredSwitches, pingAttempts, sessionSnapshot.networkEvents,
            sessionSnapshot.wifiGapP95Ms, sessionSnapshot.wifiGapMaxMs,
            sessionSnapshot.wifiSampleCount, sessionSnapshot.gatewayStats,
            sessionSnapshot.wanStats, sessionSnapshot.wifiStats,
            sessionSnapshot.impactWindowTruncated
        )
    }

    fun stopRoaming(finalStatus: String) {
        if (!running || stopping) return
        val endingJob = job
        val endingSession = session
        running = false
        stopping = true
        status = "正在停止并收敛最终统计..."
        scope.launch {
            endingJob?.cancelAndJoin()
            val finalSnapshot = endingSession?.finish()
            if (session === endingSession && finalSnapshot != null) sessionSnapshot = finalSnapshot
            stopping = false
            status = finalStatus
        }
    }

    LaunchedEffect(session) {
        session?.snapshot?.collect { next ->
            sessionSnapshot = next
            samples = roamingUiSamples(next, sessionTargetMode)
            val candidate = next.latestWifi?.candidate
            if (candidate != null && sessionStickyEnabled) {
                candidateCacheText = candidateDisplayText(next.latestWifi, candidate)
            }
            val latestWifi = next.latestWifi
            status = if (latestWifi != null) {
                "Wi-Fi ${next.wifiSampleCount} 次 · BSSID切换 ${next.switches.size} 次 · 丢包 网关${next.gatewayStats.lossCount}/外网${next.wanStats.lossCount} · 采样P95 ${next.wifiGapP95Ms ?: "--"}ms"
            } else if (running) "采集中..." else status
        }
    }

    fun refreshRoamingHistory() {
        reportHistory = prefs.roamingReports()
        reportHistoryKb = prefs.roamingReportsKb()
    }

    DisposableEffect(Unit) {
        onDispose {
            job?.cancel()
            session?.cancel()
        }
    }

    DisposableEffect(ctx, running, stopping, session) {
        val activity = ctx.findActivity() as? ComponentActivity
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && running && !stopping) {
                stopRoaming("应用进入后台，测试已停止并完成统计")
            }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    DisposableEffect(running, session) {
        val activeSession = session
        if (!running || activeSession == null) {
            onDispose { }
        } else {
            val manager = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            fun emit(kind: String, label: String) {
                val nowNanos = SystemClock.elapsedRealtimeNanos()
                activeSession.trySend(RoamingSessionInput.Network(
                    activeSession.sessionId,
                    RoamingNetworkLayerEvent(
                        observedAtNanos = nowNanos,
                        elapsedMs = ((nowNanos - activeSession.sessionId) / 1_000_000L).coerceAtLeast(0L),
                        timeText = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date()),
                        label = label,
                        kind = kind
                    )
                ))
            }
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = emit("available", "默认网络可用/恢复")
                override fun onLost(network: Network) = emit("lost", "默认网络丢失/切换")
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    val transport = when {
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "蜂窝"
                        else -> "其他"
                    }
                    val validated = if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) "已验证" else "未验证"
                    emit("capabilities", "网络能力：$transport · $validated")
                }
            }
            runCatching { manager?.registerDefaultNetworkCallback(callback) }
            onDispose { runCatching { manager?.unregisterNetworkCallback(callback) } }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            shape = LabPopupShapes.Sheet,
            containerColor = LAB_POPUP_SURFACE,
            scrimColor = LAB_POPUP_SCRIM.copy(alpha = .38f),
            dragHandle = {
                Box(
                    Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(LAB_POPUP_HANDLE.copy(alpha = .84f))
                )
            }
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RoamingReportHistoryScreen(
                    reports = reportHistory,
                    storageKb = reportHistoryKb,
                    onBack = { showHistorySheet = false },
                    onOpen = { report ->
                        selectedHistoryReport = report
                        showHistorySheet = false
                    },
                    onDelete = { id ->
                        prefs.deleteRoamingReport(id)
                        refreshRoamingHistory()
                        status = "已删除一条漫游历史 · ${reportHistory.size}/20"
                    },
                    onClear = {
                        prefs.clearRoamingReports()
                        refreshRoamingHistory()
                        status = "已清空漫游历史"
                    }
                )
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    selectedHistoryReport?.let { report ->
        ModalBottomSheet(
            onDismissRequest = { selectedHistoryReport = null },
            shape = LabPopupShapes.Sheet,
            containerColor = LAB_POPUP_SURFACE,
            scrimColor = LAB_POPUP_SCRIM.copy(alpha = .38f),
            dragHandle = {
                Box(
                    Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(LAB_POPUP_HANDLE.copy(alpha = .84f))
                )
            }
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RoamingReportDetailScreen(report = report, onBack = { selectedHistoryReport = null })
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    ExpressiveCard("漫游配置", "Wi-Fi 连接信息固定目标50ms观察；Ping独立运行。候选 AP 扫描需手动开启。", null, Color(0xFF2563EB)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoamSegmentButton("路由器+外网", targetMode == "路由器+外网", Modifier.weight(1f), enabled = !configLocked) { targetMode = "路由器+外网" }
            RoamSegmentButton("仅路由器", targetMode == "仅路由器", Modifier.weight(1f), enabled = !configLocked) { targetMode = "仅路由器" }
            RoamSegmentButton("仅外网", targetMode == "仅外网", Modifier.weight(1f), enabled = !configLocked) { targetMode = "仅外网" }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("外网", Modifier.width(52.dp), fontSize = 12.3.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .72f))
            CompactTextField(
                value = wanTarget,
                onValueChange = { wanTarget = it.trim().take(64) },
                enabled = !configLocked && targetMode != "仅路由器",
                leadingIcon = { FieldIconBox(Icons.Rounded.Public, Color(0xFF2563EB)) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TinyParamInputIcon("Ping间隔", sampleMs, { sampleMs = it.filter { c -> c.isDigit() }.take(4) }, Icons.Rounded.Schedule, KeyboardType.Number, Modifier.weight(1f), enabled = !configLocked)
            TinyParamInputIcon("Ping超时", timeoutMs, { timeoutMs = it.filter { c -> c.isDigit() }.take(4) }, Icons.Rounded.Timer, KeyboardType.Number, Modifier.weight(1f), enabled = !configLocked)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Ping 100ms", "Ping 250ms", "Ping 500ms").forEach { mode ->
                RoamSegmentButton(mode, sampleMode == mode, Modifier.weight(1f), enabled = !configLocked) {
                    sampleMode = mode
                    sampleMs = when (mode) { "Ping 100ms" -> "100"; "Ping 500ms" -> "500"; else -> "250" }
                }
            }
        }
        CandidateScanModeSelector(
            mode = candidateScanMode,
            onChange = {
                candidateScanMode = it
                enableCandidateScan = it != "关闭"
                if (it == "关闭") candidateCacheText = "候选 AP：未启用"
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !configLocked
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    session?.cancel()
                    session = null
                    sessionSnapshot = RoamingSessionSnapshot(sessionId = 0L, running = false)
                    samples = emptyList()
                    status = "已清空"
                    showCurrentSummary = false
                },
                enabled = !configLocked,
                shape = RoundedCornerShape(15.dp),
                modifier = Modifier.weight(1f).height(42.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
            ) { Text("清空", fontSize = 11.6.sp, fontWeight = FontWeight.SemiBold) }
            OutlinedButton(
                onClick = { refreshRoamingHistory(); showHistorySheet = true },
                shape = RoundedCornerShape(15.dp),
                modifier = Modifier.weight(1f).height(42.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
            ) { Text("历史", fontSize = 11.6.sp, fontWeight = FontWeight.SemiBold) }
            Button(
                onClick = {
                    if (running) {
                        stopRoaming("已停止 · 已完成最终统计")
                    } else {
                        val hasPerm = runCatching { hasRequiredWifiRoamingPermissions(ctx) }.getOrDefault(false)
                        if (!hasPerm) {
                            val missing = safeMissingWifiRoamingPermissions(ctx)
                            val activity = ctx.findActivity()
                            if (missing.isNotEmpty() && activity != null) {
                                status = "缺少必要权限，已发起定位/附近设备授权"
                                runCatching { ActivityCompat.requestPermissions(activity, missing, 9902) }
                                    .onFailure { status = "权限请求启动失败，请到系统设置中授权" }
                            } else {
                                Toast.makeText(ctx, "请在系统设置中允许定位/附近设备权限", Toast.LENGTH_SHORT).show()
                                status = "无法自动请求权限，请到系统设置中授权"
                            }
                            return@Button
                        }
                        if (!isWifiConnected(ctx)) {
                            Toast.makeText(ctx, "请连接 Wi‑Fi 后再开始漫游测试", Toast.LENGTH_SHORT).show()
                            status = "未连接 Wi‑Fi，无法开始漫游测试"
                            return@Button
                        }
                        val startedAtNanos = SystemClock.elapsedRealtimeNanos()
                        val activeSession = RoamingSession(sessionId = startedAtNanos)
                        val activeMode = targetMode
                        val activeWanTarget = wanTarget.trim().ifBlank { "223.5.5.5" }
                        val activeCandidateEnabled = stickyEnabled
                        val activeCandidateIntervalMs = candidateScanIntervalMs
                        sessionTargetMode = activeMode
                        sessionSampleMode = buildString {
                            append("Ping ${interval}ms · 超时 ${timeout}ms")
                            if (activeMode != "仅路由器") append(" · WAN ${activeWanTarget}")
                        }
                        sessionStickyEnabled = stickyEnabled
                        samples = emptyList()
                        sessionSnapshot = RoamingSessionSnapshot(sessionId = startedAtNanos)
                        candidateObservation = RoamCandidateSnapshot()
                        candidateCacheText = if (activeCandidateEnabled) "候选 AP：等待系统扫描缓存" else "候选 AP：未启用"
                        session?.cancel()
                        session = activeSession
                        running = true
                        status = "Wi-Fi 固定目标50ms采集 · Ping独立运行"
                        job = scope.launch {
                            supervisorScope {
                                launch {
                                    while (currentCoroutineContext().isActive) {
                                        val tickAt = SystemClock.elapsedRealtime()
                                        val observation = try {
                                            wifiSampler.sample(activeSession.sessionId, startedAtNanos, candidateObservation)
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (error: Throwable) {
                                            val nowNanos = SystemClock.elapsedRealtimeNanos()
                                            RoamWifiObservation(
                                                sessionId = activeSession.sessionId,
                                                observedAtNanos = nowNanos,
                                                elapsedMs = (nowNanos - startedAtNanos) / 1_000_000L,
                                                wallTimeText = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date()),
                                                ssid = "unknown",
                                                bssid = null,
                                                rssi = null,
                                                frequencyMhz = null,
                                                channel = null,
                                                linkMbps = null,
                                                txMbps = null,
                                                rxMbps = null,
                                                unavailableReason = error.message ?: "Wi-Fi 信息读取失败"
                                            )
                                        }
                                        activeSession.trySend(RoamingSessionInput.Wifi(activeSession.sessionId, observation))
                                        val spent = SystemClock.elapsedRealtime() - tickAt
                                        delay((50L - spent).coerceAtLeast(1L))
                                    }
                                }
                                if (activeCandidateEnabled) launch {
                                    while (currentCoroutineContext().isActive) {
                                        candidateObservation = runCatching {
                                            wifiSampler.refreshCandidate(sessionSnapshot.latestWifi, requestScan = true)
                                        }.getOrElse { RoamCandidateSnapshot(status = "候选 AP：读取受限") }
                                        candidateCacheText = candidateDisplayText(sessionSnapshot.latestWifi, candidateObservation)
                                        delay(activeCandidateIntervalMs.coerceAtMost(5_000L))
                                    }
                                }
                                suspend fun runProbeLoop(target: RoamProbeTarget, fixedAddress: InetAddress? = null) {
                                    while (currentCoroutineContext().isActive) {
                                        val tickAtMs = SystemClock.elapsedRealtime()
                                        val startedNanos = SystemClock.elapsedRealtimeNanos()
                                        val address = if (target == RoamProbeTarget.WAN) fixedAddress else wifiSampler.gatewayAddress()?.let { raw ->
                                            withContext(Dispatchers.IO) { runCatching { InetAddress.getByName(raw) }.getOrNull() }
                                        }
                                        val attempted = address != null
                                        val latency = if (address != null) try {
                                            pingOnceAddress(address, timeout)
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (_: Throwable) {
                                            null
                                        } else null
                                        val completedNanos = SystemClock.elapsedRealtimeNanos()
                                        activeSession.trySend(RoamingSessionInput.Ping(
                                            activeSession.sessionId,
                                            RoamPingAttempt(
                                                sessionId = activeSession.sessionId,
                                                target = target,
                                                startedAtNanos = startedNanos,
                                                completedAtNanos = completedNanos,
                                                attempted = attempted,
                                                latencyMs = latency,
                                                failureReason = when {
                                                    !attempted -> if (target == RoamProbeTarget.GATEWAY) "网关地址不可用" else "目标解析失败"
                                                    latency == null -> "Ping 无响应"
                                                    else -> null
                                                }
                                            )
                                        ))
                                        val spent = SystemClock.elapsedRealtime() - tickAtMs
                                        delay((interval.toLong() - spent).coerceAtLeast(1L))
                                    }
                                }
                                if (activeMode != "仅外网") launch { runProbeLoop(RoamProbeTarget.GATEWAY) }
                                if (activeMode != "仅路由器") launch {
                                    val address = withContext(Dispatchers.IO) { runCatching { InetAddress.getByName(activeWanTarget) }.getOrNull() }
                                    runProbeLoop(RoamProbeTarget.WAN, address)
                                }
                            }
                        }
                    }
                },
                enabled = !stopping,
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (running) Color(0xFF64748B) else Color(0xFF0284C7)),
                modifier = Modifier.weight(1f).height(42.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
            ) {
                Text(if (stopping) "正在停止" else if (running) "停止测试" else "开始测试", fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }

    ExpressiveCard("实时结果", if (samples.isEmpty()) status else "$status · 测试 ${formatSecondsCompact(((latest?.elapsedMs ?: 0L) / 1000L).toInt())}", null, Color(0xFF16A34A)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatChip("RSSI", latest?.rssi?.takeIf { it > -120 }?.let { "$it" } ?: "—", Color(0xFF16A34A), Modifier.widthIn(min = 76.dp))
            StatChip("延迟", latest?.latency?.let { "${it}ms" } ?: "—", Color(0xFFF59E0B), Modifier.widthIn(min = 82.dp))
            if (resultTargetMode != "仅外网") StatChip("网关丢包", lossRateOf(sessionSnapshot.gatewayStats), Color(0xFF64748B), Modifier.widthIn(min = 92.dp))
            if (resultTargetMode != "仅路由器") StatChip("外网丢包", lossRateOf(sessionSnapshot.wanStats), Color(0xFF64748B), Modifier.widthIn(min = 92.dp))
            StatChip("漫游", "$roamCount", LabV2.Cyan, Modifier.widthIn(min = 76.dp))
        }
        if (resultStickyEnabled) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatChip("候选AP", latest?.sameSsidApCount?.takeIf { it > 0 }?.let { "${it}个" } ?: "缓存", Color(0xFF0EA5E9), Modifier.widthIn(min = 74.dp))
                StatChip("差值", latest?.rssiGapDb?.takeIf { it > 0 }?.let { "${it}dB" } ?: "—", Color(0xFFF97316), Modifier.widthIn(min = 66.dp))
            }
        }
        RoamPlainInfo("SSID", latest?.ssid?.takeIf { it.isNotBlank() && it != "unknown" } ?: "—")
        RoamPlainInfo("BSSID", latest?.bssid?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" } ?: "—")
        if (resultStickyEnabled) {
            RoamPlainInfo("候选", candidateCacheText)
        } else {
            RoamPlainInfo("候选", "候选 AP 扫描关闭")
        }
        RoamPlainInfo("速率", buildRoamRateText(latest))
        if (samples.isEmpty()) {
            Text("点击开始测试后生成 RSSI、延迟、丢包和 AP 切换记录。", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f), lineHeight = 18.sp)
        } else {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .08f))) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("漫游图表", fontSize = 15.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.weight(1f))
                        Text("Wi-Fi目标50ms · UI 250ms/最近约5分钟", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .52f), maxLines = 1)
                    }
                    LabRoamCharts(samples, running = running, events = events, modifier = Modifier.fillMaxWidth())
                }
            }
            RoamQualityCard(quality)
            currentReport?.let { report ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = .96f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .10f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("当前测试总结", fontSize = 13.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                                Text("不进入三级页面；仅在当前页折叠展示", fontSize = 10.2.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .52f))
                            }
                            TextButton(onClick = {
                                copyRoamingReportToClipboard(ctx, report)
                                status = "测试报告已复制"
                            }) {
                                Text("复制", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(enabled = !configLocked, onClick = {
                                prefs.addRoamingReport(report)
                                refreshRoamingHistory()
                                status = "测试总结已保存 · ${reportHistory.size}/20 · ${reportHistoryKb}KB"
                            }) {
                                Text("保存", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(onClick = { showCurrentSummary = !showCurrentSummary }) {
                                Text(if (showCurrentSummary) "收起" else "展开", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        AnimatedVisibility(showCurrentSummary) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                RoamingReportLine("网关延迟", "最小${report.gatewayMinMs?.let { "${it}ms" } ?: "--"} / 最大${report.gatewayMaxMs?.let { "${it}ms" } ?: "--"} / 平均${report.gatewayAvgMs?.let { "${it}ms" } ?: "--"}")
                                RoamingReportLine("外网延迟", "最小${report.wanMinMs?.let { "${it}ms" } ?: "--"} / 最大${report.wanMaxMs?.let { "${it}ms" } ?: "--"} / 平均${report.wanAvgMs?.let { "${it}ms" } ?: "--"}")
                                RoamingReportLine("信号RSSI", "最强${report.rssiBestDbm?.let { "${it}dBm" } ?: "--"} / 最弱${report.rssiWorstDbm?.let { "${it}dBm" } ?: "--"} / 平均${report.rssiAvgDbm?.let { "${it}dBm" } ?: "--"}")
                                RoamingReportLine("协商速率", "最高${report.speedMaxMbps?.let { "${it}Mbps" } ?: "--"} / 最低${report.speedMinMbps?.let { "${it}Mbps" } ?: "--"} / 平均${report.speedAvgMbps?.let { "${it}Mbps" } ?: "--"}")
                                RoamingReportLine("BSSID切换观察", "${report.roamCount}次 · 最长窗口${report.longestObservationMs?.let { "${it}ms" } ?: "—"} · 非精确802.11握手耗时")
                                RoamingReportLine("Ping业务恢复", "网关${roamingRecoverySummary(report, RoamProbeTarget.GATEWAY)} · 外网${roamingRecoverySummary(report, RoamProbeTarget.WAN)}")
                                RoamingReportLine("全程/漫游窗口丢包", "网关${report.gatewayLossCount}/${report.gatewayRoamLossCount} · 外网${report.wanLossCount}/${report.wanRoamLossCount} · Network断开${report.networkDisconnectCount}")
                                if (report.impactWindowTruncated) RoamingReportLine("窗口证据", "BSSID 长时间不可用，部分逐包归属已截断")
                                Text(report.conclusion, fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.70f), lineHeight = 16.sp)
                                Text(if (resultStickyEnabled) "候选 AP：${candidateCacheText.removePrefix("候选 AP：")}" else "候选 AP：未启用；粘 AP 判断未启用", fontSize = 10.8.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.55f), lineHeight = 15.sp)
                            }
                        }
                    }
                }
            }
            Text("漫游事件", fontSize = 12.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.72f))
            RoamEventTimeline(events.takeLast(8))
        }
    }
}
@Composable
fun MtuScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("MTU 检测", "路径 MTU · 分片探测", onBack) { MtuTool(prefs) }
@Composable
fun DnsQualityScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("DNS 质量", "多 DNS 延迟与 A/AAAA 对比", onBack) { DnsQualityTool(prefs) }
@Composable
fun ServiceMonitorScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("服务监控", "TCP / UDP 服务可达性", onBack) { ServiceMonitorTool(prefs) }


data class DownloadTemplate(val name: String, val url: String, val note: String)
data class SpeedTestResult(val avgMbps: Double, val peakMbps: Double, val totalBytes: Long, val seconds: Int, val note: String)
data class SpeedSample(val second: Int, val mbps: Double, val avgMbps: Double)
data class LoadLatencyResult(val baselineAvg: Double, val loadedAvg: Double, val loadedMax: Int?, val lossRate: Double, val note: String)
data class Ipv6TestRow(val name: String, val status: String, val detail: String, val ok: Boolean?, val route: String = "")
data class MtuProbeResult(val summary: String, val rows: List<Pair<Int, Boolean>>)
data class WifiSample(
    val time: String,
    val ssid: String,
    val bssid: String,
    val rssi: Int,
    val latency: Int?,
    val lost: Boolean,
    val elapsedMs: Long = 0L,
    val observedAtNanos: Long = 0L,
    val gatewayLatency: Int? = null,
    val wanLatency: Int? = null,
    val gatewayLost: Boolean = false,
    val wanLost: Boolean = false,
    val linkMbps: Int = 0,
    val frequencyMHz: Int = 0,
    val txMbps: Int = 0,
    val rxMbps: Int = 0,
    val candidateBssid: String = "",
    val candidateRssi: Int = -127,
    val sameSsidApCount: Int = 0,
    val rssiGapDb: Int = 0,
    val stickyCandidate: Boolean = false
)
data class RoamEvent(
    val index: Int,
    val time: String,
    val title: String,
    val detail: String,
    val level: String = "info"
)

data class RoamQualitySummary(
    val score: Int,
    val label: String,
    val detail: String,
    val avgLatencyMs: Int?,
    val worstLatencyMs: Int?,
    val lossCount: Int,
    val roamCount: Int,
    val stickyScore: Int
)

data class RoamingReport(
    val id: Long,
    val time: String,
    val ssid: String,
    val targetMode: String,
    val sampleMode: String,
    val durationSec: Int,
    val sampleCount: Int,
    val gatewayMinMs: Int?,
    val gatewayMaxMs: Int?,
    val gatewayAvgMs: Int?,
    val rssiBestDbm: Int?,
    val rssiWorstDbm: Int?,
    val rssiAvgDbm: Int?,
    val speedMaxMbps: Int?,
    val speedMinMbps: Int?,
    val speedAvgMbps: Int?,
    val roamCount: Int,
    val longestBreakMs: Int?,
    val lossNearRoam: Int,
    val stickyScore: Int,
    val bestCandidateGap: Int?,
    val qualityScore: Int,
    val qualityLabel: String,
    val conclusion: String,
    val events: List<String>,
    val schemaVersion: Int = 1,
    val durationMs: Long = 0L,
    val longestObservationMs: Long? = null,
    val gatewayAttemptCount: Int = 0,
    val gatewayLossCount: Int = 0,
    val wanAttemptCount: Int = 0,
    val wanLossCount: Int = 0,
    val gatewayRoamLossCount: Int = 0,
    val wanRoamLossCount: Int = 0,
    val wanMinMs: Int? = null,
    val wanMaxMs: Int? = null,
    val wanAvgMs: Int? = null,
    val gatewayRecoveryMaxMs: Long? = null,
    val wanRecoveryMaxMs: Long? = null,
    val networkDisconnectCount: Int = 0,
    val wifiGapP95Ms: Long? = null,
    val wifiGapMaxMs: Long? = null,
    val impactWindowTruncated: Boolean = false,
    val switches: List<RoamingSwitchReport> = emptyList(),
    val networkEvents: List<String> = emptyList()
)

data class RoamingSwitchReport(
    val oldBssid: String,
    val newBssid: String,
    val observationMs: Long,
    val gatewayRecoveryMs: Long?,
    val wanRecoveryMs: Long?,
    val gatewayLossCount: Int,
    val wanLossCount: Int,
    val gatewayImpactState: String = RoamImpactState.NOT_MONITORED.name,
    val wanImpactState: String = RoamImpactState.NOT_MONITORED.name
) {
    fun toJson(): JSONObject = JSONObject()
        .put("oldBssid", oldBssid)
        .put("newBssid", newBssid)
        .put("observationMs", observationMs)
        .put("gatewayRecoveryMs", gatewayRecoveryMs ?: JSONObject.NULL)
        .put("wanRecoveryMs", wanRecoveryMs ?: JSONObject.NULL)
        .put("gatewayLossCount", gatewayLossCount)
        .put("wanLossCount", wanLossCount)
        .put("gatewayImpactState", gatewayImpactState)
        .put("wanImpactState", wanImpactState)

    companion object {
        fun fromJson(value: JSONObject): RoamingSwitchReport = RoamingSwitchReport(
            oldBssid = value.optString("oldBssid"),
            newBssid = value.optString("newBssid"),
            observationMs = value.optLong("observationMs"),
            gatewayRecoveryMs = value.optNullableLong("gatewayRecoveryMs"),
            wanRecoveryMs = value.optNullableLong("wanRecoveryMs"),
            gatewayLossCount = value.optInt("gatewayLossCount"),
            wanLossCount = value.optInt("wanLossCount"),
            gatewayImpactState = value.optString("gatewayImpactState").takeIf { it.isNotBlank() }
                ?: when {
                    value.optNullableLong("gatewayRecoveryMs") != null -> RoamImpactState.RECOVERED.name
                    value.optInt("gatewayLossCount") > 0 -> RoamImpactState.UNRECOVERED.name
                    else -> RoamImpactState.NOT_MONITORED.name
                },
            wanImpactState = value.optString("wanImpactState").takeIf { it.isNotBlank() }
                ?: when {
                    value.optNullableLong("wanRecoveryMs") != null -> RoamImpactState.RECOVERED.name
                    value.optInt("wanLossCount") > 0 -> RoamImpactState.UNRECOVERED.name
                    else -> RoamImpactState.NOT_MONITORED.name
                }
        )
    }
}

data class DnsQualityRow(val server: String, val ms: Long?, val a: String, val aaaa: String, val note: String)
data class ServiceTarget(val name: String, val host: String, val port: Int, val protocol: String)

fun downloadTemplates(): List<DownloadTemplate> = listOf(
    DownloadTemplate("Cloudflare 25MB", "https://speed.cloudflare.com/__down?bytes=25000000", "国际 CDN；适合粗测公网下载吞吐"),
    DownloadTemplate("Cloudflare 10MB", "https://speed.cloudflare.com/__down?bytes=10000000", "流量较小，适合移动网络快速自测"),
    DownloadTemplate("Hetzner 10MB", "https://speed.hetzner.de/10MB.bin", "海外下载源；结果受国际链路影响"),
    DownloadTemplate("GitHub 仓库包", "https://github.com/OnlyChallgener/LabProbeApp/archive/refs/heads/main.zip", "测试 GitHub 下载体验，不代表宽带上限"),
    DownloadTemplate("自定义URL", "", "手动输入下载地址")
)


@Composable
fun Ipv6TestTool(prefs: AppPrefs) {
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<Ipv6TestRow>>(emptyList()) }
    var summary by remember { mutableStateOf("等待检测") }
    val blue = Color(0xFF0284C7)
    ExpressiveCard("IPv6 配置", "对标 test-ipv6：IPv4/IPv6公网出口、双栈、大包、AAAA 与 ASN 分项检测。", Icons.Rounded.SettingsEthernet, Color(0xFF06B6D4)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TinyInfoParam("目标", "test-ipv6", Icons.Rounded.Dns, blue, Modifier.weight(1f))
            TinyInfoParam("模式", "自动检测", Icons.Rounded.Timeline, Color(0xFF06B6D4), Modifier.weight(1f))
        }
        PillButton(if (running) "检测中..." else "开始 IPv6 检测", Icons.Rounded.PlayArrow, enabled = !running, accent = Color(0xFF06B6D4)) {
            scope.launch {
                running = true
                summary = "检测中..."
                rows = emptyList()
                rows = runIpv6AvailabilityTest { partial -> rows = partial }
                val okCount = rows.count { it.ok == true }
                val total = rows.count { it.ok != null }.coerceAtLeast(1)
                val hasV6 = rows.any { it.name.contains("IPv6 公网出口") && it.ok == true }
                summary = "IPv6 可用性 ${okCount}/${total} · ${if (hasV6) "IPv6 可用" else "IPv6 不可用或受限"}"
                running = false
            }
        }
    }
    ExpressiveCard("IPv6 结果", summary, Icons.Rounded.FactCheck, blue) {
        if (rows.isEmpty()) Text("点击开始后检测 IPv4/IPv6 公网出口、双栈优先级、大数据包、AAAA 解析和 ASN 运营商。", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.62f), lineHeight = 17.sp)
        rows.forEach { row ->
            val c = when (row.ok) { true -> Color(0xFF16A34A); false -> Color(0xFFEF4444); null -> Color(0xFFF59E0B) }
            Surface(
                modifier = Modifier.fillMaxWidth().then(if (row.route.isNotBlank()) Modifier.clip(RoundedCornerShape(18.dp)).clickable { } else Modifier),
                shape = RoundedCornerShape(18.dp),
                color = c.copy(alpha = .07f),
                border = androidx.compose.foundation.BorderStroke(1.dp, c.copy(alpha = .10f))
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(13.dp)).background(c.copy(alpha=.12f)), contentAlignment = Alignment.Center) {
                        Icon(if (row.ok == true) Icons.Rounded.CheckCircle else if (row.ok == false) Icons.Rounded.Error else Icons.Rounded.Info, null, tint = c, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(row.name, fontSize = 13.4.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        Text(row.detail.ifBlank { row.status }, fontSize = 11.4.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.62f), maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                    }
                    Text(row.status, fontSize = 12.sp, fontWeight = FontWeight.Black, color = c, maxLines = 1)
                }
            }
        }
        Text("说明：对标 test-ipv6 的分项结果；Android 客户端无法完全等同浏览器站点，但会分别标注使用 IPv4/IPv6 的链路。", fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.56f), lineHeight = 15.sp)
    }
}

@Composable
fun SpeedTemplateTool(prefs: AppPrefs) {
    val templates = remember { downloadTemplates() }
    var template by remember { mutableStateOf(templates.first().name) }
    var url by remember { mutableStateOf(templates.first().url) }
    var duration by remember { mutableStateOf("8") }
    var mode by remember { mutableStateOf("下载") }
    var running by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready") }
    var current by remember { mutableStateOf("--") }
    var avg by remember { mutableStateOf("--") }
    var peak by remember { mutableStateOf("--") }
    var total by remember { mutableStateOf("0.0 MB") }
    var samples by remember { mutableStateOf<List<SpeedSample>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val blue = Color(0xFF0284C7)
    fun applyTemplate(name: String) {
        template = name
        templates.firstOrNull { it.name == name }?.let { if (it.url.isNotBlank()) url = it.url }
    }
    ExpressiveCard("测速配置", "峰值测速：预热后多次采样，速度稳定即自动停止。", Icons.Rounded.Speed, blue) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            TinyParamSelectIcon("模板", template, templates.map { it.name }, { applyTemplate(it) }, Icons.Rounded.Speed, Modifier.weight(1f))
            TinyParamSelectIcon("模式", mode, listOf("下载", "上传预留", "双向预留"), { mode = it }, Icons.Rounded.SyncAlt, Modifier.weight(1f))
        }
        CompactIconHistoryInput("URL", "https://...", url, { url = it }, "speed_url", prefs, Icons.Rounded.Public, KeyboardType.Text)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            TinyParamInputIcon("时长", duration, { duration = it.filter { c -> c.isDigit() }.take(3) }, Icons.Rounded.HourglassEmpty, KeyboardType.Number, Modifier.weight(1f))
            TinyInfoParam("停止", "峰值稳定", Icons.Rounded.Info, blue, Modifier.weight(1f))
        }
        PillButton(if (running) "峰值测速中..." else "开始峰值测速", Icons.Rounded.PlayArrow, enabled = !running, accent = blue) {
            scope.launch {
                if (mode != "下载") { status = "上传/双向需要自建测速服务端，个人测试版先保留入口。"; return@launch }
                val safeUrl = url.trim()
                if (!safeUrl.startsWith("http")) { status = "请输入有效 HTTP/HTTPS 下载 URL"; return@launch }
                prefs.addHistory("speed_url", safeUrl)
                running = true; status = "预热并寻找峰值..."; current = "--"; avg = "--"; peak = "--"; total = "0.0 MB"; samples = emptyList()
                val result = runDownloadTemplateTest(safeUrl, duration.toIntOrNull()?.coerceIn(3, 60) ?: 8) { cur, av, pk, bytes ->
                    current = String.format(Locale.US, "%.1f Mbps", cur)
                    avg = String.format(Locale.US, "%.1f Mbps", av)
                    peak = String.format(Locale.US, "%.1f Mbps", pk)
                    total = formatTraffic(bytes)
                    val next = (samples.lastOrNull()?.second ?: 0) + 1
                    samples = (samples + SpeedSample(next, cur.coerceAtLeast(0.0), av.coerceAtLeast(0.0))).takeLast(120)
                }
                status = result.note
                avg = String.format(Locale.US, "%.1f Mbps", result.avgMbps)
                peak = String.format(Locale.US, "%.1f Mbps", result.peakMbps)
                total = formatTraffic(result.totalBytes)
                running = false
            }
        }
    }
    ExpressiveCard("测速结果", status, Icons.Rounded.Timeline, Color(0xFF0EA5E9)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip("当前", current, blue, Modifier.weight(1f))
            StatChip("平均", avg, Color(0xFF0EA5E9), Modifier.weight(1f))
            StatChip("峰值", peak, LabV2.Cyan, Modifier.weight(1f))
        }
        LabSpeedChart(samples, modifier = Modifier.fillMaxWidth().height(260.dp))
        Text("总流量 $total · 峰值稳定后自动停止；测速源/CDN/运营商会影响结果，不等于宽带物理上限。", fontSize = 11.4.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.62f), lineHeight = 16.sp)
    }
}


@Composable
fun LanSpeedTool(prefs: AppPrefs) {
    var url by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("8") }
    var running by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("等待测速") }
    var current by remember { mutableStateOf("--") }
    var avg by remember { mutableStateOf("--") }
    var peak by remember { mutableStateOf("--") }
    var total by remember { mutableStateOf("0.0 MB") }
    var samples by remember { mutableStateOf<List<SpeedSample>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val blue = Color(0xFF0EA5E9)
    ExpressiveCard("局域网配置", "需要路由器 / NAS 提供 HTTP 大文件或 Homebox 下载地址。", Icons.Rounded.SettingsEthernet, blue) {
        CompactIconHistoryInput("服务地址", "填写 HTTP 下载地址", url, { url = it }, "lan_speed_url", prefs, Icons.Rounded.Public, KeyboardType.Text)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            TinyParamInputIcon("时长", duration, { duration = it.filter { c -> c.isDigit() }.take(3) }, Icons.Rounded.HourglassEmpty, KeyboardType.Number, Modifier.weight(1f))
            TinyInfoParam("模式", "下载峰值", Icons.Rounded.Speed, blue, Modifier.weight(1f))
        }
        PillButton(if (running) "局域网测速中..." else "开始局域网测速", Icons.Rounded.PlayArrow, enabled = !running, accent = blue) {
            scope.launch {
                val safeUrl = url.trim()
                if (!safeUrl.startsWith("http")) { status = "请输入局域网 HTTP 下载地址"; return@launch }
                prefs.addHistory("lan_speed_url", safeUrl)
                running = true; status = "连接局域网测速服务..."; current="--"; avg="--"; peak="--"; total="0.0 MB"; samples=emptyList()
                val result = runDownloadTemplateTest(safeUrl, duration.toIntOrNull()?.coerceIn(3, 60) ?: 8) { cur, av, pk, bytes ->
                    current = String.format(Locale.US, "%.1f Mbps", cur)
                    avg = String.format(Locale.US, "%.1f Mbps", av)
                    peak = String.format(Locale.US, "%.1f Mbps", pk)
                    total = formatTraffic(bytes)
                    val next = (samples.lastOrNull()?.second ?: 0) + 1
                    samples = (samples + SpeedSample(next, cur.coerceAtLeast(0.0), av.coerceAtLeast(0.0))).takeLast(120)
                }
                status = result.note
                avg = String.format(Locale.US, "%.1f Mbps", result.avgMbps)
                peak = String.format(Locale.US, "%.1f Mbps", result.peakMbps)
                total = formatTraffic(result.totalBytes)
                running = false
            }
        }
    }
    ExpressiveCard("局域网结果", status, Icons.Rounded.Timeline, blue) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatChip("当前", current, blue, Modifier.weight(1f))
            StatChip("平均", avg, Color(0xFF2563EB), Modifier.weight(1f))
            StatChip("峰值", peak, LabV2.Cyan, Modifier.weight(1f))
        }
        LabSpeedChart(samples, modifier = Modifier.fillMaxWidth().height(260.dp))
        Text("总流量 $total · 局域网测速取决于服务端、Wi‑Fi 协商速率、手机性能和路由器 CPU。", fontSize = 11.4.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.62f), lineHeight = 16.sp)
    }
}

@Composable
fun LoadLatencyTool(prefs: AppPrefs) {
    var url by remember { mutableStateOf("https://speed.cloudflare.com/__down?bytes=25000000") }
    var pingTarget by remember { mutableStateOf("223.5.5.5") }
    var duration by remember { mutableStateOf("8") }
    var running by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("等待测试") }
    var samples by remember { mutableStateOf<List<WifiSample>>(emptyList()) }
    var summary by remember { mutableStateOf<LoadLatencyResult?>(null) }
    val scope = rememberCoroutineScope()
    val accent = LabV2.Cyan
    ExpressiveCard("负载配置", "先测空闲 Ping，再下载满载并同步采样延迟。", Icons.Rounded.Timeline, accent) {
        CompactIconHistoryInput("下载URL", "https://...", url, { url = it }, "load_speed_url", prefs, Icons.Rounded.Public, KeyboardType.Text)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            TinyHistoryParamInputIcon("Ping目标", "223.5.5.5", pingTarget, { pingTarget = it }, "load_ping_target", prefs, Icons.Rounded.Router, KeyboardType.Text, Modifier.weight(1f))
            TinyParamInputIcon("时长", duration, { duration = it.filter { c -> c.isDigit() }.take(3) }, Icons.Rounded.HourglassEmpty, KeyboardType.Number, Modifier.weight(1f))
        }
        PillButton(if (running) "负载测试中..." else "开始负载延迟", Icons.Rounded.PlayArrow, enabled = !running, accent = accent) {
            scope.launch {
                val safeUrl = url.trim()
                if (!safeUrl.startsWith("http")) { status = "请输入有效下载 URL"; return@launch }
                prefs.addHistory("load_speed_url", safeUrl); prefs.addHistory("load_ping_target", pingTarget)
                running = true; status = "测空闲延迟..."; samples = emptyList(); summary = null
                val result = runLoadLatencyTest(safeUrl, pingTarget, duration.toIntOrNull()?.coerceIn(3, 60) ?: 8) { idx, ms, lost ->
                    samples = (samples + WifiSample(nowClock(), "load", "", 0, ms, lost, 0)).takeLast(120)
                    status = "负载采样 ${idx} 次"
                }
                summary = result; status = result.note; running = false
            }
        }
    }
    ExpressiveCard("负载结果", status, Icons.Rounded.ShowChart, accent) {
        summary?.let { r ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatChip("空闲", String.format(Locale.US, "%.0fms", r.baselineAvg), Color(0xFF2563EB), Modifier.weight(1f))
                StatChip("满载", String.format(Locale.US, "%.0fms", r.loadedAvg), accent, Modifier.weight(1f))
                StatChip("丢包", String.format(Locale.US, "%.1f%%", r.lossRate), Color(0xFFEF4444), Modifier.weight(1f))
            }
        }
        LabLatencyOnlyChart(samples, modifier = Modifier.fillMaxWidth().height(260.dp))
        Text("用于判断下载满载时是否出现 bufferbloat / 负载延迟升高。", fontSize = 11.4.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.62f), lineHeight = 16.sp)
    }
}

@Composable
fun WifiRoamingTool(prefs: AppPrefs) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var samples by remember { mutableStateOf<List<WifiSample>>(emptyList()) }
    var status by remember { mutableStateOf("等待测试") }
    var targetMode by remember { mutableStateOf("路由器+外网") }
    var wanTarget by remember { mutableStateOf("223.5.5.5") }
    var sampleMode by remember { mutableStateOf("标准250ms") }
    var sampleMs by remember { mutableStateOf("250") }
    var timeoutMs by remember { mutableStateOf("1000") }
    var scanMs by remember { mutableStateOf("1500") }
    var weakRssiThreshold by remember { mutableStateOf("-70") }
    var candidateGapDb by remember { mutableStateOf("10") }
    var triggerSeconds by remember { mutableStateOf("3") }
    var highLatencyMs by remember { mutableStateOf("150") }
    var lossTriggerCount by remember { mutableStateOf("2") }
    var advancedOpen by remember { mutableStateOf(false) }
    var roamView by remember { mutableStateOf("main") }
    var selectedReport by remember { mutableStateOf<RoamingReport?>(null) }
    var reportHistory by remember { mutableStateOf(prefs.roamingReports()) }
    var job by remember { mutableStateOf<Job?>(null) }
    var hasRoamPermissions by remember { mutableStateOf(true) }

    // build99：进入页面只渲染静态 UI，不注册 ActivityResultLauncher，
    // 不检查权限、不访问 Wi‑Fi 系统服务，避免部分国产 ROM 在页面首帧把 APP 切到后台。
    // 点击“开始测试”时再检查权限和 Wi‑Fi 状态。

    val interval = sampleMs.toIntOrNull()?.coerceIn(80, 5000) ?: when (sampleMode) {
        "高频100ms" -> 100
        "低频500ms" -> 500
        else -> 250
    }
    val timeout = timeoutMs.toIntOrNull()?.coerceIn(150, 5000) ?: 1000
    val scanInterval = scanMs.toIntOrNull()?.coerceIn(500, 10000) ?: 1500
    val weakThreshold = weakRssiThreshold.toIntOrNull()?.coerceIn(-90, -45) ?: -70
    val candidateGap = candidateGapDb.toIntOrNull()?.coerceIn(3, 35) ?: 10
    val triggerSec = triggerSeconds.toIntOrNull()?.coerceIn(1, 15) ?: 3
    val highLatency = highLatencyMs.toIntOrNull()?.coerceIn(50, 3000) ?: 150
    val lossTrigger = lossTriggerCount.toIntOrNull()?.coerceIn(1, 10) ?: 2
    val effectiveTarget = remember(targetMode, wanTarget) {
        when (targetMode) {
            "仅外网" -> wanTarget.trim().ifBlank { "223.5.5.5" }
            "仅路由器" -> "网关"
            else -> "网关+外网|${wanTarget.trim().ifBlank { "223.5.5.5" }}"
        }
    }

    val latest = samples.lastOrNull()
    val validSamples = remember(samples) { samples.filter { it.rssi > -120 && it.bssid.isNotBlank() && it.bssid != "02:00:00:00:00:00" } }
    val roamCount = remember(validSamples) { validSamples.zipWithNext().count { it.first.ssid == it.second.ssid && it.first.bssid != it.second.bssid } }
    val wifiSwitchCount = remember(validSamples) { validSamples.zipWithNext().count { it.first.ssid.isNotBlank() && it.second.ssid.isNotBlank() && it.first.ssid != it.second.ssid } }
    val lostCount = remember(samples) { samples.count { it.lost } }
    val lossRate = if (samples.isEmpty()) "--" else String.format(Locale.US, "%.1f%%", lostCount * 100.0 / samples.size.coerceAtLeast(1))
    val stickyScore = remember(samples, weakThreshold, candidateGap) { calculateStickyScore(samples, weakThreshold, candidateGap) }
    val events = remember(samples, weakThreshold, candidateGap, triggerSec, highLatency, lossTrigger) {
        buildRoamingEventChain(samples, weakThreshold, candidateGap, triggerSec * 1_000L, highLatency, lossTrigger)
    }
    val quality = remember(samples, events, stickyScore) { buildRoamingQuality(samples, events, stickyScore) }
    val currentReport = remember(samples, events, quality, targetMode, sampleMode, stickyScore) {
        buildRoamingReport(samples, events, quality, targetMode, sampleMode, stickyScore)
    }

    BackHandler(enabled = roamView != "main") {
        roamView = "main"
        selectedReport = null
    }
    if (roamView == "history") {
        RoamingReportHistoryScreen(
            reports = reportHistory,
            storageKb = prefs.roamingReportsKb(),
            onBack = { roamView = "main" },
            onOpen = { selectedReport = it; roamView = "report" },
            onDelete = { id -> prefs.deleteRoamingReport(id); reportHistory = prefs.roamingReports() },
            onClear = { prefs.clearRoamingReports(); reportHistory = emptyList() }
        )
        return
    }
    selectedReport?.takeIf { roamView == "report" }?.let { report ->
        RoamingReportDetailScreen(report = report, onBack = { roamView = "history" })
        return
    }

    ExpressiveCard("漫游配置", null, null, Color(0xFF2563EB)) {
        Text("目标", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            RoamSegmentButton("路由器+外网", targetMode == "路由器+外网", Modifier.weight(1f)) { targetMode = "路由器+外网" }
            RoamSegmentButton("仅路由器", targetMode == "仅路由器", Modifier.weight(1f)) { targetMode = "仅路由器" }
            RoamSegmentButton("仅外网", targetMode == "仅外网", Modifier.weight(1f)) { targetMode = "仅外网" }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("外网", Modifier.width(45.dp), fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f))
            CompactTextField(
                value = wanTarget,
                onValueChange = { wanTarget = it.trim().take(64) },
                enabled = targetMode != "仅路由器",
                leadingIcon = { FieldIconBox(Icons.Rounded.Public, Color(0xFF2563EB)) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactRoamInput("采样", sampleMs, { sampleMs = it.filter { c -> c.isDigit() }.take(4) }, Icons.Rounded.Schedule, Modifier.weight(1f), "ms")
            CompactRoamInput("超时", timeoutMs, { timeoutMs = it.filter { c -> c.isDigit() }.take(4) }, Icons.Rounded.Timer, Modifier.weight(1f), "ms")
        }
        Text("采样模式", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("标准250ms", "高频100ms", "低频500ms").forEach { mode ->
                RoamSegmentButton(mode, sampleMode == mode, Modifier.weight(1f)) {
                    sampleMode = mode
                    sampleMs = when (mode) { "高频100ms" -> "100"; "低频500ms" -> "500"; else -> "250" }
                    scanMs = when (mode) { "高频100ms" -> "1000"; "低频500ms" -> "3000"; else -> "1500" }
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).clickable { advancedOpen = !advancedOpen },
            shape = RoundedCornerShape(17.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = .90f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .10f))
        ) {
            Row(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, null, Modifier.size(16.dp), tint = Color(0xFF2563EB))
                Spacer(Modifier.width(7.dp))
                Text("高级参数", Modifier.weight(1f), fontSize = 12.2.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                Text("弱信号 $weakThreshold · 候选差 $candidateGap dB", fontSize = 10.4.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .52f), maxLines = 1)
                Spacer(Modifier.width(4.dp))
                Icon(if (advancedOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = .48f))
            }
        }
        AnimatedVisibility(advancedOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactRoamInput("弱信号", weakRssiThreshold, { weakRssiThreshold = sanitizeSignedNumber(it).take(4) }, Icons.Rounded.Wifi, Modifier.weight(1f), "dBm")
                    CompactRoamInput("候选差", candidateGapDb, { candidateGapDb = it.filter { c -> c.isDigit() }.take(2) }, Icons.Rounded.CompareArrows, Modifier.weight(1f), "dB")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactRoamInput("触发", triggerSeconds, { triggerSeconds = it.filter { c -> c.isDigit() }.take(2) }, Icons.Rounded.HourglassEmpty, Modifier.weight(1f), "s")
                    CompactRoamInput("高延迟", highLatencyMs, { highLatencyMs = it.filter { c -> c.isDigit() }.take(4) }, Icons.Rounded.Speed, Modifier.weight(1f), "ms")
                    CompactRoamInput("丢包", lossTriggerCount, { lossTriggerCount = it.filter { c -> c.isDigit() }.take(2) }, Icons.Rounded.Warning, Modifier.weight(1f), "个")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactRoamInput("Ping间隔", sampleMs, { sampleMs = it.filter { c -> c.isDigit() }.take(4) }, Icons.Rounded.Schedule, Modifier.weight(1f), "ms")
                    CompactRoamInput("AP扫描", scanMs, { scanMs = it.filter { c -> c.isDigit() }.take(5) }, Icons.Rounded.Radar, Modifier.weight(1f), "ms")
                }
            }
        }
        if (!hasRoamPermissions) RoamPermissionHint(false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            OutlinedButton(
                onClick = { reportHistory = prefs.roamingReports(); roamView = "history" },
                shape = RoundedCornerShape(17.dp),
                modifier = Modifier.weight(.78f).heightIn(min = 40.dp)
            ) { Text("历史", fontSize = 12.2.sp, fontWeight = FontWeight.SemiBold) }
            Button(
                onClick = {
                    if (running) {
                        job?.cancel(); running = false; status = "已停止"
                    } else {
                        hasRoamPermissions = safeHasWifiRoamingPermissions(ctx)
                        if (!hasRoamPermissions) {
                            status = "缺少必要权限，已请求授权"
                            val missing = safeMissingWifiRoamingPermissions(ctx)
                            val activity = ctx.findActivity()
                            if (missing.isNotEmpty() && activity != null) {
                                runCatching { ActivityCompat.requestPermissions(activity, missing, 9901) }
                                    .onFailure { status = "权限请求启动失败：${it.javaClass.simpleName}" }
                            } else {
                                Toast.makeText(ctx, "请在系统设置中允许定位/Wi‑Fi权限", Toast.LENGTH_SHORT).show()
                                status = "无法自动请求权限，请到系统设置中开启定位/Wi‑Fi权限"
                            }
                            return@Button
                        }
                        if (!isWifiConnected(ctx)) {
                            Toast.makeText(ctx, "请连接 Wi‑Fi 后再开始漫游测试", Toast.LENGTH_SHORT).show()
                            status = "未连接 Wi‑Fi，无法开始漫游测试"
                            return@Button
                        }
                        samples = emptyList(); running = true; status = "采集中..."
                        job = scope.launch {
                            var lastScanAt = 0L
                            while (currentCoroutineContext().isActive) {
                                val nowMs = SystemClock.elapsedRealtime()
                                val requestScan = nowMs - lastScanAt >= scanInterval
                                if (requestScan) lastScanAt = nowMs
                                val info = readWifiSample(ctx, effectiveTarget, timeout, requestScan)
                                samples = (samples + info).takeLast(3600)
                                val latestLoss = samples.count { it.lost }
                                val latestValid = samples.filter { it.bssid.isNotBlank() && it.bssid != "02:00:00:00:00:00" }
                                val latestRoam = latestValid.zipWithNext().count { it.first.ssid == it.second.ssid && it.first.bssid != it.second.bssid }
                                val latestWifiSwitch = latestValid.zipWithNext().count { it.first.ssid.isNotBlank() && it.second.ssid.isNotBlank() && it.first.ssid != it.second.ssid }
                                status = "采样 ${samples.size} · AP漫游 $latestRoam · Wi‑Fi切换 $latestWifiSwitch · 丢包 $latestLoss · 粘AP ${calculateStickyScore(samples, weakThreshold, candidateGap)}"
                                delay(interval.toLong())
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(17.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (running) Color(0xFF64748B) else Color(0xFF0284C7)),
                modifier = Modifier.weight(1.22f).heightIn(min = 40.dp)
            ) {
                Icon(if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text(if (running) "停止测试" else "开始测试", fontSize = 12.8.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    ExpressiveCard("实时结果", status, null, Color(0xFF16A34A), headerAction = {
        TextButton(onClick = { reportHistory = prefs.roamingReports(); roamView = "history" }) { Text("历史", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
        if (running) TextButton(onClick = { job?.cancel(); running = false; status = "已停止" }) { Text("停止", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted) }
    }) {
        RoamMetricStrip(
            listOf(
                RoamMetric("SSID", latest?.ssid?.takeIf { it.isNotBlank() && it != "unknown" } ?: "—", Color(0xFF2563EB), 110.dp),
                RoamMetric("RSSI", latest?.rssi?.takeIf { it > -120 }?.let { "$it dBm" } ?: "—", Color(0xFF16A34A), 92.dp),
                RoamMetric("延迟", latest?.latency?.let { if (it >= 1000) String.format(Locale.US, "%.1fs", it / 1000.0) else "${it}ms" } ?: "—", Color(0xFFF59E0B), 92.dp),
                RoamMetric("候选AP", latest?.sameSsidApCount?.takeIf { it > 0 }?.let { "${it}个" } ?: "—", Color(0xFF0EA5E9), 96.dp),
                RoamMetric("差值", latest?.rssiGapDb?.takeIf { it > 0 }?.let { "+${it}dB" } ?: "—", LabV2.Cyan, 84.dp),
                RoamMetric("粘AP", "$stickyScore", Color(0xFFEF4444), 84.dp),
                RoamMetric("漫游", "${roamCount}", LabV2.Cyan, 84.dp)
            )
        )
        RoamPlainInfo("BSSID", latest?.bssid?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" } ?: "—")
        RoamPlainInfo("候选", latest?.candidateBssid?.takeIf { it.isNotBlank() }?.let { "$it · ${latest.candidateRssi}dBm" } ?: "—")
        RoamPlainInfo("速率", buildRoamRateText(latest))
        RoamQualityCard(quality)
        if (samples.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { selectedReport = currentReport; roamView = "report" },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) { Text("查看总结", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                Button(
                    onClick = { prefs.addRoamingReport(currentReport); reportHistory = prefs.roamingReports(); status = "测试总结已保存 · ${reportHistory.size}/20" },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                    modifier = Modifier.weight(1f).height(40.dp)
                ) { Text("保存报告", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = .94f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .08f))) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("漫游图表", fontSize = 15.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    Text("复用 Ping 图表逻辑 · 竖线=事件", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .52f), maxLines = 1)
                }
                LabRoamCharts(samples, running = running, events = events, modifier = Modifier.fillMaxWidth())
            }
        }
        if (samples.isNotEmpty()) {
            Text("漫游事件链", fontSize = 12.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.72f))
            RoamEventTimeline(events.takeLast(12))
        }
    }
}

@Composable
private fun RoamPermissionHint(granted: Boolean) {
    val bg = if (granted) Color(0xFFEFFBF4) else Color(0xFFFFF7ED)
    val fg = if (granted) Color(0xFF16A34A) else Color(0xFFF97316)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = .16f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Info, null, Modifier.size(16.dp), tint = fg)
            Text(
                if (granted) "权限已就绪，可读取 Wi‑Fi 漫游信息" else "需要 Wi‑Fi / 定位权限；进入本页会自动请求",
                fontSize = 11.6.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .68f),
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun CandidateScanToggle(enabled: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (enabled) Color(0xFFEFF6FF) else MaterialTheme.colorScheme.surface.copy(alpha = .74f),
        border = BorderStroke(1.dp, if (enabled) Color(0xFF93C5FD) else MaterialTheme.colorScheme.outline.copy(alpha = .12f))
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FieldIconBox(Icons.Rounded.Wifi, if (enabled) Color(0xFF2563EB) else Color(0xFF64748B))
            Column(Modifier.weight(1f)) {
                Text("候选 AP 扫描", fontSize = 12.2.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    if (enabled) "测试中读取 scanResults，用于候选 AP / 差值 / 粘 AP 判断" else "默认关闭，不读取 scanResults；开启后才扫描候选 AP",
                    fontSize = 10.2.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f),
                    lineHeight = 13.sp
                )
            }
            Switch(checked = enabled, onCheckedChange = onChange)
        }
    }
}

@Composable
private fun CandidateScanModeSelector(mode: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val modes = listOf("关闭", "低频5s", "标准3s", "高频1s")
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (mode != "关闭") Color(0xFFEFF6FF) else MaterialTheme.colorScheme.surface.copy(alpha = .74f),
        border = BorderStroke(1.dp, if (mode != "关闭") Color(0xFF93C5FD) else MaterialTheme.colorScheme.outline.copy(alpha = .12f))
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FieldIconBox(Icons.Rounded.Wifi, if (mode != "关闭") Color(0xFF2563EB) else Color(0xFF64748B))
                Column(Modifier.weight(1f)) {
                    Text("候选 AP 扫描", fontSize = 12.2.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (mode == "关闭") "默认关闭，不读取 scanResults；开启后才分析候选 AP / 差值 / 粘 AP" else "当前 $mode · 使用缓存结果，扫描失败不影响基础测试",
                        fontSize = 10.2.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f),
                        lineHeight = 13.sp
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEach { item ->
                    RoamSegmentButton(item, mode == item, Modifier.weight(1f), enabled = enabled) { onChange(item) }
                }
            }
        }
    }
}

@Composable
private fun RoamSegmentButton(text: String, selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(42.dp).clip(RoundedCornerShape(15.dp)).clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(15.dp),
        color = if (selected) Color(0xFF0284C7).copy(alpha = .10f) else MaterialTheme.colorScheme.surface.copy(alpha = .92f),
        border = BorderStroke(1.dp, if (selected) Color(0xFF2563EB).copy(alpha = .38f) else MaterialTheme.colorScheme.outline.copy(alpha = .14f))
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text, fontSize = 11.8.sp, fontWeight = FontWeight.Black, color = if (!enabled) MaterialTheme.colorScheme.onSurface.copy(alpha = .38f) else if (selected) Color(0xFF2563EB) else MaterialTheme.colorScheme.onSurface.copy(alpha = .86f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RoamPlainInfo(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("$label：", Modifier.width(58.dp), fontSize = 12.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f))
        Row(
            Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(value, fontSize = 12.2.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .80f), maxLines = 1)
        }
    }
}


@Composable
fun MtuTool(prefs: AppPrefs) {
    var host by remember { mutableStateOf("223.5.5.5") }
    var protocol by remember { mutableStateOf("IPv4") }
    var result by remember { mutableStateOf("等待检测") }
    var mtuRows by remember { mutableStateOf<List<Pair<Int, Boolean>>>(emptyList()) }
    var running by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val accent = Color(0xFF0EA5E9)
    ExpressiveCard("MTU 配置", "常用档位先测，再对通过/失败临界区间二分细化。", Icons.Rounded.SettingsEthernet, accent) {
        CompactIconHistoryInput("目标", "223.5.5.5", host, { host = it }, "mtu_host", prefs, Icons.Rounded.Dns)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            TinyParamSelectIcon("协议", protocol, listOf("IPv4", "IPv6"), { selected ->
                protocol = selected
                if (selected == "IPv6" && (host.isBlank() || host == "223.5.5.5" || host == "www.amazon.com")) host = "2400:3200::1"
                if (selected == "IPv4" && (host.isBlank() || host == "2400:3200::1" || host == "2400:da00::6666")) host = "223.5.5.5"
            }, Icons.Rounded.Public, Modifier.weight(1f))
            TinyInfoParam("方式", if (protocol == "IPv6") "ICMPv6 Echo" else "DF + 二分", Icons.Rounded.Info, accent, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            TinyInfoParam("常用", if (protocol == "IPv6") "1280/1492/1500" else "1492/1500", Icons.Rounded.Timeline, Color(0xFF2563EB), Modifier.weight(1f))
            TinyInfoParam("说明", if (protocol == "IPv6") "payload+48" else "payload+28", Icons.Rounded.Info, LabV2.Cyan, Modifier.weight(1f))
        }
        PillButton(if (running) "检测中..." else "开始 MTU 检测", Icons.Rounded.PlayArrow, enabled = !running, accent = accent) {
            scope.launch {
                running = true; result = "检测中..."; mtuRows = emptyList()
                prefs.addHistory("mtu_host", host)
                val r = runMtuProbeSmart(host, protocol == "IPv6") { rows -> mtuRows = rows }
                mtuRows = r.rows
                result = r.summary
                running = false
            }
        }
    }
    ExpressiveCard("MTU 结果", "估算值仅供排障参考；不同 Android ping 能力会影响结果。", Icons.Rounded.Route, Color(0xFF2563EB)) {
        MtuStepChart(mtuRows, modifier = Modifier.fillMaxWidth().height(118.dp))
        ResultText(result)
    }
}

@Composable
fun DnsQualityTool(prefs: AppPrefs) {
    var domain by remember { mutableStateOf("www.baidu.com") }
    var servers by remember { mutableStateOf("223.5.5.5,119.29.29.29,8.8.8.8,1.1.1.1") }
    var rows by remember { mutableStateOf<List<DnsQualityRow>>(emptyList()) }
    var msg by remember { mutableStateOf("等待测试") }
    val scope = rememberCoroutineScope()
    ExpressiveCard("质量配置", "并行对比多个 DNS 的 A/AAAA 响应时间。", Icons.Rounded.TravelExplore, LabV2.Cyan) {
        CompactIconHistoryInput("域名", "www.baidu.com", domain, { domain = it }, "dnsq_domain", prefs, Icons.Rounded.Dns)
        CompactIconHistoryInput("DNS", "逗号分隔", servers, { servers = it }, "dnsq_servers", prefs, Icons.Rounded.Storage)
        PillButton("开始 DNS 质量测试", Icons.Rounded.PlayArrow, accent = LabV2.Cyan) {
            scope.launch {
                msg = "测试中..."; prefs.addHistory("dnsq_domain", domain); prefs.addHistory("dnsq_servers", servers)
                rows = runDnsQuality(domain, servers.split(',').map { it.trim() }.filter { it.isNotBlank() }.take(8))
                msg = "完成：${rows.size} 个 DNS"
            }
        }
    }
    ExpressiveCard("质量结果", msg, Icons.Rounded.Dns, Color(0xFF2563EB)) {
        if (rows.isEmpty()) Text("暂无结果", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.55f))
        rows.forEach { r ->
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primary.copy(alpha=.055f), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row { Text(r.server, fontWeight = FontWeight.Black, fontSize = 12.7.sp); Spacer(Modifier.weight(1f)); Text(r.ms?.let { "${it}ms" } ?: "超时", color = if (r.ms == null) Color(0xFFEF4444) else Color(0xFF2563EB), fontWeight = FontWeight.Black, fontSize = 12.7.sp) }
                    Text("A ${r.a.ifBlank { "--" }}", fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("AAAA ${r.aaaa.ifBlank { "--" }}", fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun ServiceMonitorTool(prefs: AppPrefs) {
    var targetsText by remember { mutableStateOf("阿里DNS,223.5.5.5,53,UDP\nGitHub,github.com,443,TCP") }
    var result by remember { mutableStateOf<List<String>>(emptyList()) }
    var running by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ExpressiveCard("监控配置", "每行：名称,主机,端口,TCP/UDP。", Icons.Rounded.Public, Color(0xFFF59E0B)) {
        OutlinedTextField(
            value = targetsText,
            onValueChange = { targetsText = it },
            minLines = 4,
            maxLines = 6,
            textStyle = LocalTextStyle.current.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp),
            colors = labOutlinedColors(),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        )
        PillButton(if (running) "检测中..." else "开始服务监控", Icons.Rounded.PlayArrow, enabled = !running, accent = Color(0xFFF59E0B)) {
            scope.launch {
                running = true; result = listOf("检测中...")
                result = runServiceMonitor(parseServiceTargets(targetsText), prefs)
                running = false
            }
        }
    }
    ExpressiveCard("监控结果", "TCP 结果较明确；UDP 无响应仍需谨慎解释。", Icons.Rounded.Storage, Color(0xFFF59E0B)) {
        if (result.isEmpty()) Text("暂无结果", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.55f))
        result.forEach { line -> ResultText(line) }
    }
}

@Composable
fun PingTool(prefs: AppPrefs) {
    var host by remember { mutableStateOf(prefs.pingHost) }
    var count by remember { mutableStateOf(prefs.pingCount) }
    var interval by remember { mutableStateOf(prefs.pingInterval) }
    var timeout by remember { mutableStateOf(prefs.pingTimeout) }
    var protocol by remember { mutableStateOf(prefs.pingProtocol) }
    var ipMode by remember { mutableStateOf(prefs.pingIpMode) }
    var dnsMode by remember { mutableStateOf(prefs.pingDnsMode) }
    var port by remember { mutableStateOf(prefs.pingPort) }
    var running by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var points by remember { mutableStateOf<List<PingPoint>>(emptyList()) }
    var log by remember { mutableStateOf("等待测试") }
    var runMode by remember { mutableStateOf("高频采样，波形滑动，真实时间轴。") }
    var history by remember { mutableStateOf(prefs.pingHistory()) }
    var showHistory by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val blue = Color(0xFF0284C7)
    val showPort = protocol.startsWith("TCP") || protocol.startsWith("HTTP")

    if (showHistory) {
        PingHistoryDialog(
            history = history,
            bytes = prefs.pingHistoryBytes(),
            onClear = { prefs.clearPingHistory(); history = emptyList() },
            onDismiss = { showHistory = false }
        )
    }

    ExpressiveCard("参数", runMode, Icons.Rounded.Tune, blue) {
        CompactIconHistoryInput("目标", "example.com / 192.168.0.1", host, { host = it; prefs.pingHost = it }, "ping_host", prefs, Icons.Rounded.Dns)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamSelectIcon("协议", protocol, listOf("ICMP", "TCP", "HTTP HEAD", "HTTP GET"), { protocol = it; prefs.pingProtocol = it }, Icons.Rounded.SettingsEthernet, Modifier.weight(1f))
            TinyParamSelectIcon("IP策略", ipMode, listOf("自动", "IPv6优先", "IPv4优先", "仅IPv6", "仅IPv4"), { ipMode = it; prefs.pingIpMode = it }, Icons.Rounded.Router, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamSelectIcon("DNS", dnsMode, listOf("自动DNS", "优先AAAA", "优先A", "系统默认"), { dnsMode = it; prefs.pingDnsMode = it }, Icons.Rounded.Public, Modifier.weight(1f))
            if (showPort) {
                TinyParamInputIcon("端口", port, { port = it; prefs.pingPort = it }, Icons.Rounded.SettingsEthernet, KeyboardType.Number, Modifier.weight(1f))
            } else {
                TinyParamSelectIcon("间隔", interval, listOf("25", "30", "50", "100", "200", "500", "1000"), { interval = it; prefs.pingInterval = it }, Icons.Rounded.HourglassEmpty, Modifier.weight(1f), "ms")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamSelectIcon("次数", count, listOf("200", "500", "1000", "2000"), { count = it; prefs.pingCount = it }, Icons.Rounded.Repeat, Modifier.weight(1f))
            if (showPort) {
                TinyParamSelectIcon("间隔", interval, listOf("25", "30", "50", "100", "200", "500", "1000"), { interval = it; prefs.pingInterval = it }, Icons.Rounded.HourglassEmpty, Modifier.weight(1f), "ms")
            }
            TinyParamSelectIcon("超时", timeout, listOf("自动", "300", "500", "800", "1000", "1500", "3000"), { timeout = it; prefs.pingTimeout = it }, Icons.Rounded.HourglassEmpty, Modifier.weight(1f), if (timeout == "自动") "" else "ms")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                prefs.addHistory("ping_host", host)
                running = true
                points = emptyList()
                log = "开始测试..."
                runMode = "正在解析 DNS 与启动稳定采样。"
                job?.cancel()
                job = scope.launch {
                    val c = (count.toIntOrNull() ?: 1000).coerceIn(1, 5000)
                    val inter = (interval.toLongOrNull() ?: 500L).coerceIn(10L, 10_000L)
                    val to = autoPingTimeoutMs(inter, timeout)
                    val pt = (port.toIntOrNull() ?: defaultPortFor(host, protocol)).coerceIn(1, 65535)
                    val buffer = mutableListOf<PingPoint>()
                    var lastUi = 0L
                    val wakeLock = runCatching {
                        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                        pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LabProbe:PingRun").apply { acquire(60 * 60 * 1000L) }
                    }.getOrNull()
                    try {
                        val result = runLatencySeries(host, protocol, ipMode, dnsMode, pt, c, inter, to) { p ->
                            buffer += p
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastUi >= 1000L || p.index >= c) {
                                points = buffer.toList()
                                log = buffer.takeLast(9).joinToString("\n") { it.text }
                                lastUi = now
                            }
                        }
                        points = result.points
                        val entry = buildPingHistoryEntry(host, protocol, ipMode, dnsMode, result, c)
                        prefs.addPingHistory(entry)
                        history = prefs.pingHistory()
                        log = result.points.takeLast(9).joinToString("\n") { it.text }
                            .ifBlank { "没有收到有效响应" } + "\n${result.mode} · 实际耗时 ${formatElapsedMs(result.elapsedMs)}"
                        runMode = result.mode + " · ${formatRate(result.points)} 次/s"
                    } finally {
                        runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
                        running = false
                    }
                }
            }, enabled = !running, shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f).heightIn(min = 40.dp), colors = ButtonDefaults.buttonColors(containerColor = blue)) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (points.isEmpty()) "开始" else "重新")
            }
            Button(onClick = { running = false; job?.cancel(); log = if (points.isEmpty()) "已停止" else log + "\n已停止" }, enabled = running, shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f).heightIn(min = 40.dp), colors = ButtonDefaults.buttonColors(containerColor = blue, disabledContainerColor = blue.copy(alpha=.11f), disabledContentColor = blue.copy(alpha=.34f))) {
                Icon(Icons.Rounded.Stop, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("停止")
            }
        }
    }
    PingLatencyCard(points = points, accent = blue, onHistory = { showHistory = true })
    ExpressiveCard("响应日志", null, Icons.Rounded.Notes, Color(0xFF64748B)) { ResultText(log) }
}

@Composable
fun PingLatencyCard(points: List<PingPoint>, accent: Color, onHistory: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    Surface(
        modifier = Modifier.fillMaxWidth().then(if (polished) Modifier else Modifier.shadow(1.dp, shape, clip = false)),
        shape = shape,
        color = if (polished) polishColors.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        shadowElevation = if (polished) 1.dp else 0.dp,
        border = if (polished) null else androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.82f))
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.ShowChart, null, tint = accent, modifier = Modifier.size(17.dp)) }
                Spacer(Modifier.width(9.dp))
                Text("延迟", Modifier.weight(1f), fontSize = 14.8.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                PingRatePillCompact(points)
                Spacer(Modifier.width(5.dp))
                PingLossPillCompact(points)
                Spacer(Modifier.width(5.dp))
                Surface(onClick = onHistory, shape = CircleShape, color = accent.copy(alpha = .10f), border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = .16f))) {
                    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.History, null, Modifier.size(15.dp), tint = accent) }
                }
            }
            PingChart(points, 1000L)
            PingStats(points)
        }
    }
}

@Composable
fun PingRatePillCompact(points: List<PingPoint>) {
    val rate = formatRate(points)
    Surface(shape = RoundedCornerShape(50), color = Color(0xFF0284C7).copy(alpha = .10f), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = .14f))) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Speed, null, Modifier.size(12.dp), tint = Color(0xFF2563EB))
            Spacer(Modifier.width(3.dp))
            Text("真实 ${rate}次/s", fontSize = 9.8.sp, fontWeight = FontWeight.Black, color = Color(0xFF2563EB), maxLines = 1)
        }
    }
}

@Composable
fun PingLossPillCompact(points: List<PingPoint>) {
    val sent = points.size
    val okCount = points.count { it.ms != null }
    val loss = if (sent == 0) 0 else ((sent - okCount) * 100 / sent)
    Surface(shape = RoundedCornerShape(50), color = Color(0xFF2563EB).copy(alpha = .08f), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = .12f))) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFEF4444)))
            Spacer(Modifier.width(4.dp))
            Text("丢包 $loss%", fontSize = 9.8.sp, fontWeight = FontWeight.Black, color = Color(0xFF2563EB), maxLines = 1)
        }
    }
}

@Composable
fun PingRatePill(points: List<PingPoint>) {
    val rate = formatRate(points)
    Surface(shape = RoundedCornerShape(50), color = Color(0xFF0284C7).copy(alpha = .10f), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = .14f))) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Speed, null, Modifier.size(13.dp), tint = Color(0xFF2563EB))
            Spacer(Modifier.width(4.dp))
            Text("真实 ${rate}次/s", fontSize = 10.6.sp, fontWeight = FontWeight.Black, color = Color(0xFF2563EB), maxLines = 1)
        }
    }
}

@Composable
fun PingHistoryDialog(history: List<PingHistoryEntry>, bytes: Int, onClear: () -> Unit, onDismiss: () -> Unit) {
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    LabCompactAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭", fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onClick = onClear, enabled = history.isNotEmpty()) { Text("清空", fontWeight = FontWeight.Bold) } },
        shape = RoundedCornerShape(30.dp),
        containerColor = if (polished) polishColors.glassFallback.copy(alpha = .97f) else LAB_POPUP_SURFACE,
        title = { Text("延迟测试历史", fontWeight = FontWeight.Black, fontSize = 19.sp) },
        text = {
            Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                if (history.isEmpty()) {
                    Text("暂无历史。完成一次测试后自动保存最近 10 条汇总。", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .60f))
                }
                history.forEach { item -> PingHistoryItem(item) }
                Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF2563EB).copy(alpha = .07f), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = .10f))) {
                    Text("历史记录占用：约 ${formatBytes(bytes)} · 最多 10 条", Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                }
            }
        }
    )
}

@Composable
fun PingHistoryItem(item: PingHistoryEntry) {
    var expanded by remember(item.id) { mutableStateOf(false) }
    val avg = item.avg?.let { "${it}ms" } ?: "--"
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { expanded = !expanded },
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .13f)),
        shadowElevation = 1.dp
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FieldIconBox(Icons.Rounded.History)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("${item.protocol} · ${item.target}", fontSize = 12.7.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${item.sent}/${item.count} 次 · 平均 $avg · 丢包 ${item.loss}% · ${String.format(Locale.US, "%.1f", item.rate)}次/s", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .60f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = .45f))
            }
            AnimatedVisibility(expanded, enter = fadeIn(), exit = fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("时间：${item.time}", fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .64f))
                    Text("解析：${item.resolvedIp.ifBlank { "未解析" }} · ${item.ipMode} · ${item.dnsMode}", fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .64f))
                    Text("最低 ${item.min?.let { "${it}ms" } ?: "--"} · 最高 ${item.max?.let { "${it}ms" } ?: "--"} · 耗时 ${formatElapsedMs(item.elapsedMs)}", fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .64f))
                }
            }
        }
    }
}

private fun pingNiceYMax(raw: Int): Int = when {
    raw <= 15 -> 15
    raw <= 30 -> 30
    raw <= 60 -> 60
    raw <= 90 -> 90
    raw <= 120 -> 120
    raw <= 160 -> 160
    raw <= 200 -> 200
    raw <= 240 -> 240
    raw <= 320 -> 320
    raw <= 400 -> 400
    raw <= 600 -> 600
    raw <= 1000 -> 1000
    else -> ((raw + 499) / 500) * 500
}

private fun pingYTicks(yMax: Int): List<Int> {
    val safeMax = yMax.coerceAtLeast(120)
    val step = (safeMax / 4).coerceAtLeast(30)
    return listOf(0, step, step * 2, step * 3, safeMax).distinct().take(5)
}

private fun formatSecondsLabel(sec: Float): String {
    return if (sec < 3f && sec != sec.roundToInt().toFloat()) String.format(Locale.US, "%.1fs", sec) else "${sec.roundToInt()}s"
}

private fun formatPingAxisSeconds(sec: Float, stepSec: Float): String {
    return when {
        stepSec < 1f -> String.format(Locale.US, "%.1fs", sec)
        stepSec < 3f && abs(sec - sec.roundToInt()) > 0.08f -> String.format(Locale.US, "%.1fs", sec)
        else -> "${sec.roundToInt()}s"
    }
}

private fun pingVisualBucketMs(intervalMs: Long): Long = 1000L

private fun buildPingBuckets(points: List<PingPoint>, intervalMs: Long): List<PingBucket> {
    if (points.isEmpty()) return emptyList()
    val bucketMs = 1000L
    return points
        .groupBy { (it.elapsedMs.coerceAtLeast(0L) / bucketMs) }
        .toSortedMap()
        .map { (bucket, list) ->
            val ok = list.mapNotNull { it.ms }
            PingBucket(
                startMs = bucket * bucketMs,
                avgMs = if (ok.isEmpty()) null else ok.average().roundToInt(),
                peakMs = ok.maxOrNull(),
                hasLoss = list.any { it.ms == null },
                sampleCount = list.size
            )
        }
}

@Composable
fun PingLossPill(points: List<PingPoint>) {
    val sent = points.size
    val okCount = points.count { it.ms != null }
    val loss = if (sent == 0) 0 else ((sent - okCount) * 100 / sent)
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF2563EB).copy(alpha = .08f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = .12f))
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFEF4444)))
            Spacer(Modifier.width(5.dp))
            Text("丢包 $loss%", fontSize = 10.6.sp, fontWeight = FontWeight.Black, color = Color(0xFF2563EB), maxLines = 1)
        }
    }
}

@Composable
fun PingChart(points: List<PingPoint>, intervalMs: Long) {
    val scrollState = rememberScrollState()
    val ok = points.mapNotNull { it.ms }
    // Y 轴优先参考当前尾部可视数据，避免历史偶发尖峰把整张图拉到过大的区间。
    val axisOk = remember(points) { points.takeLast(360).mapNotNull { it.ms }.ifEmpty { ok } }
    val minOk = axisOk.minOrNull()
    val maxOk = axisOk.maxOrNull()
    val adaptiveRange = remember(points) {
        if (minOk == null || maxOk == null) {
            0 to 30
        } else {
            val rawRange = (maxOk - minOk).coerceAtLeast(0)
            when {
                maxOk <= 15 && rawRange <= 3 -> (minOk - 3).coerceAtLeast(0) to (maxOk + 5).coerceAtLeast(8)
                maxOk <= 18 && rawRange <= 5 -> (minOk - 4).coerceAtLeast(0) to (maxOk + 6).coerceAtLeast(12)
                maxOk <= 30 && rawRange <= 10 -> (minOk - 5).coerceAtLeast(0) to (maxOk + 8).coerceAtLeast(18)
                maxOk <= 60 -> 0 to pingNiceYMax(maxOk.coerceAtLeast(30))
                else -> 0 to pingNiceYMax((maxOk * 1.12f).roundToInt())
            }
        }
    }
    val yMin = adaptiveRange.first
    val yMax = adaptiveRange.second.coerceAtLeast(yMin + 5)
    val rawLast = points.maxOfOrNull { it.elapsedMs } ?: intervalMs.coerceAtLeast(1000L)
    val rawFirst = points.firstOrNull()?.elapsedMs ?: 0L
    val totalMs = (rawLast - rawFirst).coerceAtLeast(intervalMs.coerceAtLeast(1000L))
    val chartSurfaceColor = MaterialTheme.colorScheme.surface

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(194.dp)
            .clip(RoundedCornerShape(12.dp))
    ) {
        val axisWidth = 30.dp
        val baseWidth = maxWidth
        val plotViewportWidth = (baseWidth - axisWidth).coerceAtLeast(120.dp)
        val extraWidth = when {
            points.size <= 80 -> 0.dp
            points.size <= 300 -> ((points.size - 80) * 1.0f).dp
            points.size <= 1000 -> (220 + (points.size - 300) * .42f).dp
            else -> (520 + (points.size - 1000) * .20f).dp
        }
        val chartWidth = (plotViewportWidth + extraWidth).coerceAtLeast(plotViewportWidth)
        LaunchedEffect(points.size) {
            if (points.size > 120) scrollState.scrollTo(scrollState.maxValue)
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .10f)),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(Modifier.fillMaxSize()) {
                if (points.isEmpty()) {
                    Text(
                        "等待测试",
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha=.40f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.0.sp
                    )
                }

                // 滚动层只占用曲线区域，永远不会压到左侧 Y 轴数字。
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(start = axisWidth, end = 2.dp, top = 2.dp, bottom = 0.dp)
                        .horizontalScroll(scrollState)
                        .zIndex(1f)
                ) {
                    Canvas(Modifier.width(chartWidth).fillMaxHeight()) {
                        val fullW = size.width
                        val fullH = size.height
                        val bottomH = 16.dp.toPx()
                        val topH = 5.dp.toPx()
                        val rightPad = 2.dp.toPx()
                        val plotLeft = 0f
                        val plotTop = topH
                        val plotRight = fullW - rightPad
                        val plotBottom = fullH - bottomH
                        val plotW = (plotRight - plotLeft).coerceAtLeast(1f)
                        val plotH = (plotBottom - plotTop).coerceAtLeast(1f)
                        val faintGrid = Color(0xFF64748B).copy(alpha = 0.026f)
                        val labelColor = android.graphics.Color.argb(235, 15, 23, 42)
                        val xPaint = Paint().apply {
                            color = labelColor
                            textSize = 7.2.sp.toPx()
                            isFakeBoldText = true
                            isAntiAlias = true
                            textAlign = Paint.Align.CENTER
                        }
                        val totalSec = totalMs / 1000f
                        val xTickCount = when {
                            totalSec <= 3f -> 4
                            totalSec <= 10f -> 5
                            totalSec <= 60f -> 6
                            else -> 7
                        }
                        (0 until xTickCount).forEach { idx ->
                            val ratio = if (xTickCount <= 1) 0f else idx.toFloat() / (xTickCount - 1)
                            val x = plotLeft + ratio * plotW
                            drawLine(faintGrid, Offset(x, plotTop), Offset(x, plotBottom), strokeWidth = 1f)
                            val labelX = when (idx) {
                                0 -> (x + 7.dp.toPx()).coerceAtMost(plotRight)
                                xTickCount - 1 -> (x - 8.dp.toPx()).coerceAtLeast(plotLeft)
                                else -> x
                            }
                            // X 轴标签改由固定覆盖层绘制：保证当前可视区域始终至少 6 个时间点位。
                        }
                        fun yFor(ms: Int): Float {
                            val ratio = ((ms - yMin).toFloat() / (yMax - yMin).toFloat()).coerceIn(0f, 1f)
                            return plotBottom - ratio * plotH
                        }
                        fun xFor(elapsed: Long): Float {
                            val ratio = if (points.size <= 1) .5f else ((elapsed - rawFirst).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                            return plotLeft + ratio * plotW
                        }
                        val linePoints = points.mapNotNull { pnt ->
                            val ms = pnt.ms ?: return@mapNotNull null
                            Offset(xFor(pnt.elapsedMs), yFor(ms))
                        }
                        if (linePoints.size >= 2) {
                            val path = Path().apply {
                                moveTo(plotLeft, linePoints.first().y)
                                lineTo(linePoints.first().x, linePoints.first().y)
                                for (i in 1 until linePoints.size) {
                                    val p0 = linePoints[i - 1]
                                    val p1 = linePoints[i]
                                    val cx = (p0.x + p1.x) / 2f
                                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                                }
                                lineTo(plotRight, linePoints.last().y)
                            }
                            drawPath(path, Color(0xFF2563EB), style = Stroke(width = 1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        } else if (linePoints.size == 1) {
                            drawCircle(Color(0xFF2563EB), radius = 1.8.dp.toPx(), center = linePoints.first())
                        }
                        points.forEach { pnt ->
                            if (pnt.ms == null) {
                                val x = xFor(pnt.elapsedMs)
                                drawLine(Color(0xFFEF4444), Offset(x, plotBottom - 11.dp.toPx()), Offset(x, plotBottom - 2.dp.toPx()), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                            }
                        }
                    }
                }

                // 固定覆盖层最后绘制：Y 轴数字和横向网格固定在视口，不随横向滚动。
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .padding(start = 0.dp, end = 2.dp, top = 2.dp, bottom = 0.dp)
                        .zIndex(2f)
                ) {
                    val fullW = size.width
                    val fullH = size.height
                    val labelW = axisWidth.toPx()
                    val bottomH = 16.dp.toPx()
                    val topH = 5.dp.toPx()
                    val rightPad = 2.dp.toPx()
                    val plotLeft = labelW
                    val plotTop = topH
                    val plotRight = fullW - rightPad
                    val plotBottom = fullH - bottomH
                    val plotH = (plotBottom - plotTop).coerceAtLeast(1f)
                    // 给 Y 轴标签一个极淡背景，彻底避免曲线划过数字。
                    drawRect(chartSurfaceColor.copy(alpha = 0.96f), topLeft = Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(labelW, fullH))
                    val grid = Color(0xFF64748B).copy(alpha = 0.068f)
                    val labelColor = android.graphics.Color.argb(238, 15, 23, 42)
                    val yPaint = Paint().apply {
                        color = labelColor
                        textSize = 7.2.sp.toPx()
                        isFakeBoldText = true
                        isAntiAlias = true
                        textAlign = Paint.Align.LEFT
                    }
                    val tickStep = (yMax - yMin) / 4.0
                    val yTicks = (0..4).map { (yMin + tickStep * it).roundToInt() }.distinct()
                    yTicks.forEach { tick ->
                        val yRatio = ((tick - yMin).toFloat() / (yMax - yMin).toFloat()).coerceIn(0f, 1f)
                        val y = plotBottom - yRatio * plotH
                        drawLine(grid, Offset(plotLeft, y), Offset(plotRight, y), strokeWidth = 1f)
                        val yText = when (tick) {
                            yMin -> y - 1.4.dp.toPx()
                            yMax -> y + 3.0.dp.toPx()
                            else -> y + 2.5f
                        }
                        drawContext.canvas.nativeCanvas.drawText(tick.toString(), 5.dp.toPx(), yText, yPaint)
                    }

                    // 固定 X 轴覆盖层：根据当前横向滚动视口重新计算时间刻度。
                    // 这样长测试滚动到任意位置，底部都不会只剩 0s / 5s 两个点。
                    val xPaint = Paint().apply {
                        color = labelColor
                        textSize = 7.0.sp.toPx()
                        isFakeBoldText = true
                        isAntiAlias = true
                        textAlign = Paint.Align.CENTER
                    }
                    val visiblePlotW = (plotRight - plotLeft).coerceAtLeast(1f)
                    val contentPlotW = (chartWidth.toPx() - 2.dp.toPx()).coerceAtLeast(visiblePlotW)
                    val maxScrollPx = (contentPlotW - visiblePlotW).coerceAtLeast(0f)
                    val scrollPx = scrollState.value.toFloat().coerceIn(0f, maxScrollPx)
                    val totalSec = totalMs / 1000f
                    val startRatio = (scrollPx / contentPlotW).coerceIn(0f, 1f)
                    val endRatio = ((scrollPx + visiblePlotW) / contentPlotW).coerceIn(0f, 1f)
                    val startSec = totalSec * startRatio
                    val endSec = totalSec * endRatio
                    val visibleSec = (endSec - startSec).coerceAtLeast(0.001f)
                    val xTickCount = 6
                    val xGrid = Color(0xFF64748B).copy(alpha = 0.030f)
                    for (idx in 0 until xTickCount) {
                        val ratio = if (xTickCount <= 1) 0f else idx.toFloat() / (xTickCount - 1)
                        val x = plotLeft + ratio * visiblePlotW
                        drawLine(xGrid, Offset(x, plotTop), Offset(x, plotBottom), strokeWidth = 1f)
                        val stepSec = visibleSec / (xTickCount - 1)
                        val label = formatPingAxisSeconds(startSec + visibleSec * ratio, stepSec)
                        val labelX = when (idx) {
                            0 -> (x + 6.dp.toPx()).coerceAtMost(plotRight)
                            xTickCount - 1 -> (x - 7.dp.toPx()).coerceAtLeast(plotLeft)
                            else -> x
                        }
                        drawContext.canvas.nativeCanvas.drawText(label, labelX, plotBottom + 12.dp.toPx(), xPaint)
                    }
                }
            }
        }
    }
}


@Composable
fun PingStats(points: List<PingPoint>) {
    val ok = points.mapNotNull { it.ms }
    val current = ok.lastOrNull()?.let { "当前 ${it}ms" } ?: "当前 --"
    val avg = if (ok.isEmpty()) "平均 --" else "平均 ${ok.average().roundToInt()}ms"
    val max = ok.maxOrNull()?.let { "最高 ${it}ms" } ?: "最高 --"
    val min = ok.minOrNull()?.let { "最低 ${it}ms" } ?: "最低 --"
    val jitter = pingJitterMs(points)?.let { "抖动 ${it}ms" } ?: "抖动 --"
    val timeout = if (points.isEmpty()) "超时 --" else "超时 ${pingTimeoutCount(points)}"
    val elapsed = points.maxOfOrNull { it.elapsedMs } ?: 0L
    val spent = if (points.isEmpty()) "耗时 --" else "耗时 ${formatElapsedMs(elapsed)}"
    val text = listOf(current, avg, max, min, jitter, timeout, spent).joinToString(" ·")
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF2563EB).copy(alpha = .050f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = .08f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, fontSize = 10.4.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .76f), maxLines = 1)
        }
    }
}


@Composable
fun StatChip(label: String, value: String, color: Color = MaterialTheme.colorScheme.primary, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(42.dp).widthIn(min = 72.dp),
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = .06f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = .08f))
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                fontSize = 9.4.sp,
                lineHeight = 10.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(4.dp))
            Text(
                value,
                fontWeight = FontWeight.Black,
                color = color,
                fontSize = 13.0.sp,
                lineHeight = 14.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}



@Composable
fun LabSpeedChart(points: List<SpeedSample>, modifier: Modifier = Modifier) {
    val values = points.map { it.mbps }
    val labels = points.map { p -> "${p.second}s\n下载 ${String.format(Locale.US, "%.1f", p.mbps)} Mbps\n平均 ${String.format(Locale.US, "%.1f", p.avgMbps)} Mbps" }
    val maxY = niceSpeedMax((values.maxOrNull() ?: 1.0).coerceAtLeast(1.0))
    SelectableLineChart(
        values = values,
        minY = 0.0,
        maxY = maxY,
        color = Color(0xFF2563EB),
        empty = "等待测速",
        yFormat = { v -> if (v >= 1000) "${(v/1000).roundToInt()}G" else "${v.roundToInt()}M" },
        pointLabels = labels,
        modifier = modifier
    )
}

@Composable
fun LabLatencyOnlyChart(samples: List<WifiSample>, modifier: Modifier = Modifier) {
    val latencySamples = samples.filter { it.latency != null }
    val maxLat = niceLatencyMax((latencySamples.mapNotNull { it.latency }.maxOrNull() ?: 30))
    SelectableLineChart(
        values = latencySamples.mapNotNull { it.latency?.toDouble() },
        minY = 0.0,
        maxY = maxLat.toDouble(),
        color = LabV2.Cyan,
        empty = "等待负载延迟",
        yFormat = { it.roundToInt().toString() },
        pointLabels = latencySamples.map { "${it.time}\n延迟 ${it.latency ?: 0} ms\n丢包 ${if (it.lost) "是" else "否"}" },
        modifier = modifier
    )
}

@Composable
fun SelectableLineChart(
    values: List<Double>,
    minY: Double,
    maxY: Double,
    color: Color,
    empty: String,
    yFormat: (Double)->String,
    pointLabels: List<String>,
    modifier: Modifier = Modifier
) {
    var selected by remember(values) { mutableStateOf<Int?>(null) }
    val safeMax = if (maxY <= minY) minY + 1 else maxY
    val density = LocalDensity.current
    val axisLeft = with(density) { 36.dp.toPx() }
    val axisRightPad = with(density) { 10.dp.toPx() }
    LabChartFrame(
        modifier = modifier.pointerInput(values, axisLeft, axisRightPad) {
            detectTapGestures { offset ->
                if (values.isEmpty()) return@detectTapGestures
                val left = axisLeft
                val right = size.width - axisRightPad
                val ratio = ((offset.x - left) / (right - left).coerceAtLeast(1f)).coerceIn(0f, 1f)
                selected = (ratio * (values.size - 1)).roundToInt().coerceIn(0, values.lastIndex)
            }
        },
        emptyText = if (values.isEmpty()) empty else null
    ) { w, h, paint ->
        if (values.isEmpty()) return@LabChartFrame
        val left = axisLeft
        val right = w - axisRightPad
        val top = 18.dp.toPx()
        val bottom = h - 28.dp.toPx()
        val ticks = listOf(minY, minY + (safeMax-minY)/4, minY + (safeMax-minY)/2, minY + (safeMax-minY)*3/4, safeMax)
        drawGrid(drawContext.canvas.nativeCanvas, paint, left, right, top, bottom, ticks, yFormat)
        val pts = values.mapIndexed { idx, v ->
            val x = left + (right-left) * idx / (values.size-1).coerceAtLeast(1)
            val y = bottom - (((v-minY)/(safeMax-minY)).coerceIn(0.0,1.0).toFloat())*(bottom-top)
            Offset(x, y)
        }
        if (pts.size >= 2) {
            val path = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                    val prev = pts[i-1]
                    val cur = pts[i]
                    val midX = (prev.x + cur.x) / 2f
                    quadraticBezierTo(prev.x, prev.y, midX, (prev.y + cur.y) / 2f)
                }
                lineTo(pts.last().x, pts.last().y)
            }
            drawPath(path, color = color, style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else {
            drawCircle(color, 5f, pts.first())
        }
        selected?.let { idx ->
            val pt = pts.getOrNull(idx) ?: return@let
            drawLine(Color(0xFF64748B).copy(alpha=.32f), Offset(pt.x, top), Offset(pt.x, bottom), strokeWidth = 1.4f)
            drawCircle(Color.White, 7f, pt)
            drawCircle(color, 5f, pt)
            val label = pointLabels.getOrNull(idx) ?: yFormat(values[idx])
            val lines = label.split('\n').take(4)
            val boxW = 150f
            val boxH = 28f + lines.size * 24f
            val x = (pt.x + 12f).coerceAtMost(right - boxW).coerceAtLeast(left)
            val y = (pt.y - boxH - 8f).coerceAtLeast(top)
            drawRoundRect(Color.White.copy(alpha=.96f), Offset(x, y), androidx.compose.ui.geometry.Size(boxW, boxH), androidx.compose.ui.geometry.CornerRadius(14f, 14f))
            drawRoundRect(Color(0xFFE2E8F0), Offset(x, y), androidx.compose.ui.geometry.Size(boxW, boxH), androidx.compose.ui.geometry.CornerRadius(14f, 14f), style = Stroke(width=1.2f))
            drawContext.canvas.nativeCanvas.apply {
                paint.color = android.graphics.Color.rgb(51,65,85)
                paint.textSize = 21f
                paint.isFakeBoldText = true
                paint.textAlign = Paint.Align.LEFT
                lines.forEachIndexed { i, line -> drawText(line, x+12f, y+28f+i*24f, paint) }
                paint.isFakeBoldText = false
            }
        }
        drawContext.canvas.nativeCanvas.apply {
            paint.color = android.graphics.Color.rgb(2,6,23)
            paint.textSize = 10.5.sp.toPx()
            paint.textAlign = Paint.Align.LEFT
            paint.isFakeBoldText = true
            drawText("0", left, h - 7.dp.toPx(), paint)
            paint.textAlign = Paint.Align.LEFT
            drawText("${values.lastIndex}s", right, h - 7.dp.toPx(), paint)
            paint.isFakeBoldText = false
        }
    }
}

@Composable
fun MtuStepChart(rows: List<Pair<Int, Boolean>>, modifier: Modifier = Modifier) {
    LabChartFrame(modifier, emptyText = if (rows.isEmpty()) "等待 MTU 检测" else null) { w, h, paint ->
        if (rows.isEmpty()) return@LabChartFrame
        val left = 10f; val right = w - 10f; val top = 14f; val rowH = ((h - 28f) / rows.size.coerceAtMost(12)).coerceAtLeast(12f)
        rows.takeLast(12).forEachIndexed { idx, (payload, ok) ->
            val y = top + idx * rowH
            val barW = (right-left) * ((payload - 1000).coerceAtLeast(0) / 600.0f).coerceIn(0f, 1f)
            drawRoundRect(color = (if (ok) Color(0xFF16A34A) else Color(0xFFEF4444)).copy(alpha=.16f), topLeft = Offset(left, y), size = androidx.compose.ui.geometry.Size((barW).coerceAtLeast(70f), rowH-4f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f,8f))
            drawContext.canvas.nativeCanvas.apply {
                paint.textSize = 22f; paint.textAlign = Paint.Align.LEFT; paint.color = if (ok) android.graphics.Color.rgb(22,163,74) else android.graphics.Color.rgb(239,68,68)
                drawText("$payload  ${if (ok) "通过" else "失败"}", left+8f, y+rowH-8f, paint)
            }
        }
    }
}

@Composable
fun LabChartFrame(modifier: Modifier = Modifier, emptyText: String? = null, draw: androidx.compose.ui.graphics.drawscope.DrawScope.(Float, Float, Paint) -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFFF8FAFC), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = modifier) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            draw(size.width, size.height, paint)
            if (!emptyText.isNullOrBlank()) {
                drawContext.canvas.nativeCanvas.apply {
                    paint.color = android.graphics.Color.rgb(148,163,184); paint.textSize = 28f; paint.textAlign = Paint.Align.CENTER; paint.isFakeBoldText = true
                    drawText(emptyText, size.width/2, size.height/2, paint)
                    paint.isFakeBoldText = false
                }
            }
        }
    }
}

fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGrid(canvas: android.graphics.Canvas, paint: Paint, left: Float, right: Float, top: Float, bottom: Float, ticks: List<Double>, format: (Double)->String) {
    paint.strokeWidth = 1.15f
    paint.color = android.graphics.Color.rgb(226,232,240)
    paint.textSize = 10.5.sp.toPx()
    paint.textAlign = Paint.Align.LEFT
    paint.isFakeBoldText = true
    val labelGap = 4.dp.toPx()
    ticks.forEach { t ->
        val min = ticks.minOrNull() ?: 0.0
        val max = ticks.maxOrNull() ?: 1.0
        val y = bottom - (((t-min)/(max-min).coerceAtLeast(0.0001)).toFloat())*(bottom-top)
        drawLine(Color(0xFFE2E8F0), Offset(left, y), Offset(right, y), strokeWidth = 1.05f)
        paint.color = android.graphics.Color.rgb(2,6,23)
        val fm = paint.fontMetrics
        val baseline = y - (fm.ascent + fm.descent) / 2f
        canvas.drawText(format(t), left-labelGap, baseline, paint)
        paint.color = android.graphics.Color.rgb(226,232,240)
    }
    paint.isFakeBoldText = false
}

@Composable
fun RoamEventTimeline(events: List<RoamEvent>) {
    if (events.isEmpty()) {
        Text(
            "暂无漫游事件；开始测试后会记录弱信号、候选AP、AP切换、丢包和恢复。",
            fontSize = 11.2.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha=.58f),
            lineHeight = 15.sp
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        events.takeLast(12).forEach { event ->
            val color = when (event.level) {
                "bad" -> Color(0xFFEF4444)
                "warn" -> Color(0xFFF59E0B)
                "good" -> Color(0xFF16A34A)
                else -> Color(0xFF2563EB)
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = color.copy(alpha = .055f),
                border = BorderStroke(1.dp, color.copy(alpha = .09f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(horizontal = 9.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${event.time}  ${event.title}", fontSize = 11.3.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(event.detail, fontSize = 10.4.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f), maxLines = 4, lineHeight = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun RoamMiniStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.height(60.dp),
        shape = RoundedCornerShape(17.dp),
        color = color.copy(alpha = .060f),
        border = BorderStroke(1.dp, color.copy(alpha = .095f))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                label,
                fontSize = 10.sp,
                lineHeight = 10.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .54f),
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(Modifier.height(3.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    value,
                    fontWeight = FontWeight.Black,
                    color = color,
                    fontSize = 16.2.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun CompactRoamInput(label: String, value: String, onValueChange: (String) -> Unit, icon: ImageVector, modifier: Modifier = Modifier, suffix: String = "") {
    Surface(
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(17.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .12f))
    ) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF2563EB).copy(alpha=.10f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(14.dp), tint = Color(0xFF2563EB))
            }
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(label, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.52f), maxLines = 1)
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.4.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (suffix.isNotBlank()) Text(suffix, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.48f), maxLines = 1)
        }
    }
}

@Composable
fun RoamQualityCard(summary: RoamQualitySummary) {
    val color = when {
        summary.score >= 85 -> Color(0xFF16A34A)
        summary.score >= 70 -> Color(0xFF2563EB)
        summary.score >= 55 -> Color(0xFFF59E0B)
        else -> Color(0xFFEF4444)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = color.copy(alpha = .055f),
        border = BorderStroke(1.dp, color.copy(alpha = .10f))
    ) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("漫游评分", fontSize = 12.2.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                Text("${summary.score}", fontSize = 17.sp, fontWeight = FontWeight.Black, color = color)
                Spacer(Modifier.width(4.dp))
                Text(summary.label, fontSize = 11.sp, fontWeight = FontWeight.Black, color = color)
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                Text(summary.detail, fontSize = 10.6.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f), maxLines = 1)
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RoamScorePill("稳定性", if (summary.lossCount == 0) "优秀" else "丢包${summary.lossCount}", if (summary.lossCount == 0) Color(0xFF16A34A) else Color(0xFFF59E0B))
                RoamScorePill("延迟", summary.avgLatencyMs?.let { "均${it}ms" } ?: "--", Color(0xFF2563EB))
                RoamScorePill("峰值", summary.worstLatencyMs?.let { "${it}ms" } ?: "--", if ((summary.worstLatencyMs ?: 0) > 150) Color(0xFFF59E0B) else Color(0xFF16A34A))
                RoamScorePill("切换", "${summary.roamCount}次", LabV2.Cyan)
                RoamScorePill("粘AP", "${summary.stickyScore}", if (summary.stickyScore > 35) Color(0xFFEF4444) else Color(0xFF64748B))
            }
        }
    }
}

@Composable
fun RoamScorePill(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = .075f),
        border = BorderStroke(1.dp, color.copy(alpha = .10f))
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 9.2.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .50f), maxLines = 1)
            Spacer(Modifier.width(4.dp))
            Text(value, fontSize = 10.sp, fontWeight = FontWeight.Black, color = color, maxLines = 1)
        }
    }
}

fun sanitizeSignedNumber(input: String): String {
    val clean = input.filterIndexed { idx, c -> c.isDigit() || (idx == 0 && c == '-') }
    return if (clean == "-") clean else clean
}

fun buildRoamRateText(sample: WifiSample?): String {
    if (sample == null) return "—"
    val parts = mutableListOf<String>()
    if (sample.frequencyMHz > 0) parts += when {
        sample.frequencyMHz >= 5925 -> "6G"
        sample.frequencyMHz >= 4900 -> "5G"
        sample.frequencyMHz >= 2400 -> "2.4G"
        else -> "${sample.frequencyMHz}MHz"
    }
    if (sample.linkMbps > 0) parts += "链路 ${sample.linkMbps}Mbps"
    if (sample.txMbps > 0) parts += "Tx ${sample.txMbps}Mbps"
    if (sample.rxMbps > 0) parts += "Rx ${sample.rxMbps}Mbps"
    return parts.joinToString(" · ").ifBlank { "—" }
}


data class RoamMetric(val label: String, val value: String, val color: Color, val minWidth: Dp)

@Composable
fun RoamMetricStrip(items: List<RoamMetric>) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            RoamMiniStat(item.label, item.value, item.color, Modifier.widthIn(min = item.minWidth))
        }
    }
}

fun formatSecondsCompact(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    val m = s / 60
    val r = s % 60
    return if (m > 0) String.format(Locale.US, "%d:%02d", m, r) else "${r}s"
}

fun roamingReportText(report: RoamingReport): String = buildString {
    appendLine("LabProbe 漫游测试报告")
    appendLine("SSID: ${report.ssid}")
    appendLine("时间: ${report.time}")
    appendLine("模式: ${report.targetMode} / ${report.sampleMode}")
    appendLine("样本: ${report.sampleCount} 次，时长 ${formatSecondsCompact(report.durationSec)}")
    appendLine("评分: ${report.qualityScore} ${report.qualityLabel}")
    appendLine(if (report.schemaVersion >= 2) "网关 Ping RTT: 最小 ${report.gatewayMinMs?.let { "${it}ms" } ?: "--"} / 最大 ${report.gatewayMaxMs?.let { "${it}ms" } ?: "--"} / 平均 ${report.gatewayAvgMs?.let { "${it}ms" } ?: "--"}" else "旧版目标延迟: 最小 ${report.gatewayMinMs?.let { "${it}ms" } ?: "--"} / 最大 ${report.gatewayMaxMs?.let { "${it}ms" } ?: "--"} / 平均 ${report.gatewayAvgMs?.let { "${it}ms" } ?: "--"}")
    if (report.schemaVersion >= 2) appendLine("外网 Ping RTT: 最小 ${report.wanMinMs?.let { "${it}ms" } ?: "--"} / 最大 ${report.wanMaxMs?.let { "${it}ms" } ?: "--"} / 平均 ${report.wanAvgMs?.let { "${it}ms" } ?: "--"}")
    appendLine("RSSI: 最强 ${report.rssiBestDbm?.let { "${it}dBm" } ?: "--"} / 最弱 ${report.rssiWorstDbm?.let { "${it}dBm" } ?: "--"} / 平均 ${report.rssiAvgDbm?.let { "${it}dBm" } ?: "--"}")
    appendLine("协商速率: 最高 ${report.speedMaxMbps?.let { "${it}Mbps" } ?: "--"} / 最低 ${report.speedMinMbps?.let { "${it}Mbps" } ?: "--"} / 平均 ${report.speedAvgMbps?.let { "${it}Mbps" } ?: "--"}")
    if (report.schemaVersion >= 2) {
        appendLine("BSSID切换: ${report.roamCount} 次，最长观察窗口 ${report.longestObservationMs?.let { "${it}ms" } ?: "--"}（非精确802.11握手耗时）")
        appendLine("业务恢复: 网关 ${roamingRecoverySummary(report, RoamProbeTarget.GATEWAY)} / 外网 ${roamingRecoverySummary(report, RoamProbeTarget.WAN)}")
        appendLine("全程 Ping 丢包: 网关 ${report.gatewayLossCount}/${report.gatewayAttemptCount} / 外网 ${report.wanLossCount}/${report.wanAttemptCount}")
        appendLine("漫游窗口丢包: 网关 ${report.gatewayRoamLossCount} / 外网 ${report.wanRoamLossCount}")
        appendLine("Network层断开: ${report.networkDisconnectCount} 次；Wi-Fi采样间隔 P95 ${report.wifiGapP95Ms ?: "--"}ms / 最大 ${report.wifiGapMaxMs ?: "--"}ms")
        if (report.impactWindowTruncated) appendLine("窗口证据: BSSID 长时间不可用，部分逐包归属已截断")
    } else {
        appendLine("旧版漫游估算: ${report.roamCount} 次，估算中断 ${report.longestBreakMs?.let { "${it}ms" } ?: "--"}，附近丢包 ${report.lossNearRoam}")
    }
    appendLine("粘AP: ${report.stickyScore}，最高候选差 ${report.bestCandidateGap?.let { "${it}dB" } ?: "--"}")
    appendLine("结论: ${report.conclusion}")
    if (report.events.isNotEmpty()) {
        appendLine("事件:")
        report.events.takeLast(12).forEach { appendLine("- $it") }
    }
}

fun copyRoamingReportToClipboard(ctx: Context, report: RoamingReport) {
    runCatching {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("LabProbe 漫游报告", roamingReportText(report)))
    }
    Toast.makeText(ctx, "漫游报告已复制", Toast.LENGTH_SHORT).show()
}

fun JSONObject.optNullableInt(name: String): Int? = if (has(name) && !isNull(name)) optInt(name) else null
fun JSONObject.optNullableLong(name: String): Long? = if (has(name) && !isNull(name)) optLong(name) else null

fun RoamingReport.toJson(): JSONObject {
    val ev = JSONArray()
    events.take(80).forEach { ev.put(it) }
    val switchArray = JSONArray()
    switches.take(80).forEach { switchArray.put(it.toJson()) }
    val networkArray = JSONArray()
    networkEvents.take(80).forEach { networkArray.put(it) }
    return JSONObject()
        .put("id", id)
        .put("time", time)
        .put("ssid", ssid)
        .put("targetMode", targetMode)
        .put("sampleMode", sampleMode)
        .put("durationSec", durationSec)
        .put("sampleCount", sampleCount)
        .put("gatewayMinMs", gatewayMinMs ?: JSONObject.NULL)
        .put("gatewayMaxMs", gatewayMaxMs ?: JSONObject.NULL)
        .put("gatewayAvgMs", gatewayAvgMs ?: JSONObject.NULL)
        .put("rssiBestDbm", rssiBestDbm ?: JSONObject.NULL)
        .put("rssiWorstDbm", rssiWorstDbm ?: JSONObject.NULL)
        .put("rssiAvgDbm", rssiAvgDbm ?: JSONObject.NULL)
        .put("speedMaxMbps", speedMaxMbps ?: JSONObject.NULL)
        .put("speedMinMbps", speedMinMbps ?: JSONObject.NULL)
        .put("speedAvgMbps", speedAvgMbps ?: JSONObject.NULL)
        .put("roamCount", roamCount)
        .put("longestBreakMs", longestBreakMs ?: JSONObject.NULL)
        .put("lossNearRoam", lossNearRoam)
        .put("stickyScore", stickyScore)
        .put("bestCandidateGap", bestCandidateGap ?: JSONObject.NULL)
        .put("qualityScore", qualityScore)
        .put("qualityLabel", qualityLabel)
        .put("conclusion", conclusion)
        .put("events", ev)
        .put("schemaVersion", schemaVersion)
        .put("durationMs", durationMs)
        .put("longestObservationMs", longestObservationMs ?: JSONObject.NULL)
        .put("gatewayAttemptCount", gatewayAttemptCount)
        .put("gatewayLossCount", gatewayLossCount)
        .put("wanAttemptCount", wanAttemptCount)
        .put("wanLossCount", wanLossCount)
        .put("gatewayRoamLossCount", gatewayRoamLossCount)
        .put("wanRoamLossCount", wanRoamLossCount)
        .put("wanMinMs", wanMinMs ?: JSONObject.NULL)
        .put("wanMaxMs", wanMaxMs ?: JSONObject.NULL)
        .put("wanAvgMs", wanAvgMs ?: JSONObject.NULL)
        .put("gatewayRecoveryMaxMs", gatewayRecoveryMaxMs ?: JSONObject.NULL)
        .put("wanRecoveryMaxMs", wanRecoveryMaxMs ?: JSONObject.NULL)
        .put("networkDisconnectCount", networkDisconnectCount)
        .put("wifiGapP95Ms", wifiGapP95Ms ?: JSONObject.NULL)
        .put("wifiGapMaxMs", wifiGapMaxMs ?: JSONObject.NULL)
        .put("impactWindowTruncated", impactWindowTruncated)
        .put("switches", switchArray)
        .put("networkEvents", networkArray)
}

internal fun buildRoamingReport(
    samples: List<WifiSample>,
    events: List<RoamEvent>,
    quality: RoamQualitySummary,
    targetMode: String,
    sampleMode: String,
    stickyScore: Int,
    switches: List<BssidSwitchEvent> = emptyList(),
    pingAttempts: List<RoamPingAttempt> = emptyList(),
    networkEvents: List<RoamingNetworkLayerEvent> = emptyList(),
    wifiGapP95Ms: Long? = null,
    wifiGapMaxMs: Long? = null,
    wifiSampleCount: Int = samples.size,
    gatewayStats: RoamingProbeStats = RoamingProbeStats(),
    wanStats: RoamingProbeStats = RoamingProbeStats(),
    wifiStats: RoamingWifiStats = RoamingWifiStats(),
    impactWindowTruncated: Boolean = false
): RoamingReport {
    val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
    val rssi = samples.map { it.rssi }.filter { it > -120 }
    val isV2 = samples.any { it.observedAtNanos > 0L }
    val gatewayAttempts = pingAttempts.filter { it.target == RoamProbeTarget.GATEWAY && it.attempted }
    val wanAttempts = pingAttempts.filter { it.target == RoamProbeTarget.WAN && it.attempted }
    val gatewayLatency = gatewayAttempts.mapNotNull { it.latencyMs }
    val wanLatency = wanAttempts.mapNotNull { it.latencyMs }
    fun effectiveStats(stats: RoamingProbeStats, attempts: List<RoamPingAttempt>): RoamingProbeStats {
        if (stats.attemptedCount > 0) return stats
        val successful = attempts.mapNotNull { it.latencyMs }
        return RoamingProbeStats(
            attemptedCount = attempts.size,
            lossCount = attempts.count { it.latencyMs == null },
            successCount = successful.size,
            latencySumMs = successful.sumOf { it.toLong() },
            minLatencyMs = successful.minOrNull(),
            maxLatencyMs = successful.maxOrNull()
        )
    }
    val gatewayAll = effectiveStats(gatewayStats, gatewayAttempts)
    val wanAll = effectiveStats(wanStats, wanAttempts)
    val legacyLatency = samples.mapNotNull { it.latency }
    val lat = if (isV2) gatewayLatency else legacyLatency
    val speeds = samples.map { it.linkMbps }.filter { it > 0 }
    val durationMs = (samples.lastOrNull()?.elapsedMs ?: 0L).coerceAtLeast(0L)
    val duration = if (isV2) ((durationMs + 999L) / 1_000L).toInt().coerceAtLeast(1) else samples.size.coerceAtLeast(1)
    val roamCount = if (isV2) switches.size else events.count { it.title == "AP 切换" }
    val lossNear = if (isV2) switches.sumOf { it.gatewayImpact.lossCount + it.wanImpact.lossCount } else events.filter { it.title == "AP 切换" }.sumOf { e ->
        Regex("""丢包\s*(\d+)""").find(e.detail)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }
    val bestGap = samples.map { it.rssiGapDb }.filter { it > 0 }.maxOrNull()
    val gatewayRecoveryMax = switches.mapNotNull { it.gatewayImpact.recoveryAfterNewBssidMs }.maxOrNull()
    val wanRecoveryMax = switches.mapNotNull { it.wanImpact.recoveryAfterNewBssidMs }.maxOrNull()
    val longestBreak = if (isV2) listOfNotNull(gatewayRecoveryMax, wanRecoveryMax).maxOrNull()?.toInt() else estimateLongestBreakMs(samples)
    val conclusion = when {
        samples.isEmpty() -> "暂无有效样本。"
        roamCount == 0 && stickyScore <= 10 && (quality.lossCount == 0) -> "本次未发生漫游，当前连接稳定。"
        roamCount == 0 && stickyScore > 35 -> "本次未切换 AP，但存在粘 AP 倾向，建议检查 AP 漫游阈值与覆盖重叠。"
        quality.score >= 85 -> "漫游质量优秀，切换过程对业务影响较小。"
        quality.score >= 70 -> "漫游质量良好，存在轻微抖动或少量异常。"
        quality.score >= 55 -> "漫游质量一般，建议结合事件链查看高延迟或丢包位置。"
        else -> "漫游质量较差，存在明显断流、粘 AP 或高延迟问题。"
    }
    return RoamingReport(
        id = System.currentTimeMillis(),
        time = now,
        ssid = samples.lastOrNull()?.ssid?.takeIf { it.isNotBlank() && it != "unknown" } ?: "未知 SSID",
        targetMode = targetMode,
        sampleMode = sampleMode,
        durationSec = duration,
        sampleCount = wifiSampleCount,
        gatewayMinMs = if (isV2) gatewayAll.minLatencyMs else lat.minOrNull(),
        gatewayMaxMs = if (isV2) gatewayAll.maxLatencyMs else lat.maxOrNull(),
        gatewayAvgMs = if (isV2) gatewayAll.takeIf { it.successCount > 0 }?.let { (it.latencySumMs.toDouble() / it.successCount).roundToInt() } else if (lat.isNotEmpty()) lat.average().roundToInt() else null,
        rssiBestDbm = if (isV2) wifiStats.bestRssiDbm ?: rssi.maxOrNull() else rssi.maxOrNull(),
        rssiWorstDbm = if (isV2) wifiStats.worstRssiDbm ?: rssi.minOrNull() else rssi.minOrNull(),
        rssiAvgDbm = if (isV2 && wifiStats.rssiCount > 0) (wifiStats.rssiSumDbm.toDouble() / wifiStats.rssiCount).roundToInt() else if (rssi.isNotEmpty()) rssi.average().roundToInt() else null,
        speedMaxMbps = if (isV2) wifiStats.maxSpeedMbps ?: speeds.maxOrNull() else speeds.maxOrNull(),
        speedMinMbps = if (isV2) wifiStats.minSpeedMbps ?: speeds.minOrNull() else speeds.minOrNull(),
        speedAvgMbps = if (isV2 && wifiStats.speedCount > 0) (wifiStats.speedSumMbps.toDouble() / wifiStats.speedCount).roundToInt() else if (speeds.isNotEmpty()) speeds.average().roundToInt() else null,
        roamCount = roamCount,
        longestBreakMs = longestBreak,
        lossNearRoam = lossNear,
        stickyScore = stickyScore,
        bestCandidateGap = bestGap,
        qualityScore = quality.score,
        qualityLabel = quality.label,
        conclusion = conclusion,
        events = events.takeLast(30).map { "${it.time}  ${it.title}：${it.detail}" },
        schemaVersion = if (isV2) 2 else 1,
        durationMs = if (isV2) durationMs else duration * 1_000L,
        longestObservationMs = switches.maxOfOrNull { it.observationMs },
        gatewayAttemptCount = gatewayAll.attemptedCount,
        gatewayLossCount = gatewayAll.lossCount,
        wanAttemptCount = wanAll.attemptedCount,
        wanLossCount = wanAll.lossCount,
        gatewayRoamLossCount = switches.sumOf { it.gatewayImpact.lossCount },
        wanRoamLossCount = switches.sumOf { it.wanImpact.lossCount },
        wanMinMs = wanAll.minLatencyMs,
        wanMaxMs = wanAll.maxLatencyMs,
        wanAvgMs = wanAll.takeIf { it.successCount > 0 }?.let { (it.latencySumMs.toDouble() / it.successCount).roundToInt() },
        gatewayRecoveryMaxMs = gatewayRecoveryMax,
        wanRecoveryMaxMs = wanRecoveryMax,
        networkDisconnectCount = networkEvents.count { it.kind == "lost" },
        wifiGapP95Ms = wifiGapP95Ms,
        wifiGapMaxMs = wifiGapMaxMs,
        impactWindowTruncated = impactWindowTruncated,
        switches = switches.map {
            RoamingSwitchReport(
                oldBssid = it.oldBssid,
                newBssid = it.newBssid,
                observationMs = it.observationMs,
                gatewayRecoveryMs = it.gatewayImpact.recoveryAfterNewBssidMs,
                wanRecoveryMs = it.wanImpact.recoveryAfterNewBssidMs,
                gatewayLossCount = it.gatewayImpact.lossCount,
                wanLossCount = it.wanImpact.lossCount,
                gatewayImpactState = it.gatewayImpact.state.name,
                wanImpactState = it.wanImpact.state.name
            )
        },
        networkEvents = networkEvents.map { "${it.timeText} ${it.label}" }
    )
}

fun estimateLongestBreakMs(samples: List<WifiSample>): Int? {
    var runStartedAt: Long? = null
    var longest = 0L
    samples.forEach { s ->
        if (s.lost && runStartedAt == null) runStartedAt = s.elapsedMs
        if (!s.lost && runStartedAt != null) {
            longest = maxOf(longest, (s.elapsedMs - runStartedAt!!).coerceAtLeast(0L))
            runStartedAt = null
        }
    }
    runStartedAt?.let { longest = maxOf(longest, ((samples.lastOrNull()?.elapsedMs ?: it) - it).coerceAtLeast(0L)) }
    return longest.takeIf { it > 0L }?.toInt()
}

@Composable
fun RoamingReportHistoryScreen(
    reports: List<RoamingReport>,
    storageKb: Int,
    onBack: () -> Unit,
    onOpen: (RoamingReport) -> Unit,
    onDelete: (Long) -> Unit,
    onClear: () -> Unit
) {
    var expandedIds by remember { mutableStateOf(setOf<Long>()) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) { Icon(Icons.Rounded.ArrowBack, null) }
            Column(Modifier.weight(1f)) {
                Text("漫游历史", fontSize = 22.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                Text("${reports.size}/20 条 · 占用 ${storageKb}KB", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.55f))
            }
            if (reports.isNotEmpty()) TextButton(onClick = onClear) { Text("清空", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        }
        if (reports.isEmpty()) {
            ExpressiveCard("暂无历史", "测试结束后点击保存报告，会在这里保留最近 20 条。", Icons.Rounded.History, Color(0xFF2563EB)) {
                Text("历史记录可折叠、可删除。保存的是结构化摘要，不保存完整原始采样，避免占用过大。", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.62f), lineHeight = 17.sp)
            }
        } else {
            reports.forEach { report ->
                val expanded = expandedIds.contains(report.id)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha=.96f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha=.10f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(report.ssid, fontSize = 14.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${report.time} · ${report.sampleMode} · ${report.sampleCount}样本", fontSize = 10.6.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.54f), maxLines = 1)
                            }
                            Text("${report.qualityScore} ${report.qualityLabel}", fontSize = 12.sp, fontWeight = FontWeight.Black, color = if (report.qualityScore >= 85) Color(0xFF16A34A) else Color(0xFFF59E0B))
                            IconButton(onClick = { expandedIds = if (expanded) expandedIds - report.id else expandedIds + report.id }, modifier = Modifier.size(32.dp)) {
                                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, Modifier.size(18.dp))
                            }
                        }
                        AnimatedVisibility(expanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(report.conclusion, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.68f), lineHeight = 16.sp)
                                Text("${if (report.schemaVersion >= 2) "网关RTT" else "旧版延迟"} ${report.gatewayMinMs?.let { "${it}ms" } ?: "--"}/${report.gatewayMaxMs?.let { "${it}ms" } ?: "--"}/${report.gatewayAvgMs?.let { "${it}ms" } ?: "--"} · RSSI ${report.rssiBestDbm ?: "--"}/${report.rssiWorstDbm ?: "--"}/${report.rssiAvgDbm ?: "--"}dBm · BSSID切换 ${report.roamCount} 次 · 粘AP ${report.stickyScore}", fontSize = 10.8.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.58f), lineHeight = 15.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onOpen(report) }, modifier = Modifier.weight(1f).height(38.dp), shape = RoundedCornerShape(14.dp)) { Text("查看总结", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                                    OutlinedButton(onClick = { onDelete(report.id) }, modifier = Modifier.weight(1f).height(38.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF4444))) { Text("删除", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoamingReportDetailScreen(report: RoamingReport, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) { Icon(Icons.Rounded.ArrowBack, null) }
            Column(Modifier.weight(1f)) {
                Text("测试总结", fontSize = 22.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                Text("${report.ssid} · ${report.time}", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.55f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        ExpressiveCard("总览", "评分 ${report.qualityScore} · ${report.qualityLabel}", Icons.Rounded.FactCheck, Color(0xFF16A34A)) {
            RoamingReportLine("网关延迟", "最小${report.gatewayMinMs?.let { "${it}ms" } ?: "--"} / 最大${report.gatewayMaxMs?.let { "${it}ms" } ?: "--"} / 平均${report.gatewayAvgMs?.let { "${it}ms" } ?: "--"}")
            RoamingReportLine("外网延迟", if (report.schemaVersion >= 2) "最小${report.wanMinMs?.let { "${it}ms" } ?: "--"} / 最大${report.wanMaxMs?.let { "${it}ms" } ?: "--"} / 平均${report.wanAvgMs?.let { "${it}ms" } ?: "--"}" else if (report.targetMode.contains("外网")) "旧版目标延迟未区分网关/外网" else "未启用外网目标")
            RoamingReportLine("信号RSSI", "最强${report.rssiBestDbm?.let { "${it}dBm" } ?: "--"} / 最弱${report.rssiWorstDbm?.let { "${it}dBm" } ?: "--"} / 平均${report.rssiAvgDbm?.let { "${it}dBm" } ?: "--"}")
            RoamingReportLine("协商速率", "最高${report.speedMaxMbps?.let { "${it}Mbps" } ?: "--"} / 最低${report.speedMinMbps?.let { "${it}Mbps" } ?: "--"} / 平均${report.speedAvgMbps?.let { "${it}Mbps" } ?: "--"}")
            if (report.schemaVersion >= 2) {
                RoamingReportLine("BSSID切换观察", "${report.roamCount}次 · 最长窗口${report.longestObservationMs?.let { "${it}ms" } ?: "—"} · 非精确802.11握手耗时")
                RoamingReportLine("Ping业务恢复", "网关${roamingRecoverySummary(report, RoamProbeTarget.GATEWAY)} · 外网${roamingRecoverySummary(report, RoamProbeTarget.WAN)}")
                RoamingReportLine("全程Ping丢包", "网关${report.gatewayLossCount}/${report.gatewayAttemptCount} · 外网${report.wanLossCount}/${report.wanAttemptCount}")
                RoamingReportLine("漫游窗口丢包", "网关${report.gatewayRoamLossCount} · 外网${report.wanRoamLossCount}")
                RoamingReportLine("Network层", "断开${report.networkDisconnectCount}次 · 采样P95 ${report.wifiGapP95Ms ?: "--"}ms / 最大${report.wifiGapMaxMs ?: "--"}ms")
                if (report.impactWindowTruncated) RoamingReportLine("窗口证据", "BSSID 长时间不可用，部分逐包归属已截断")
            } else {
                RoamingReportLine("旧版漫游估算", "${report.roamCount}次 · 估算中断${report.longestBreakMs?.let { "${it}ms" } ?: "—"} · 附近丢包${report.lossNearRoam}")
            }
            RoamingReportLine("粘AP分析", "Sticky ${report.stickyScore} · 最高候选差${report.bestCandidateGap?.let { "${it}dB" } ?: "--"}")
            Text(report.conclusion, fontSize = 12.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.72f), lineHeight = 17.sp)
        }
        ExpressiveCard("事件链", "最多显示最近 30 条关键事件", Icons.Rounded.Timeline, LabV2.Cyan) {
            if (report.events.isEmpty()) Text("暂无事件。", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.60f))
            report.events.forEach { line ->
                Text(line, fontSize = 10.8.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.66f), lineHeight = 15.sp)
            }
        }
    }
}

@Composable
fun RoamingReportLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(label, Modifier.width(72.dp), fontSize = 11.3.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.62f))
        Text(value, Modifier.weight(1f), fontSize = 12.4.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface, lineHeight = 17.sp)
    }
}

fun calculateStickyScore(samples: List<WifiSample>, weakThreshold: Int, candidateGap: Int): Int {
    val valid = samples.filter { it.rssi > -120 && it.bssid.isNotBlank() && it.bssid != "02:00:00:00:00:00" }
    if (valid.size < 3) return 0
    var stickyMs = 0L
    var weakMs = 0L
    valid.zipWithNext().forEach { (current, next) ->
        val duration = (next.elapsedMs - current.elapsedMs).coerceIn(0L, 2_000L)
        if (current.rssi <= weakThreshold) {
            weakMs += duration
            if (current.rssiGapDb >= candidateGap && current.candidateBssid.isNotBlank()) stickyMs += duration
        }
    }
    return if (weakMs <= 0L) 0 else ((stickyMs * 100.0 / weakMs).roundToInt()).coerceIn(0, 100)
}

private fun roamingUiSamples(snapshot: RoamingSessionSnapshot, targetMode: String): List<WifiSample> {
    if (snapshot.displayWifi.isEmpty()) return emptyList()
    val attempts = snapshot.pingAttempts.filter { it.attempted }.sortedBy { it.completedAtNanos }
    return snapshot.displayWifi.mapIndexed { index, observation ->
        val previousNanos = snapshot.displayWifi.getOrNull(index - 1)?.observedAtNanos ?: Long.MIN_VALUE
        fun latestAttempt(target: RoamProbeTarget): RoamPingAttempt? = attempts.lastOrNull {
            it.target == target && it.completedAtNanos > previousNanos && it.completedAtNanos <= observation.observedAtNanos
        }
        val gateway = latestAttempt(RoamProbeTarget.GATEWAY)
        val wan = latestAttempt(RoamProbeTarget.WAN)
        val selectedLatency = when (targetMode) {
            "仅外网" -> wan?.latencyMs
            else -> gateway?.latencyMs ?: wan?.latencyMs
        }
        val selectedLost = when (targetMode) {
            "仅外网" -> wan?.latencyMs == null && wan != null
            "仅路由器" -> gateway?.latencyMs == null && gateway != null
            else -> (gateway?.latencyMs == null && gateway != null) || (wan?.latencyMs == null && wan != null)
        }
        val candidateRssi = observation.candidate.rssi ?: -127
        val rssi = observation.rssi ?: -127
        val gap = if (candidateRssi > -120 && rssi > -120) candidateRssi - rssi else 0
        WifiSample(
            time = observation.wallTimeText,
            ssid = observation.ssid,
            bssid = observation.bssid.orEmpty(),
            rssi = rssi,
            latency = selectedLatency,
            lost = selectedLost,
            elapsedMs = observation.elapsedMs,
            observedAtNanos = observation.observedAtNanos,
            gatewayLatency = gateway?.latencyMs,
            wanLatency = wan?.latencyMs,
            gatewayLost = gateway != null && gateway.latencyMs == null,
            wanLost = wan != null && wan.latencyMs == null,
            linkMbps = observation.linkMbps ?: 0,
            frequencyMHz = observation.frequencyMhz ?: 0,
            txMbps = observation.txMbps ?: 0,
            rxMbps = observation.rxMbps ?: 0,
            candidateBssid = observation.candidate.bssid.orEmpty(),
            candidateRssi = candidateRssi,
            sameSsidApCount = observation.candidate.sameSsidCount,
            rssiGapDb = gap.coerceAtLeast(0),
            stickyCandidate = observation.candidate.bssid != null && gap >= 10
        )
    }
}

private fun candidateDisplayText(current: RoamWifiObservation?, candidate: RoamCandidateSnapshot): String {
    val bssid = candidate.bssid ?: return candidate.status
    val gap = if (candidate.rssi != null && current?.rssi != null) candidate.rssi - current.rssi else null
    val age = candidate.resultAgeMs?.let { " · 缓存${it}ms" }.orEmpty()
    val gapText = gap?.let { " · 强${it}dB" }.orEmpty()
    return "候选 AP：${candidate.sameSsidCount}个 · ${bssid.takeLast(8)} · ${candidate.rssi ?: "--"}dBm$gapText$age"
}

private fun roamImpactText(impact: com.labprobe.app.roaming.RoamTargetImpact): String = when (impact.state) {
    RoamImpactState.NOT_MONITORED -> "未监测"
    RoamImpactState.INSUFFICIENT_EVIDENCE -> "证据不足"
    RoamImpactState.NO_OUTAGE_OBSERVED -> "未观察到中断"
    RoamImpactState.PENDING -> "等待恢复"
    RoamImpactState.RECOVERED -> "恢复${impact.recoveryAfterNewBssidMs ?: 0}ms/丢包${impact.lossCount}"
    RoamImpactState.UNRECOVERED -> "未恢复/丢包${impact.lossCount}"
}

private fun roamingRecoverySummary(report: RoamingReport, target: RoamProbeTarget): String {
    val disabled = when (target) {
        RoamProbeTarget.GATEWAY -> report.targetMode == "仅外网"
        RoamProbeTarget.WAN -> report.targetMode == "仅路由器"
    }
    if (disabled) return "未监测"
    if (report.switches.isEmpty()) return if (report.roamCount == 0) "无BSSID切换" else "旧记录未区分"
    val states = report.switches.map {
        if (target == RoamProbeTarget.GATEWAY) it.gatewayImpactState else it.wanImpactState
    }
    val unrecovered = states.count { it == RoamImpactState.UNRECOVERED.name }
    if (unrecovered > 0) return "未恢复${if (unrecovered > 1) "${unrecovered}次" else ""}"
    if (states.any { it == RoamImpactState.PENDING.name }) return "等待恢复"
    val recovery = if (target == RoamProbeTarget.GATEWAY) report.gatewayRecoveryMaxMs else report.wanRecoveryMaxMs
    if (states.any { it == RoamImpactState.RECOVERED.name }) return recovery?.let { "最长${it}ms" } ?: "已恢复"
    if (states.any { it == RoamImpactState.INSUFFICIENT_EVIDENCE.name }) return "证据不足"
    if (states.any { it == RoamImpactState.NO_OUTAGE_OBSERVED.name }) return "未观察到中断"
    return "未监测"
}

private fun buildProductionRoamingEventChain(
    samples: List<WifiSample>,
    switches: List<BssidSwitchEvent>,
    networkEvents: List<RoamingNetworkLayerEvent>,
    weakThreshold: Int,
    candidateGap: Int,
    stickyDurationMs: Long,
    highLatencyMs: Int,
    lossTrigger: Int
): List<RoamEvent> {
    val base = buildRoamingEventChain(samples, weakThreshold, candidateGap, stickyDurationMs, highLatencyMs, lossTrigger)
        .filterNot { it.title == "AP 切换" || it.title == "Wi-Fi 切换" }
    fun indexFor(nanos: Long): Int = samples.indices.minByOrNull { index ->
        kotlin.math.abs(samples[index].observedAtNanos - nanos)
    } ?: 0
    val switchRows = switches.map { event ->
        val oldRadio = "${wifiBandOf(event.oldFrequencyMhz ?: 0)}/${event.oldRssi?.let { "${it}dBm" } ?: "--"}"
        val newRadio = "${wifiBandOf(event.newFrequencyMhz ?: 0)}/${event.newRssi?.let { "${it}dBm" } ?: "--"}"
        RoamEvent(
            index = indexFor(event.newObservedAtNanos),
            time = samples.getOrNull(indexFor(event.newObservedAtNanos))?.time ?: "",
            title = "BSSID 切换",
            detail = "${event.oldBssid.takeLast(8)} → ${event.newBssid.takeLast(8)} · 观察窗口 ${event.observationMs}ms（非802.11握手耗时）\n$oldRadio → $newRadio · 网关${roamImpactText(event.gatewayImpact)} · 外网${roamImpactText(event.wanImpact)}",
            level = if (event.gatewayImpact.lossCount + event.wanImpact.lossCount > 0) "warn" else "good"
        )
    }
    val networkRows = networkEvents.map { event ->
        RoamEvent(
            index = samples.indexOfFirst { it.elapsedMs >= event.elapsedMs }.takeIf { it >= 0 } ?: samples.lastIndex.coerceAtLeast(0),
            time = event.timeText,
            title = "Network层事件",
            detail = event.label,
            level = if (event.kind == "lost") "bad" else "info"
        )
    }
    return (base + switchRows + networkRows)
        .sortedWith(compareBy<RoamEvent> { it.index }.thenBy { it.time })
        .distinctBy { "${it.index}-${it.title}-${it.detail}" }
        .takeLast(80)
}

fun buildRoamingEventChain(samples: List<WifiSample>, weakThreshold: Int, candidateGap: Int, stickyDurationMs: Long, highLatencyMs: Int, lossTrigger: Int): List<RoamEvent> {
    if (samples.isEmpty()) return emptyList()
    val events = mutableListOf<RoamEvent>()
    var weakRun = 0
    var stickyStartedAtMs: Long? = null
    var stickyEventEmitted = false
    var lossRun = 0
    var lastBssid = ""
    var lastSsid = ""
    samples.forEachIndexed { idx, s ->
        val validBssid = s.bssid.isNotBlank() && s.bssid != "02:00:00:00:00:00"
        val weak = s.rssi > -120 && s.rssi <= weakThreshold
        val hasCandidate = s.candidateBssid.isNotBlank() && s.rssiGapDb >= candidateGap
        weakRun = if (weak) weakRun + 1 else 0
        val stickyNow = weak && hasCandidate && validBssid && s.candidateBssid != s.bssid
        if (stickyNow) {
            if (stickyStartedAtMs == null) stickyStartedAtMs = s.elapsedMs
        } else {
            stickyStartedAtMs = null
            stickyEventEmitted = false
        }
        lossRun = if (s.lost) lossRun + 1 else 0
        if (weakRun == 1) {
            events += RoamEvent(idx, s.time, "弱信号观察", "当前 RSSI ${s.rssi}dBm，低于阈值 ${weakThreshold}dBm", "warn")
        }
        if (stickyNow && stickyStartedAtMs == s.elapsedMs) {
            events += RoamEvent(idx, s.time, "发现更强候选 AP", "${s.candidateBssid.takeLast(8)} · ${s.candidateRssi}dBm，比当前强 ${s.rssiGapDb}dB", "info")
        }
        val stickyElapsedMs = stickyStartedAtMs?.let { (s.elapsedMs - it).coerceAtLeast(0L) } ?: 0L
        if (stickyNow && !stickyEventEmitted && stickyElapsedMs >= stickyDurationMs.coerceAtLeast(1L)) {
            events += RoamEvent(idx, s.time, "疑似粘 AP", "持续 ${String.format(Locale.US, "%.1f", stickyElapsedMs / 1000.0)}s 存在更强候选 AP，但仍停留在 ${s.bssid.takeLast(8)}", "bad")
            stickyEventEmitted = true
        }
        if (validBssid && lastBssid.isNotBlank() && lastSsid.isNotBlank() && s.ssid != lastSsid) {
            val lossNear = samples.subList((idx - 3).coerceAtLeast(0), (idx + 2).coerceAtMost(samples.size)).count { it.lost }
            val latency = s.latency?.let { " · 当次 Ping RTT ${it}ms" } ?: " · 当次无 Ping 响应"
            events += RoamEvent(
                idx,
                s.time,
                "Wi-Fi 切换",
                "${lastSsid.ifBlank { "未知" }} → ${s.ssid.ifBlank { "未知" }}\n${lastBssid.takeLast(8)} → ${s.bssid.takeLast(8)}\n${latency.removePrefix(" · ")} · 丢包 $lossNear",
                if (lossNear == 0) "info" else "warn"
            )
        } else if (validBssid && lastBssid.isNotBlank() && s.ssid == lastSsid && s.bssid != lastBssid) {
            val lossNear = samples.subList((idx - 2).coerceAtLeast(0), (idx + 1).coerceAtMost(samples.size)).count { it.lost }
            val latency = s.latency?.let { " · 当次 Ping RTT ${it}ms" } ?: " · 当次无 Ping 响应"
            events += RoamEvent(idx, s.time, "AP 切换", "${lastBssid.takeLast(8)} → ${s.bssid.takeLast(8)}$latency · 丢包 $lossNear", if (lossNear == 0) "good" else "warn")
        }
        if (s.latency != null && s.latency > highLatencyMs) {
            events += RoamEvent(idx, s.time, "高延迟", "${s.latency}ms，高于阈值 ${highLatencyMs}ms", "warn")
        }
        if (lossRun == lossTrigger.coerceAtLeast(1)) {
            events += RoamEvent(idx, s.time, "连续丢包", "连续 ${lossTrigger} 个采样未收到响应，疑似业务中断", "bad")
        }
        if (!s.lost && lossRun == 0 && idx > 0 && samples[idx - 1].lost) {
            events += RoamEvent(idx, s.time, "Ping 恢复", "延迟 ${s.latency ?: 0}ms，网络业务恢复", "good")
        }
        if (validBssid) {
            lastBssid = s.bssid
            lastSsid = s.ssid
        }
    }
    return events.distinctBy { "${it.index}-${it.title}-${it.detail}" }.takeLast(80)
}

internal fun buildRoamingQuality(
    samples: List<WifiSample>,
    events: List<RoamEvent>,
    stickyScore: Int,
    targetMode: String? = null,
    pingAttempts: List<RoamPingAttempt> = emptyList(),
    gatewayStats: RoamingProbeStats = RoamingProbeStats(),
    wanStats: RoamingProbeStats = RoamingProbeStats()
): RoamQualitySummary {
    val selectedAttempts = pingAttempts.filter { attempt ->
        attempt.attempted && when (targetMode) {
            "仅路由器" -> attempt.target == RoamProbeTarget.GATEWAY
            "仅外网" -> attempt.target == RoamProbeTarget.WAN
            else -> true
        }
    }
    val hasStructuredPings = pingAttempts.isNotEmpty() || samples.any { it.observedAtNanos > 0L }
    val latencies = if (hasStructuredPings) selectedAttempts.mapNotNull { it.latencyMs } else samples.mapNotNull { it.latency }
    val selectedStats = when (targetMode) {
        "仅路由器" -> listOf(gatewayStats)
        "仅外网" -> listOf(wanStats)
        else -> listOf(gatewayStats, wanStats)
    }
    val aggregateAttempts = selectedStats.sumOf { it.attemptedCount }
    val aggregateSuccesses = selectedStats.sumOf { it.successCount }
    val aggregateLatencySum = selectedStats.sumOf { it.latencySumMs }
    val useAggregate = aggregateAttempts > 0
    val avg = if (useAggregate && aggregateSuccesses > 0) (aggregateLatencySum.toDouble() / aggregateSuccesses).roundToInt()
        else if (latencies.isNotEmpty()) latencies.average().roundToInt() else null
    val worst = if (useAggregate) selectedStats.mapNotNull { it.maxLatencyMs }.maxOrNull() else latencies.maxOrNull()
    val loss = if (useAggregate) selectedStats.sumOf { it.lossCount }
        else if (hasStructuredPings) selectedAttempts.count { it.latencyMs == null } else samples.count { it.lost }
    val roam = events.count { it.title == "AP 切换" || it.title == "BSSID 切换" }
    val high = events.count { it.title == "高延迟" }
    val stickyEvents = events.count { it.title.contains("粘") }
    val lossDenominator = if (useAggregate) aggregateAttempts else if (hasStructuredPings) selectedAttempts.size else samples.size
    val lossRate = if (lossDenominator == 0) 0.0 else loss * 100.0 / lossDenominator
    var score = 100
    score -= (lossRate * 2.2).roundToInt()
    score -= (high * 4)
    score -= (stickyScore / 5)
    score -= stickyEvents * 8
    worst?.let { if (it > 1000) score -= 22 else if (it > 500) score -= 14 else if (it > 150) score -= 6 }
    score = score.coerceIn(0, 100)
    val label = when {
        score >= 85 -> "优秀"
        score >= 70 -> "良好"
        score >= 55 -> "一般"
        else -> "较差"
    }
    val detail = "漫游 ${roam} 次 · 平均 ${avg?.let { "${it}ms" } ?: "--"} · 最高 ${worst?.let { "${it}ms" } ?: "--"} · 丢包 $loss/$lossDenominator · 粘AP $stickyScore"
    return RoamQualitySummary(score, label, detail, avg, worst, loss, roam, stickyScore)
}

fun niceLatencyMax(v: Int): Int = when {
    v <= 30 -> 30
    v <= 60 -> 60
    v <= 120 -> 120
    v <= 300 -> 300
    v <= 600 -> 600
    v <= 1000 -> 1000
    else -> ((v + 499) / 500) * 500
}

fun niceSpeedMax(v: Double): Double = when {
    v <= 10.0 -> 10.0
    v <= 50.0 -> 50.0
    v <= 100.0 -> 100.0
    v <= 300.0 -> 300.0
    v <= 1000.0 -> 1000.0
    else -> 2000.0
}


@Composable
fun SmallSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val bg by animateColorAsState(if (checked) Color(0xFF2563EB) else Color(0xFFE2E8F0), label = "small-switch-bg")
    val knobOffset by animateFloatAsState(if (checked) 18f else 0f, label = "small-switch-knob")
    Box(
        Modifier
            .size(width = 42.dp, height = 24.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(bg)
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp)
    ) {
        Box(
            Modifier
                .size(18.dp)
                .graphicsLayer { translationX = knobOffset }
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun DnsTool(prefs: AppPrefs) {
    var domain by remember { mutableStateOf(prefs.dnsDomain) }
    var dns1 by remember { mutableStateOf(prefs.dns1) }
    var dns2 by remember { mutableStateOf(prefs.dns2) }
    var type by remember { mutableStateOf(prefs.dnsRecord) }
    var useSystem by remember { mutableStateOf(prefs.dnsUseSystem) }
    var result by remember { mutableStateOf<List<DnsRecord>>(emptyList()) }
    var history by remember { mutableStateOf(prefs.dnsQueryHistory()) }
    var msg by remember { mutableStateOf("等待解析") }
    val scope = rememberCoroutineScope(); val ctx = LocalContext.current
    val localDns = remember { getLocalDnsServers(ctx) }.ifEmpty { listOf("系统 DNS") }
    ExpressiveCard("查询配置", "双 DNS 备选，A / AAAA / CNAME / TXT 解析与运营商识别。", Icons.Rounded.Dns, Color(0xFF2563EB)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("本机DNS", fontSize = 12.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.70f))
            Spacer(Modifier.width(8.dp))
            SmallSwitch(checked = useSystem, onCheckedChange = { useSystem = it; prefs.dnsUseSystem = it })
            Spacer(Modifier.width(8.dp))
            Text(if (useSystem) "使用系统解析" else "使用自定义DNS", fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.58f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TinyInfoParam("本机DNS", localDns.joinToString(" / "), Icons.Rounded.Info, Color(0xFF2563EB))
        CompactIconHistoryInput("域名", "输入域名", domain, { domain = it; prefs.dnsDomain = it }, "dns_domain", prefs, Icons.Rounded.Dns)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamSelectIcon("记录", type, listOf("A", "AAAA", "CNAME", "TXT", "ALL"), { type = it; prefs.dnsRecord = it }, Icons.Rounded.FilterAlt, Modifier.weight(1f))
            if (type == "CNAME" || type == "TXT") {
                TinyInfoParam("类型", if (type == "CNAME") "别名记录" else "文本记录", Icons.Rounded.Info, Color(0xFF2563EB), Modifier.weight(1f))
            } else {
                TinyParamSelectIcon("策略", if (type == "AAAA") "优先AAAA" else if (type == "A") "优先A" else "自动", listOf("自动", "优先AAAA", "优先A"), { v -> type = when(v){"优先AAAA" -> "AAAA"; "优先A" -> "A"; else -> "ALL"}; prefs.dnsRecord = type }, Icons.Rounded.Public, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyHistoryParamInputIcon("DNS1", "223.5.5.5", dns1, { dns1 = it; prefs.dns1 = it }, "dns1", prefs, Icons.Rounded.Storage, KeyboardType.Text, Modifier.weight(1f))
            TinyHistoryParamInputIcon("DNS2", "8.8.8.8", dns2, { dns2 = it; prefs.dns2 = it }, "dns2", prefs, Icons.Rounded.Storage, KeyboardType.Text, Modifier.weight(1f))
        }
        PillButton("查询 DNS", Icons.Rounded.Search, accent = Color(0xFF2563EB)) {
            scope.launch {
                val target = domain.trim()
                if (target.isBlank()) { msg = "请输入域名"; return@launch }
                msg = "查询中..."; prefs.addHistory("dns_domain", target); prefs.addHistory("dns1", dns1); prefs.addHistory("dns2", dns2)
                val records = dnsLookup(
                    target,
                    if (useSystem) "system" else dns1,
                    if (useSystem) "system" else dns2,
                    type,
                    prefs,
                    systemServers = if (useSystem) localDns.filter { it != "系统 DNS" } else emptyList()
                )
                result = records
                if (records.none { it.value.startsWith("无记录") || it.value.startsWith("系统DNS 不支持") }) {
                    prefs.addDnsQueryHistory(target, records)
                    history = prefs.dnsQueryHistory()
                }
                msg = records.firstOrNull { it.value.startsWith("无记录") || it.value.startsWith("系统DNS 不支持") }?.value
                    ?: "完成：${records.size} 条"
            }
        }
    }
    ExpressiveCard("查询结果", msg, Icons.Rounded.TravelExplore, Color(0xFF06B6D4)) { if (result.isEmpty()) Text("暂无结果", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.55f)); result.forEach { r -> DnsResultRow(r) { copy(ctx, r.value) } } }
    if (history.isNotEmpty()) {
        ExpressiveCard("查询记录", "最多保存 10 条，结果相同自动丢弃。", Icons.Rounded.History, LabV2.Cyan) {
            history.forEach { h -> DnsHistoryRow(h) { copy(ctx, h.summary) } }
            TextButton(onClick = { prefs.clearDnsQueryHistory(); history = emptyList() }) { Text("清空查询记录", fontSize = 12.sp) }
        }
    }
}

@Composable
fun DnsHistoryRow(h: DnsQueryHistory, onCopy: () -> Unit) {
    fun legacyLines(summary: String): List<String> {
        val clean = summary.replace(" · ", " ").trim()
        if (clean.contains("\n")) return clean.split("\n").map { it.trim() }.filter { it.isNotBlank() }
        val aaaaAt = clean.indexOf("AAAA ")
        val lines = mutableListOf<String>()
        if (clean.startsWith("A ")) {
            val a = if (aaaaAt > 0) clean.substring(0, aaaaAt).trim() else clean
            if (a.isNotBlank()) lines += a
        }
        if (aaaaAt >= 0) lines += clean.substring(aaaaAt).trim()
        if (lines.isEmpty()) lines += clean
        return lines
    }
    val lines = legacyLines(h.summary).take(4)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .10f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).clickable { onCopy() }
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(h.time, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f), maxLines = 1)
                Spacer(Modifier.weight(1f))
                Text(h.domain, fontSize = 12.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
            }
            lines.forEach { line ->
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    Text(line, fontSize = 12.3.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .82f), maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun DnsResultRow(r: DnsRecord, onCopy: () -> Unit) {
    Surface(shape = RoundedCornerShape(17.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .06f), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).clickable { onCopy() }) {
        Column(Modifier.padding(11.dp)) {
            Text("${r.value} (${r.type})", fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOf(r.operator, r.source).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private data class ProbeStatusVisual(
    val label: String,
    val color: Color,
    val bg: Color,
    val border: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
fun ProbeResultCard(
    resultText: String,
    probing: Boolean,
    isUdp: Boolean = false,
    onRetry: (() -> Unit)? = null
) {
    val ctx = LocalContext.current
    if (probing) {
        Surface(
            shape = LabCoreSurface.CardShape,
            color = LabCoreSurface.Card,
            border = BorderStroke(1.dp, LabCoreSurface.Border),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.2.dp,
                    color = if (isUdp) Color(0xFF06B6D4) else Color(0xFF0EA5E9)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    if (isUdp) "正在发送 UDP 探测并等待回包..." else "正在进行 TCP 三次握手测试...",
                    style = LabTypography.Body,
                    color = LabV2.Ink
                )
            }
        }
        return
    }

    if (resultText == "等待检测" || resultText == "等待探测") {
        Surface(
            shape = LabCoreSurface.CardShape,
            color = LabCoreSurface.Card,
            border = BorderStroke(1.dp, LabCoreSurface.Border),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    if (isUdp) Icons.Rounded.TravelExplore else Icons.Rounded.Route,
                    null,
                    tint = LabV2.InkMuted.copy(alpha = 0.5f),
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    if (isUdp) "点击上方「开始 UDP 探测」测试协议通路" else "点击上方「开始 TCP 测试」检测端口连通性",
                    style = LabTypography.Supporting,
                    color = LabV2.InkMuted
                )
            }
        }
        return
    }

    val lines = resultText.lines().map { it.trim() }.filter { it.isNotBlank() }
    val firstLine = lines.firstOrNull().orEmpty()
    val isOpen = firstLine == "OPEN" || firstLine.startsWith("UDP RESPONSE")
    val isClosed = firstLine.startsWith("UDP CLOSED") || (firstLine == "FAILED" && resultText.contains("连接拒绝"))
    val isTimeout = firstLine.startsWith("UDP NO RESPONSE") || (firstLine == "FAILED" && resultText.contains("超时"))

    val visual = when {
        isOpen -> ProbeStatusVisual("端口开放 · 通信正常", Color(0xFF15803D), Color(0xFFDCFCE7), Color(0xFF86EFAC), Icons.Rounded.CheckCircle)
        isClosed -> ProbeStatusVisual("连接拒绝 · 端口关闭", Color(0xFFB91C1C), Color(0xFFFEE2E2), Color(0xFFFCA5A5), Icons.Rounded.Close)
        isTimeout -> ProbeStatusVisual(if (isUdp) "无响应 · 可能被过滤" else "连接超时 · 握手失败", Color(0xFFB45309), Color(0xFFFEF3C7), Color(0xFFFCD34D), Icons.Rounded.HourglassEmpty)
        else -> ProbeStatusVisual("检测未完成 / 解析失败", Color(0xFF475569), Color(0xFFF1F5F9), Color(0xFFCBD5E1), Icons.Rounded.Info)
    }

    val latencyMatch = Regex("耗时\\s*(\\d+ms)").find(resultText)
    val latency = latencyMatch?.groupValues?.getOrNull(1)
    val targetLine = lines.getOrNull(1)

    Surface(
        shape = LabCoreSurface.CardShape,
        color = LabCoreSurface.Card,
        border = BorderStroke(1.dp, visual.border),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header status banner
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = visual.bg,
                    border = BorderStroke(1.dp, visual.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(visual.icon, null, tint = visual.color, modifier = Modifier.size(15.dp))
                        Text(visual.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = visual.color)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (latency != null) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = LabCoreSurface.Inner,
                        border = BorderStroke(1.dp, LabCoreSurface.Border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("⚡ $latency", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (isOpen) Color(0xFF0D9488) else LabV2.InkMuted)
                        }
                    }
                }
            }

            // Target Info Box
            if (!targetLine.isNullOrBlank()) {
                Surface(
                    shape = LabCoreSurface.InnerShape,
                    color = LabCoreSurface.Inner,
                    border = BorderStroke(1.dp, LabCoreSurface.Border.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("目标与路由路径", style = LabTypography.Caption, color = LabV2.InkMuted)
                        Text(targetLine, style = LabTypography.Body, fontWeight = FontWeight.SemiBold, color = LabV2.Ink)
                    }
                }
            }

            // Diagnostic notes & logs
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                lines.drop(2).forEach { line ->
                    if (line.startsWith("说明：") || line.startsWith("STUN 识别") || line.startsWith("DNS 响应") || line.startsWith("NTP 层级")) {
                        Text(line, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LabV2.Ink, lineHeight = 16.sp)
                    } else {
                        Text(line, fontSize = 11.5.sp, color = LabV2.InkMuted, lineHeight = 15.sp)
                    }
                }
            }

            // Action Row: Copy Result & Retry
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { copy(ctx, resultText); toast(ctx, "已复制测试结果") },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LabCoreSurface.Border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    modifier = Modifier.weight(1f).height(36.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, tint = LabV2.Ink, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("复制结果", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LabV2.Ink)
                }
                if (onRetry != null) {
                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, LabCoreSurface.Border),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, null, tint = LabV2.Ink, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("再次测试", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LabV2.Ink)
                    }
                }
            }
        }
    }
}

@Composable
fun TcpTool(prefs: AppPrefs) {
    var host by remember { mutableStateOf(prefs.tcpHost) }
    var port by remember { mutableStateOf(prefs.tcpPort) }
    var timeout by remember { mutableStateOf(prefs.tcpTimeout) }
    var ipMode by remember { mutableStateOf("自动") }
    var result by remember { mutableStateOf("等待检测") }
    var probing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun triggerProbe() {
        if (probing) return
        val (cleanHost, extPort) = cleanProbeHost(host)
        if (extPort != null) {
            port = extPort.toString()
            prefs.tcpPort = port
        }
        if (cleanHost.isNotBlank() && cleanHost != host) {
            host = cleanHost
            prefs.tcpHost = host
        }
        probing = true
        scope.launch {
            prefs.addHistory("port_host", host)
            prefs.addHistory("port_port", port)
            result = tcpProbeSmart(host, port.toIntOrNull() ?: 80, timeout.toIntOrNull() ?: 1000, prefs.dns1, prefs.dns2, ipMode)
            probing = false
        }
    }

    ExpressiveCard("TCP 配置", "TCP Connect，等同 telnet / nc 端口连通性。", Icons.Rounded.SettingsEthernet, Color(0xFF0EA5E9)) {
        CompactIconHistoryInput("主机", "example.com / 240e::1", host, {
            val (cHost, cPort) = cleanProbeHost(it)
            host = it
            prefs.tcpHost = it
            if (cPort != null) {
                port = cPort.toString()
                prefs.tcpPort = port
            }
        }, "port_host", prefs, Icons.Rounded.Dns)

        // Quick Port Selection Chips
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("常用端口预设", style = LabTypography.Caption, color = LabV2.InkMuted)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "80 Web", "443 HTTPS", "22 SSH", "8080 备用",
                    "3389 RDP", "445 SMB", "5000 群晖", "5244 AList", "8096 Emby"
                ).forEach { item ->
                    val pNum = item.substringBefore(' ')
                    val isSelected = port == pNum
                    Surface(
                        onClick = { port = pNum; prefs.tcpPort = port },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) Color(0xFF0EA5E9).copy(alpha = 0.14f) else LabCoreSurface.Inner,
                        border = BorderStroke(1.dp, if (isSelected) Color(0xFF0EA5E9) else LabCoreSurface.Border)
                    ) {
                        Text(
                            item,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color(0xFF0284C7) else LabV2.Ink
                        )
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamInputIcon("端口", port, { port = it; prefs.tcpPort = it }, Icons.Rounded.SettingsEthernet, KeyboardType.Number, Modifier.weight(1f))
            TinyParamInputIcon("超时(ms)", timeout, { timeout = it; prefs.tcpTimeout = it }, Icons.Rounded.HourglassEmpty, KeyboardType.Number, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamSelectIcon("IP策略", ipMode, listOf("自动", "IPv6优先", "IPv4优先", "仅IPv6", "仅IPv4"), { ipMode = it }, Icons.Rounded.Router, Modifier.weight(1f))
            TinyInfoParam("协议", "TCP握手 (SYN+ACK)", Icons.Rounded.Info, Color(0xFF0EA5E9), Modifier.weight(1f))
        }
        PillButton(
            text = if (probing) "正在测试 TCP 连通性..." else "开始 TCP 测试",
            icon = if (probing) null else Icons.Rounded.Power,
            enabled = !probing && host.isNotBlank(),
            accent = Color(0xFF0EA5E9)
        ) {
            triggerProbe()
        }
    }

    ExpressiveCard("TCP 结果", "连接成功 / 拒绝 / 超时", Icons.Rounded.Route, Color(0xFF2563EB)) {
        ProbeResultCard(resultText = result, probing = probing, isUdp = false, onRetry = { triggerProbe() })
    }
}

data class UdpTemplateSpec(val name: String, val host: String, val port: String, val note: String)

fun udpTemplateSpec(name: String, routerExitIpv4: String = ""): UdpTemplateSpec {
    val exitIp = routerExitIpv4.trim().ifBlank { "1.1.1.1" }
    return when (name) {
        "DNS 查询" -> UdpTemplateSpec("DNS 查询", "223.5.5.5", "53", "发送标准 DNS Query，适合测试 UDP 53。")
        "NTP 请求" -> UdpTemplateSpec("NTP 请求", "ntp.aliyun.com", "123", "发送 NTP 请求，适合测试时间服务器 UDP 123。")
        "WireGuard 握手" -> UdpTemplateSpec("WireGuard 握手", exitIp, "51820", "发送 WireGuard 握手探测包，适合测试 VPN UDP。")
        "HTTP/3 QUIC" -> UdpTemplateSpec("HTTP/3 QUIC", "www.qq.com", "443", "发送 QUIC Initial 探测，测试 HTTP/3 UDP 443。")
        "UDP 空包" -> UdpTemplateSpec("UDP 空包", exitIp, "443", "只发送空 UDP 包；无响应不代表关闭。")
        else -> UdpTemplateSpec("STUN Binding", "stun.voip.aebc.com", "3478", "发送 STUN Binding Request，适合测试 STUN/UDP 映射。")
    }
}

@Composable
fun UdpTool(prefs: AppPrefs, routerExitIpv4: String = "") {
    val effectiveExitIp = routerExitIpv4.ifBlank { prefs.routerExitIpv4 }
    var host by remember {
        val initial = prefs.udpHost
        mutableStateOf(
            if (initial == "cloudflare.com") "www.qq.com"
            else if (initial == "1.1.1.1" && effectiveExitIp.isNotBlank()) effectiveExitIp
            else initial
        )
    }
    var port by remember { mutableStateOf(prefs.udpPort) }
    var timeout by remember { mutableStateOf(prefs.udpTimeout) }
    var template by remember { mutableStateOf(prefs.udpTemplate) }
    var ipMode by remember { mutableStateOf(prefs.udpIpMode) }
    var result by remember { mutableStateOf("等待探测") }
    var probing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun applyUdpTemplate(name: String) {
        val spec = udpTemplateSpec(name, effectiveExitIp)
        template = spec.name
        host = spec.host
        port = spec.port
        prefs.udpTemplate = spec.name
        prefs.udpHost = spec.host
        prefs.udpPort = spec.port
    }

    fun triggerProbe() {
        if (probing) return
        val (cleanHost, extPort) = cleanProbeHost(host)
        if (extPort != null) {
            port = extPort.toString()
            prefs.udpPort = port
        }
        if (cleanHost.isNotBlank() && cleanHost != host) {
            host = cleanHost
            prefs.udpHost = host
        }
        probing = true
        scope.launch {
            prefs.addHistory("udp_host", host)
            prefs.addHistory("udp_port", port)
            result = udpProbeSmart(host, port.toIntOrNull() ?: 3478, timeout.toIntOrNull() ?: 1000, prefs.dns1, prefs.dns2, ipMode, template)
            probing = false
        }
    }

    ExpressiveCard(
        "UDP 配置",
        "切换模板会自动填入默认目标与端口。",
        Icons.Rounded.SyncAlt,
        Color(0xFF06B6D4),
        headerAction = {
            IconButton(onClick = { applyUdpTemplate(template) }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Restore, null, tint = Color(0xFF06B6D4), modifier = Modifier.size(19.dp))
            }
        }
    ) {
        CompactIconHistoryInput("目标", udpTemplateSpec(template).host, host, {
            val (cHost, cPort) = cleanProbeHost(it)
            host = it
            prefs.udpHost = it
            if (cPort != null) {
                port = cPort.toString()
                prefs.udpPort = port
            }
        }, "udp_host", prefs, Icons.Rounded.Dns)

        // Quick template selection chips
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("UDP 协议模板预设", style = LabTypography.Caption, color = LabV2.InkMuted)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("STUN Binding", "DNS 查询", "NTP 请求", "WireGuard 握手", "HTTP/3 QUIC", "UDP 空包").forEach { item ->
                    val isSelected = template == item
                    Surface(
                        onClick = { applyUdpTemplate(item) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) Color(0xFF06B6D4).copy(alpha = 0.14f) else LabCoreSurface.Inner,
                        border = BorderStroke(1.dp, if (isSelected) Color(0xFF06B6D4) else LabCoreSurface.Border)
                    ) {
                        Text(
                            item,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color(0xFF0891B2) else LabV2.Ink
                        )
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamSelectIcon("模板", template, listOf("STUN Binding", "DNS 查询", "NTP 请求", "WireGuard 握手", "HTTP/3 QUIC", "UDP 空包"), { applyUdpTemplate(it) }, Icons.Rounded.FilterAlt, Modifier.weight(1f))
            TinyParamSelectIcon("IP策略", ipMode, listOf("自动", "IPv6优先", "IPv4优先", "仅IPv6", "仅IPv4"), { ipMode = it; prefs.udpIpMode = it }, Icons.Rounded.Router, Modifier.weight(1f))
        }
        Text(udpTemplateSpec(template).note, fontSize = 11.2.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .56f), lineHeight = 15.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamInputIcon("端口", port, { port = it; prefs.udpPort = it }, Icons.Rounded.SettingsEthernet, KeyboardType.Number, Modifier.weight(1f))
            TinyParamInputIcon("超时(ms)", timeout, { timeout = it; prefs.udpTimeout = it }, Icons.Rounded.HourglassEmpty, KeyboardType.Number, Modifier.weight(1f))
        }
        PillButton(
            text = if (probing) "正在进行 UDP 探测..." else "开始 UDP 探测",
            icon = if (probing) null else Icons.Rounded.Waves,
            enabled = !probing && host.isNotBlank(),
            accent = Color(0xFF06B6D4)
        ) {
            triggerProbe()
        }
    }

    ExpressiveCard("UDP 结果", template, Icons.Rounded.TravelExplore, Color(0xFF06B6D4)) {
        ProbeResultCard(resultText = result, probing = probing, isUdp = true, onRetry = { triggerProbe() })
        Spacer(Modifier.height(6.dp))
        Text("提示：UDP 只有收到协议响应或 ICMP Port Unreachable 才较明确；无响应通常应显示为未知/可能过滤。", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f), lineHeight = 16.sp)
    }
}

@Composable
fun NatTool(prefs: AppPrefs, openHistory: () -> Unit) {
    var mode by remember { mutableStateOf(prefs.natMode) }
    var servers by remember(mode) { mutableStateOf(prefs.natServers(mode)) }
    var selected by remember(mode, servers) { mutableStateOf(servers.firstOrNull() ?: defaultNatServer(mode)) }
    var host by remember(selected) { mutableStateOf(selected.host) }
    var port by remember(selected) { mutableStateOf(selected.port.toString()) }
    var timeout by remember { mutableStateOf(prefs.natTimeout) }
    var ipMode by remember { mutableStateOf(prefs.natIpMode) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<NatRunResult?>(null) }
    var msg by remember { mutableStateOf("等待检测") }
    var showServers by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = if (mode == "RFC3489") LabV2.Cyan else Color(0xFF2563EB)

    val natChipColors = FilterChipDefaults.filterChipColors(
        containerColor = Color.White,
        labelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .70f),
        selectedContainerColor = Color(0xFFE8F1FF),
        selectedLabelColor = Color(0xFF2563EB)
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = mode == "RFC5780", onClick = { mode = "RFC5780"; prefs.natMode = mode }, label = { Text("RFC5780 / 8489", fontSize = 12.sp, fontWeight = FontWeight.Black) }, colors = natChipColors)
        FilterChip(selected = mode == "RFC3489", onClick = { mode = "RFC3489"; prefs.natMode = mode }, label = { Text("RFC3489 TEST", fontSize = 12.sp, fontWeight = FontWeight.Black) }, colors = natChipColors)
        Spacer(Modifier.weight(1f))
        Surface(onClick = openHistory, shape = CircleShape, color = Color(0xFF0284C7).copy(alpha = .10f), modifier = Modifier.size(38.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.History, null, tint = Color(0xFF2563EB), modifier = Modifier.size(19.dp)) }
        }
    }

    ExpressiveCard("检测配置", if (mode == "RFC3489") "传统 TEST 1-4 · 默认 stun.miwifi.com" else "RFC5780 行为发现 · 默认 stun.voip.aebc.com", Icons.Rounded.Router, accent) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showServers = !showServers }, shape = RoundedCornerShape(22.dp), modifier = Modifier.weight(1f).heightIn(min = 40.dp)) {
                Icon(Icons.Rounded.Storage, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("服务器列表", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
            OutlinedButton(onClick = { prefs.resetNatServers(mode); servers = prefs.natServers(mode); selected = servers.first(); host = selected.host; port = selected.port.toString() }, shape = RoundedCornerShape(22.dp), modifier = Modifier.weight(1f).heightIn(min = 40.dp)) {
                Icon(Icons.Rounded.RestartAlt, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("恢复默认", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        }
        AnimatedVisibility(showServers) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                servers.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (item.host == host && item.port.toString() == port) accent.copy(alpha = .10f) else MaterialTheme.colorScheme.onSurface.copy(alpha = .035f),
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { selected = item; host = item.host; port = item.port.toString() }
                    ) {
                        Row(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Dns, null, tint = accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(item.toString(), Modifier.weight(1f), fontSize = 12.4.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { prefs.deleteNatServer(mode, item); servers = prefs.natServers(mode); if (servers.none { it.host == host && it.port.toString() == port }) { selected = servers.first(); host = selected.host; port = selected.port.toString() } }) { Icon(LabActionIcons.Delete, null, tint = Color(0xFFEF4444), modifier = Modifier.size(17.dp)) }
                        }
                    }
                }
            }
        }
        CompactIconHistoryInput("服务器", defaultNatServer(mode).host, host, { host = it }, "nat_server_$mode", prefs, Icons.Rounded.Dns)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamInputIcon("端口", port, { port = it }, Icons.Rounded.SettingsEthernet, KeyboardType.Number, Modifier.weight(1f))
            TinyParamInputIcon("超时", timeout, { timeout = it; prefs.natTimeout = it }, Icons.Rounded.HourglassEmpty, KeyboardType.Number, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamSelectIcon("IP策略", ipMode, listOf("自动", "IPv6优先", "IPv4优先", "仅IPv6", "仅IPv4"), { ipMode = it; prefs.natIpMode = it }, Icons.Rounded.Router, Modifier.weight(1f))
            TinyInfoParam("模式", if (mode == "RFC3489") "TEST 1-4" else "行为发现", Icons.Rounded.Info, accent, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Button(
                onClick = {
                    val safePort = port.toIntOrNull()?.coerceIn(1, 65535) ?: defaultNatServer(mode).port
                    val safeTimeout = timeout.toIntOrNull()?.coerceIn(300, 8000) ?: 1200
                    prefs.addNatServer(mode, host, safePort)
                    servers = prefs.natServers(mode)
                    scope.launch {
                        running = true
                        msg = "检测中：${if (mode == "RFC3489") "TEST 1/2/3/4" else "RFC5780 行为发现"}"
                        val chain = (listOf(StunServerItem(host, safePort)) + servers).distinctBy { it.host.lowercase(Locale.getDefault()) + ":" + it.port }.take(10)
                        result = runNatBehaviorTestChain(mode, chain, safeTimeout, ipMode)
                        val r = result
                        msg = r?.summary ?: "完成"
                        if (r != null) {
                            val profile = detectNetworkProfile(ctx, prefs)
                            prefs.addNatHistory(NatHistoryEntry(
                                id = System.currentTimeMillis(),
                                time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
                                mode = mode,
                                server = r.serverUsed ?: chain.first().toString(),
                                classicType = r.classicType,
                                confidence = r.confidence,
                                mapped = r.mapped?.toString().orEmpty(),
                                local = r.local?.toString().orEmpty(),
                                ipv6 = profile.ipv6Address,
                                operator = profile.operator,
                                priority = profile.priority,
                                elapsedMs = r.elapsedMs,
                                summary = r.summary
                            ))
                        }
                        running = false
                    }
                },
                enabled = !running,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier.weight(1f).heightIn(min = 40.dp)
            ) { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (running) "检测中" else "开始检测", fontWeight = FontWeight.SemiBold) }
            OutlinedButton(onClick = openHistory, shape = RoundedCornerShape(22.dp), modifier = Modifier.weight(1f).heightIn(min = 40.dp)) {
                Icon(Icons.Rounded.History, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("NAT记录", fontWeight = FontWeight.Bold)
            }
        }
    }
    val r = result
    ExpressiveCard("结果", msg, Icons.Rounded.TravelExplore, Color(0xFF2563EB)) {
        if (r == null) {
            ResultText("说明：RFC5780 用 STUN 行为发现描述映射/过滤行为；RFC3489 保留 TEST 1-4 传统分类。公共 STUN 服务器能力不一致，失败会按服务器列表顺序重测。")
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("类型", r.classicType, LabV2.Cyan)
                StatusPill("可信度", r.confidence, Color(0xFF2563EB))
            }
            InfoRow("服务器", r.serverUsed, copyable = true)
            InfoRow("公网映射", r.mapped?.toString(), copyable = true)
            InfoRow("本地端点", r.local?.toString())
            InfoRow("备用地址", r.other?.toString(), copyable = true)
            InfoRow("映射行为", r.mappingBehavior)
            InfoRow("过滤行为", r.filteringBehavior)
            InfoRow("耗时", formatElapsedMs(r.elapsedMs))
        }
    }
    ExpressiveCard(if (mode == "RFC3489") "TEST 1/2/3/4" else "RFC5780 步骤", "日志保留传统编号，结论使用行为描述。", Icons.Rounded.Notes, Color(0xFF0EA5E9)) {
        val steps = r?.steps ?: listOf(
            NatStep("TEST 1 基础映射", "等待", "向 STUN 主地址发送 Binding Request，获取公网映射。", null),
            NatStep("TEST 2 换IP+端口回包", "等待", "要求服务器从备用 IP 与备用端口回包，用于判断过滤行为。", null),
            NatStep("TEST 3 换端口回包", "等待", "要求服务器仅换端口回包，用于区分地址限制和端口限制。", null),
            NatStep("TEST 4 映射一致性", "等待", "换目标地址再次获取映射，判断是否疑似对称 NAT。", null)
        )
        steps.forEach { NatStepRow(it) }
    }
}

@Composable
fun NatHistoryTool(prefs: AppPrefs) {
    var list by remember { mutableStateOf(prefs.natHistory()) }
    var opened by remember { mutableStateOf<Long?>(null) }
    ExpressiveCard("记录概览", "${list.size}/50 条 · 保存日期时间、服务器、类型和映射", Icons.Rounded.History, Color(0xFF2563EB)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { prefs.clearNatHistory(); list = prefs.natHistory() }, shape = RoundedCornerShape(22.dp), modifier = Modifier.weight(1f).heightIn(min = 40.dp)) { Icon(LabActionIcons.Delete, null, Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("清空", fontWeight = FontWeight.SemiBold) }
        }
    }
    if (list.isEmpty()) {
        ExpressiveCard("暂无记录", "完成 NAT 检测后自动保存。", Icons.Rounded.Notes, Color(0xFF64748B)) { Text("等待检测", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f)) }
    }
    list.forEach { item ->
        NatHistoryCard(item, opened == item.id, onToggle = { opened = if (opened == item.id) null else item.id }, onDelete = { prefs.deleteNatHistory(item.id); list = prefs.natHistory() })
    }
}

@Composable
fun NatHistoryCard(item: NatHistoryEntry, expanded: Boolean, onToggle: () -> Unit, onDelete: () -> Unit) {
    val density = LocalDensity.current
    val deleteWidthPx = with(density) { 92.dp.toPx() }
    var targetOffsetPx by remember(item.id) { mutableStateOf(0f) }
    var dragging by remember(item.id) { mutableStateOf(false) }
    var pendingDelete by remember(item.id) { mutableStateOf(false) }
    val animatedOffsetPx by animateFloatAsState(targetOffsetPx, animationSpec = tween(if (dragging) 0 else 180), label = "nat-history-offset")
    LaunchedEffect(pendingDelete) { if (pendingDelete) { delay(170); onDelete() } }
    AnimatedVisibility(visible = !pendingDelete, exit = fadeOut(animationSpec = tween(120)) + shrinkVertically(animationSpec = tween(170)), modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().heightIn(min = 92.dp)) {
            Box(Modifier.align(Alignment.CenterEnd).width(92.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp)).background(Color(0xFFEF4444)).clickable { targetOffsetPx = 0f; pendingDelete = true }, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(LabActionIcons.Delete, null, tint = Color.White, modifier = Modifier.size(22.dp)); Text("删除", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp) }
            }
            Surface(
                modifier = Modifier.fillMaxWidth().offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }.pointerInput(item.id) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false; targetOffsetPx = if (targetOffsetPx < -deleteWidthPx / 2f) -deleteWidthPx else 0f },
                        onDragCancel = { dragging = false; targetOffsetPx = 0f },
                        onHorizontalDrag = { _, dragAmount -> targetOffsetPx = (targetOffsetPx + dragAmount).coerceIn(-deleteWidthPx, 0f) }
                    )
                }.shadow(4.dp, RoundedCornerShape(24.dp), clip = false),
                onClick = onToggle,
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = .985f)
            ) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).clip(RoundedCornerShape(14.dp)).background(LabV2.Cyan.copy(alpha=.12f)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Router, null, tint = LabV2.Cyan, modifier = Modifier.size(18.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.time, fontSize = 12.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.72f))
                            Text(item.classicType.ifBlank { "未知" }, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        StatusPill(item.mode, item.confidence.ifBlank { "低" }, Color(0xFF2563EB))
                    }
                    Text(item.summary.ifBlank { item.server }, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.62f), maxLines = if (expanded) 3 else 1, overflow = TextOverflow.Ellipsis)
                    if (expanded) {
                        InfoRow("服务器", item.server)
                        InfoRow("公网映射", item.mapped.ifBlank { "--" }, copyable = true)
                        InfoRow("本地IP", item.local.ifBlank { "--" })
                        InfoRow("IPv6", item.ipv6.ifBlank { "--" })
                        InfoRow("运营商", item.operator.ifBlank { "未知" })
                        InfoRow("优先级", item.priority.ifBlank { "未知" })
                        InfoRow("耗时", formatElapsedMs(item.elapsedMs))
                    }
                }
            }
        }
    }
}

@Composable
fun NatStepRow(step: NatStep) {
    val color = when (step.success) {
        true -> Color(0xFF2563EB)
        false -> Color(0xFFEF4444)
        null -> Color(0xFF64748B)
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = color.copy(alpha = .06f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = .10f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(7.dp))
                Text(step.title, fontSize = 12.4.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.weight(1f))
                Text(step.status, fontSize = 11.sp, fontWeight = FontWeight.Black, color = color, maxLines = 1)
            }
            Text(step.detail, fontSize = 11.3.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .66f))
        }
    }
}

@Composable
fun TraceTool(prefs: AppPrefs) {
    var host by remember { mutableStateOf(prefs.traceHost) }
    var maxHops by remember { mutableStateOf(prefs.traceMaxHops) }
    var timeout by remember { mutableStateOf(prefs.traceTimeout) }
    var ipMode by remember { mutableStateOf(prefs.traceIpMode) }
    var result by remember { mutableStateOf("等待追踪") }
    var running by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(prefs.traceHistory()) }
    var openedSwipeId by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    ExpressiveCard("追踪配置", "逐跳追踪域名经过的 IP；结果实时追加显示。", Icons.Rounded.AltRoute, Color(0xFF2563EB)) {
        CompactIconHistoryInput("目标", "example.com / 223.5.5.5", host, { host = it; prefs.traceHost = it }, "trace_host", prefs, Icons.Rounded.Dns)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamSelectIcon("IP策略", ipMode, listOf("自动", "IPv6优先", "IPv4优先", "仅IPv6", "仅IPv4"), { ipMode = it; prefs.traceIpMode = it }, Icons.Rounded.Router, Modifier.weight(1f))
            TinyParamInputIcon("跳数", maxHops, { maxHops = it; prefs.traceMaxHops = it }, Icons.Rounded.Timeline, KeyboardType.Number, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamInputIcon("超时", timeout, { timeout = it; prefs.traceTimeout = it }, Icons.Rounded.HourglassEmpty, KeyboardType.Number, Modifier.weight(1f))
            TinyInfoParam("说明", "实时过程", Icons.Rounded.Info, Color(0xFF2563EB), Modifier.weight(1f))
        }
        PillButton(if (running) "追踪中" else "开始追踪", Icons.Rounded.AltRoute, accent = Color(0xFF2563EB)) {
            if (!running) scope.launch {
                running = true
                prefs.addHistory("trace_host", host)
                result = "正在追踪：$host\n"
                val started = SystemClock.elapsedRealtime()
                val finalResult = traceRouteSmart(
                    host,
                    maxHops.toIntOrNull() ?: 16,
                    timeout.toIntOrNull() ?: 1200,
                    prefs.dns1,
                    prefs.dns2,
                    ipMode
                ) { partial -> result = partial }
                val elapsed = SystemClock.elapsedRealtime() - started
                result = finalResult + "\n完成：${formatElapsedMs(elapsed)}"
                prefs.addTraceHistory(TraceHistoryEntry(
                    id = System.currentTimeMillis(),
                    time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
                    host = host,
                    ipMode = ipMode,
                    hops = countTraceHops(finalResult),
                    status = if (finalResult.contains("无法解析") || finalResult.contains("timeout", true)) "完成/部分超时" else "完成",
                    output = finalResult
                ))
                history = prefs.traceHistory()
                running = false
            }
        }
    }
    ExpressiveCard("追踪结果", if (running) "正在追踪，逐跳追加。点击结果可复制。" else "点击结果可复制。", Icons.Rounded.Notes, Color(0xFF2563EB)) {
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .045f), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { copy(ctx, result) }) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(result, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .72f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
    }
    ExpressiveCard("追踪历史", "最多保存 15 条；点击展开，长按复制，左滑删除。", Icons.Rounded.History, Color(0xFF2563EB)) {
        if (history.isEmpty()) {
            Text("暂无追踪历史", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f), fontWeight = FontWeight.SemiBold)
        } else {
            history.forEach { item ->
                key(item.id) {
                    TraceHistoryCard(
                        item = item,
                        openedSwipeId = openedSwipeId,
                        onSwipeOpen = { openedSwipeId = it },
                        onSwipeClose = { if (openedSwipeId == item.id) openedSwipeId = null },
                        onCopy = { copy(ctx, item.output) },
                        onDelete = { openedSwipeId = null; prefs.deleteTraceHistory(item.id); history = prefs.traceHistory() }
                    )
                }
            }
            TextButton(onClick = { prefs.clearTraceHistory(); history = emptyList() }) { Text("清空追踪历史", fontSize = 12.sp) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TraceHistoryCard(item: TraceHistoryEntry, openedSwipeId: Long?, onSwipeOpen: (Long) -> Unit, onSwipeClose: () -> Unit, onCopy: () -> Unit, onDelete: () -> Unit) {
    val density = LocalDensity.current
    val deleteWidthPx = with(density) { 88.dp.toPx() }
    var targetOffsetPx by remember(item.id) { mutableStateOf(0f) }
    var dragging by remember(item.id) { mutableStateOf(false) }
    var pendingDelete by remember(item.id) { mutableStateOf(false) }
    var expanded by remember(item.id) { mutableStateOf(false) }
    val animatedOffsetPx by animateFloatAsState(targetOffsetPx, animationSpec = tween(if (dragging) 0 else 180), label = "trace-history-offset")
    LaunchedEffect(openedSwipeId) { if (openedSwipeId != item.id && targetOffsetPx != 0f) targetOffsetPx = 0f }
    LaunchedEffect(pendingDelete) { if (pendingDelete) { delay(170); onDelete() } }
    AnimatedVisibility(visible = !pendingDelete, exit = fadeOut(animationSpec = tween(120)) + shrinkVertically(animationSpec = tween(170)), modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().heightIn(min = 92.dp)) {
            if (animatedOffsetPx < -1f || targetOffsetPx < -1f) {
                Box(
                    Modifier.align(Alignment.CenterEnd).width(88.dp).fillMaxHeight().clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFFEF4444))
                        .clickable { targetOffsetPx = 0f; onSwipeClose(); pendingDelete = true },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(LabActionIcons.Delete, null, tint = Color.White, modifier = Modifier.size(21.dp))
                        Text("删除", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = .055f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .10f)),
                modifier = Modifier.fillMaxWidth().offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
                    .pointerInput(item.id) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                dragging = false
                                targetOffsetPx = if (targetOffsetPx < -deleteWidthPx / 2f) { onSwipeOpen(item.id); -deleteWidthPx } else { onSwipeClose(); 0f }
                            },
                            onDragCancel = { dragging = false; targetOffsetPx = 0f; onSwipeClose() },
                            onHorizontalDrag = { _, dragAmount ->
                                if (dragAmount < 0) onSwipeOpen(item.id)
                                targetOffsetPx = (targetOffsetPx + dragAmount).coerceIn(-deleteWidthPx, 0f)
                            }
                        )
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .labCardCombinedClickable(onClick = { targetOffsetPx = 0f; onSwipeClose(); expanded = !expanded }, onLongClick = { targetOffsetPx = 0f; onSwipeClose(); onCopy() })
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.time, fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f))
                        Spacer(Modifier.weight(1f))
                        Text("${item.hops}跳 · ${item.status}", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    }
                    Text(item.host, fontSize = 12.6.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (expanded) item.output else item.output.lines().take(4).joinToString("\n"), fontSize = 11.8.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .72f), lineHeight = 16.sp, maxLines = if (expanded) 100 else 4, overflow = TextOverflow.Ellipsis)
                    Text(if (expanded) "点击收起 · 长按复制" else "点击展开 · 长按复制", fontSize = 10.8.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary.copy(alpha = .80f))
                }
            }
        }
    }
}

@Composable
fun SshTool(prefs: AppPrefs, openHistory: () -> Unit) {
    var host by remember { mutableStateOf(prefs.sshHost) }
    var port by remember { mutableStateOf(prefs.sshPort) }
    var user by remember { mutableStateOf(prefs.sshUser) }
    var savePass by remember { mutableStateOf(prefs.sshSavePass) }
    var password by remember { mutableStateOf(if (prefs.sshSavePass) prefs.sshPassword else "") }
    var showPassword by remember { mutableStateOf(false) }
    var command by remember { mutableStateOf(prefs.sshCommand) }
    var results by remember { mutableStateOf(prefs.sshResults()) }
    var openedSwipeId by remember { mutableStateOf<Long?>(null) }
    var running by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    ExpressiveCard("连接与命令", "路由器 / NAS 单条命令执行，返回仍在 APP 内。", Icons.Rounded.Terminal, Color(0xFF2563EB), compactTitle = true) {
        CompactIconHistoryInput("主机", "192.168.1.1", host, { host = it; prefs.sshHost = it }, "ssh_host", prefs, Icons.Rounded.Dns)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            TinyParamInputIcon("端口", port, { port = it; prefs.sshPort = it }, Icons.Rounded.SettingsEthernet, KeyboardType.Number, Modifier.weight(1f))
            TinyParamInputIcon("用户", user, { user = it; prefs.sshUser = it }, Icons.Rounded.Person, KeyboardType.Text, Modifier.weight(1f))
        }
        SshPasswordInput(
            value = password,
            visible = showPassword,
            save = savePass,
            onValueChange = { password = it; if (savePass) prefs.sshPassword = it },
            onVisibilityChange = { showPassword = it },
            onSaveChange = {
                savePass = it
                prefs.sshSavePass = it
                prefs.sshPassword = if (it) password else ""
            },
        )
        CompactIconHistoryInput("命令", "ip -6 neigh show", command, { command = it; prefs.sshCommand = it }, "ssh_cmd", prefs, Icons.Rounded.Terminal)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("邻居" to "ip -6 neigh show", "WAN" to "ip -6 addr show dev pppoe-wan scope global", "运行" to "uptime", "内核" to "uname -a", "存储" to "df -h", "路由" to "ip route show").forEach { (t,c) ->
                AssistChip(onClick = { command = c; prefs.sshCommand = c }, label = { Text(t, fontSize = 11.5.sp) })
            }
        }
        PillButton(if (running) "执行中" else "执行 SSH", Icons.Rounded.Terminal, accent = Color(0xFF2563EB)) {
            if (!running) scope.launch {
                running = true
                prefs.addHistory("ssh_host", host)
                prefs.addHistory("ssh_cmd", command)
                val raw = runCatching { sshExec(ctx, host, port.toIntOrNull() ?: 22, user, password, command) }.getOrElse { "SSH失败：${it.message}" }
                val clean = sshRealOutput(raw)
                prefs.addSshResult(SshResultEntry(
                    id = System.currentTimeMillis(),
                    time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
                    host = host,
                    command = command,
                    output = clean
                ))
                results = prefs.sshResults()
                running = false
            }
        }
    }
    ExpressiveCard("执行结果", "当前页显示最近 6 条；完整记录最多保存 30 条。", Icons.Rounded.Notes, Color(0xFF2563EB)) {
        if (results.isEmpty()) {
            Text("等待连接", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f), fontWeight = FontWeight.SemiBold)
        } else {
            results.take(6).forEach { item ->
                key(item.id) {
                    SshResultCard(
                        item = item,
                        openedSwipeId = openedSwipeId,
                        onSwipeOpen = { openedSwipeId = it },
                        onSwipeClose = { if (openedSwipeId == item.id) openedSwipeId = null },
                        onCopy = { copy(ctx, item.output.ifBlank { "无输出" }) },
                        onDelete = { openedSwipeId = null; prefs.deleteSshResult(item.id); results = prefs.sshResults() }
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { prefs.clearSshResults(); results = emptyList() },
                enabled = results.isNotEmpty()
            ) { Text("清空执行记录", fontSize = 11.5.sp) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = openHistory) {
                Icon(Icons.Rounded.History, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("执行记录", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun SshPasswordInput(
    value: String,
    visible: Boolean,
    save: Boolean,
    onValueChange: (String) -> Unit,
    onVisibilityChange: (Boolean) -> Unit,
    onSaveChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "密码",
            Modifier.width(50.dp),
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .70f),
            fontSize = 11.4.sp,
            maxLines = 1,
        )
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            CompactTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = "SSH 密码",
                leadingIcon = { FieldIconBox(Icons.Rounded.Lock) },
                trailingIcon = {
                    IconButton(
                        onClick = { onVisibilityChange(!visible) },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            if (visible) "隐藏密码" else "显示密码",
                            Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = .55f),
                        )
                    }
                },
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = { onSaveChange(!save) },
                modifier = Modifier.size(20.dp).semantics { contentDescription = "保存密码" },
                shape = RoundedCornerShape(4.dp),
                color = if (save) Color(0xFF2563EB) else Color.White,
                border = BorderStroke(1.dp, if (save) Color(0xFF2563EB) else MaterialTheme.colorScheme.onSurface.copy(alpha = .28f)),
            ) {
                if (save) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun SshHistoryTool(prefs: AppPrefs) {
    var results by remember { mutableStateOf(prefs.sshResults()) }
    var openedSwipeId by remember { mutableStateOf<Long?>(null) }
    val ctx = LocalContext.current
    val usedBytes = remember(results) { prefs.sshResultsStorageBytes() }
    val capacityProgress = (results.size / 30f).coerceIn(0f, 1f)

    ExpressiveCard(
        "记录空间",
        "最多保存 30 条 SSH 执行结果",
        Icons.Rounded.History,
        Color(0xFF2563EB),
        compactTitle = true
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${results.size} / 30 条", fontSize = 11.8.sp, fontWeight = FontWeight.Black, color = LabV2.Ink)
            Spacer(Modifier.weight(1f))
            Text("占用 ${String.format("%.1f KB", usedBytes / 1024.0)}", fontSize = 11.2.sp, fontWeight = FontWeight.Black, color = LabV2.InkMuted)
        }
        LinearProgressIndicator(
            progress = { capacityProgress },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)),
            color = Color(0xFF2563EB),
            trackColor = Color(0xFFDCE6F3)
        )
    }

    if (results.isEmpty()) {
        ExpressiveCard("暂无记录", "执行 SSH 命令后会自动保存到这里。", Icons.Rounded.Notes, Color(0xFF64748B), compactTitle = true) {
            Text("返回上一页执行命令即可。", fontSize = 12.sp, color = LabV2.InkMuted, fontWeight = FontWeight.SemiBold)
        }
    } else {
        results.forEach { item ->
            key(item.id) {
                SshResultCard(
                    item = item,
                    openedSwipeId = openedSwipeId,
                    onSwipeOpen = { openedSwipeId = it },
                    onSwipeClose = { if (openedSwipeId == item.id) openedSwipeId = null },
                    onCopy = { copy(ctx, item.output.ifBlank { "无输出" }) },
                    onDelete = {
                        openedSwipeId = null
                        prefs.deleteSshResult(item.id)
                        results = prefs.sshResults()
                    }
                )
            }
        }
        OutlinedButton(
            onClick = { prefs.clearSshResults(); results = emptyList() },
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)
        ) {
            Icon(LabActionIcons.Delete, null, Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("清空全部记录", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SshResultCard(item: SshResultEntry, openedSwipeId: Long?, onSwipeOpen: (Long) -> Unit, onSwipeClose: () -> Unit, onCopy: () -> Unit, onDelete: () -> Unit) {
    val density = LocalDensity.current
    val deleteWidthPx = with(density) { 92.dp.toPx() }
    var targetOffsetPx by remember(item.id) { mutableStateOf(0f) }
    var dragging by remember(item.id) { mutableStateOf(false) }
    var pendingDelete by remember(item.id) { mutableStateOf(false) }
    var showDetail by remember(item.id) { mutableStateOf(false) }
    val animatedOffsetPx by animateFloatAsState(targetOffsetPx, animationSpec = tween(if (dragging) 0 else 180), label = "ssh-result-offset")
    LaunchedEffect(openedSwipeId) { if (openedSwipeId != item.id && targetOffsetPx != 0f) targetOffsetPx = 0f }
    LaunchedEffect(pendingDelete) { if (pendingDelete) { delay(170); onDelete() } }
    AnimatedVisibility(visible = !pendingDelete, exit = fadeOut(animationSpec = tween(120)) + shrinkVertically(animationSpec = tween(170)), modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().heightIn(min = 106.dp)) {
            if (animatedOffsetPx < -1f || targetOffsetPx < -1f) {
                Box(Modifier.align(Alignment.CenterEnd).width(92.dp).fillMaxHeight().clip(RoundedCornerShape(22.dp)).background(Color(0xFFEF4444)).clickable { targetOffsetPx = 0f; onSwipeClose(); pendingDelete = true }, contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(LabActionIcons.Delete, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Text("删除", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = .055f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .10f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
                    .pointerInput(item.id) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                dragging = false
                                targetOffsetPx = if (targetOffsetPx < -deleteWidthPx / 2f) {
                                    onSwipeOpen(item.id)
                                    -deleteWidthPx
                                } else {
                                    onSwipeClose()
                                    0f
                                }
                            },
                            onDragCancel = { dragging = false; targetOffsetPx = 0f; onSwipeClose() },
                            onHorizontalDrag = { _, dragAmount ->
                                if (dragAmount < 0) onSwipeOpen(item.id)
                                targetOffsetPx = (targetOffsetPx + dragAmount).coerceIn(-deleteWidthPx, 0f)
                            }
                        )
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .labCardCombinedClickable(onClick = { targetOffsetPx = 0f; onSwipeClose(); showDetail = true }, onLongClick = { targetOffsetPx = 0f; onSwipeClose(); onCopy() })
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.time, fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f))
                        Spacer(Modifier.weight(1f))
                        Text(item.host, fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(item.command, fontSize = 12.4.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.output.ifBlank { "无输出" }, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .72f), lineHeight = 16.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (showDetail) {
        SshResultDetailDialog(item = item, onDismiss = { showDetail = false }, onCopy = onCopy)
    }
}

@Composable
fun SshResultDetailDialog(item: SshResultEntry, onDismiss: () -> Unit, onCopy: () -> Unit) {
    LabCompactAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onCopy) { Text("复制输出", fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭", fontWeight = FontWeight.SemiBold) } },
        title = { Text("执行结果", fontWeight = FontWeight.Black) },
        text = {
            // LabCompactAlertDialog owns the bounded scroll area and fixed actions.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("主机：${item.host}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("时间：${item.time}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.Top) {
                    Text("命令：", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    SelectionContainer {
                        Text(item.command, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .055f), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .10f))) {
                    SelectionContainer {
                        Text(item.output.ifBlank { "无输出" }, modifier = Modifier.padding(12.dp), fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = LAB_POPUP_SURFACE,
        tonalElevation = 0.dp
    )
}

@Composable fun ResultText(text: String) { Text(text, Modifier.fillMaxWidth().padding(top = 4.dp, start = 2.dp, end = 2.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .72f), fontWeight = FontWeight.SemiBold, lineHeight = 18.sp, fontSize = 12.2.sp) }

@Composable
fun EventsScreen(state: AppState, onRefresh: () -> Unit, openDaily: () -> Unit, topNav: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    var openedSwipeId by remember { mutableStateOf<Int?>(null) }
    var openedDaySwipe by remember { mutableStateOf<String?>(null) }
    val today = remember { todayDateString() }
    var expandedDays by remember { mutableStateOf(setOf(today)) }
    val eventDevices = remember(state.devices, state.onlineDevices, state.offlineDevices) {
        mergeSharedDeviceState(state.devices + state.offlineDevices, state.onlineDevices)
    }
    val eventDeviceLookup = remember(eventDevices) { EventDeviceLookup.from(eventDevices) }
    val visibleEvents = remember(state.events, eventDevices, state.deviceOverrides, state.hiddenEventDates) {
        applyEventDeviceNames(state.events, eventDevices, state.deviceOverrides)
            .filterNot { eventDayKey(it) in state.hiddenEventDates }
    }
    val visibleEventBytes = remember(visibleEvents) { eventStorageBytes(visibleEvents) }
    val dayGroups = remember(visibleEvents) {
        visibleEvents.groupBy(::eventDayKey)
            .toSortedMap(reverseOrder())
            .map { (date, events) ->
                EventDayGroup(date = date, events = events, storageLabel = formatEventStorageBytes(eventStorageBytes(events)))
            }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = LabV2.PageHorizontal, vertical = LabV2.PageTop),
        verticalArrangement = Arrangement.spacedBy(0.75.dp)
    ) {
        item {
            CompactPageHeader(title = "记录", subtitle = "按天折叠 · 长按复制 · 左滑删除", action = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = openDaily, label = { Text("每日总结", fontSize = 12.sp) }, leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(17.dp)) })
                    AssistChip(onClick = onRefresh, label = { Text("刷新", fontSize = 12.sp) }, leadingIcon = { LabRefreshIcon(state.loading, Modifier.size(17.dp)) })
                }
            })
        }
        item { topNav() }
        item { ExpressiveCard("事件同步", "新事件同步后会在手机状态栏弹出系统通知。", Icons.Rounded.NotificationsActive, LabV2.Cyan, headerAction = { Text("${visibleEvents.size}条 · ${formatEventStorageBytes(visibleEventBytes)}", fontSize = 10.8.sp, fontWeight = FontWeight.Black, color = LabV2.InkMuted) }) { Text(state.message, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .62f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) } }
        dayGroups.forEach { group ->
            val date = group.date
            val events = group.events
            item(key = "event-day-$date") {
                EventDayHeaderCard(
                    date = date,
                    count = events.size,
                    expanded = date in expandedDays,
                    openedDate = openedDaySwipe,
                    onSwipeOpen = { openedDaySwipe = it },
                    onSwipeClose = { if (openedDaySwipe == date) openedDaySwipe = null },
                    onToggle = {
                        expandedDays = if (date in expandedDays) expandedDays - date else expandedDays + date
                    },
                    onDelete = {
                        openedDaySwipe = null
                        expandedDays = expandedDays - date
                        state.hideEventDay(date)
                    },
                    storageLabel = group.storageLabel
                )
            }
            if (date in expandedDays) {
                items(events, key = { eventNotificationIdentity(it) }) { e ->
                    EventCompactCard(
                        e = e,
                        deviceLookup = eventDeviceLookup,
                        openedSwipeId = openedSwipeId,
                        onSwipeOpen = { openedSwipeId = it },
                        onSwipeClose = { if (openedSwipeId == e.id) openedSwipeId = null },
                        onDelete = {
                            openedSwipeId = null
                            scope.launch { state.deleteEvent(e) }
                        }
                    )
                }
            }
        }
        item { Spacer(Modifier.height(2.dp)) }
    }
}

private fun eventDayKey(event: EventItem): String {
    Regex("""\d{4}-\d{2}-\d{2}""").find(event.time)?.value?.let { return it }
    val millis = parseEventMillis(event.time) ?: return "日期未知"
    return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(millis))
}
private data class EventDayGroup(
    val date: String,
    val events: List<EventItem>,
    val storageLabel: String
)

private fun eventStorageBytes(events: List<EventItem>): Long {
    var bytes = 2L
    for (e in events) {
        bytes += e.time.length + e.type.length + e.title.length + e.name.length + 80L
    }
    return bytes
}

private fun formatEventStorageBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "${bytes.coerceAtLeast(0L)} B"
}

@Composable
private fun EventDayHeaderCard(
    date: String,
    count: Int,
    expanded: Boolean,
    openedDate: String?,
    onSwipeOpen: (String) -> Unit,
    onSwipeClose: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    storageLabel: String
) {
    val density = LocalDensity.current
    val deleteWidthPx = with(density) { 78.dp.toPx() }
    var targetOffsetPx by remember(date) { mutableStateOf(0f) }
    var dragging by remember(date) { mutableStateOf(false) }
    val offsetPx by animateFloatAsState(targetOffsetPx, tween(if (dragging) 0 else 180), label = "event-day-swipe")
    LaunchedEffect(openedDate) {
        if (openedDate != date && targetOffsetPx != 0f) targetOffsetPx = 0f
    }
    Box(Modifier.fillMaxWidth().height(58.dp)) {
        if (offsetPx < -1f || targetOffsetPx < -1f) {
            Surface(
                onClick = {
                    targetOffsetPx = 0f
                    onSwipeClose()
                    onDelete()
                },
                modifier = Modifier.align(Alignment.CenterEnd).width(78.dp).fillMaxHeight(),
                shape = RoundedCornerShape(18.dp),
                color = LabV2.Red
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(LabActionIcons.Delete, null, Modifier.size(20.dp), tint = Color.White)
                    Text("删除当天", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        Surface(
            onClick = {
                targetOffsetPx = 0f
                onSwipeClose()
                onToggle()
            },
            modifier = Modifier.fillMaxSize().offset { IntOffset(offsetPx.roundToInt(), 0) }
                .pointerInput(date) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            targetOffsetPx = if (targetOffsetPx < -deleteWidthPx / 2f) {
                                onSwipeOpen(date)
                                -deleteWidthPx
                            } else {
                                onSwipeClose()
                                0f
                            }
                        },
                        onDragCancel = { dragging = false; targetOffsetPx = 0f; onSwipeClose() },
                        onHorizontalDrag = { _, amount ->
                            if (amount < 0) onSwipeOpen(date)
                            targetOffsetPx = (targetOffsetPx + amount).coerceIn(-deleteWidthPx, 0f)
                        }
                    )
                },
            shape = RoundedCornerShape(18.dp),
            color = LabV2.Field,
            border = BorderStroke(1.dp, LabV2.Border)
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(LabV2.Primary.copy(alpha = .10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(18.dp), tint = LabV2.Primary)
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(if (date == todayDateString()) "今天" else date, fontSize = 14.sp, fontWeight = FontWeight.Black, color = LabV2.Ink)
                    Text("$count 条事件 · $storageLabel", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    if (expanded) "收起" else "展开",
                    Modifier.size(20.dp),
                    tint = LabV2.InkMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EventCompactCard(e: EventItem, deviceLookup: EventDeviceLookup, openedSwipeId: Int?, onSwipeOpen: (Int) -> Unit, onSwipeClose: () -> Unit, onDelete: () -> Unit) {
    val isOnline = e.type == "device_online"
    val isOffline = e.type == "device_offline"
    val accent = when {
        isOnline -> Color(0xFF16A34A)
        isOffline -> LabV2.Red
        e.type.contains("stun") || e.type.contains("wireguard") || e.type.contains("vpn") -> Color(0xFF0EA5E9)
        e.type.contains("ddns") -> Color(0xFFF59E0B)
        else -> Color(0xFF64748B)
    }
    val icon = when {
        isOnline -> Icons.Rounded.PhoneAndroid
        isOffline -> Icons.Rounded.Bedtime
        e.type.contains("stun") || e.type.contains("wireguard") || e.type.contains("vpn") -> Icons.Rounded.SyncAlt
        e.type.contains("ddns") -> Icons.Rounded.Public
        else -> Icons.Rounded.Notifications
    }
    val density = LocalDensity.current
    val deleteWidthPx = with(density) { 78.dp.toPx() }
    var targetOffsetPx by remember(e.id) { mutableStateOf(0f) }
    var dragging by remember(e.id) { mutableStateOf(false) }
    var pendingDelete by remember(e.id) { mutableStateOf(false) }
    var showSelection by remember(eventNotificationIdentity(e)) { mutableStateOf(false) }
    val animatedOffsetPx by animateFloatAsState(targetOffsetPx, animationSpec = tween(if (dragging) 0 else 180), label = "event-swipe-offset")

    LaunchedEffect(e.id) { targetOffsetPx = 0f }
    LaunchedEffect(openedSwipeId) { if (openedSwipeId != e.id && targetOffsetPx != 0f) targetOffsetPx = 0f }
    LaunchedEffect(pendingDelete) {
        if (pendingDelete) {
            delay(170)
            onDelete()
        }
    }

    AnimatedVisibility(
        visible = !pendingDelete,
        exit = fadeOut(animationSpec = tween(120)) + shrinkVertically(animationSpec = tween(170)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            if (animatedOffsetPx < -1f || targetOffsetPx < -1f) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(78.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFEF4444))
                        .clickable {
                            targetOffsetPx = 0f
                            onSwipeClose()
                            pendingDelete = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(LabActionIcons.Delete, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Text("删除", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
                    .pointerInput(e.id) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                dragging = false
                                targetOffsetPx = if (targetOffsetPx < -deleteWidthPx / 2f) {
                                    onSwipeOpen(e.id)
                                    -deleteWidthPx
                                } else {
                                    onSwipeClose()
                                    0f
                                }
                            },
                            onDragCancel = { dragging = false; targetOffsetPx = 0f; onSwipeClose() },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                if (dragAmount < 0) onSwipeOpen(e.id)
                                targetOffsetPx = (targetOffsetPx + dragAmount).coerceIn(-deleteWidthPx, 0f)
                            }
                        )
                    }
                    .shadow(0.dp, RoundedCornerShape(14.dp), clip = false)
                    .clip(RoundedCornerShape(14.dp))
                    .labCardCombinedClickable(
                        onClick = {
                            if (targetOffsetPx < -1f) {
                                targetOffsetPx = 0f
                                onSwipeClose()
                            }
                        },
                        onLongClick = { targetOffsetPx = 0f; onSwipeClose(); showSelection = true }
                    ),
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, LabV2.Border.copy(alpha = .72f))
            ) {
                Column {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(accent.copy(alpha=.10f)), contentAlignment = Alignment.Center) {
                            if (isOnline) {
                                val profile = remember(e, deviceLookup) { eventDeviceProfile(e, deviceLookup) }
                                LabMiniDeviceIcon(profile.iconKey, profile.accent, sizeDp = 25)
                            } else {
                                Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(eventTitle(e), Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(shortTime(e.time), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.46f), fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                            Text(eventLine(e), fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.70f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    HorizontalDivider(color = LabV2.Border.copy(alpha = .72f), thickness = 1.dp)
                }
            }
        }
    }
    if (showSelection) EventSelectionDialog(e = e, onDismiss = { showSelection = false })
}

@Composable
private fun EventSelectionDialog(e: EventItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text = remember(e) {
        buildString {
            appendLine(eventTitle(e))
            appendLine("时间：${e.time}")
            appendLine("类型：${eventLabel(e.type)}")
            appendLine("内容：${eventLine(e)}")
            cleanApiText(e.oldValue).takeIf { it.isNotBlank() }?.let { appendLine("原值：$it") }
            cleanApiText(e.newValue).takeIf { it.isNotBlank() }?.let { appendLine("新值：$it") }
        }.trim()
    }
    LabCompactAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择并复制事件信息", fontWeight = FontWeight.Black) },
        text = {
            Surface(shape = RoundedCornerShape(18.dp), color = LabV2.FieldSoft, border = BorderStroke(1.dp, LabV2.Border)) {
                SelectionContainer {
                    Text(text, Modifier.padding(12.dp), fontSize = 12.5.sp, lineHeight = 18.sp, color = LabV2.Ink)
                }
            }
        },
        confirmButton = { TextButton(onClick = { copy(context, text) }) { Text("复制全部", fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
        shape = RoundedCornerShape(28.dp),
        containerColor = LAB_POPUP_SURFACE
    )
}


private data class EventDeviceLookup(
    val byMac: Map<String, DeviceItem>,
    val byNameIdentity: Map<String, DeviceItem>
) {
    companion object {
        fun from(devices: List<DeviceItem>): EventDeviceLookup {
            val byMac = LinkedHashMap<String, DeviceItem>()
            val byNameIdentity = LinkedHashMap<String, DeviceItem>()
            devices.forEach { device ->
                cleanMac(device.mac).takeIf(String::isNotBlank)?.let { byMac.putIfAbsent(it, device) }
                offlineDeviceIdentity(device)
                    .takeIf { it.startsWith("name:") }
                    ?.let { byNameIdentity.putIfAbsent(it, device) }
            }
            return EventDeviceLookup(byMac = byMac, byNameIdentity = byNameIdentity)
        }
    }
}

private fun eventDeviceProfile(e: EventItem, deviceLookup: EventDeviceLookup): DeviceVisualProfile {
    val probe = DeviceItem(
        name = e.name.ifBlank { e.title },
        mac = e.mac,
        online = e.type == "device_online",
        ip = e.ip,
        ssid = e.ssid,
        band = e.band,
        rssi = e.rssi,
        rxrate = e.rxrate,
        onlineSince = e.onlineSince,
        offlineAt = e.offlineAt,
        onlineDurationText = e.onlineDurationText,
        lastSeenAt = e.time,
        manufacture = e.manufacture,
        devModel = e.devModel,
        devType = e.devType,
        osType = e.osType,
        hostName = e.hostName,
        remark = e.remark,
        manualType = e.manualType
    )
    val eventMac = cleanMac(e.mac)
    val identity = offlineDeviceIdentity(probe)
    val matched = eventMac.takeIf(String::isNotBlank)?.let(deviceLookup.byMac::get)
        ?: identity.takeIf { it.startsWith("name:") }?.let(deviceLookup.byNameIdentity::get)
    return inferDeviceProfile(matched?.withPreviousModel(probe) ?: probe)
}

fun eventTitle(e: EventItem): String {
    val n = webhookDisplayText(e.name.ifBlank { e.title.removeSuffix(" 上线").removeSuffix(" 离线") }).ifBlank { "事件" }
    return when (e.type) {
        "device_online" -> "$n 上线"
        "device_offline" -> "$n 离线"
        else -> webhookDisplayText(e.title).ifBlank { n }
    }
}

fun webhookDisplayText(raw: String): String = raw
    .replace(Regex("""\*([^*：:\r\n]{1,40})([：:])"""), "$1$2")
    .replace(Regex("""^\s*\*+"""), "")
    .trim()

fun eventLine(e: EventItem): String {
    fun clean(v: String) = v.takeIf { it.isNotBlank() && it.lowercase(Locale.getDefault()) != "null" && it != "-" } ?: ""
    val ip = clean(e.ip).takeIf { looksLikeIp(it) } ?: ""
    val rssi = clean(e.rssi).let { if (it.isNotBlank() && !it.endsWith("dBm")) "$it dBm" else it }
    val bandRate = listOf(clean(e.band), clean(e.rxrate)).filter { it.isNotBlank() }.joinToString(" ")
    return when (e.type) {
        "device_online" -> listOf(ip, rssi, bandRate, clean(e.ssid)).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "已连接" }
        "device_offline" -> listOf(clean(formatDurationText(e.onlineDurationText)).takeIf { it.isNotBlank() }?.let { "在线 $it" } ?: "", rssi.takeIf { it.isNotBlank() }?.let { "最后 $it" } ?: "", ip, bandRate).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "已断开" }
        else -> listOf(clean(webhookDisplayText(e.name)), clean(webhookDisplayText(e.newValue))).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { e.type }
    }
}

fun shortTime(t: String): String = if (t.length >= 19) t.substring(11, 19) else t

fun formatDurationText(raw: String): String {
    val s = raw.trim()
    if (s.isBlank() || s == "-" || s.lowercase(Locale.getDefault()) == "null") return ""
    val normalized = s
        .replace("小小时", "小时")
        .replace(Regex("(?<!小)时"), "小时")
    parseDurationSeconds(normalized)?.let { seconds ->
        return compactDurationFromSeconds(seconds)
    }
    Regex("^(\\d+)分(\\d+)秒$").find(s)?.let {
        val totalMin = it.groupValues[1].toIntOrNull() ?: 0
        val sec = it.groupValues[2].toIntOrNull() ?: 0
        val h = totalMin / 60
        val m = totalMin % 60
        return compactDurationFromSeconds(h * 3600L + m * 60L + sec)
    }
    Regex("^(\\d+)分$").find(s)?.let {
        val totalMin = it.groupValues[1].toIntOrNull() ?: 0
        val h = totalMin / 60
        val m = totalMin % 60
        return compactDurationFromSeconds(h * 3600L + m * 60L)
    }
    return normalized
}

private fun compactDurationFromSeconds(seconds: Long): String {
    val days = seconds / 86400L
    val hours = (seconds % 86400L) / 3600L
    val minutes = (seconds % 3600L) / 60L
    val rest = seconds % 60L
    return buildString {
        if (days > 0) append(days).append("天")
        if (hours > 0) append(hours).append("小时")
        if (minutes > 0) append(minutes).append("分")
        if (isEmpty()) append(rest).append("秒")
    }
}


fun looksLikeIp(v: String): Boolean = v.contains(".") || v.contains(":")

@Composable
fun TwoColsVisible(l1: String, v1: String, l2: String, v2: String) {
    if (v1.isBlank() && v2.isBlank()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (v1.isNotBlank()) MiniField(l1, v1, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
        if (v2.isNotBlank()) MiniField(l2, v2, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
    }
}

@Composable
fun TwoCols(l1: String, v1: String, l2: String, v2: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniField(l1, v1, Modifier.weight(1f))
        MiniField(l2, v2, Modifier.weight(1f))
    }
}

@Composable
fun MiniField(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.46f), fontWeight = FontWeight.Bold, maxLines = 1)
        Text(value.ifBlank { "-" }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.76f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun eventLabel(type: String): String = when {
    type.contains("online") -> "上线"
    type.contains("offline") -> "离线"
    type.contains("stun") -> "STUN"
    type.contains("ddns") -> "DDNS"
    type.contains("router") -> "路由"
    else -> "事件"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell("每日总结", "实时聚合，最近 7 天", onBack) {
    val scope = rememberCoroutineScope()
    val localDates = remember { recentSevenDates() }
    var dates by remember { mutableStateOf(localDates) }
    var selected by remember { mutableStateOf(localDates.first()) }
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var noteEdit by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf("") }
    var dailyLoadJob by remember { mutableStateOf<Job?>(null) }
    var dailyRequestId by remember { mutableLongStateOf(0L) }
    var dailySyncMessage by remember { mutableStateOf("") }
    var preparedLocalEvents by remember { mutableStateOf<List<EventItem>>(emptyList()) }
    var localSnapshot by remember { mutableStateOf(HomeDailySnapshot(0, 0, 0, 0, false, "")) }
    var localDevices by remember { mutableStateOf(JSONArray()) }

    fun localDailyShell(note: String = ""): JSONObject = JSONObject()
        .put("summary", JSONObject())
        .put("sections", JSONObject())
        .put("note", note)

    fun loadDate(d: String) {
        dailyLoadJob?.cancel()
        val requestId = ++dailyRequestId
        noteText = ""
        data = localDailyShell()
        dailySyncMessage = "正在后台同步…"
        dailyLoadJob = scope.launch {
            val result = runCatching { HubApi(prefs).getDaily(d) }
            if (requestId != dailyRequestId) return@launch
            result.onSuccess {
                val value = it.optJSONObject("daily") ?: it
                data = value
                noteText = value.optString("note")
                dailySyncMessage = ""
            }.onFailure {
                dailySyncMessage = "同步失败，已显示本地缓存"
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { dailyLoadJob?.cancel() }
    }
    LaunchedEffect(Unit) {
        dates = localDates
        selected = localDates.first()
        loadDate(selected)
    }
    // Parsing cache JSON and normalizing the complete event history can be
    // expensive. Prepare it off the UI thread so every entry path opens the
    // summary shell immediately instead of blocking the first frame.
    LaunchedEffect(
        prefs.cacheEvents,
        prefs.cacheDevices,
        prefs.cacheOnlineDevices,
        prefs.cacheOfflineDevices,
        prefs.deviceOverridesJson
    ) {
        preparedLocalEvents = withContext(Dispatchers.Default) {
            val overrides = parseDeviceOverrides(prefs.deviceOverridesJson)
            val devices = applyDeviceOverrides(
                parseDeviceArray(prefs.cacheDevices) +
                    parseDeviceArray(prefs.cacheOnlineDevices) +
                    parseDeviceArray(prefs.cacheOfflineDevices),
                overrides
            )
            applyEventDeviceNames(normalizeDeviceEvents(parseEvents(prefs.cacheEvents)), devices, overrides)
        }
    }
    LaunchedEffect(preparedLocalEvents, selected) {
        val breakdown = withContext(Dispatchers.Default) {
            homeDailyFromEvents(preparedLocalEvents, selected, "本地规范化事件") to
                localDailyDeviceSummary(preparedLocalEvents, selected)
        }
        localSnapshot = breakdown.first
        localDevices = breakdown.second
    }
    if (noteEdit) {
        LabCompactAlertDialog(
            onDismissRequest = { noteEdit = false },
            title = {
                Text(
                    "编辑今日备注",
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = labOutlinedColors(),
                    textStyle = LocalTextStyle.current.copy(fontSize = 14.5.sp, fontFamily = FontFamily.Default, fontWeight = FontWeight.SemiBold),
                    placeholder = { Text("写下今天网络情况、异常判断或处理记录", fontSize = 13.sp) }
                )
            },
            confirmButton = { TextButton(onClick = { scope.launch { runCatching { HubApi(prefs).putDailyNote(selected, noteText) }.onSuccess { loadDate(selected); noteEdit = false } } }) { Text("保存", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { noteEdit = false }) { Text("取消", fontWeight = FontWeight.Bold) } },
            shape = RoundedCornerShape(28.dp),
            containerColor = LAB_POPUP_SURFACE,
            tonalElevation = 0.dp
        )
    }
    ExpressiveCard("日期", selected.ifBlank { "今天" }, Icons.Rounded.CalendarMonth, Color(0xFF2563EB)) {
        Box {
            PillButton("选择日期", Icons.Rounded.CalendarMonth, accent = Color(0xFF2563EB)) { expanded = true }
            LabDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, shape = LabPopupShapes.Menu, containerColor = LAB_MENU_SURFACE, tonalElevation = 0.dp, shadowElevation = 10.dp, modifier = Modifier) {
                dates.take(7).forEachIndexed { idx, d ->
                    val label = when (idx) { 0 -> "今天  $d"; 1 -> "昨天  $d"; 2 -> "前天  $d"; else -> d }
                    LabDropdownMenuItem(text = { Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }, onClick = { selected = d; expanded = false; loadDate(d) }, leadingIcon = if (d == selected) ({ Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) }) else null)
                }
            }
        }
    }
    CertificateExpirySection(prefs)
    if (dailySyncMessage.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .10f)),
        ) {
            Text(
                dailySyncMessage,
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                fontSize = 10.8.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .58f),
            )
        }
    }
    val d = data
    if (d == null) { ExpressiveCard("总结", "暂无数据", Icons.Rounded.Notes, Color(0xFF64748B)) { Text("等待查询", fontSize = 12.sp) } } else {
        val summary = d.optJSONObject("summary") ?: JSONObject()
        ExpressiveCard("概览", "上线 / 下线 / VPN-STUN / DDNS / 备注", Icons.Rounded.Dashboard, LabV2.Cyan) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StatusPill("上线", localSnapshot.up.toString()+"次", Color(0xFF16A34A))
                StatusPill("下线", localSnapshot.down.toString()+"次", Color(0xFFEF4444))
                StatusPill("VPN-STUN", summary.optInt("vpnChanges", localSnapshot.vpn).toString()+"次", Color(0xFF0EA5E9))
                StatusPill("DDNS", summary.optInt("ddnsChanges", localSnapshot.ddns).toString()+"次", Color(0xFFF59E0B))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatusPill("备注", if (noteText.isBlank()) "0条" else "1条", Color(0xFF64748B))
            }
        }
        val sections = d.optJSONObject("sections") ?: JSONObject()
        fun arr(name:String) = sections.optJSONArray(name) ?: JSONArray()
        DailySection("终端情况", if (localDevices.length() > 0) localDevices else arr("devices"), Icons.Rounded.Devices, Color(0xFFF59E0B), kind = "devices")
        DailySection("VPN / STUN", arr("vpn"), Icons.Rounded.VpnKey, LabV2.Cyan, kind = "address")
        DailySection("网络变化", arr("network"), Icons.Rounded.Public, Color(0xFF0EA5E9), kind = "address")
        DailySection("DDNS 状态", arr("ddns"), Icons.Rounded.Dns, Color(0xFF2563EB), kind = "normal")
        ExpressiveCard("今日备注", if (noteText.isBlank()) "未填写" else "已保存", Icons.Rounded.EditNote, Color(0xFF64748B)) {
            if (noteText.isBlank()) Text("暂无备注。可记录今天的网络异常、处理动作或观察结果。", fontSize=12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha=.56f)) else Text(noteText, fontSize=12.5.sp, fontWeight = FontWeight.SemiBold)
            PillButton(if (noteText.isBlank()) "添加备注" else "编辑备注", Icons.Rounded.Edit, accent = Color(0xFF64748B)) { noteEdit = true }
        }
    }
}


@Composable
fun DailySection(title: String, items: JSONArray, icon: ImageVector, accent: Color, kind: String) {
    if (items.length() <= 0) return
    ExpressiveCard(title, "${items.length()} 条", icon, accent) {
        SelectionContainer {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (kind == "devices") 6.dp else 0.dp),
            ) {
                for (i in 0 until items.length()) {
                    val o = items.optJSONObject(i) ?: continue
                    when (kind) {
                        "devices" -> DailyDeviceSummaryRow(o)
                        "address" -> DailyAddressSummaryRow(o)
                        else -> DailyTextSummaryRow(o)
                    }
                    if (i < items.length() - 1) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
                    }
                }
            }
        }
    }
}


@Composable
fun DailyDeviceSummaryRow(o: JSONObject) {
    val text = o.optString("text", o.toString()).replace("\r", "").trim()
    val lines = text.split("\n").map { it.trim() }.filter { it.isNotBlank() }
    val name = cleanApiText(o.optString("name")).ifBlank { lines.firstOrNull().orEmpty() }
    val detailParts = mutableListOf<String>()
    if (o.has("online")) detailParts += "上线 ${o.optInt("online", 0)} 次"
    if (o.has("offline")) detailParts += "下线 ${o.optInt("offline", 0)} 次"
    cleanApiText(o.optString("onlineDurationText")).takeIf { it.isNotBlank() }?.let { detailParts += "在线 ${formatDurationText(it)}" }
    cleanApiText(o.optString("lastIp")).takeIf { it.isNotBlank() }?.let { detailParts += it }
    cleanApiText(o.optString("lastSignal")).takeIf { it.isNotBlank() }?.let { detailParts += it }
    val fallbackDetail = lines.drop(1).joinToString(" · ")
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(name.ifBlank { "未知终端" }, fontSize = 12.6.sp, lineHeight = 15.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            detailParts.joinToString(" · ").ifBlank { fallbackDetail.ifBlank { "暂无详情" } },
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.70f),
            maxLines = 2
        )
    }
}

@Composable
fun DailyAddressSummaryRow(o: JSONObject) {
    val ctx = LocalContext.current
    val rawText = o.optString("text", o.toString()).replace("\r", "").trim()
    val time = cleanApiText(o.optString("time"))
    val name = cleanApiText(o.optString("name")).ifBlank {
        cleanApiText(o.optString("service")).ifBlank {
            val beforeDot = rawText.substringBefore(" · ").trim()
            beforeDot.ifBlank { "网络变化" }
        }
    }
    val address = cleanApiText(o.optString("address")).ifBlank {
        cleanApiText(o.optString("newValue")).ifBlank {
            if (rawText.contains(" · ")) rawText.substringAfterLast(" · ").trim() else ""
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), fontSize = 12.6.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (time.isNotBlank()) Text(time, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f))
        }
        if (address.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { copy(ctx, address) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(address, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            }
        } else {
            Text(rawText.ifBlank { "暂无地址详情" }, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.70f), maxLines = 2)
        }
    }
}

@Composable
fun DailyTextSummaryRow(o: JSONObject) {
    val text = o.optString("text", o.toString()).replace("\r", "").trim()
    Text(text, fontSize=12.sp, fontWeight=FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f), maxLines=3)
}

fun todayDateString(): String = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

fun normalizeHomeOrder(raw: String): List<String> {
    val all = listOf("score", "mini", "router", "exit", "vpn", "devices", "today")
    val parsed = raw.split(",").map { it.trim() }.filter { it in all }.distinct()
    return (parsed + all.filter { it !in parsed }).take(all.size)
}

fun normalizeToolSectionOrder(raw: String): List<String> {
    val all = listOf("net", "public", "device")
    val parsed = raw.split(",").map { it.trim() }.filter { it in all }.distinct()
    return (parsed + all.filter { it !in parsed }).take(all.size)
}

fun maskAddressForUi(value: String?, privacyMode: Boolean): String {
    val v = cleanApiText(value)
    if (!privacyMode || v.isBlank()) return v
    return v
        .replace(Regex("""(?<![\d.])((?:\d{1,3}\.){3}\d{1,3})(?::\d+)?""")) { m ->
            val parts = m.value.split(":", limit = 2)
            val ip = parts[0].split(".")
            val masked = if (ip.size == 4) "${ip[0]}.${ip[1]}.***.***" else "***.***.***.***"
            if (parts.size > 1) "$masked:*****" else masked
        }
        .replace(Regex("""\[([0-9a-fA-F:]{8,})\](?::\d+)?""")) { m ->
            val port = m.value.substringAfter("]:", "")
            if (port.isNotBlank() && port != m.value) "[****:****:****::****]:$port" else "[****:****:****::****]"
        }
        .replace(Regex("""(?i)([0-9a-f]{1,4}:){2,}[0-9a-f:]{1,}"""), "****:****:****::****")
}

fun recentSevenDates(): List<String> {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val cal = Calendar.getInstance()
    val out = mutableListOf<String>()
    repeat(7) {
        out += fmt.format(cal.time)
        cal.add(Calendar.DATE, -1)
    }
    return out
}

data class RouterConfigSnapshot(
    val name: String = "",
    val username: String = "",
    val address: String = "",
    val passwordConfigured: Boolean = false,
    val sessionSeconds: Int = 0,
    val verifyTls: Boolean = false,
    val connected: Boolean = false,
    val state: String = "",
    val message: String = "",
    val routerId: String = "",
) {
    companion object {
        fun fromJson(root: JSONObject): RouterConfigSnapshot = RouterConfigSnapshot(
            name = root.optString("name", ""), username = root.optString("username", ""),
            address = root.optString("address", ""), passwordConfigured = root.optBoolean("passwordConfigured", false),
            sessionSeconds = root.optInt("sessionSeconds", 0), verifyTls = root.optBoolean("verifyTls", false),
            connected = root.optBoolean("connected", false), state = root.optString("state", ""),
            message = root.optString("message", ""),
            // Hub 自报的通道身份。老 Hub 不带这个字段，读出来就是空串。
            routerId = root.optString("routerId", ""),
        )
    }
}

data class RouterConfigUpdate(val name: String, val username: String, val address: String, val password: String? = null) {
    fun toJson(): JSONObject = JSONObject().put("name", name).put("username", username).put("address", address).put("test", true)
        .also { root -> password?.takeIf { it.isNotBlank() }?.let { root.put("password", it) } }
}

@Composable
fun SettingsScreen(
    prefs: AppPrefs,
    routerWorkspace: RouterWorkspace,
    state: AppState,
    autoRefresh: String,
    onAuto: (String) -> Unit,
    onBack: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenOfficialAccount: () -> Unit,
    onOpenHttpsCertificates: () -> Unit,
) = DetailShell(
    title = "APP设置", subtitle = "连接、AI、通知、隐私与关于", onBack = onBack,
    titleStyleOverride = LabTypography.PageTitle.copy(
        fontSize = (LabTypography.PageTitle.fontSize.value - 1f).coerceAtLeast(1f).sp,
        lineHeight = (LabTypography.PageTitle.lineHeight.value - 1f).coerceAtLeast(1f).sp,
    )
) {
    var hub by remember { mutableStateOf(prefs.hub) }
    var hubRouteId by remember { mutableStateOf(prefs.routerHubId) }
    var appToken by remember { mutableStateOf(prefs.token) }
    var dns by remember { mutableStateOf(prefs.hubDns) }
    var routerName by remember { mutableStateOf(prefs.routerDisplayName) }
    var routerUsername by remember { mutableStateOf(prefs.routerUsername) }
    var routerAddress by remember { mutableStateOf(prefs.routerLanUrl) }
    var routerPassword by remember { mutableStateOf(prefs.routerPassword) }
    var routerPasswordConfigured by remember { mutableStateOf(prefs.routerPasswordConfigured) }
    var routerConfigLoading by remember { mutableStateOf(false) }
    var routerConfigSaving by remember { mutableStateOf(false) }
    var userEditedRouter by remember { mutableStateOf(false) }
    var connectionExpanded by remember { mutableStateOf(true) }
    var routerExpanded by remember { mutableStateOf(false) }
    var officialAccount by remember(prefs.hubRoot, prefs.token) { mutableStateOf<OfficialAccountSnapshot?>(null) }
    var officialAccountError by remember(prefs.hubRoot, prefs.token) { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val settingsMint = Color(0xFF10A9C8)
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val officialAccountRepository = remember(prefs.hubRoot, prefs.token) { OfficialAccountRepository(prefs) }

    LaunchedEffect(officialAccountRepository) {
        try {
            officialAccount = officialAccountRepository.status()
            officialAccountError = false
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            officialAccountError = true
        }
    }

    fun hasVerifiedBinding(candidateHub: String, candidateToken: String): Boolean =
        prefs.hub == candidateHub && prefs.token == candidateToken &&
            prefs.verifiedHubBindingDigest == workspaceDigest(candidateHub + "|" + candidateToken)

    LaunchedEffect(prefs.hub, prefs.token) {
        val requestedHub = prefs.hub
        val requestedToken = prefs.token
        if (requestedHub.isBlank() || requestedToken.isBlank()) return@LaunchedEffect
        routerConfigLoading = true
        runCatching { HubApi(prefs).getRouterConfig() }.onSuccess { config ->
            if (!userEditedRouter && !prefs.pendingRouterSettings && !prefs.pendingHubIdentity &&
                config.name.isNotBlank() && hub == requestedHub && appToken == requestedToken &&
                (hasVerifiedBinding(requestedHub, requestedToken) || workspaceMatchesRouterConfig(
                    prefs.workspaceId, routerWorkspace.model, routerWorkspace.name,
                    prefs.routerDisplayName, config.name))) {
                if (config.name.isNotBlank() || routerName.isBlank()) {
                    routerName = config.name
                    prefs.routerDisplayName = config.name
                }
                if (config.username.isNotBlank() || routerUsername.isBlank()) {
                    routerUsername = config.username
                    prefs.routerUsername = config.username
                }
                if (config.address.isNotBlank() || routerAddress.isBlank()) {
                    routerAddress = config.address
                    prefs.routerLanUrl = config.address
                }
                routerPasswordConfigured = config.passwordConfigured
                prefs.routerPasswordConfigured = config.passwordConfigured
            }
        }.onFailure {
            if (it is CancellationException) throw it
            if (hub == requestedHub && appToken == requestedToken && !prefs.pendingHubIdentity)
                msg = "路由器配置读取失败：${uiMessageZh(it.message.orEmpty())}"
        }
        routerConfigLoading = false
    }

    SettingsExpandableCard(
        title = "连接设置",
        expanded = connectionExpanded,
        onToggle = { connectionExpanded = !connectionExpanded },
        leading = { SettingsCardLeading(Icons.Rounded.Link, Color(0xFF2563EB)) },
    ) {
        if (prefs.workspaceId != DEFAULT_ROUTER_WORKSPACE_ID && appToken.isBlank()) {
            Text(
                "需先填写该路由访问令牌：输入此路由的 APP_TOKEN 后点“保存设置”。令牌仅保存在当前路由器工作区。",
                style = LabTypography.Supporting,
                color = LabV2.Amber,
            )
        }
        SettingsAddressField(
            label = "Hub 地址",
            value = hub,
            onValueChange = { hub = it },
            placeholder = "192.168.1.2:58443",
            history = { HistoryDropdown("hub", prefs) { picked -> hub = picked } },
        )
        if (prefs.workspaceId.startsWith("local_")) {
            LabeledInput("Hub 路由标识", "例如：be50", hubRouteId, { hubRouteId = it })
            Text(
                "独立 Hub 只需填写地址和专属令牌；路由标识可留空。",
                style = LabTypography.Supporting,
                color = LabV2.InkMuted,
            )
        }
        SettingsPasswordField(
            label = "APP Token",
            value = appToken,
            onValueChange = { appToken = it },
            placeholder = "Hub APP_TOKEN",
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("DNS", style = LabTypography.FieldLabel.copy(color = LabV2.InkMuted), modifier = Modifier.padding(start = 2.dp))
                CompactTextField(dns, { dns = it }, Modifier.fillMaxWidth(), placeholder = "223.5.5.5")
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("同步", style = LabTypography.FieldLabel.copy(color = LabV2.InkMuted), modifier = Modifier.padding(start = 2.dp))
                Surface(
                    Modifier.fillMaxWidth().height(LabV2.FieldHeight),
                    shape = LabV2.FieldShape,
                    color = LabV2.FieldSoft,
                    border = BorderStroke(1.dp, LabV2.BorderStrong.copy(alpha = .78f)),
                ) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.WifiTethering,
                            null,
                            Modifier.size(16.dp),
                            tint = if (state.realtimeDataFresh) LabV2.Green else if (state.mqttConnected) LabV2.Amber else LabV2.InkMuted,
                        )
                        Spacer(Modifier.width(6.dp))
                        val syncLabel = if (state.realtimeFallbackActive && state.realtimeDataFresh) "备用链路更新中" else when (val realtime = state.mqttState) {
                            HubRealtimeState.Connected -> if (state.realtimeDataFresh) "实时数据正常" else if (state.lastRouterRealtimeAt > 0L) "数据暂未更新" else "等待首帧"
                            HubRealtimeState.Connecting -> "正在连接"
                            is HubRealtimeState.Reconnecting -> "重连 ${realtime.attempt}/${realtime.maxAttempts}"
                            HubRealtimeState.Disabled -> "实时未连接"
                        }
                        Text(
                            syncLabel,
                            style = LabTypography.FieldValue.copy(color = LabV2.Ink),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        SettingsConnectionStatusRow(
            settingsConnectionStatus(
                message = msg,
                stateMessage = state.message,
                realtimeState = state.mqttState,
                hubConnected = state.hubConnected,
                mqttConnected = state.mqttConnected,
                realtimeDataFresh = state.realtimeDataFresh,
                lastRouterRealtimeAt = state.lastRouterRealtimeAt,
                realtimeFallbackActive = state.realtimeFallbackActive,
            )
        )
    }

    SettingsExpandableCard(
        title = "路由器配置",
        expanded = routerExpanded,
        onToggle = { routerExpanded = !routerExpanded },
        leading = {
            SettingsRoundedIconContainer(Color(0xFFEBF4FD)) {
                RouterModelArtwork(routerWorkspace.model, routerWorkspace.name, routerWorkspace.routerId)
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("名称", style = LabTypography.FieldLabel.copy(color = LabV2.InkMuted), modifier = Modifier.padding(start = 2.dp))
            CompactTextField(routerName, {
                routerName = it
                userEditedRouter = true
            }, placeholder = "例如：BE50")
        }
        SettingsAddressField(
            label = "管理地址",
            value = routerAddress,
            onValueChange = {
                routerAddress = it
                userEditedRouter = true
            },
            placeholder = "192.168.1.1",
            history = { HistoryDropdown("router_address", prefs) { picked -> routerAddress = picked; userEditedRouter = true } },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("账号", style = LabTypography.FieldLabel.copy(color = LabV2.InkMuted), modifier = Modifier.padding(start = 2.dp))
                CompactTextField(routerUsername, {
                    routerUsername = it
                    userEditedRouter = true
                }, placeholder = "路由器管理账号")
            }
            SettingsPasswordField(
                label = "密码",
                value = routerPassword,
                onValueChange = {
                    routerPassword = it
                    userEditedRouter = true
                },
                modifier = Modifier.weight(1f),
                placeholder = if (routerPasswordConfigured) "已配置，留空不修改" else "路由器管理密码",
            )
        }
        if (routerConfigLoading) Text("正在从 Hub 读取路由器配置…", fontSize = 10.5.sp, color = LabV2.InkMuted)
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            if (routerConfigSaving) return@Button
            val cleanHub = normalizeHubBaseUrl(hub)
            val cleanAppToken = appToken.trim()
            val cleanRouterName = routerName.trim()
            val cleanRouterAddress = routerAddress.trim()
            val cleanRouterUsername = routerUsername.trim()
            val cleanRouterPassword = routerPassword.trim()
            try {
                val expectedName = prefs.expectedHubRouterName.ifBlank { routerWorkspace.name }
                state.stopRealtime()
                prefs.saveConnectionSettings(
                    cleanHub,
                    cleanAppToken,
                    dns,
                    hubRouteId,
                    if (userEditedRouter) RouterConfigUpdate(
                        cleanRouterName,
                        cleanRouterUsername,
                        cleanRouterAddress,
                        cleanRouterPassword.takeIf(String::isNotBlank),
                    ) else null,
                    expectedName,
                )
                toast(ctx, "设置已保存，正在连接新地址")
            } catch (error: Exception) {
                msg = "设置未保存：${uiMessageZh(error.message.orEmpty())}"
                scope.launch { state.startRealtime() }
            }
        }, modifier = Modifier.weight(1f).heightIn(min = 40.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp), shape = LabV2.ButtonShape, colors = ButtonDefaults.buttonColors(containerColor = settingsMint, contentColor = Color.White)) {
            Icon(Icons.Rounded.Save, null, Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(if (routerConfigSaving) "保存中" else "保存设置", style = LabTypography.Button, color = Color.White, maxLines = 1)
        }
        Button(onClick = {
            if (prefs.hub != normalizeHubBaseUrl(hub) || prefs.token != appToken.trim() ||
                prefs.hubDns != dns.trim() || userEditedRouter) {
                msg = "请先保存设置，再校准数据"
                return@Button
            }
            scope.launch {
                msg = "正在校准数据"
                runCatching {
                    state.networkChanged()
                    state.startRealtime()
                    state.refreshAll(forceHealth = true, forceFull = true)
                    if (!state.hubConnected) error(state.message)
                }.onSuccess {
                    msg = ""
                    toast(ctx, "数据校准完成")
                }.onFailure { msg = "校准失败：${uiMessageZh(it.message.orEmpty())}" }
            }
        }, modifier = Modifier.weight(1f).heightIn(min = 40.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp), shape = LabV2.ButtonShape, colors = ButtonDefaults.buttonColors(containerColor = settingsMint, contentColor = Color.White)) {
            Icon(Icons.Rounded.Sync, null, Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text("立即校准", style = LabTypography.Button, color = Color.White, maxLines = 1)
        }
    }

    val accountSnapshot = officialAccount
    val officialStatus = officialAccountEntryStatus(accountSnapshot, officialAccountError)
    SettingsEntryCard(
        title = "锐捷官方账号",
        leading = { SettingsCardLeading(Icons.Rounded.Person, Color(0xFF64748B)) },
        trailing = {
            Text(officialStatus, fontSize = 12.sp, color = if (officialStatus == "已授权") LabV2.Green else LabV2.InkMuted)
            Icon(Icons.Rounded.ChevronRight, "打开锐捷官方账号", Modifier.size(20.dp), tint = LabV2.Primary)
        },
        onClick = onOpenOfficialAccount,
    )
    SettingsEntryCard(
        title = "HTTPS 与证书",
        leading = { SettingsCardLeading(Icons.Rounded.Lock, Color(0xFF0F766E)) },
        onClick = onOpenHttpsCertificates,
    )
    SettingsEntryCard(
        title = "AI 与模型",
        leading = { SettingsCardLeading(Icons.Rounded.SmartToy, LabV2.Cyan) },
        onClick = onOpenAi,
    )

    var privacy by remember { mutableStateOf(prefs.privacyMode) }
    ExpressiveCard("隐私模式", "隐藏首页公网 IPv4 / IPv6 / VPN-STUN 地址，点击复制仍复制真实地址。", Icons.Rounded.VisibilityOff, LabV2.Cyan, titleFontSize = 14.5.sp) {
        PillButton(if (privacy) "关闭隐私模式" else "开启隐私模式", Icons.Rounded.VpnKey, accent = settingsMint) {
            privacy = !privacy
            prefs.privacyMode = privacy
        }
    }
    ExpressiveCard("关于", "Kotlin + Compose · Material 3 Expressive × One UI", Icons.Rounded.Info, Color(0xFF64748B), titleFontSize = 14.5.sp) {
        Text("极客网探\n版本 ${AppVersion.NAME} build ${AppVersion.CODE}\n${AppVersion.CHANGELOG.firstOrNull()?.first.orEmpty()}", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .70f), fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, lineHeight = 19.sp)
    }
}

private class HubAuthInterceptor(private val tokenProvider: () -> String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val request = chain.request()
        val path = request.url.encodedPath
        // Hub may be deployed under a reverse-proxy path prefix. Match any /api/
        // segment so every Hub API request, including /api/router/*, is authorized.
        if (!path.contains("/api/")) return chain.proceed(request)

        val appToken = tokenProvider().trim()
        if (appToken.isBlank()) {
            throw HubAuthenticationException(0, "Hub API认证失败：APP_TOKEN 为空")
        }
        return chain.proceed(
            request.newBuilder()
                .header("Authorization", "Bearer $appToken")
                .build()
        )
    }
}

class HubApi(private val prefs: AppPrefs, hubOverride: String? = null, tokenOverride: String? = null) {
    // A request started before a workspace switch must keep its original target.
    private val targetHub = hubOverride ?: prefs.hub
    private val targetToken = tokenOverride ?: prefs.token
    private val connectionKey = HubConnectionRequests.key(prefs.workspaceId, targetHub, targetToken)
    private val connectionGeneration = HubConnectionRequests.generation(connectionKey)
    private val client = hubTransportClient()
        .dns(CustomDns(prefs.hubDns))
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(HubAuthInterceptor { targetToken })
        .build()
    private val shortControlClient = client.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .build()
    private val snapshotClient = boundedSnapshotClient(client)
    private val childGuardClient = client.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(11, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()
    // Reads are idempotent, so a keep-alive connection that the tunnel/proxy
    // already recycled may safely be retried on a fresh socket. Writes keep the
    // non-retrying client: replaying a POST could duplicate a router command.
    private val childGuardReadClient = client.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(11, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun health(): String = withContext(Dispatchers.IO) {
        if (targetHub.isBlank()) return@withContext "失败：Hub 地址为空"
        "连接成功：${retryText("/health", 3)}"
    }

    suspend fun healthWithRetry(attempts: Int = 3): String = withContext(Dispatchers.IO) {
        if (targetHub.isBlank()) throw RuntimeException("Hub 地址为空，请先输入")
        retryText("/health", attempts)
    }

    suspend fun keepaliveWithRetry(attempts: Int = 3): String = withContext(Dispatchers.IO) {
        if (targetHub.isBlank()) throw RuntimeException("Hub 地址为空，请先输入")
        retryText("/api/sync/revision", attempts)
    }

    suspend fun getSyncSnapshot(): HubSyncSnapshot = withContext(Dispatchers.IO) {
        val root = try {
            JSONObject(requestText("/api/sync/snapshot", requestClient = snapshotClient))
        } catch (error: HubHttpException) {
            if (error.statusCode == 404 || error.statusCode == 405) throw HubSyncUnsupported("Hub 不支持增量同步")
            throw error
        }
        val status = root.optJSONObject("status") ?: JSONObject()
        val devices = root.optJSONObject("devices") ?: JSONObject()
        HubSyncSnapshot(
            revision = root.optLong("revision", root.optLong("sequence", 0L)),
            statusRoot = JSONObject().put("ok", true).put("data", status),
            watchedDevices = parseDeviceArray((devices.optJSONArray("watched") ?: JSONArray()).toString()),
            onlineDevices = parseDeviceArray((devices.optJSONArray("online") ?: JSONArray()).toString()),
            offlineDevices = parseDeviceArray((devices.optJSONArray("offline") ?: JSONArray()).toString()),
            events = parseEvents((root.optJSONArray("events") ?: JSONArray()).toString())
        )
    }

    suspend fun getSyncChanges(since: Long): HubSyncChanges = withContext(Dispatchers.IO) {
        val root = try {
            requestJsonShort("/api/sync/changes?since=$since&limit=500")
        } catch (error: HubHttpException) {
            if (error.statusCode == 404 || error.statusCode == 405) throw HubSyncUnsupported("Hub 不支持增量同步")
            throw error
        }
        HubSyncChanges(
            revision = root.optLong("revision", since),
            nextRevision = root.optLong("nextRevision", since),
            fullRequired = root.optBoolean("fullRequired", false),
            hasMore = root.optBoolean("hasMore", false),
            changes = root.optJSONArray("changes") ?: JSONArray()
        )
    }

    suspend fun getStatus(): JSONObject = withContext(Dispatchers.IO) { requestJsonShort("/api/status") }
    suspend fun getHttpsStatus(): JSONObject = withContext(Dispatchers.IO) { requestJsonShort("/api/https/status") }
    suspend fun listHttpsImportFiles(): JSONObject = withContext(Dispatchers.IO) {
        requestHttpsManaged("/api/https/import/list", "GET", null)
    }
    suspend fun saveHttpsConfig(body: JSONObject): JSONObject = withContext(Dispatchers.IO) { requestHttpsManaged("/api/https/config", "POST", body) }
    suspend fun setHttpsEnabled(enabled: Boolean): JSONObject = withContext(Dispatchers.IO) {
        requestHttpsManaged("/api/https/enable", "POST", JSONObject().put("enabled", enabled))
    }
    suspend fun importHttpsManual(body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        check(hubHttpsUsesEncryptedTransport(targetHub)) { "私钥只能通过 HTTPS 上传；首次配置请使用 NAS 本地证书文件" }
        requestHttpsManaged("/api/https/import/manual", "POST", body)
    }
    suspend fun importHttpsLocal(certPath: String, keyPath: String, domain: String): JSONObject = withContext(Dispatchers.IO) {
        requestHttpsManaged("/api/https/import/local", "POST", JSONObject()
            .put("certPath", certPath).put("keyPath", keyPath).put("domain", domain))
    }
    suspend fun deleteHttpsCertificate(): JSONObject = withContext(Dispatchers.IO) {
        requestHttpsManaged("/api/https/certificate", "DELETE", null)
    }
    suspend fun getRouterDashboard(): JSONObject = withContext(Dispatchers.IO) {
        requireRouterStatus(requestJsonShort("/api/router/dashboard"))
    }
    suspend fun requestRouterDashboardRefresh(): Long = withContext(Dispatchers.IO) {
        requireRouterStatus(requestJsonShort("/api/router/dashboard/refresh", "POST", JSONObject()))
            .optLong("refreshNonce", 0L)
    }
    suspend fun getRouterCredentials(): JSONObject = withContext(Dispatchers.IO) {
        requireRouterStatus(requestJsonShort("/api/router/dashboard/credentials"))
    }
    suspend fun requestRouterCredentialsRefresh(): Long = withContext(Dispatchers.IO) {
        requireRouterStatus(requestJsonShort("/api/router/dashboard/credentials/refresh", "POST", JSONObject()))
            .optLong("refreshNonce", 0L)
    }
    suspend fun getRouterConfig(): RouterConfigSnapshot = withContext(Dispatchers.IO) {
        RouterConfigSnapshot.fromJson(requireRouterStatus(requestJsonShort("/api/router/config")))
    }
    /** Hub 自报的局域网直连地址。拿不到就返回 null，让调用方保留上一次的已知值。 */
    suspend fun getReachability(): JSONObject? = withContext(Dispatchers.IO) {
        runCatching { requestJsonShort("/api/hub/reachability") }.getOrNull()?.takeIf { it.optBoolean("ok") }
    }
    suspend fun putRouterConfig(config: RouterConfigUpdate): RouterConfigSnapshot = withContext(Dispatchers.IO) {
        RouterConfigSnapshot.fromJson(requireRouterStatus(requestJson("/api/router/config", "PUT", config.toJson())))
    }
    suspend fun getDevices(online: Boolean): List<DeviceItem> = withContext(Dispatchers.IO) {
        val path = if (online) "/api/devices?view=online" else "/api/devices"
        val root = requestJson(path)
        parseDeviceArray((root.optJSONArray("devices") ?: JSONArray()).toString())
    }
    suspend fun getEvents(): List<EventItem> = withContext(Dispatchers.IO) {
        val root = requestJson("/api/events")
        parseEvents((root.optJSONArray("events") ?: JSONArray()).toString()).reversed()
    }
    suspend fun getAgentUpdateStatus(): AgentUpdateInfo = withContext(Dispatchers.IO) {
        val root = requestJson("/api/agent/update/status")
        AgentUpdateInfo(
            currentVersion = root.optString("currentVersion", "未知"),
            latestVersion = root.optString("latestVersion", "未知"),
            updateAvailable = root.optBoolean("updateAvailable", false),
            state = root.optString("state", "idle"),
            message = root.optString("message", ""),
            lastSeenAt = root.optString("lastSeenAt", "")
        )
    }
    suspend fun requestAgentUpdateCheck(): JSONObject = withContext(Dispatchers.IO) {
        requestJson("/api/agent/update/check", "POST", JSONObject())
    }
    suspend fun requestAgentUpdate(): JSONObject = withContext(Dispatchers.IO) {
        requestJson(
            "/api/agent/update",
            "POST",
            JSONObject().put("manifestUrl", UpdateRepository.AGENT_MANIFEST).put("installerUrl", UpdateRepository.AGENT_INSTALLER)
        )
    }
    suspend fun requestAgentCleanup(): JSONObject = withContext(Dispatchers.IO) {
        requestJson("/api/agent/cleanup", "POST", JSONObject())
    }
    suspend fun getTcpPeakTask(wanId: String = "", taskId: String = ""): TcpPeakSnapshot = withContext(Dispatchers.IO) {
        TcpPeakSnapshot.fromRelayJson(requestJsonShort(tcpPeakTaskPath(wanId, taskId)))
    }
    suspend fun startTcpPeakTask(config: TcpPeakConfig): TcpPeakSnapshot = withContext(Dispatchers.IO) {
        val body = config.toRelayStartJson()
        TcpPeakSnapshot.fromRelayJson(requestJsonShort("/api/tcp-session-test/start", "POST", body))
    }
    suspend fun stopTcpPeakTask(taskId: String, wanId: String = ""): TcpPeakSnapshot = withContext(Dispatchers.IO) {
        TcpPeakSnapshot.fromRelayJson(
            requestJsonShort("/api/tcp-session-test/stop", "POST", tcpPeakStopBody(wanId, taskId))
        )
    }
    suspend fun getAgentCleanupStatus(commandId: String): JSONObject = withContext(Dispatchers.IO) {
        requestJson("/api/agent/cleanup/status?commandId=${URLEncoder.encode(commandId, "UTF-8")}")
    }
    suspend fun deleteEvent(id: Int): String = withContext(Dispatchers.IO) {
        requestText("/api/events/$id", "DELETE")
    }
    suspend fun sendWol(mac: String): JSONObject = withContext(Dispatchers.IO) {
        requestJson("/api/wol", "POST", JSONObject().put("mac", mac))
    }
    suspend fun getDaily(date: String? = null): JSONObject = withContext(Dispatchers.IO) {
        requestJson(if (date.isNullOrBlank()) "/api/daily/latest" else "/api/daily?date=$date")
    }
    suspend fun getDailyList(): JSONObject = withContext(Dispatchers.IO) { requestJson("/api/daily/list") }
    suspend fun putDailyNote(date: String, note: String): JSONObject = withContext(Dispatchers.IO) {
        requestJson("/api/daily/note?date=$date", "PUT", JSONObject().put("note", note))
    }

    private fun retryText(path: String, attempts: Int): String {
        var last: Exception? = null
        repeat(attempts.coerceAtLeast(1)) { idx ->
            try {
                return requestText(path, requestClient = shortControlClient)
            } catch (error: Exception) {
                HubConnectionRequests.requireCurrent(connectionKey, connectionGeneration)
                if (error is CancellationException) throw error
                last = error
                if (idx < attempts - 1) Thread.sleep(650)
            }
        }
        val reason = last?.message ?: "未知错误"
        throw RuntimeException("已尝试 ${attempts.coerceAtLeast(1)} 次仍失败：$reason")
    }

    internal fun requestJson(path: String, method: String = "GET", body: JSONObject? = null): JSONObject =
        JSONObject(requestText(path, method, body?.toString()))

    internal fun requestJsonShort(path: String, method: String = "GET", body: JSONObject? = null): JSONObject =
        JSONObject(requestText(path, method, body?.toString(), shortControlClient))

    internal fun requestChildGuardJson(path: String, method: String, body: JSONObject?): JSONObject =
        JSONObject(requestText(
            path,
            method,
            body?.toString(),
            if (method.equals("GET", true)) childGuardReadClient else childGuardClient,
        ))

    private fun requestHttpsManaged(path: String, method: String, body: JSONObject?): JSONObject =
        JSONObject(requestText(path, method, body?.toString(), client, management = true, adminToken = prefs.httpsAdminToken))

    private fun jsonRequest(
        path: String,
        method: String,
        json: String?,
        requestClient: OkHttpClient,
        management: Boolean = false,
        adminToken: String = "",
    ): Request {
        val pendingReadAllowed = method.equals("GET", true) && path in setOf(
            "/api/router/config", "/api/routers", "/api/official-account", "/api/https/status", "/api/https/import/list",
        )
        if (prefs.pendingHubIdentity && !pendingReadAllowed)
            throw java.io.IOException("设置已保存，等待确认目标路由器身份")
        if (targetHub.isBlank()) throw RuntimeException("Hub 地址为空，请先输入")
        val requestBuilder = Request.Builder()
            .url(joinUrl(validateHubTransportAddress(targetHub), path))
            .header("Accept", "application/json")
        if (management) {
            requestBuilder.header("X-LabProbe-Confirm", "https-management")
            if (adminToken.isNotBlank()) requestBuilder.header("X-LabProbe-Admin-Token", adminToken)
        }
        val body = json?.toRequestBody("application/json; charset=utf-8".toMediaType())
        return when (method.uppercase(Locale.ROOT)) {
            "GET" -> requestBuilder.get().build()
            "POST" -> requestBuilder.post(body ?: "{}".toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            "PUT" -> requestBuilder.put(body ?: "{}".toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            "PATCH" -> requestBuilder.patch(body ?: "{}".toRequestBody("application/json; charset=utf-8".toMediaType())).build()
            "DELETE" -> if (body == null) requestBuilder.delete().build() else requestBuilder.delete(body).build()
            else -> error("Unsupported method $method")
        }
    }

    private fun readTextResponse(request: Request, call: Call, response: okhttp3.Response): String {
        HubConnectionRequests.requireCurrent(connectionKey, connectionGeneration)
        val text = response.body?.string().orEmpty()
        HubConnectionRequests.requireCurrent(connectionKey, connectionGeneration)
        if (HubConnectionRequests.wasCancelled(call)) throw CancellationException("连接已切换，请求已停止")
        routerApiException(request.url.encodedPath, text)?.let { throw it }
        if (response.code == 401 || response.code == 403) {
            val serverMsg = runCatching {
                JSONObject(text).let { root ->
                    root.optString("error").ifBlank { root.optString("message") }.ifBlank { root.optString("errorCode") }
                }
            }.getOrNull()?.takeIf { it.isNotBlank() }
            if (request.url.encodedPath.contains("/api/https") && serverMsg != null) {
                throw HubHttpException(response.code, serverMsg)
            }
            throw HubAuthenticationException(response.code, "APP_TOKEN 错误：请检查 Hub API Authorization")
        }
        if (!response.isSuccessful) {
            val serverMsg = runCatching {
                JSONObject(text).let { root ->
                    root.optString("error").ifBlank { root.optString("message") }.ifBlank { root.optString("errorCode") }
                }
            }.getOrNull()?.takeIf { it.isNotBlank() }
            if (serverMsg != null) throw HubHttpException(response.code, serverMsg)
            if (request.url.encodedPath.contains("/api/router/") &&
                !request.url.encodedPath.contains("/config") &&
                !request.url.encodedPath.contains("/child-guard")
            ) {
                throw RouterStatusUnavailableException()
            }
            throw HubHttpException(response.code, "HTTP ${response.code}: $text")
        }
        return text
    }

    internal fun requestText(
        path: String,
        method: String = "GET",
        json: String? = null,
        requestClient: OkHttpClient = client,
        management: Boolean = false,
        adminToken: String = "",
    ): String {
        HubConnectionRequests.requireCurrent(connectionKey, connectionGeneration)
        val request = jsonRequest(path, method, json, requestClient, management, adminToken)
        val call = requestClient.newCall(request)
        HubConnectionRequests.register(connectionKey, connectionGeneration, call)
        try {
            return call.execute().use { readTextResponse(request, call, it) }
        } catch (error: java.io.IOException) {
            HubConnectionRequests.requireCurrent(connectionKey, connectionGeneration)
            if (HubConnectionRequests.wasCancelled(call)) throw CancellationException("连接已切换，请求已停止", error)
            throw error
        } finally {
            HubConnectionRequests.remove(connectionKey, call)
        }
    }

    internal suspend fun requestJsonShortCancellable(path: String, method: String = "GET", body: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
            HubConnectionRequests.requireCurrent(connectionKey, connectionGeneration)
            val request = jsonRequest(path, method, body?.toString(), shortControlClient)
            val call = shortControlClient.newCall(request)
            HubConnectionRequests.register(connectionKey, connectionGeneration, call)
            try {
                JSONObject(call.awaitCancellableResponse().use { readTextResponse(request, call, it) })
            } catch (error: java.io.IOException) {
                HubConnectionRequests.requireCurrent(connectionKey, connectionGeneration)
                if (HubConnectionRequests.wasCancelled(call)) throw CancellationException("连接已切换，请求已停止", error)
                throw error
            } finally {
                HubConnectionRequests.remove(connectionKey, call)
            }
        }

    internal suspend fun downloadToStream(path: String, output: OutputStream): Long = suspendCancellableCoroutine { continuation ->
        HubConnectionRequests.requireCurrent(connectionKey, connectionGeneration)
        if (prefs.pendingHubIdentity) throw java.io.IOException("设置已保存，等待确认目标路由器身份")
        if (targetHub.isBlank()) throw RuntimeException("Hub 地址为空，请先输入")
        val request = Request.Builder()
            .url(joinUrl(validateHubTransportAddress(targetHub), path))
            .header("Accept", "application/zip")
            .get()
            .build()
        val call = client.newCall(request)
        HubConnectionRequests.register(connectionKey, connectionGeneration, call)
        continuation.invokeOnCancellation {
            call.cancel()
            runCatching { output.close() }
        }
        call.enqueue(object : okhttp3.Callback {
            override fun onFailure(call: Call, error: java.io.IOException) {
                HubConnectionRequests.remove(connectionKey, call)
                if (continuation.isActive) continuation.resumeWithException(error)
            }

            override fun onResponse(call: Call, response: okhttp3.Response) {
                if (!continuation.isActive) {
                    response.close()
                    HubConnectionRequests.remove(connectionKey, call)
                    return
                }
                val worker = Thread({
                    try {
                        HubConnectionRequests.requireCurrent(connectionKey, connectionGeneration)
                        if (!response.isSuccessful) {
                            val message = response.body?.string().orEmpty()
                            throw HubHttpException(response.code, message.ifBlank { "下载失败：HTTP ${response.code}" })
                        }
                        if (response.code == 401 || response.code == 403) {
                            throw HubAuthenticationException(response.code, "APP_TOKEN 错误：请检查 Hub API Authorization")
                        }
                        val body = response.body ?: throw HubHttpException(response.code, "下载内容为空")
                        if (body.contentLength() > 5L * 1024L * 1024L) throw HubHttpException(response.code, "下载内容超过 5 MB 限制")
                        var total = 0L
                        val buffer = ByteArray(64 * 1024)
                        body.byteStream().use { input ->
                            output.buffered().use { target ->
                                while (continuation.isActive) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    total += read
                                    if (total > 5L * 1024L * 1024L) throw HubHttpException(response.code, "下载内容超过 5 MB 限制")
                                    target.write(buffer, 0, read)
                                }
                                target.flush()
                            }
                        }
                        HubConnectionRequests.requireCurrent(connectionKey, connectionGeneration)
                        if (HubConnectionRequests.wasCancelled(call)) throw CancellationException("连接已切换，请求已停止")
                        if (continuation.isActive) continuation.resume(total)
                    } catch (error: Throwable) {
                        if (continuation.isActive) continuation.resumeWithException(error)
                    } finally {
                        response.close()
                        HubConnectionRequests.remove(connectionKey, call)
                    }
                }, "LabProbe-download")
                worker.isDaemon = true
                worker.start()
            }
        })
    }

    private fun requireRouterStatus(root: JSONObject): JSONObject {
        if (root.has("ok") && !root.optBoolean("ok")) {
            routerApiException("/api/router", root.toString())?.let { throw it }
            throw RouterStatusUnavailableException()
        }
        return root
    }

    private fun routerApiException(path: String, text: String): RuntimeException? {
        if (!path.contains("/api/router")) return null
        if (path.contains("/api/router/child-guard")) return null
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (root.optBoolean("ok", false)) return null
        val code = root.optString("code").ifBlank { root.optString("errorCode") }
            .ifBlank { root.optString("error") }.uppercase(Locale.ROOT)
        val message = root.optString("message").ifBlank { root.optString("error") }.trim()
        return when (code) {
            "HUB_NO_ROUTER_DATA", "ROUTER_NOT_CONFIGURED" ->
                HubRouterNoDataException("Hub 在线，路由器数据暂不可用")
            "LOGIN_FAILED", "AUTH_EXPIRED", "SESSION_EXPIRED" ->
                HubRouterLoginException(uiMessageZh(message).ifBlank { "Hub 登录路由器失败" })
            "ROUTER_UNREACHABLE", "RPC_TIMEOUT", "RPC_HTTP_ERROR", "RPC_INVALID_RESPONSE", "RPC_PATH_NOT_FOUND" ->
                HubRouterLoginException("Hub 暂时无法读取路由器管理接口")
            "INVALID_IPV6_CONFIG", "IPV6_SAVE_REJECTED", "IPV6_CONFIG_INVALID" ->
                IllegalArgumentException(message.ifBlank { "IPv6 配置无效" })
            else -> null
        }
    }
}

class CustomDns(private val server: String) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val trimmedHost = hostname.trim().trimEnd('.')
        runCatching { InetAddress.getByName(trimmedHost) }.getOrNull()?.let { return listOf(it) }

        if (server.equals("system", true) || server.isBlank()) {
            return Dns.SYSTEM.lookup(trimmedHost).filterNot { it.hostAddress == "127.0.0.1" }
        }

        val systemResult = runCatching {
            Dns.SYSTEM.lookup(trimmedHost).filterNot { it.hostAddress == "127.0.0.1" }
        }.getOrNull().orEmpty()
        if (systemResult.isNotEmpty()) {
            return systemResult
        }

        val v6 = DnsWire.query(trimmedHost, server, 28)
        val v4 = DnsWire.query(trimmedHost, server, 1).filter { it != "127.0.0.1" }
        val all = (v6 + v4).distinct().mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }
        return all.ifEmpty { systemResult }
    }
}

object DnsWire {
    fun query(host: String, server: String, qtype: Int): List<String> = runCatching {
        DatagramSocket().use { socket ->
            socket.soTimeout = 2500
            val target = InetAddress.getByName(server.trim())
            val packet = buildQuery(SecureRandom().nextInt(65535), host.trim().trimEnd('.'), qtype)
            socket.send(DatagramPacket(packet, packet.size, target, 53))
            val buf = ByteArray(1500); val resp = DatagramPacket(buf, buf.size); socket.receive(resp)
            parseResponse(buf.copyOf(resp.length), qtype)
        }
    }.getOrDefault(emptyList())
    private fun buildQuery(id: Int, host: String, qtype: Int): ByteArray { val out = ByteArrayOutputStream(); val d = DataOutputStream(out); d.writeShort(id); d.writeShort(0x0100); d.writeShort(1); d.writeShort(0); d.writeShort(0); d.writeShort(0); host.split('.').forEach { val b=it.toByteArray(); d.writeByte(b.size); d.write(b) }; d.writeByte(0); d.writeShort(qtype); d.writeShort(1); return out.toByteArray() }
    private fun parseResponse(data: ByteArray, qtype: Int): List<String> {
        if (data.size < 12) return emptyList()
        val an = u16(data, 6)
        var off = 12
        while (off < data.size && data[off].toInt() != 0) off += 1 + (data[off].toInt() and 0xff)
        off += 5
        val list = mutableListOf<String>()
        for (index in 0 until an) {
            off = skipName(data, off)
            if (off + 10 > data.size) break
            val type = u16(data, off); off += 2
            off += 2
            off += 4
            val len = u16(data, off); off += 2
            if (off + len > data.size) break
            if (type == qtype) {
                when (type) {
                    1 -> if (len == 4) list += InetAddress.getByAddress(data.copyOfRange(off, off + 4)).hostAddress ?: ""
                    28 -> if (len == 16) list += InetAddress.getByAddress(data.copyOfRange(off, off + 16)).hostAddress ?: ""
                    5 -> list += readName(data, off)
                    16 -> list += readTxt(data, off, len)
                }
            }
            off += len
        }
        return list.filter { it.isNotBlank() }.distinct()
    }
    private fun readName(data: ByteArray, start: Int): String {
        val out = StringBuilder()
        var off = start
        var jumps = 0
        while (off in data.indices && jumps < 32) {
            val len = data[off].toInt() and 0xff
            if (len == 0) break
            if (len and 0xc0 == 0xc0) {
                if (off + 1 >= data.size) break
                off = ((len and 0x3f) shl 8) or (data[off + 1].toInt() and 0xff)
                jumps++
                continue
            }
            if (len > 63 || off + 1 + len > data.size) break
            if (out.isNotEmpty()) out.append('.')
            out.append(String(data, off + 1, len, Charsets.UTF_8))
            off += 1 + len
        }
        return out.toString()
    }
    private fun readTxt(data: ByteArray, start: Int, length: Int): String {
        val end = minOf(start + length, data.size)
        var off = start
        val out = StringBuilder()
        while (off < end) {
            val size = data[off].toInt() and 0xff
            off++
            if (off + size > end) break
            out.append(String(data, off, size, Charsets.UTF_8))
            off += size
        }
        return out.toString()
    }
    private fun skipName(data: ByteArray, start: Int): Int { var o=start; while(o<data.size){ val v=data[o].toInt() and 0xff; if(v and 0xc0 == 0xc0) return o+2; if(v==0) return o+1; o += 1+v }; return o }
    private fun u16(data: ByteArray, off: Int): Int = ((data[off].toInt() and 0xff) shl 8) or (data[off+1].toInt() and 0xff)
}


fun getLocalDnsServers(ctx: Context): List<String> {
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return emptyList()
    val lp = cm.getLinkProperties(cm.activeNetwork) ?: return emptyList()
    return lp.dnsServers.mapNotNull { it.hostAddress }.filter { it.isNotBlank() }.distinct()
}

suspend fun runLoadLatencyTest(url: String, pingHost: String, durationSec: Int, onTick: suspend (Int, Int?, Boolean) -> Unit): LoadLatencyResult = coroutineScope {
    val baseline = mutableListOf<Int>()
    repeat(3) {
        pingOnce(pingHost, 1000)?.let { baseline += it }
        delay(250)
    }
    val baselineAvg = baseline.takeIf { it.isNotEmpty() }?.average() ?: 0.0
    val loaded = mutableListOf<Int?>()
    runDownloadTemplateTest(url, durationSec) { _, _, _, _ ->
        val ms = pingOnce(pingHost, 900)
        loaded += ms
        onTick(loaded.size, ms, ms == null)
    }
    val ok = loaded.mapNotNull { it }
    val lossRate = if (loaded.isEmpty()) 0.0 else loaded.count { it == null } * 100.0 / loaded.size
    val loadedAvg = ok.takeIf { it.isNotEmpty() }?.average() ?: 0.0
    val loadedMax = ok.maxOrNull()
    val note = "空闲 ${String.format(Locale.US, "%.0f", baselineAvg)}ms · 满载 ${String.format(Locale.US, "%.0f", loadedAvg)}ms · 丢包 ${String.format(Locale.US, "%.1f%%", lossRate)}"
    LoadLatencyResult(baselineAvg, loadedAvg, loadedMax, lossRate, note)
}

suspend fun dnsLookup(
    domain: String,
    dns1: String,
    dns2: String,
    type: String,
    prefs: AppPrefs,
    systemServers: List<String> = emptyList()
): List<DnsRecord> = withContext(Dispatchers.IO) {
    val target = domain.trim().trimEnd('.')
    if (target.isBlank()) return@withContext listOf(DnsRecord("请输入域名", type, ""))
    val normalizedType = type.trim().uppercase(Locale.ROOT)
    val queryTypes = when (normalizedType) {
        "A" -> listOf(1)
        "AAAA" -> listOf(28)
        "CNAME" -> listOf(5)
        "TXT" -> listOf(16)
        else -> listOf(1, 28, 5, 16)
    }
    fun typeLabel(qtype: Int): String = when (qtype) {
        1 -> "A"
        28 -> "AAAA"
        5 -> "CNAME"
        else -> "TXT"
    }
    val servers = listOf(dns1.ifBlank { "system" }, dns2.ifBlank { DEFAULT_DNS2 }).distinct()
    for (server in servers) {
        val raw = mutableListOf<DnsRecord>()
        if (server.equals("system", true)) {
            if (queryTypes.any { it == 1 || it == 28 }) {
                runCatching {
                    InetAddress.getAllByName(target)
                        .filterNot { it.hostAddress == "127.0.0.1" }
                        .forEach { address ->
                            val qtype = if (address is Inet6Address) 28 else 1
                            if (qtype in queryTypes) {
                                raw += DnsRecord(address.hostAddress ?: address.hostName, typeLabel(qtype), "系统DNS")
                            }
                        }
                }
            }
            if (queryTypes.any { it == 5 || it == 16 }) {
                val dnsServer = systemServers.firstOrNull()
                if (dnsServer == null) {
                    if (normalizedType == "CNAME" || normalizedType == "TXT") {
                        return@withContext listOf(DnsRecord("系统DNS 不支持该记录类型，请关闭“使用系统解析”后指定 DNS", normalizedType, "系统DNS"))
                    }
                } else {
                    if (5 in queryTypes) raw += DnsWire.query(target, dnsServer, 5).map { DnsRecord(it, "CNAME", "系统DNS") }
                    if (16 in queryTypes) raw += DnsWire.query(target, dnsServer, 16).map { DnsRecord(it, "TXT", "系统DNS") }
                }
            }
        } else {
            queryTypes.forEach { qtype ->
                raw += DnsWire.query(target, server, qtype).map { DnsRecord(it, typeLabel(qtype), server) }
            }
        }
        if (raw.isNotEmpty()) {
            return@withContext raw.map {
                if (it.type == "A" || it.type == "AAAA") it.copy(operator = operatorLookup(it.value, prefs)) else it
            }
        }
    }
    listOf(DnsRecord("无记录或超时", normalizedType, servers.joinToString(" / ")))
}

fun operatorLookup(ip: String, prefs: AppPrefs): String {
    val clean = ip.trim().removePrefix("[").removeSuffix("]")
    if (clean.isBlank() || clean.startsWith("无记录") || clean.contains("超时")) return "运营商未知"
    if (isPrivateOrLocalIp(clean)) return "本地/局域网"

    // DNS 解析页也走联网 ASN / Geo 查询；失败时再回退到 IPv6 前缀快速判断。
    runCatching { return lookupIpOwnerOnline(clean) }

    if (prefs.hub.isNotBlank()) {
        runCatching {
            val o = HubApi(prefs).requestJson("/api/geo?ip=${URLEncoder.encode(clean, "UTF-8")}")
            if (o.optBoolean("ok")) {
                val g = o.optJSONObject("geo") ?: JSONObject()
                val local = g.optString("localLabel")
                val operator = g.optString("operator")
                val asn = g.optString("asn")
                return listOf(
                    local.takeIf { it.isNotBlank() }?.let { "本地：$it" } ?: "",
                    operator.takeIf { it.isNotBlank() }?.let { "运营商：$it" } ?: "",
                    asn.takeIf { it.isNotBlank() }?.let { "AS$it" } ?: ""
                ).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "运营商未知" }
            }
        }
    }
    return inferOperatorByIpOnly(clean).ifBlank { "运营商未知" }
}

fun isPrivateOrLocalIp(ip: String): Boolean = runCatching {
    val addr = InetAddress.getByName(ip)
    addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress || addr.isMulticastAddress
}.getOrElse { false }

fun inferOperatorByIpOnly(ip: String): String {
    val lower = ip.trim().removePrefix("[").removeSuffix("]").lowercase(Locale.getDefault())
    return when {
        lower.startsWith("240e:") -> "中国电信"
        lower.startsWith("2408:") -> "中国联通"
        lower.startsWith("2409:") -> "中国移动"
        lower.startsWith("240a:") -> "中国移动"
        else -> ""
    }
}

private fun formatElapsedMs(ms: Long): String = String.format(Locale.US, "%.2fs", ms.coerceAtLeast(0L) / 1000.0)

private fun formatRate(points: List<PingPoint>): String {
    val elapsed = (points.maxOfOrNull { it.elapsedMs } ?: 0L).coerceAtLeast(1L)
    val rate = if (points.isEmpty()) 0.0 else points.size * 1000.0 / elapsed
    return String.format(Locale.US, "%.1f", rate)
}

private fun autoPingTimeoutMs(intervalMs: Long, timeoutText: String): Int {
    val manual = timeoutText.trim().toIntOrNull()
    if (manual != null) return manual.coerceIn(120, 30_000)
    // 自动超时：小间隔用于高频采样，但超时不能过短，否则 Android 调度/息屏会制造伪丢包。
    // 原则：至少覆盖 8 个发送间隔，同时给系统 ping/Socket 留 250~400ms 抖动余量。
    val byInterval = (intervalMs * 8 + 260).toInt()
    return when {
        intervalMs <= 30L -> byInterval.coerceIn(300, 650)
        intervalMs <= 50L -> byInterval.coerceIn(450, 800)
        intervalMs <= 100L -> byInterval.coerceIn(700, 1100)
        intervalMs <= 200L -> byInterval.coerceIn(1000, 1600)
        intervalMs <= 500L -> byInterval.coerceIn(1500, 2600)
        else -> byInterval.coerceIn(3000, 6000)
    }
}

private fun pingJitterMs(points: List<PingPoint>): Int? {
    // RFC 常见思路的简化版：只用最近 50 个成功 RTT，丢包/超时不进队列。
    val queue = ArrayDeque<Int>()
    points.forEach { p ->
        val ms = p.ms ?: return@forEach
        queue.addLast(ms)
        while (queue.size > 50) queue.removeFirst()
    }
    if (queue.size < 2) return null
    var sum = 0
    var last: Int? = null
    var n = 0
    queue.forEach { v ->
        val prev = last
        if (prev != null) {
            sum += kotlin.math.abs(v - prev)
            n++
        }
        last = v
    }
    return if (n <= 0) null else (sum.toDouble() / n).roundToInt()
}

private fun pingTimeoutCount(points: List<PingPoint>): Int = points.count { it.ms == null }

private fun shouldAutoStopPingNoReply(points: List<PingPoint>, nowElapsedMs: Long, windowMs: Long = 3000L, minAttempts: Int = 3): Boolean {
    if (nowElapsedMs < windowMs || points.size < minAttempts) return false
    val windowStart = (nowElapsedMs - windowMs).coerceAtLeast(0L)
    var recent = 0
    var success = 0
    var i = points.size - 1
    while (i >= 0) {
        val p = points[i]
        if (p.elapsedMs < windowStart) break
        recent++
        if (p.ms != null) success++
        i--
    }
    return recent >= minAttempts && success == 0
}


private fun formatBytes(bytes: Int): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
}

private fun defaultPortFor(host: String, protocol: String): Int = when {
    protocol.startsWith("HTTP") && host.trim().startsWith("https://", ignoreCase = true) -> 443
    protocol.startsWith("HTTP") -> 80
    protocol.startsWith("TCP") -> 80
    else -> 0
}

private fun buildPingHistoryEntry(target: String, protocol: String, ipMode: String, dnsMode: String, result: PingRunResult, requestedCount: Int): PingHistoryEntry {
    val ok = result.points.mapNotNull { it.ms }
    val sent = result.points.size
    val elapsed = result.elapsedMs.coerceAtLeast(result.points.maxOfOrNull { it.elapsedMs } ?: 0L)
    val rate = if (elapsed <= 0L) 0.0 else sent * 1000.0 / elapsed
    val loss = if (sent == 0) 0 else ((sent - ok.size) * 100 / sent)
    return PingHistoryEntry(
        id = System.currentTimeMillis(),
        time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
        target = target.trim(),
        protocol = protocol,
        ipMode = ipMode,
        dnsMode = dnsMode,
        resolvedIp = result.resolvedIp,
        count = requestedCount,
        sent = sent,
        ok = ok.size,
        loss = loss,
        avg = if (ok.isEmpty()) null else ok.average().roundToInt(),
        max = ok.maxOrNull(),
        min = ok.minOrNull(),
        elapsedMs = elapsed,
        rate = rate
    )
}

suspend fun runLatencySeries(
    host: String,
    protocol: String,
    ipMode: String,
    dnsMode: String,
    port: Int,
    count: Int,
    intervalMs: Long,
    timeoutMs: Int,
    onPoint: suspend (PingPoint) -> Unit
): PingRunResult {
    val safeCount = count.coerceIn(1, 5000)
    val safeInterval = intervalMs.coerceIn(10L, 10_000L)
    val safeTimeout = timeoutMs.coerceIn(100, 30_000)
    val start = SystemClock.elapsedRealtime()
    val targetHost = extractLatencyHost(host)
    val targets = resolveLatencyTargets(targetHost, ipMode, dnsMode)
    if (targets.isEmpty()) {
        val points = (1..safeCount).map { i ->
            PingPoint(i, null, "#$i DNS失败 @${formatElapsedMs(SystemClock.elapsedRealtime() - start)}", SystemClock.elapsedRealtime() - start)
        }
        points.forEach { onPoint(it) }
        val elapsed = SystemClock.elapsedRealtime() - start
        return PingRunResult(points, elapsed, "DNS 解析失败：$targetHost", protocol, "")
    }
    val target = targets.first()
    val resolvedIp = target.hostAddress ?: targetHost
    return when {
        protocol == "ICMP" -> runIcmpSeries(target, safeCount, safeInterval, safeTimeout, start, onPoint)
        protocol == "TCP" -> runConnectSeries(target, protocol, port, safeCount, safeInterval, safeTimeout, start, onPoint)
        protocol.startsWith("HTTP") -> runHttpSeries(host, targetHost, target, protocol, port, safeCount, safeInterval, safeTimeout, start, onPoint)
        else -> runIcmpSeries(target, safeCount, safeInterval, safeTimeout, start, onPoint)
    }.let { it.copy(protocol = protocol, resolvedIp = resolvedIp) }
}


private class PingRtoEstimator(private val baseTimeoutMs: Int, private val intervalMs: Long) {
    private var srtt = 0.0
    private var rttvar = 0.0
    private var initialized = false

    val rtoMs: Int
        get() {
            val minRto = kotlin.math.max(200.0, intervalMs * 4.0)
            val raw = if (!initialized) baseTimeoutMs.toDouble() else srtt + 4.0 * rttvar
            return raw.coerceIn(minRto, 3000.0).roundToInt()
        }

    fun onRtt(rttMs: Int) {
        val r = rttMs.toDouble().coerceAtLeast(0.1)
        if (!initialized) {
            srtt = r
            rttvar = r / 2.0
            initialized = true
        } else {
            rttvar = (1.0 - 0.25) * rttvar + 0.25 * abs(srtt - r)
            srtt = (1.0 - 0.125) * srtt + 0.125 * r
        }
    }
}

private fun buildIcmpEchoPacket(buffer: ByteArray, seq: Int, ipv6: Boolean): Int {
    val type = if (ipv6) 128 else 8
    buffer[0] = type.toByte()
    buffer[1] = 0
    buffer[2] = 0
    buffer[3] = 0
    // Linux ping datagram socket 会重写 identifier，所以这里不依赖 ID 匹配。
    buffer[4] = 0
    buffer[5] = 0
    buffer[6] = ((seq ushr 8) and 0xff).toByte()
    buffer[7] = (seq and 0xff).toByte()
    buffer[8] = 'L'.code.toByte()
    buffer[9] = 'P'.code.toByte()
    buffer[10] = 0x35
    buffer[11] = 0x0f
    val len = 16
    if (!ipv6) {
        val c = icmpChecksum(buffer, len)
        buffer[2] = ((c ushr 8) and 0xff).toByte()
        buffer[3] = (c and 0xff).toByte()
    }
    return len
}

private fun icmpChecksum(data: ByteArray, len: Int): Int {
    var sum = 0
    var i = 0
    while (i + 1 < len) {
        sum += ((data[i].toInt() and 0xff) shl 8) or (data[i + 1].toInt() and 0xff)
        i += 2
    }
    if (i < len) sum += (data[i].toInt() and 0xff) shl 8
    while ((sum ushr 16) != 0) sum = (sum and 0xffff) + (sum ushr 16)
    return sum.inv() and 0xffff
}

private fun parseIcmpReplySeq(buf: ByteArray, len: Int, ipv6: Boolean): Int {
    if (len < 8) return -1
    val type = buf[0].toInt() and 0xff
    val expected = if (ipv6) 129 else 0
    if (type != expected) return -1
    return ((buf[6].toInt() and 0xff) shl 8) or (buf[7].toInt() and 0xff)
}

private fun setNonBlocking(fd: FileDescriptor) {
    runCatching {
        val flags = Os.fcntlInt(fd, OsConstants.F_GETFL, 0)
        Os.fcntlInt(fd, OsConstants.F_SETFL, flags or OsConstants.O_NONBLOCK)
    }
}

private suspend fun runPosixIcmpSeries(
    address: InetAddress,
    count: Int,
    intervalMs: Long,
    timeoutMs: Int,
    start: Long,
    onPoint: suspend (PingPoint) -> Unit
): PingRunResult? = withContext(Dispatchers.IO) {
    val host = address.hostAddress ?: address.hostName
    val ipv6 = address is Inet6Address
    val family = if (ipv6) OsConstants.AF_INET6 else OsConstants.AF_INET
    val proto = if (ipv6) OsConstants.IPPROTO_ICMPV6 else OsConstants.IPPROTO_ICMP
    val fd = try {
        Os.socket(family, OsConstants.SOCK_DGRAM, proto)
    } catch (_: Throwable) {
        return@withContext null
    }

    val points = ArrayList<PingPoint>(count.coerceAtMost(5000))
    val sendBuf = ByteArray(16)
    val recvBuf = ByteArray(512)
    val sendTimes = LongArray(count + 1)
    val done = BooleanArray(count + 1)
    val rto = PingRtoEstimator(timeoutMs, intervalMs)
    val pollFds = arrayOf(StructPollfd().apply {
        this.fd = fd
        this.events = OsConstants.POLLIN.toShort()
    })
    val recvFrom = InetSocketAddress(0)
    var sent = 0
    var finished = 0
    var nextSendAt = SystemClock.elapsedRealtime()
    var firstSendAt = 0L
    var successCount = 0
    var noReplyFallback = false
    var autoStopNoReply = false
    var hadKernelError = false

    fun earliestTimeout(now: Long): Long {
        var t = Long.MAX_VALUE
        val currentRto = rto.rtoMs.toLong()
        var i = 1
        while (i <= sent) {
            if (!done[i]) {
                val due = sendTimes[i] + currentRto
                if (due < t) t = due
            }
            i++
        }
        return t
    }

    try {
        setNonBlocking(fd)
        runCatching { Os.setsockoptInt(fd, OsConstants.SOL_SOCKET, OsConstants.SO_RCVBUF, 1 shl 20) }
        while (currentCoroutineContext().isActive && finished < count) {
            val now = SystemClock.elapsedRealtime()
            if (sent < count && now >= nextSendAt) {
                sent++
                val len = buildIcmpEchoPacket(sendBuf, sent, ipv6)
                try {
                    Os.sendto(fd, sendBuf, 0, len, 0, address, 0)
                    val t = SystemClock.elapsedRealtime()
                    if (firstSendAt == 0L) firstSendAt = t
                    sendTimes[sent] = t
                    // 不追赶式补发，避免 App/系统短暂调度延迟后瞬间突发塞爆内核队列。
                    nextSendAt = if (t - nextSendAt > intervalMs * 4) t + intervalMs else nextSendAt + intervalMs
                } catch (e: Throwable) {
                    hadKernelError = true
                }
            }
            if (hadKernelError) break

            val timeoutDue = earliestTimeout(now)
            val nextDue = if (sent < count) min(nextSendAt, timeoutDue) else timeoutDue
            val waitMs = when {
                nextDue == Long.MAX_VALUE -> 10
                nextDue <= now -> 0
                else -> (nextDue - now).coerceIn(0L, 50L).toInt()
            }

            val ready = runCatching { Os.poll(pollFds, waitMs) }.getOrElse { hadKernelError = true; -1 }
            if (hadKernelError) break
            if (ready > 0 && (pollFds[0].revents.toInt() and OsConstants.POLLIN) != 0) {
                while (currentCoroutineContext().isActive) {
                    val recvAt = SystemClock.elapsedRealtime()
                    val n = try {
                        Os.recvfrom(fd, recvBuf, 0, recvBuf.size, 0, recvFrom)
                    } catch (e: ErrnoException) {
                        if (e.errno == OsConstants.EAGAIN) -1 else { hadKernelError = true; -2 }
                    } catch (_: Throwable) {
                        hadKernelError = true; -2
                    }
                    if (n <= 0) break
                    val seq = parseIcmpReplySeq(recvBuf, n, ipv6)
                    if (seq in 1..count && !done[seq] && sendTimes[seq] > 0L) {
                        done[seq] = true
                        finished++
                        successCount++
                        val ms = (recvAt - sendTimes[seq]).toInt().coerceAtLeast(0)
                        rto.onRtt(ms)
                        val elapsed = recvAt - start
                        val point = PingPoint(seq, ms, "#$seq ${ms}ms @${formatElapsedMs(elapsed)}", elapsed)
                        points += point
                        withContext(Dispatchers.Main) { onPoint(point) }
                    }
                }
            }

            val after = SystemClock.elapsedRealtime()
            val currentRto = rto.rtoMs.toLong()
            var i = 1
            while (i <= sent) {
                if (!done[i] && sendTimes[i] > 0L && after - sendTimes[i] >= currentRto) {
                    done[i] = true
                    finished++
                    val elapsed = after - start
                    val point = PingPoint(i, null, "#$i timeout @${formatElapsedMs(elapsed)}", elapsed)
                    points += point
                    withContext(Dispatchers.Main) { onPoint(point) }
                }
                i++
            }
            val nowElapsed = after - start
            if (shouldAutoStopPingNoReply(points, nowElapsed)) {
                autoStopNoReply = true
                break
            }
            // 某些 ROM 允许创建 socket 但 ICMPv6/ICMP datagram 实际不回包。
            // 3 秒内仍无任何有效响应时直接结束，不再长期空跑。
            if (successCount == 0 && nowElapsed >= 3000L && sent >= 3) {
                autoStopNoReply = true
                break
            }
        }
    } finally {
        runCatching { Os.close(fd) }
    }

    if (hadKernelError || noReplyFallback || sent == 0) {
        null
    } else {
        val elapsed = (points.maxOfOrNull { it.elapsedMs } ?: (SystemClock.elapsedRealtime() - start)).coerceAtLeast(0L)
        val mode = if (autoStopNoReply) "ICMP 自动停止：连续 3 秒 100% 丢包，目标可能不可达" else "ICMP Posix Os.poll 引擎：无特权 Socket，高频事件驱动"
        PingRunResult(points.sortedBy { it.elapsedMs }, elapsed, mode, "ICMP", host)
    }
}

suspend fun runIcmpSeries(
    address: InetAddress,
    count: Int,
    intervalMs: Long,
    timeoutMs: Int,
    start: Long,
    onPoint: suspend (PingPoint) -> Unit
): PingRunResult {
    // buildfix35：优先使用 Android Posix Os.socket + Os.poll 无特权 ICMP。
    // 部分 ROM / 内核未开放 ping_group_range 时会失败，此时自动降级到系统 ping 单进程采样。
    val posix = runPosixIcmpSeries(address, count, intervalMs, timeoutMs, start, onPoint)
    if (posix != null && posix.points.isNotEmpty()) return posix

    val host = address.hostAddress ?: address.hostName
    val is6 = address is Inet6Address
    val fastPoints = mutableListOf<PingPoint>()
    val fastWorked = withContext(Dispatchers.IO) {
        var process: Process? = null
        runCatching {
            val timeoutSec = ((timeoutMs + 999) / 1000).coerceAtLeast(1)
            val intervalSec = String.format(Locale.US, "%.3f", intervalMs / 1000.0)
            val commands = if (is6) {
                listOf(
                    listOf("/system/bin/ping6", "-c", count.toString(), "-i", intervalSec, "-W", timeoutSec.toString(), host),
                    listOf("/system/bin/ping", "-6", "-c", count.toString(), "-i", intervalSec, "-W", timeoutSec.toString(), host)
                )
            } else {
                listOf(listOf("/system/bin/ping", "-c", count.toString(), "-i", intervalSec, "-W", timeoutSec.toString(), host))
            }
            val timeRegex = Regex("time[=<]([0-9.]+)")
            val timeoutRegex = Regex("request timeout|destination host unreachable|network is unreachable|100% packet loss|no answer yet", RegexOption.IGNORE_CASE)
            for (cmd in commands) {
                val before = fastPoints.size
                var unsupported = false
                val ok = runCatching {
                    process = ProcessBuilder(cmd).redirectErrorStream(true).start()
                    val cancelHook = currentCoroutineContext()[Job]?.invokeOnCompletion {
                        runCatching { if (process?.isAlive == true) process?.destroyForcibly() }
                    }
                    val reader = process!!.inputStream.bufferedReader()
                    try {
                        while (currentCoroutineContext().isActive) {
                            val line = reader.readLine() ?: break
                            val lower = line.lowercase(Locale.US)
                            if (lower.contains("invalid") || lower.contains("permission") || lower.contains("not permitted") || lower.contains("bad") || lower.contains("no such") || lower.contains("unknown option")) unsupported = true
                            val elapsed = SystemClock.elapsedRealtime() - start
                            val match = timeRegex.find(line)
                            if (match != null) {
                                val ms = match.groupValues.getOrNull(1)?.toFloatOrNull()?.roundToInt() ?: continue
                                val idx = fastPoints.size + 1
                                val point = PingPoint(idx, ms, "#$idx ${ms}ms @${formatElapsedMs(elapsed)}", elapsed)
                                fastPoints += point
                                withContext(Dispatchers.Main) { onPoint(point) }
                                if (shouldAutoStopPingNoReply(fastPoints, elapsed)) break
                                if (idx >= count) break
                                continue
                            }
                            if (timeoutRegex.containsMatchIn(line) && fastPoints.size < count) {
                                val idx = fastPoints.size + 1
                                val point = PingPoint(idx, null, "#$idx timeout @${formatElapsedMs(elapsed)}", elapsed)
                                fastPoints += point
                                withContext(Dispatchers.Main) { onPoint(point) }
                                if (shouldAutoStopPingNoReply(fastPoints, elapsed)) break
                                if (idx >= count) break
                            }
                        }
                    } finally {
                        cancelHook?.dispose()
                        runCatching { reader.close() }
                        if (process?.isAlive == true) {
                            runCatching { process?.destroy() }
                            runCatching { process?.waitFor(250, TimeUnit.MILLISECONDS) }
                            runCatching { if (process?.isAlive == true) process?.destroyForcibly() }
                        }
                    }
                    process?.waitFor(1, TimeUnit.SECONDS)
                    !unsupported && fastPoints.size > before
                }.getOrElse {
                    if (fastPoints.size > before) fastPoints.subList(before, fastPoints.size).clear()
                    if (process?.isAlive == true) runCatching { process?.destroyForcibly() }
                    false
                }
                if (ok) return@withContext true
                if (fastPoints.size > before) fastPoints.subList(before, fastPoints.size).clear()
            }
            false
        }.getOrElse {
            if (process?.isAlive == true) process?.destroy()
            false
        }
    }
    if (fastWorked) {
        // 不再把“未执行到的剩余次数”补成 timeout，避免 Android 调度 / ping 实现限制造成伪丢包。
        // 只有系统 ping 明确输出 timeout/unreachable 时，才记录为超时。
        val finalElapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(0L)
        val elapsed = (fastPoints.maxOfOrNull { it.elapsedMs } ?: finalElapsed).coerceAtLeast(0L)
        return PingRunResult(fastPoints.toList(), elapsed, "ICMP 单进程采样：减少伪超时，真实时间轴", "ICMP", host)
    }
    val fallbackPoints = mutableListOf<PingPoint>()
    var nextAt = SystemClock.elapsedRealtime()
    var consecutiveTimeout = 0
    val noDataStop = (5000L / intervalMs.coerceAtLeast(25L)).toInt().coerceIn(12, 60)
    var autoStopped = false
    for (i in 1..count) {
        if (!currentCoroutineContext().isActive) break
        val ms = pingOnceAddress(address, timeoutMs)
        if (ms == null) consecutiveTimeout++ else consecutiveTimeout = 0
        val elapsed = SystemClock.elapsedRealtime() - start
        val point = PingPoint(i, ms, if (ms == null) "#$i timeout @${formatElapsedMs(elapsed)}" else "#$i ${ms}ms @${formatElapsedMs(elapsed)}", elapsed)
        fallbackPoints += point
        onPoint(point)
        if (shouldAutoStopPingNoReply(fallbackPoints, elapsed) || (fallbackPoints.none { it.ms != null } && consecutiveTimeout >= noDataStop)) {
            autoStopped = true
            break
        }
        nextAt += intervalMs
        val sleepMs = nextAt - SystemClock.elapsedRealtime()
        if (sleepMs > 0L) delay(sleepMs)
    }
    val elapsed = (fallbackPoints.maxOfOrNull { it.elapsedMs } ?: (SystemClock.elapsedRealtime() - start)).coerceAtLeast(0L)
    val mode = if (autoStopped) "ICMP 自动停止：连续 3 秒 100% 丢包，目标可能不可达" else "ICMP 兼容稳定采样：真实时间轴"
    return PingRunResult(fallbackPoints.toList(), elapsed, mode, "ICMP", host)
}

suspend fun runConnectSeries(
    address: InetAddress,
    protocol: String,
    port: Int,
    count: Int,
    intervalMs: Long,
    timeoutMs: Int,
    start: Long,
    onPoint: suspend (PingPoint) -> Unit
): PingRunResult {
    val points = mutableListOf<PingPoint>()
    val host = address.hostAddress ?: address.hostName
    var nextAt = SystemClock.elapsedRealtime()
    for (i in 1..count) {
        if (!currentCoroutineContext().isActive) break
        val ms = tcpConnectOnce(address, port, timeoutMs)
        val elapsed = SystemClock.elapsedRealtime() - start
        val point = PingPoint(i, ms, if (ms == null) "#$i TCP超时 @${formatElapsedMs(elapsed)}" else "#$i TCP ${ms}ms @${formatElapsedMs(elapsed)}", elapsed)
        points += point
        onPoint(point)
        if (shouldAutoStopPingNoReply(points, elapsed)) break
        nextAt += intervalMs
        val sleepMs = nextAt - SystemClock.elapsedRealtime()
        if (sleepMs > 0L) delay(sleepMs)
    }
    val elapsed = (points.maxOfOrNull { it.elapsedMs } ?: (SystemClock.elapsedRealtime() - start)).coerceAtLeast(0L)
    return PingRunResult(points.toList(), elapsed, "TCP Connect：端口握手延迟，X轴真实时间", protocol, host)
}

suspend fun runHttpSeries(
    rawInput: String,
    hostOnly: String,
    address: InetAddress,
    protocol: String,
    port: Int,
    count: Int,
    intervalMs: Long,
    timeoutMs: Int,
    start: Long,
    onPoint: suspend (PingPoint) -> Unit
): PingRunResult {
    val points = mutableListOf<PingPoint>()
    val host = address.hostAddress ?: address.hostName
    var nextAt = SystemClock.elapsedRealtime()
    for (i in 1..count) {
        if (!currentCoroutineContext().isActive) break
        val result = httpOnce(rawInput, hostOnly, address, protocol, port, timeoutMs)
        val elapsed = SystemClock.elapsedRealtime() - start
        val point = PingPoint(i, result.first, if (result.first == null) "#$i HTTP失败 @${formatElapsedMs(elapsed)}" else "#$i HTTP ${result.first}ms @${formatElapsedMs(elapsed)}", elapsed)
        points += point
        onPoint(point)
        if (shouldAutoStopPingNoReply(points, elapsed)) break
        nextAt += intervalMs
        val sleepMs = nextAt - SystemClock.elapsedRealtime()
        if (sleepMs > 0L) delay(sleepMs)
    }
    val elapsed = (points.maxOfOrNull { it.elapsedMs } ?: (SystemClock.elapsedRealtime() - start)).coerceAtLeast(0L)
    return PingRunResult(points.toList(), elapsed, "$protocol：包含 DNS策略、TCP/TLS 与服务器响应", protocol, host)
}

suspend fun pingOnceAddress(address: InetAddress, timeoutMs: Int): Int? = withContext(Dispatchers.IO) {
    val host = address.hostAddress ?: address.hostName
    val timeoutSec = ((timeoutMs + 999) / 1000).coerceAtLeast(1)
    val commands = if (address is Inet6Address) {
        listOf(listOf("/system/bin/ping6", "-c", "1", "-W", timeoutSec.toString(), host), listOf("/system/bin/ping", "-6", "-c", "1", "-W", timeoutSec.toString(), host))
    } else {
        listOf(listOf("/system/bin/ping", "-c", "1", "-W", timeoutSec.toString(), host))
    }
    for (cmd in commands) {
        val ms = runCatching {
            val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
            val text = p.inputStream.bufferedReader().readText()
            p.waitFor((timeoutSec + 2).toLong(), TimeUnit.SECONDS)
            Regex("time[=<]([0-9.]+)").find(text)?.groupValues?.getOrNull(1)?.toFloatOrNull()?.roundToInt()
        }.getOrNull()
        if (ms != null) return@withContext ms
    }
    null
}

suspend fun tcpConnectOnce(address: InetAddress, port: Int, timeoutMs: Int): Int? = withContext(Dispatchers.IO) {
    runCatching {
        val start = SystemClock.elapsedRealtime()
        Socket().use { socket -> socket.connect(InetSocketAddress(address, port), timeoutMs) }
        (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(0)
    }.getOrNull()
}

suspend fun httpOnce(rawInput: String, hostOnly: String, address: InetAddress, protocol: String, port: Int, timeoutMs: Int): Pair<Int?, String> = withContext(Dispatchers.IO) {
    runCatching {
        val url = buildHttpUrl(rawInput, hostOnly, port)
        val client = OkHttpClient.Builder()
            .connectTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .callTimeout((timeoutMs + 1000).toLong(), TimeUnit.MILLISECONDS)
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> = listOf(address)
            })
            .build()
        val reqBuilder = Request.Builder().url(url).header("User-Agent", "Labprobe/${AppVersion.NAME}")
        val req = if (protocol == "HTTP HEAD") reqBuilder.head().build() else reqBuilder.get().build()
        val start = SystemClock.elapsedRealtime()
        client.newCall(req).execute().use { response ->
            val ms = (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(0)
            ms to "HTTP ${response.code} · ${address.hostAddress ?: hostOnly}"
        }
    }.getOrElse { null to (it.javaClass.simpleName.ifBlank { "HTTP错误" }) }
}

private fun buildHttpUrl(rawInput: String, hostOnly: String, port: Int): String {
    val raw = rawInput.trim()
    if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) return raw
    val host = if (hostOnly.contains(":") && !hostOnly.startsWith("[")) "[$hostOnly]" else hostOnly
    return "http://$host:${port.coerceIn(1, 65535)}/"
}

private fun extractLatencyHost(input: String): String {
    val raw = input.trim().ifBlank { "223.5.5.5" }
    if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) {
        val uri = Uri.parse(raw)
        return (uri.host ?: raw).trim('[', ']')
    }
    val noPathRaw = raw.substringBefore('/').trim()
    if (noPathRaw.startsWith("[") && noPathRaw.contains("]")) return noPathRaw.substringAfter("[").substringBefore("]")
    val noPath = noPathRaw.trim('[', ']')
    val colonCount = noPath.count { it == ':' }
    return if (colonCount == 1 && noPath.substringAfterLast(':').all { it.isDigit() }) noPath.substringBeforeLast(':') else noPath
}

private suspend fun resolveLatencyTargets(host: String, ipMode: String, dnsMode: String): List<InetAddress> = withContext(Dispatchers.IO) {
    runCatching {
        val all = if (isIpLiteral(host)) listOf(InetAddress.getByName(host)) else InetAddress.getAllByName(host).toList()
        val filtered = all.filter { addr ->
            when (ipMode) {
                "仅IPv6" -> addr is Inet6Address
                "仅IPv4" -> addr !is Inet6Address
                else -> true
            }
        }
        val prefer6 = ipMode == "IPv6优先" || dnsMode == "优先AAAA" || dnsMode == "自动DNS" || (ipMode == "自动" && dnsMode != "优先A" && dnsMode != "系统默认")
        val prefer4 = ipMode == "IPv4优先" || dnsMode == "优先A"
        when {
            prefer6 -> filtered.sortedBy { if (it is Inet6Address) 0 else 1 }
            prefer4 -> filtered.sortedBy { if (it is Inet6Address) 1 else 0 }
            else -> filtered
        }.distinctBy { it.hostAddress }
    }.getOrElse { emptyList() }
}

suspend fun pingOnce(host: String, timeoutMs: Int): Int? = withContext(Dispatchers.IO) {
    runCatching { pingOnceAddress(InetAddress.getByName(host), timeoutMs) }.getOrNull()
}

fun cleanProbeHost(input: String): Pair<String, Int?> {
    val trimmed = input.trim()
    val noScheme = when {
        trimmed.startsWith("http://", ignoreCase = true) -> trimmed.substring(7)
        trimmed.startsWith("https://", ignoreCase = true) -> trimmed.substring(8)
        trimmed.startsWith("tcp://", ignoreCase = true) -> trimmed.substring(6)
        trimmed.startsWith("udp://", ignoreCase = true) -> trimmed.substring(6)
        else -> trimmed
    }.substringBefore('/').trim()

    if (noScheme.startsWith("[") && noScheme.contains("]")) {
        val v6 = noScheme.substringAfter("[").substringBefore("]")
        val portPart = noScheme.substringAfter("]", "").removePrefix(":")
        val port = portPart.toIntOrNull()
        return v6 to port
    }
    if (noScheme.count { it == ':' } == 1) {
        val hostPart = noScheme.substringBefore(':')
        val portPart = noScheme.substringAfter(':')
        val port = portPart.toIntOrNull()
        if (port != null && port in 1..65535) {
            return hostPart to port
        }
    }
    return noScheme to null
}

private fun resolveProbeTargets(host: String, dns1: String, dns2: String, ipMode: String): List<String> {
    val cleanHost = cleanProbeHost(host).first
    if (cleanHost.isBlank()) return emptyList()
    if (isIpLiteral(cleanHost)) return listOf(cleanHost)

    // 1. Fast system DNS lookup (uses OS DNS cache, private DNS / DoT, active network Wi-Fi/Cellular DNS)
    val sysDns = runCatching {
        InetAddress.getAllByName(cleanHost).mapNotNull { it.hostAddress }
    }.getOrDefault(emptyList())

    // 2. Custom DNSWire lookup only if needed, with non-blocking resilience
    val customDns = if (dns1.isNotBlank() || dns2.isNotBlank() || sysDns.isEmpty()) {
        runCatching {
            val s1 = dns1.ifBlank { DEFAULT_DNS1 }
            val s2 = dns2.ifBlank { DEFAULT_DNS2 }
            listOf(
                runCatching { DnsWire.query(cleanHost, s1, 28) }.getOrDefault(emptyList()),
                runCatching { DnsWire.query(cleanHost, s1, 1) }.getOrDefault(emptyList()),
                runCatching { DnsWire.query(cleanHost, s2, 28) }.getOrDefault(emptyList()),
                runCatching { DnsWire.query(cleanHost, s2, 1) }.getOrDefault(emptyList())
            ).flatten()
        }.getOrDefault(emptyList())
    } else emptyList()

    val raw = (sysDns + customDns).distinct().filter { it != "127.0.0.1" || cleanHost == "localhost" }
    return raw.filter { ip ->
        val is6 = ip.contains(":")
        when (ipMode) {
            "仅IPv6" -> is6
            "仅IPv4" -> !is6
            else -> true
        }
    }.let { list ->
        when (ipMode) {
            "IPv6优先", "自动" -> list.sortedBy { if (it.contains(":")) 0 else 1 }
            "IPv4优先" -> list.sortedBy { if (it.contains(":")) 1 else 0 }
            else -> list
        }
    }.distinct()
}

suspend fun tcpProbeSmart(host: String, port: Int, timeout: Int, dns1: String, dns2: String, ipMode: String = "自动"): String = withContext(Dispatchers.IO) {
    val (cleanHost, extPort) = cleanProbeHost(host)
    val actualPort = extPort ?: port
    val targets = resolveProbeTargets(cleanHost, dns1, dns2, ipMode)
    if (targets.isEmpty()) return@withContext "FAILED\n无法解析或当前 IP 策略无可用地址：$cleanHost"
    val logs = mutableListOf<String>()
    val actualTimeout = timeout.coerceIn(300, 8000)
    for (ip in targets) {
        val start = System.currentTimeMillis()
        try {
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(InetAddress.getByName(ip), actualPort), actualTimeout)
            }
            val elapsed = System.currentTimeMillis() - start
            return@withContext "OPEN\n$cleanHost → $ip:$actualPort\n耗时 ${elapsed}ms\n说明：TCP 三次握手成功，端口可达。"
        } catch (e: java.net.ConnectException) {
            val elapsed = System.currentTimeMillis() - start
            logs += "$ip:$actualPort 连接拒绝 (${elapsed}ms)：主机在线但端口未开放/拒绝连接"
        } catch (e: java.net.SocketTimeoutException) {
            logs += "$ip:$actualPort 超时 (${actualTimeout}ms)：可能被防火墙过滤或路由不可达"
        } catch (e: Exception) {
            logs += "$ip:$actualPort 失败：${e.javaClass.simpleName}${e.message?.let { ": $it" } ?: ""}"
        }
    }
    "FAILED\n$cleanHost:$actualPort\n" + logs.joinToString("\n")
}

private fun udpPayload(template: String, host: String): Pair<ByteArray, ByteArray?> {
    return when (template) {
        "STUN Binding" -> {
            val (req, tx) = buildStunRequest(false, false)
            req to tx
        }
        "DNS 查询" -> {
            val domain = host.takeIf { !isIpLiteral(it) } ?: "example.com"
            val out = ByteArrayOutputStream()
            val id = SecureRandom().nextInt(65535)
            out.write(byteArrayOf((id ushr 8).toByte(), id.toByte(), 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
            domain.split('.').filter { it.isNotBlank() }.forEach { label -> val b = label.toByteArray(); out.write(b.size); out.write(b) }
            out.write(0); out.write(byteArrayOf(0x00, 0x01, 0x00, 0x01))
            out.toByteArray() to null
        }
        "NTP 请求" -> (ByteArray(48).also { it[0] = 0x1B }) to null
        "WireGuard 握手" -> {
            val p = ByteArray(148)
            p[0] = 0x01
            SecureRandom().nextBytes(p)
            p[0] = 0x01
            p to null
        }
        "HTTP/3 QUIC" -> byteArrayOf(0xc0.toByte(), 0x00, 0x00, 0x00, 0x01, 0x00, 0x00) to null
        else -> byteArrayOf(0x4c, 0x61, 0x62, 0x50, 0x72, 0x6f, 0x62, 0x65) to null
    }
}

suspend fun udpProbeSmart(host: String, port: Int, timeout: Int, dns1: String, dns2: String, ipMode: String = "自动", template: String = "UDP 空包"): String = withContext(Dispatchers.IO) {
    val (cleanHost, extPort) = cleanProbeHost(host)
    val actualPort = extPort ?: port
    val targets = resolveProbeTargets(cleanHost, dns1, dns2, ipMode)
    if (targets.isEmpty()) return@withContext "FAILED\n无法解析或当前 IP 策略无可用地址：$cleanHost"
    val logs = mutableListOf<String>()
    val (payload, tx) = udpPayload(template, cleanHost)
    val actualTimeout = timeout.coerceIn(300, 8000)
    for (ip in targets) {
        val start = System.currentTimeMillis()
        try {
            DatagramSocket().use { socket ->
                socket.soTimeout = actualTimeout
                val addr = InetAddress.getByName(ip)
                socket.connect(addr, actualPort)
                socket.send(DatagramPacket(payload, payload.size, addr, actualPort))
                val buf = ByteArray(1500)
                val resp = DatagramPacket(buf, buf.size)
                socket.receive(resp)
                val elapsed = System.currentTimeMillis() - start
                val extra = when (template) {
                    "STUN Binding" -> {
                        if (tx != null) {
                            val stun = parseStunResponse(buf.copyOf(resp.length), tx, StunEndpoint(ip, actualPort), elapsed)
                            if (stun?.mapped != null) "\nSTUN 识别映射端点: ${stun.mapped.address}:${stun.mapped.port}" else ""
                        } else ""
                    }
                    "DNS 查询" -> {
                        if (resp.length >= 12) {
                            val rcode = buf[3].toInt() and 0x0F
                            val an = ((buf[6].toInt() and 0xff) shl 8) or (buf[7].toInt() and 0xff)
                            "\nDNS 响应: ${if (rcode == 0) "解析成功" else "RCode=$rcode"} · 应答数: $an"
                        } else ""
                    }
                    "NTP 请求" -> {
                        if (resp.length >= 48) {
                            val stratum = buf[1].toInt() and 0xff
                            "\nNTP 层级: Stratum $stratum"
                        } else ""
                    }
                    else -> ""
                }
                return@withContext "UDP RESPONSE\n$template · $cleanHost → $ip:$actualPort\n耗时 ${elapsed}ms\n收到 ${resp.length} bytes，来源 ${resp.address.hostAddress}:${resp.port}$extra\n说明：收到 UDP 响应，目标协议可达。"
            }
        } catch (e: java.net.PortUnreachableException) {
            return@withContext "UDP CLOSED\n$cleanHost → $ip:$actualPort\n收到 ICMP Port Unreachable，端口大概率关闭。"
        } catch (e: java.net.SocketTimeoutException) {
            logs += "$ip:$actualPort 无响应 (${actualTimeout}ms)：未知 / 可能过滤 / 服务不回复"
        } catch (e: Exception) {
            logs += "$ip:$actualPort 失败：${e.javaClass.simpleName}${e.message?.let { ": $it" } ?: ""}"
        }
    }
    "UDP NO RESPONSE\n$template · $cleanHost:$actualPort\n" + logs.joinToString("\n") + "\n说明：UDP 无响应不代表端口关闭。"
}

fun isIpLiteral(s: String): Boolean = s.contains(":") || Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$").matches(s)

fun detectNetworkBrief(ctx: Context): NetworkBrief {
    val transport = runCatching {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true -> "VPN"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi‑Fi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "蜂窝"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "以太网"
            else -> "未知"
        }
    }.getOrDefault("未知")
    var hasV4 = false
    var hasV6 = false
    runCatching {
        val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
        while (interfaces.hasMoreElements()) {
            val ni = interfaces.nextElement()
            if (!ni.isUp || ni.isLoopback) continue
            val addrs = ni.inetAddresses
            while (addrs.hasMoreElements()) {
                val a = addrs.nextElement()
                if (a.isLoopbackAddress || a.isLinkLocalAddress) continue
                if (a is Inet6Address) hasV6 = true else hasV4 = true
            }
        }
    }
    return NetworkBrief(transport, hasV4, hasV6)
}

fun detectNetworkProfile(ctx: Context, prefs: AppPrefs): NetworkProfile {
    val brief = detectNetworkBrief(ctx)
    var localV4 = ""
    var globalV4 = ""
    var globalV6 = ""
    runCatching {
        val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
        while (interfaces.hasMoreElements()) {
            val ni = interfaces.nextElement()
            if (!ni.isUp || ni.isLoopback) continue
            val addrs = ni.inetAddresses
            while (addrs.hasMoreElements()) {
                val a = addrs.nextElement()
                if (a.isLoopbackAddress || a.isLinkLocalAddress) continue
                val ip = a.hostAddress?.substringBefore('%').orEmpty()
                if (ip.isBlank()) continue
                if (a is Inet6Address) {
                    if (!a.isSiteLocalAddress && globalV6.isBlank()) globalV6 = ip
                } else {
                    if (isPrivateIpv4(ip) && localV4.isBlank()) localV4 = ip
                    if (!isPrivateIpv4(ip) && globalV4.isBlank()) globalV4 = ip
                }
            }
        }
    }
    val lastNat = prefs.natHistory().firstOrNull()
    val mappedIp = extractIpv4FromEndpoint(lastNat?.mapped.orEmpty())
    val ipv4Exit = mappedIp ?: globalV4.ifBlank { "未测" }
    val natType = lastNat?.classicType?.takeIf { it.isNotBlank() } ?: "未测"
    val local = localV4.ifBlank { globalV6.ifBlank { "未知" } }
    val priority = when {
        brief.hasV6 && brief.hasV4 -> "IPv6优先"
        brief.hasV6 -> "仅IPv6"
        brief.hasV4 -> "仅IPv4"
        else -> "未知"
    }
    val operator = lastNat?.operator?.takeIf { it.isNotBlank() && it != "未知" && !it.contains("未知") }
        ?: inferOperatorFast(globalV6.ifBlank { ipv4Exit }, brief.transport)
    return NetworkProfile(
        ipv4Exit = ipv4Exit,
        ipv6Address = globalV6.ifBlank { "未见" },
        natType = natType,
        operator = operator,
        localIp = local,
        priority = priority
    )
}


fun inferOperatorFast(ip: String, transport: String): String {
    val lower = ip.lowercase(Locale.getDefault())
    val op = inferOperatorByIpOnly(lower)
    return when {
        op.isNotBlank() && transport.isNotBlank() && transport != "未知" -> "$op · $transport"
        op.isNotBlank() -> op
        transport.isNotBlank() && transport != "未知" -> transport
        else -> "未知"
    }
}

fun extractIpv4FromEndpoint(text: String): String? {
    val host = text.substringBeforeLast(':')
    return host.takeIf { Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$").matches(it) }
}
fun isPrivateIpv4(ip: String): Boolean {
    val p = ip.split('.').mapNotNull { it.toIntOrNull() }
    if (p.size != 4) return false
    return p[0] == 10 || (p[0] == 172 && p[1] in 16..31) || (p[0] == 192 && p[1] == 168) || (p[0] == 100 && p[1] in 64..127) || p[0] == 169
}


private fun resolveNatTargets(host: String, ipMode: String): List<InetAddress> {
    val all = runCatching { if (isIpLiteral(host)) listOf(InetAddress.getByName(host)) else InetAddress.getAllByName(host).toList() }.getOrElse { emptyList() }
    val filtered = all.filter { addr ->
        when (ipMode) {
            "仅IPv6" -> addr is Inet6Address
            "仅IPv4" -> addr !is Inet6Address
            else -> true
        }
    }
    val prefer6 = ipMode == "IPv6优先"
    val prefer4 = ipMode == "IPv4优先"
    return when {
        prefer6 -> filtered.sortedBy { if (it is Inet6Address) 0 else 1 }
        prefer4 -> filtered.sortedBy { if (it is Inet6Address) 1 else 0 }
        else -> filtered
    }.distinctBy { it.hostAddress }
}

fun defaultNatServer(mode: String): StunServerItem = if (mode == "RFC3489") StunServerItem("stun.miwifi.com", 3478) else StunServerItem("stun.voip.aebc.com", 3478)

suspend fun runNatBehaviorTestChain(mode: String, servers: List<StunServerItem>, timeoutMs: Int, ipMode: String): NatRunResult = withContext(Dispatchers.IO) {
    val ordered = servers.ifEmpty { listOf(defaultNatServer(mode)) }.take(10)
    val failures = mutableListOf<NatStep>()
    var best: NatRunResult? = null
    for (server in ordered) {
        val r = runCatching { runNatBehaviorTest(server.host, server.port, timeoutMs, ipMode) }.getOrElse { e ->
            NatRunResult(
                title = "检测异常",
                summary = "${server} 执行异常：${e.message ?: e.javaClass.simpleName}",
                mapped = null, local = null, other = null,
                mappingBehavior = "未知", filteringBehavior = "未知", classicType = "无法判断", confidence = "低",
                steps = listOf(NatStep("服务器 ${server}", "异常", e.javaClass.simpleName + ": " + (e.message ?: ""), false)),
                elapsedMs = 0L, serverUsed = server.toString()
            )
        }.copy(serverUsed = server.toString())
        val supportsEnhanced = r.other != null || r.steps.any { it.title.contains("TEST 2") && it.success == true }
        val basicOk = r.mapped != null
        if (basicOk && (mode == "RFC3489" || supportsEnhanced || best == null)) best = r
        if (basicOk && supportsEnhanced) return@withContext r
        failures += NatStep("服务器 ${server}", if (basicOk) "基础可用" else "失败", r.summary, basicOk)
    }
    best?.let { b ->
        val merged = failures + b.steps
        return@withContext b.copy(
            summary = if (b.other == null) "基础 STUN 可用，但未找到支持增强行为发现的服务器" else b.summary,
            steps = merged.take(12)
        )
    }
    NatRunResult(
        title = "全部失败",
        summary = "服务器列表全部无可用 STUN 响应",
        mapped = null, local = null, other = null,
        mappingBehavior = "未知", filteringBehavior = "未知", classicType = "无法判断", confidence = "低",
        steps = failures.ifEmpty { listOf(NatStep("服务器列表", "失败", "没有可用服务器", false)) },
        elapsedMs = 0L, serverUsed = ordered.joinToString(", ")
    )
}

suspend fun runNatBehaviorTest(server: String, port: Int, timeoutMs: Int, ipMode: String): NatRunResult = withContext(Dispatchers.IO) {
    val started = SystemClock.elapsedRealtime()
    val host = server.trim().ifBlank { "stun.l.google.com" }
    val targets = resolveNatTargets(host, ipMode)
    if (targets.isEmpty()) {
        return@withContext NatRunResult(
            title = "DNS失败",
            summary = "无法解析 STUN 服务器：$host",
            mapped = null,
            local = null,
            other = null,
            mappingBehavior = "未知",
            filteringBehavior = "未知",
            classicType = "无法判断",
            confidence = "低",
            steps = listOf(NatStep("TEST 1 基础映射", "失败", "DNS 解析失败或当前 IP 策略没有可用地址。", false)),
            elapsedMs = SystemClock.elapsedRealtime() - started
        )
    }
    val target = targets.first()
    DatagramSocket().use { socket ->
        socket.soTimeout = timeoutMs.coerceIn(300, 8000)
        val steps = mutableListOf<NatStep>()
        val localBefore = StunEndpoint(socket.localAddress?.hostAddress ?: "0.0.0.0", socket.localPort)
        val t1 = stunTransaction(socket, target, port, timeoutMs, changeIp = false, changePort = false)
        if (t1 == null) {
            steps += NatStep("TEST 1 基础映射", "失败", "未收到 STUN Binding Response。可能 UDP 被拦截、服务器不可用或超时。", false)
            return@withContext NatRunResult(
                title = "STUN无响应",
                summary = "TEST 1 未收到响应，无法继续 TEST 2/3/4",
                mapped = null,
                local = localBefore,
                other = null,
                mappingBehavior = "未知",
                filteringBehavior = "未知",
                classicType = "无法判断",
                confidence = "低",
                steps = steps,
                elapsedMs = SystemClock.elapsedRealtime() - started
            )
        }
        val local = StunEndpoint(socket.localAddress?.hostAddress ?: "0.0.0.0", socket.localPort)
        val other = t1.other ?: t1.changed
        steps += NatStep(
            "TEST 1 基础映射",
            "成功",
            "公网映射 ${t1.mapped ?: "未知"}，响应源 ${t1.source}，备用地址 ${other ?: "服务器未返回"}。",
            true
        )
        val noNat = t1.mapped?.let { it.port == local.port && endpointHostSame(it.address, local.address) } == true
        val t2 = stunTransaction(socket, target, port, timeoutMs, changeIp = true, changePort = true)
        steps += if (t2 != null) {
            NatStep("TEST 2 换IP+端口回包", "成功", "收到来自 ${t2.source} 的响应，外部任意地址/端口回包能力较强。", true)
        } else {
            NatStep("TEST 2 换IP+端口回包", "无响应", "未收到换地址+换端口响应，继续 TEST 3 判断过滤强度。", false)
        }
        val t3 = stunTransaction(socket, target, port, timeoutMs, changeIp = false, changePort = true)
        steps += if (t3 != null) {
            NatStep("TEST 3 换端口回包", "成功", "收到同 IP 不同端口响应：过滤行为偏地址限制。", true)
        } else {
            NatStep("TEST 3 换端口回包", "无响应", "未收到同 IP 换端口响应：过滤行为偏端口限制或服务器不支持。", false)
        }
        val t4 = other?.let { alt ->
            runCatching { stunTransaction(socket, InetAddress.getByName(alt.address), alt.port, timeoutMs, changeIp = false, changePort = false) }.getOrNull()
        }
        steps += when {
            other == null -> NatStep("TEST 4 映射一致性", "跳过", "服务器未返回 CHANGED-ADDRESS / OTHER-ADDRESS，无法换目标复测映射。", null)
            t4 == null -> NatStep("TEST 4 映射一致性", "无响应", "向备用地址 $other 发送 Binding Request 未收到响应，可能备用地址不可达。", false)
            endpointsSame(t1.mapped, t4.mapped) -> NatStep("TEST 4 映射一致性", "一致", "换目标后映射仍为 ${t4.mapped}，映射行为偏 Endpoint-Independent。", true)
            else -> NatStep("TEST 4 映射一致性", "变化", "第一次 ${t1.mapped}，换目标后 ${t4.mapped}，疑似对称/地址相关映射。", false)
        }
        val mappingBehavior = when {
            noNat -> "无 NAT / 公网直连"
            other == null || t4 == null -> "未知：服务器不支持增强行为发现"
            endpointsSame(t1.mapped, t4.mapped) -> "Endpoint-Independent Mapping（端点独立映射）"
            else -> "Address/Port-Dependent Mapping（疑似对称 NAT）"
        }
        val filteringBehavior = when {
            noNat -> "无 NAT 过滤或主机防火墙未限制"
            t2 != null -> "Endpoint-Independent Filtering（接近 Full Cone）"
            t3 != null -> "Address-Dependent Filtering（Restricted Cone 倾向）"
            else -> "Address and Port-Dependent Filtering（Port Restricted 倾向）"
        }
        val classicType = when {
            noNat -> "Open Internet"
            mappingBehavior.startsWith("Unknown", true) || mappingBehavior.startsWith("未知") -> "基础 STUN：无法完整分类"
            mappingBehavior.startsWith("Address") -> "Symmetric NAT"
            t2 != null -> "Full Cone NAT"
            t3 != null -> "Restricted Cone NAT"
            else -> "Port Restricted Cone NAT"
        }
        val confidence = when {
            noNat -> "中"
            other == null || t4 == null -> "低：缺少增强 STUN"
            t2 == null && t3 == null -> "中：可能受服务器能力影响"
            else -> "较高"
        }
        val summary = when {
            noNat -> "TEST 1 成功：疑似公网直连"
            other == null -> "基础映射成功，但服务器不支持完整 TEST 2/3/4"
            else -> "检测完成：$classicType"
        }
        NatRunResult(
            title = "NAT 行为检测完成",
            summary = summary,
            mapped = t1.mapped,
            local = local,
            other = other,
            mappingBehavior = mappingBehavior,
            filteringBehavior = filteringBehavior,
            classicType = classicType,
            confidence = confidence,
            steps = steps,
            elapsedMs = SystemClock.elapsedRealtime() - started
        )
    }
}

private fun endpointsSame(a: StunEndpoint?, b: StunEndpoint?): Boolean = a != null && b != null && a.port == b.port && endpointHostSame(a.address, b.address)

private fun endpointHostSame(a: String, b: String): Boolean = runCatching { InetAddress.getByName(a) == InetAddress.getByName(b) }.getOrElse { a == b }

private fun stunTransaction(socket: DatagramSocket, address: InetAddress, port: Int, timeoutMs: Int, changeIp: Boolean, changePort: Boolean): StunResponse? {
    repeat(2) {
        val req = buildStunRequest(changeIp, changePort)
        val data = req.first
        val tx = req.second
        val start = SystemClock.elapsedRealtime()
        runCatching {
            socket.soTimeout = timeoutMs.coerceIn(300, 8000)
            socket.send(DatagramPacket(data, data.size, address, port))
            val buf = ByteArray(1500)
            val packet = DatagramPacket(buf, buf.size)
            socket.receive(packet)
            val elapsed = SystemClock.elapsedRealtime() - start
            val bytes = packet.data.copyOf(packet.length)
            val parsed = parseStunResponse(bytes, tx, StunEndpoint(packet.address.hostAddress ?: packet.address.hostName, packet.port), elapsed)
            if (parsed != null) return parsed
        }
    }
    return null
}

private fun buildStunRequest(changeIp: Boolean, changePort: Boolean): Pair<ByteArray, ByteArray> {
    val tx = ByteArray(12)
    SecureRandom().nextBytes(tx)
    val flags = (if (changeIp) 0x04 else 0x00) or (if (changePort) 0x02 else 0x00)
    val attrLen = if (flags != 0) 8 else 0
    val out = ByteArray(20 + attrLen)
    out[0] = 0x00; out[1] = 0x01
    out[2] = ((attrLen ushr 8) and 0xff).toByte(); out[3] = (attrLen and 0xff).toByte()
    out[4] = 0x21; out[5] = 0x12; out[6] = 0xA4.toByte(); out[7] = 0x42
    for (i in tx.indices) out[8 + i] = tx[i]
    if (flags != 0) {
        out[20] = 0x00; out[21] = 0x03
        out[22] = 0x00; out[23] = 0x04
        out[24] = 0x00; out[25] = 0x00; out[26] = 0x00; out[27] = flags.toByte()
    }
    return out to tx
}

private fun parseStunResponse(data: ByteArray, tx: ByteArray, source: StunEndpoint, elapsedMs: Long): StunResponse? {
    if (data.size < 20) return null
    val type = u16(data, 0)
    if (type != 0x0101) return null
    if (data[4] != 0x21.toByte() || data[5] != 0x12.toByte() || data[6] != 0xA4.toByte() || data[7] != 0x42.toByte()) return null
    for (i in tx.indices) if (data[8 + i] != tx[i]) return null
    val length = u16(data, 2).coerceAtMost(data.size - 20)
    var pos = 20
    val end = 20 + length
    var mapped: StunEndpoint? = null
    var changed: StunEndpoint? = null
    var other: StunEndpoint? = null
    while (pos + 4 <= end && pos + 4 <= data.size) {
        val attrType = u16(data, pos)
        val attrLen = u16(data, pos + 2)
        val valuePos = pos + 4
        if (valuePos + attrLen > data.size) break
        when (attrType) {
            0x0001 -> mapped = parseMappedAddress(data, valuePos, attrLen, false, data.copyOfRange(8, 20)) ?: mapped
            0x0020 -> mapped = parseMappedAddress(data, valuePos, attrLen, true, data.copyOfRange(8, 20)) ?: mapped
            0x0005 -> changed = parseMappedAddress(data, valuePos, attrLen, false, data.copyOfRange(8, 20)) ?: changed
            0x802c -> other = parseMappedAddress(data, valuePos, attrLen, false, data.copyOfRange(8, 20)) ?: other
        }
        pos = valuePos + attrLen + ((4 - (attrLen % 4)) % 4)
    }
    return StunResponse(mapped, changed, other, source, elapsedMs)
}

private fun parseMappedAddress(data: ByteArray, pos: Int, len: Int, xor: Boolean, tx: ByteArray): StunEndpoint? {
    if (len < 8 || pos + len > data.size) return null
    val family = u8(data, pos + 1)
    val rawPort = u16(data, pos + 2)
    val port = if (xor) rawPort xor 0x2112 else rawPort
    return when (family) {
        0x01 -> {
            if (len < 8) return null
            val addr = ByteArray(4)
            val cookie = byteArrayOf(0x21, 0x12, 0xA4.toByte(), 0x42)
            for (i in 0 until 4) addr[i] = (u8(data, pos + 4 + i) xor (if (xor) u8(cookie, i) else 0)).toByte()
            StunEndpoint(InetAddress.getByAddress(addr).hostAddress ?: "", port)
        }
        0x02 -> {
            if (len < 20) return null
            val mask = ByteArray(16)
            mask[0] = 0x21; mask[1] = 0x12; mask[2] = 0xA4.toByte(); mask[3] = 0x42
            for (i in tx.indices) mask[4 + i] = tx[i]
            val addr = ByteArray(16)
            for (i in 0 until 16) addr[i] = (u8(data, pos + 4 + i) xor (if (xor) u8(mask, i) else 0)).toByte()
            StunEndpoint(InetAddress.getByAddress(addr).hostAddress ?: "", port)
        }
        else -> null
    }
}

private fun u8(data: ByteArray, idx: Int): Int = data[idx].toInt() and 0xff
private fun u16(data: ByteArray, idx: Int): Int = (u8(data, idx) shl 8) or u8(data, idx + 1)


suspend fun sshExec(context: Context, host: String, port: Int, user: String, pass: String, cmd: String): String = withContext(Dispatchers.IO) {
    val jsch = JSch()
    val knownHosts = File(context.filesDir, "ssh_known_hosts").apply { if (!exists()) createNewFile() }
    jsch.setKnownHosts(knownHosts.absolutePath)
    val session = jsch.getSession(user, host, port); session.setPassword(pass)
    // StrictHostKeyChecking accept-new semantics: accept the first key and reject a changed key.
    val cfg = java.util.Properties(); cfg["StrictHostKeyChecking"]="ask"; cfg["PreferredAuthentications"]="password,keyboard-interactive,publickey"; cfg["server_host_key"]="rsa-sha2-256,rsa-sha2-512,ssh-ed25519,ecdsa-sha2-nistp256,ssh-rsa"; cfg["PubkeyAcceptedAlgorithms"]="rsa-sha2-256,rsa-sha2-512,ssh-rsa"; cfg["kex"]="curve25519-sha256@libssh.org,curve25519-sha256,ecdh-sha2-nistp256,diffie-hellman-group14-sha256,diffie-hellman-group14-sha1"; cfg["cipher.s2c"]="aes256-ctr,aes192-ctr,aes128-ctr"; cfg["cipher.c2s"]="aes256-ctr,aes192-ctr,aes128-ctr"; cfg["mac.s2c"]="hmac-sha2-256,hmac-sha2-512"; cfg["mac.c2s"]="hmac-sha2-256,hmac-sha2-512"; cfg["enable_server_sig_algs"]="yes"; session.setConfig(cfg)
    session.userInfo = object: UserInfo, UIKeyboardInteractive { override fun getPassphrase(): String?=null; override fun getPassword(): String=pass; override fun promptPassword(message:String?)=true; override fun promptPassphrase(message:String?)=false; override fun promptYesNo(message:String?) = message?.contains("HOST IDENTIFICATION HAS CHANGED", ignoreCase = true) != true; override fun showMessage(message:String?){}; override fun promptKeyboardInteractive(destination:String?, name:String?, instruction:String?, prompt:Array<out String>?, echo:BooleanArray?): Array<String> = Array(prompt?.size ?: 0) { pass } }
    session.connect(10000); val ch = session.openChannel("exec") as ChannelExec; ch.setCommand(cmd); val err=ByteArrayOutputStream(); ch.setErrStream(err); val input=ch.inputStream; ch.connect(10000); val out=input.bufferedReader().readText(); val errText=err.toString().trim(); val exit=ch.exitStatus; ch.disconnect(); session.disconnect(); buildString { val hasOut = out.isNotBlank(); val title = when { exit == 0 -> "执行成功"; exit == -1 && hasOut -> "执行完成 · 未获取退出码"; exit != 0 && hasOut -> "执行完成 · exit $exit"; else -> "执行失败 · exit $exit" }; append(title); append("\n"); append(out.ifBlank { "无输出" }); if(errText.isNotBlank()) append("\nERR: ").append(errText); if (exit != 0 && !hasOut) append("\n返回码：").append(exit) }
}


fun sshRealOutput(raw: String): String {
    val lines = raw.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
    val useful = lines.dropWhile { it.startsWith("执行") || it.startsWith("SSH失败") }
        .filterNot { it.startsWith("返回码：") }
    return useful.joinToString("\n").ifBlank { raw.lines().filterNot { it.startsWith("返回码：") }.joinToString("\n").trim().ifBlank { "无输出" } }
}

suspend fun traceRouteSmart(host: String, maxHops: Int, timeoutMs: Int, dns1: String, dns2: String, ipMode: String, onUpdate: suspend (String) -> Unit = {}): String = withContext(Dispatchers.IO) {
    val targetHost = extractLatencyHost(host)
    val targets = resolveProbeTargets(targetHost, dns1, dns2, ipMode)
    if (targets.isEmpty()) return@withContext "无法解析或当前 IP 策略无可用地址：$targetHost"
    val target = targets.first()
    val is6 = target.contains(":")
    val max = maxHops.coerceIn(4, 32)
    val timeoutSec = ((timeoutMs.coerceIn(500, 5000) + 999) / 1000).coerceAtLeast(1)
    val cmdName = if (is6) "/system/bin/ping6" else "/system/bin/ping"
    val fallbackCmdName = "/system/bin/ping"
    val out = mutableListOf<String>()
    out += "目标 $targetHost → $target"
    out += "说明：Android 无原生 traceroute 权限时，用逐跳 TTL Ping 近似追踪。"
    withContext(Dispatchers.Main) { onUpdate(out.joinToString("\n")) }
    for (ttl in 1..max) {
        val start = SystemClock.elapsedRealtime()
        val commands = if (is6) listOf(
            listOf(cmdName, "-c", "1", "-W", timeoutSec.toString(), "-t", ttl.toString(), target),
            listOf(fallbackCmdName, "-6", "-c", "1", "-W", timeoutSec.toString(), "-t", ttl.toString(), target)
        ) else listOf(listOf(cmdName, "-c", "1", "-W", timeoutSec.toString(), "-t", ttl.toString(), target))
        val raw = commands.asSequence().mapNotNull { cmd -> runCatching { runTraceCommand(cmd, timeoutMs.coerceIn(500, 5000) + 1200) }.getOrNull() }.firstOrNull { it.isNotBlank() }.orEmpty()
        val elapsed = SystemClock.elapsedRealtime() - start
        val hop = parseTraceHop(raw)
        val reached = raw.contains("bytes from", true) || raw.contains(" 0% packet loss", true) || hop == target
        out += ttl.toString().padStart(2, '0') + "  " + (hop ?: "*") + "  ${elapsed}ms"
        withContext(Dispatchers.Main) { onUpdate(out.joinToString("\n")) }
        if (reached) break
    }
    out.joinToString("\n")
}

fun countTraceHops(output: String): Int = output.lines().count { line -> line.trimStart().take(2).trim().toIntOrNull() != null }

private fun runTraceCommand(cmd: List<String>, waitMs: Int): String {
    val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
    val done = p.waitFor(waitMs.toLong(), TimeUnit.MILLISECONDS)
    if (!done) p.destroyForcibly()
    return p.inputStream.bufferedReader().readText().trim()
}

private fun parseTraceHop(raw: String): String? {
    val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
    val fromRegex = Regex("(?i)(?:from|bytes from)\\s+([0-9a-fA-F:.%]+)")
    for (line in lines) {
        fromRegex.find(line)?.groupValues?.getOrNull(1)?.trim('[', ']', ':')?.substringBefore('%')?.let { if (it.isNotBlank()) return it }
    }
    return null
}

fun cleanApiText(v: String?): String {
    val t = v?.trim().orEmpty()
    return if (t.equals("null", true) || t == "-" || t.equals("None", true)) "" else t
}

fun shortIpv6(value: String): String {
    val ip = value.substringBefore('/').trim()
    if (ip.length <= 24) return ip
    val parts = ip.split(':').filter { it.isNotBlank() }
    return if (parts.size >= 4) "${parts.take(2).joinToString(":")}:…:${parts.takeLast(2).joinToString(":")}" else ip.take(18) + "…"
}

fun maskSensitive(s: String): String = s.replace(Regex("(?i)(token|password|secret)[^,}]*"), "$1:***")
fun nowClock(): String = SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(Date())
fun toast(ctx: Context, text: String) = Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()

private fun formatTraffic(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
    else -> String.format(Locale.US, "%.2f GB", bytes / 1024.0 / 1024.0 / 1024.0)
}


suspend fun runDownloadTemplateTest(url: String, durationSec: Int, onTick: suspend (Double, Double, Double, Long) -> Unit): SpeedTestResult = withContext(Dispatchers.IO) {
    val client = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).build()
    val start = SystemClock.elapsedRealtime()
    val maxDuration = durationSec.coerceIn(4, 60) * 1000L
    val minDuration = 4000L
    var total = 0L
    var lastTotal = 0L
    var lastAt = start
    var peak = 0.0
    var stableTicks = 0
    var samples = 0
    var stopByPeak = false
    runCatching {
        while (SystemClock.elapsedRealtime() - start < maxDuration && currentCoroutineContext().isActive) {
            val req = Request.Builder().url(url).header("Cache-Control", "no-cache").header("Pragma", "no-cache").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                val input = resp.body?.byteStream() ?: throw IllegalStateException("空响应")
                val buf = ByteArray(128 * 1024)
                while (SystemClock.elapsedRealtime() - start < maxDuration && currentCoroutineContext().isActive) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastAt >= 650) {
                        val cur = (total - lastTotal) * 8.0 / (now - lastAt) / 1000.0
                        val avgElapsed = (now - start - 1000L).coerceAtLeast(1L)
                        val avg = total * 8.0 / avgElapsed / 1000.0
                        samples++
                        val improve = if (peak <= 0.1) 1.0 else (cur - peak) / peak
                        if (cur > peak) peak = cur
                        if (now - start > minDuration) {
                            stableTicks = if (improve < 0.03) stableTicks + 1 else 0
                            if (stableTicks >= 3) { stopByPeak = true; break }
                        }
                        withContext(Dispatchers.Main) { onTick(cur.coerceAtLeast(0.0), avg.coerceAtLeast(0.0), peak.coerceAtLeast(0.0), total) }
                        lastTotal = total; lastAt = now
                    }
                }
            }
            if (stopByPeak) break
        }
    }.onFailure {
        val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1)
        val avg = total * 8.0 / elapsed / 1000.0
        return@withContext SpeedTestResult(avg, peak, total, (elapsed/1000).toInt(), "测速中断：${it.javaClass.simpleName}${it.message?.let { m -> ": $m" } ?: ""}")
    }
    val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1)
    val avg = total * 8.0 / elapsed / 1000.0
    val note = if (stopByPeak) "峰值稳定，自动停止：${formatTraffic(total)} · 峰值 ${String.format(Locale.US, "%.1f Mbps", peak)}" else "完成：${formatTraffic(total)} · 峰值 ${String.format(Locale.US, "%.1f Mbps", peak)}"
    SpeedTestResult(avg, peak, total, (elapsed/1000).toInt(), note)
}


fun safeMissingWifiRoamingPermissions(ctx: Context): Array<String> =
    runCatching { missingWifiRoamingPermissions(ctx) }.getOrDefault(requiredWifiRoamingPermissions())

fun safeHasWifiRoamingPermissions(ctx: Context): Boolean =
    runCatching { hasRequiredWifiRoamingPermissions(ctx) }.getOrDefault(false)

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

fun requiredWifiRoamingPermissions(): Array<String> {
    val perms = mutableListOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        perms += Manifest.permission.NEARBY_WIFI_DEVICES
    }
    return perms.distinct().toTypedArray()
}

fun missingWifiRoamingPermissions(ctx: Context): Array<String> =
    requiredWifiRoamingPermissions().filter { runCatching { ctx.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }.getOrDefault(false) }.toTypedArray()

fun hasRequiredWifiRoamingPermissions(ctx: Context): Boolean = missingWifiRoamingPermissions(ctx).isEmpty()

fun isWifiConnected(ctx: Context): Boolean {
    return runCatching {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = cm?.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) return true
        val wifi = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val info = runCatching { wifi?.connectionInfo }.getOrNull()
        val ssid = info?.ssid?.replace("\"", "")?.trim().orEmpty()
        val bssid = info?.bssid.orEmpty()
        info != null && info.networkId != -1 && ssid.isNotBlank() && ssid != "<unknown ssid>" && bssid.isNotBlank() && bssid != "02:00:00:00:00:00"
    }.getOrDefault(false)
}

suspend fun readWifiSample(ctx: Context, pingTarget: String = "网关", timeoutMs: Int = 800, requestScan: Boolean = false): WifiSample = withContext(Dispatchers.IO) {
    val now = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
    val wifi = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    val info = runCatching { wifi?.connectionInfo }.getOrNull()
    val ssid = info?.ssid?.replace("\"", "")?.trim().orEmpty().ifBlank { "unknown" }
    val bssid = info?.bssid?.lowercase(Locale.US).orEmpty()
    val rssi = info?.rssi ?: -127
    val linkMbps = runCatching { info?.linkSpeed ?: 0 }.getOrDefault(0)
    val frequencyMHz = runCatching { info?.frequency ?: 0 }.getOrDefault(0)
    val txMbps = runCatching { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info?.txLinkSpeedMbps ?: 0 else 0 }.getOrDefault(0)
    val rxMbps = runCatching { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) info?.rxLinkSpeedMbps ?: 0 else 0 }.getOrDefault(0)
    val scanResults = if (requestScan) {
        runCatching { wifi?.startScan() }
        runCatching { wifi?.scanResults.orEmpty() }.getOrDefault(emptyList())
    } else {
        emptyList()
    }
    val sameSsidCandidates = scanResults
        .asSequence()
        .filter { it.SSID?.trim().orEmpty() == ssid && it.BSSID?.lowercase(Locale.US).orEmpty() != bssid && it.level > -120 }
        .sortedByDescending { it.level }
        .toList()
    val bestCandidate = sameSsidCandidates.firstOrNull()
    val candidateBssid = bestCandidate?.BSSID?.lowercase(Locale.US).orEmpty()
    val candidateRssi = bestCandidate?.level ?: -127
    val rssiGap = if (candidateRssi > -120 && rssi > -120) candidateRssi - rssi else 0
    val gateway = runCatching { intToIp(wifi?.dhcpInfo?.gateway ?: 0) }.getOrDefault("")
    val rawTarget = pingTarget.trim().ifBlank { "网关" }
    val combinedTarget = rawTarget.startsWith("网关+外网|")
    val wanTarget = if (combinedTarget) rawTarget.substringAfter("|").trim().ifBlank { "223.5.5.5" } else rawTarget
    val wantGateway = combinedTarget || rawTarget == "网关" || rawTarget.equals("gateway", true)
    val wantWan = combinedTarget || (!rawTarget.equals("网关", true) && !rawTarget.equals("gateway", true))
    suspend fun pingTargetOnce(host: String): Int? = if (host.isNotBlank() && host != "0.0.0.0") {
        runCatching { pingOnceAddress(InetAddress.getByName(host), timeoutMs.coerceIn(300, 5000)) }.getOrNull()
    } else null
    val gatewayLatency = if (wantGateway) pingTargetOnce(gateway) else null
    val wanLatency = if (wantWan) pingTargetOnce(wanTarget) else null
    val latency = when {
        combinedTarget -> wanLatency ?: gatewayLatency
        wantGateway -> gatewayLatency
        else -> wanLatency
    }
    val lost = when {
        combinedTarget -> gatewayLatency == null && wanLatency == null
        wantGateway -> gatewayLatency == null
        else -> wanLatency == null
    }
    WifiSample(
        time = now,
        ssid = ssid,
        bssid = bssid,
        rssi = rssi,
        latency = latency,
        lost = lost,
        gatewayLatency = gatewayLatency,
        wanLatency = wanLatency,
        gatewayLost = wantGateway && gatewayLatency == null,
        wanLost = wantWan && wanLatency == null,
        linkMbps = linkMbps,
        frequencyMHz = frequencyMHz,
        txMbps = txMbps,
        rxMbps = rxMbps,
        candidateBssid = candidateBssid,
        candidateRssi = candidateRssi,
        sameSsidApCount = sameSsidCandidates.size,
        rssiGapDb = rssiGap.coerceAtLeast(0),
        stickyCandidate = candidateBssid.isNotBlank() && rssiGap >= 10
    )
}

private fun intToIp(i: Int): String {
    if (i == 0) return ""
    return listOf(i and 0xff, i shr 8 and 0xff, i shr 16 and 0xff, i shr 24 and 0xff).joinToString(".")
}

suspend fun runMtuProbeSmart(host: String, ipv6: Boolean, onProgress: suspend (List<Pair<Int, Boolean>>) -> Unit = {}): MtuProbeResult = withContext(Dispatchers.IO) {
    val target = host.trim().ifBlank { if (ipv6) "2400:3200::1" else "223.5.5.5" }
    val resolvedAddr = resolveAddressForFamily(target, ipv6)
    if (resolvedAddr == null) {
        val type = if (ipv6) "AAAA / IPv6" else "A / IPv4"
        val summary = "无法按当前协议解析目标。\n协议：${if (ipv6) "IPv6" else "IPv4"}\n需要记录：$type\n目标：$target\n建议：IPv6请使用IPv6地址或有AAAA记录的域名；IPv4请使用IPv4地址或有A记录的域名。"
        return@withContext MtuProbeResult(summary, emptyList())
    }
    val resolved = resolvedAddr.hostAddress ?: target

    val basicOk = basicPingForMtu(resolved, ipv6)
    if (!basicOk) {
        val summary = "基础 Ping 不通，无法进行 MTU 探测。\n协议：${if (ipv6) "IPv6" else "IPv4"}\n目标：$target → $resolved\n说明：目标可能禁止 ICMP${if (ipv6) "v6" else ""} Echo、VPN/防火墙拦截，或当前网络不支持该协议；这不是 MTU 全部失败。"
        return@withContext MtuProbeResult(summary, emptyList())
    }

    val common = if (ipv6) {
        // IPv6 MTU ≈ payload + 48. 1232≈1280, 1444≈1492, 1452≈1500.
        listOf(1200, 1232, 1400, 1444, 1452)
    } else {
        // IPv4 MTU ≈ payload + 28. 1464≈1492, 1472≈1500.
        listOf(1200, 1280, 1400, 1460, 1464, 1472, 1480)
    }
    val rows = mutableListOf<Pair<Int, Boolean>>()
    var lastOk: Int? = null
    var firstFail: Int? = null
    for (p in common) {
        if (!currentCoroutineContext().isActive) break
        val ok = mtuPingOnce(resolved, p, ipv6)
        rows += p to ok
        withContext(Dispatchers.Main) { onProgress(rows.toList()) }
        if (ok) {
            lastOk = p
        } else if (firstFail == null && lastOk != null) {
            firstFail = p
        }
        if (!ok && lastOk != null) break
    }
    if (lastOk != null && firstFail != null && firstFail!! - lastOk!! > 1) {
        var lo = lastOk!!
        var hi = firstFail!!
        while (hi - lo > 1 && currentCoroutineContext().isActive) {
            val mid = (lo + hi) / 2
            val ok = mtuPingOnce(resolved, mid, ipv6)
            rows += mid to ok
            withContext(Dispatchers.Main) { onProgress(rows.toList()) }
            if (ok) lo = mid else hi = mid
        }
        lastOk = lo
    }
    val best = lastOk
    val mtuOverhead = if (ipv6) 48 else 28
    val mssOverhead = if (ipv6) 60 else 40
    val header = if (ipv6) {
        "IPv6 使用 ICMPv6 Echo payload 估算路径 MTU；不使用 IPv4 的 DF / -M do。\npayload 1232≈MTU 1280，1444≈1492，1452≈1500。"
    } else {
        "IPv4 使用 DF 禁止分片方式估算路径 MTU。\npayload 1464≈MTU 1492，1472≈1500。"
    }
    val summary = if (best != null) {
        val mtu = best + mtuOverhead
        val mss = (mtu - mssOverhead).coerceAtLeast(0)
        val hint = when {
            !ipv6 && mtu in 1488..1496 -> "疑似 PPPoE / VPN 常见 MTU 区间"
            !ipv6 && mtu >= 1500 -> "接近以太网常见 1500 MTU"
            ipv6 && mtu <= 1280 -> "IPv6 最小 MTU 附近；需关注 ICMPv6/PMTUD"
            ipv6 && mtu >= 1500 -> "IPv6 路径接近 1500 MTU"
            else -> "路径 MTU 可用，建议结合实际业务复测"
        }
        "$header\n\n最大通过 payload：$best bytes\n估算 ${if (ipv6) "IPv6" else "IPv4"} MTU：$mtu bytes\n建议 TCP MSS：$mss bytes\n判断：$hint\n目标：$target → $resolved\n" + rows.distinctBy { it.first }.sortedBy { it.first }.joinToString("\n") { "payload ${it.first}: ${if (it.second) "通过" else "失败/受限"}" }
    } else {
        "$header\n\n基础 Ping 可通，但未找到可通过 payload。可能 Android ping 参数受限、VPN/防火墙拦截大包，或路径 ICMP 报文被过滤。\n目标：$target → $resolved\n" + rows.distinctBy { it.first }.sortedBy { it.first }.joinToString("\n") { "payload ${it.first}: ${if (it.second) "通过" else "失败"}" }
    }
    MtuProbeResult(summary, rows.distinctBy { it.first }.sortedBy { it.first })
}

private fun resolveAddressForFamily(target: String, ipv6: Boolean): InetAddress? = runCatching {
    InetAddress.getAllByName(target).firstOrNull { addr -> if (ipv6) addr is Inet6Address else addr is Inet4Address }
}.getOrNull()

private fun basicPingForMtu(host: String, ipv6: Boolean): Boolean {
    val commands = if (ipv6) {
        listOf(
            listOf("/system/bin/ping6", "-c", "1", "-W", "1", host),
            listOf("/system/bin/ping", "-6", "-c", "1", "-W", "1", host)
        )
    } else {
        listOf(
            listOf("/system/bin/ping", "-c", "1", "-W", "1", host),
            listOf("/system/bin/ping", "-4", "-c", "1", "-W", "1", host)
        )
    }
    return commands.any { runPingCommand(it) }
}

private fun mtuPingOnce(host: String, payload: Int, ipv6: Boolean = false): Boolean {
    val commands = if (ipv6) {
        // IPv6 不使用 -M do；通过 ICMPv6 Echo 的 payload 大小估算。
        listOf(
            listOf("/system/bin/ping6", "-c", "1", "-W", "1", "-s", payload.toString(), host),
            listOf("/system/bin/ping", "-6", "-c", "1", "-W", "1", "-s", payload.toString(), host)
        )
    } else {
        listOf(
            listOf("/system/bin/ping", "-c", "1", "-W", "1", "-M", "do", "-s", payload.toString(), host)
        )
    }
    return commands.any { runPingCommand(it) }
}

private fun runPingCommand(cmd: List<String>): Boolean = runCatching {
    val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
    val text = p.inputStream.bufferedReader().readText()
    val finished = p.waitFor(2200, TimeUnit.MILLISECONDS)
    if (!finished || p.isAlive) p.destroyForcibly()
    val code = runCatching { p.exitValue() }.getOrDefault(1)
    code == 0 || text.contains("1 received", ignoreCase = true) || text.contains("1 packets received", ignoreCase = true) || text.contains("bytes from", ignoreCase = true)
}.getOrDefault(false)

suspend fun runDnsQuality(domain: String, servers: List<String>): List<DnsQualityRow> = withContext(Dispatchers.IO) {
    servers.map { server ->
        val start = SystemClock.elapsedRealtime()
        val a = DnsWire.query(domain, server, 1)
        val aaaa = DnsWire.query(domain, server, 28)
        val elapsed = SystemClock.elapsedRealtime() - start
        DnsQualityRow(server, if (a.isEmpty() && aaaa.isEmpty()) null else elapsed, a.take(2).joinToString(" / "), aaaa.take(2).joinToString(" / "), if (a.isEmpty() && aaaa.isEmpty()) "超时或无记录" else "正常")
    }
}

fun parseServiceTargets(text: String): List<ServiceTarget> = text.lines().mapNotNull { line ->
    val p = line.split(',').map { it.trim() }
    if (p.size < 4) null else ServiceTarget(p[0], p[1], p[2].toIntOrNull() ?: return@mapNotNull null, p[3].uppercase(Locale.getDefault()))
}.take(12)

suspend fun runServiceMonitor(targets: List<ServiceTarget>, prefs: AppPrefs): List<String> = withContext(Dispatchers.IO) {
    if (targets.isEmpty()) return@withContext listOf("没有可检测服务。")
    targets.map { t ->
        val r = if (t.protocol == "UDP") udpProbeSmart(t.host, t.port, 1000, prefs.dns1, prefs.dns2, "自动", "UDP 空包").lineSequence().firstOrNull().orEmpty() else tcpProbeSmart(t.host, t.port, 1000, prefs.dns1, prefs.dns2, "自动").lineSequence().firstOrNull().orEmpty()
        "${t.name}  ${t.protocol} ${t.host}:${t.port}\n$r"
    }
}


suspend fun runIpv6AvailabilityTest(onProgress: suspend (List<Ipv6TestRow>) -> Unit = {}): List<Ipv6TestRow> = withContext(Dispatchers.IO) {
    val rows = mutableListOf<Ipv6TestRow>()
    suspend fun add(name: String, ok: Boolean?, ms: Long, family: String, detail: String, route: String = "") {
        val status = when (ok) { true -> "成功"; false -> "失败"; null -> "完成" }
        val d = buildString {
            if (ms >= 0) append("(${String.format(Locale.US, "%.3fs", ms / 1000.0)}) ")
            if (family.isNotBlank()) append("使用 ").append(family).append(" · ")
            append(detail)
        }
        rows += Ipv6TestRow(name, status, d, ok, route)
        withContext(Dispatchers.Main) { onProgress(rows.toList()) }
    }

    suspend fun timed(name: String, family: String, route: String = "", block: () -> String): String? {
        val st = SystemClock.elapsedRealtime()
        return try {
            val detail = block().ifBlank { "无返回内容" }
            add(name, true, SystemClock.elapsedRealtime() - st, family, detail, route)
            detail
        } catch (e: Exception) {
            add(name, false, SystemClock.elapsedRealtime() - st, family, e.message ?: e.javaClass.simpleName, route)
            null
        }
    }

    var ipv4Exit = ""
    var ipv6Exit = ""
    var dualFamily = ""

    val ipv4 = timed("IPv4 公网出口测试", "ipv4", "tool_dns") {
        val r = firstHttpProbe(
            listOf("https://api.ipify.org", "https://ipv4.icanhazip.com", "https://v4.ident.me"),
            preferredIpv6 = false,
            timeoutMs = 3500
        )
        ipv4Exit = r.body.trim()
        "IPv4 出口 $ipv4Exit · 来源 ${hostOfUrl(r.url)}"
    }

    val ipv6 = timed("IPv6 公网出口测试", "ipv6", "tool_dns") {
        val r = firstHttpProbe(
            listOf("https://api64.ipify.org", "https://ipv6.icanhazip.com", "https://v6.ident.me"),
            preferredIpv6 = true,
            timeoutMs = 4500
        )
        ipv6Exit = r.body.trim()
        "IPv6 出口 $ipv6Exit · 来源 ${hostOfUrl(r.url)}"
    }

    timed("双栈域名连接测试", "自动", "tool_dns") {
        val r = firstHttpProbe(
            listOf("https://api64.ipify.org", "https://icanhazip.com", "https://ident.me"),
            preferredIpv6 = null,
            timeoutMs = 4500
        )
        dualFamily = inferFamilyFromIpText(r.body).ifBlank { r.family }
        "双栈域名可访问，实际使用 $dualFamily，返回 ${r.body.trim()} · 来源 ${hostOfUrl(r.url)}"
    }

    timed("双栈域名大数据包传输测试", dualFamily.ifBlank { "自动" }, "tool_ipv6") {
        val prefer = when (dualFamily) { "ipv6" -> true; "ipv4" -> false; else -> null }
        val r = httpGetWithPreferredFamily("https://speed.cloudflare.com/__down?bytes=65536", prefer, 6000)
        "下载 ${r.body.length.coerceAtLeast(0)} bytes · 实际使用 ${r.family}"
    }

    timed("IPv6 大数据包传输测试", "ipv6", "tool_ipv6") {
        val r = httpGetWithPreferredFamily("https://speed.cloudflare.com/__down?bytes=65536", true, 6500)
        "下载 ${r.body.length.coerceAtLeast(0)} bytes"
    }

    timed("本机 DNS AAAA 解析能力", "系统DNS", "tool_dns") {
        val domains = listOf("test-ipv6.com", "ipv6.google.com", "www.cloudflare.com", "testipv6.cn")
        val first = domains.firstNotNullOfOrNull { d ->
            val aaaas = runCatching { InetAddress.getAllByName(d).toList().filterIsInstance<Inet6Address>().mapNotNull { it.hostAddress } }.getOrDefault(emptyList())
            if (aaaas.isNotEmpty()) d to aaaas else null
        } ?: throw IllegalStateException("系统 DNS 未返回 AAAA；这不等同于运营商 DNS IPv6 权威查询能力")
        "${first.first} 返回 AAAA ${first.second.take(2).joinToString(" / ")}"
    }

    timed("查询 IPv4 运营商", "ipv4", "tool_dns") {
        if (ipv4Exit.isBlank()) throw IllegalStateException("未获得 IPv4 公网出口，无法查询 ASN")
        lookupIpOwnerOnline(ipv4Exit)
    }

    timed("查询 IPv6 运营商", "ipv6", "tool_dns") {
        if (ipv6Exit.isBlank()) throw IllegalStateException("未获得 IPv6 公网出口，无法查询 ASN")
        lookupIpOwnerOnline(ipv6Exit)
    }

    val checked = rows.count { it.ok != null }.coerceAtLeast(1)
    val okCount = rows.count { it.ok == true }
    val conclusion = when {
        ipv6 != null && ipv4 != null -> "IPv6 可用性 $okCount/$checked，IPv4/IPv6 双栈公网出口均可用"
        ipv6 != null && ipv4 == null -> "IPv6 可用性 $okCount/$checked，IPv6 可用；IPv4 公网出口失败或受限"
        ipv6 == null && ipv4 != null -> "IPv6 可用性 $okCount/$checked，仅 IPv4 公网出口可用；IPv6 不可用或受限"
        else -> "IPv6 可用性 $okCount/$checked，IPv4/IPv6 公网出口均失败，请检查网络/VPN/DNS"
    }
    add("IPv6 综合结论", null, -1, "", conclusion)
    rows.toList()
}

private data class HttpFamilyProbe(val url: String, val body: String, val family: String)

private fun firstHttpProbe(urls: List<String>, preferredIpv6: Boolean?, timeoutMs: Long): HttpFamilyProbe {
    var lastError = ""
    for (url in urls) {
        try {
            return httpGetWithPreferredFamily(url, preferredIpv6, timeoutMs)
        } catch (e: Exception) {
            lastError = "${hostOfUrl(url)}: ${e.message ?: e.javaClass.simpleName}"
        }
    }
    throw IllegalStateException("所有测试源失败：$lastError")
}

private fun httpGetWithPreferredFamily(url: String, preferredIpv6: Boolean?, timeoutMs: Long): HttpFamilyProbe {
    val clientBuilder = OkHttpClient.Builder()
        .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
    if (preferredIpv6 != null) {
        clientBuilder.dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val all = InetAddress.getAllByName(hostname).toList()
                val selected = all.filter { if (preferredIpv6) it is Inet6Address else it is Inet4Address }
                if (selected.isEmpty()) throw IllegalStateException("DNS 未解析到 ${if (preferredIpv6) "IPv6/AAAA" else "IPv4/A"} 记录")
                return selected
            }
        })
    }
    val client = clientBuilder.build()
    client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
        if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
        val body = resp.body?.string().orEmpty().trim()
        val family = inferFamilyFromIpText(body).ifBlank {
            when (preferredIpv6) { true -> "ipv6"; false -> "ipv4"; null -> "自动" }
        }
        return HttpFamilyProbe(url, body, family)
    }
}

private fun inferFamilyFromIpText(text: String): String {
    val t = text.trim().removePrefix("[").removeSuffix("]")
    return when {
        t.contains(":") -> "ipv6"
        Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(t) -> "ipv4"
        else -> ""
    }
}

private fun hostOfUrl(url: String): String = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault(url)

private fun lookupIpOwnerOnline(ip: String): String {
    val cleanIp = ip.trim().removePrefix("[").removeSuffix("]")
    val prefixGuess = inferOperatorByIpOnly(cleanIp)
    val client = OkHttpClient.Builder()
        .connectTimeout(3500, TimeUnit.MILLISECONDS)
        .readTimeout(3500, TimeUnit.MILLISECONDS)
        .build()

    val encoded = URLEncoder.encode(cleanIp, "UTF-8")
    runCatching {
        val url = "http://ip-api.com/json/$encoded?fields=status,message,query,as,isp,org"
        val text = client.newCall(Request.Builder().url(url).build()).execute().use { it.body?.string().orEmpty() }
        val o = JSONObject(text)
        if (o.optString("status") == "success") {
            val asText = o.optString("as")
            val isp = o.optString("isp")
            val org = o.optString("org")
            val carrier = carrierFromAsnOrg(asText, isp, org).ifBlank { prefixGuess }
            return listOf(carrier, asText, isp.ifBlank { org }).filter { it.isNotBlank() }.distinct().joinToString(" · ").ifBlank { "ASN 查询成功，但运营商未知" }
        }
    }

    runCatching {
        val url = "https://api.ip.sb/geoip/$encoded"
        val text = client.newCall(Request.Builder().url(url).build()).execute().use { it.body?.string().orEmpty() }
        val o = JSONObject(text)
        val asn = o.optString("asn")
        val org = o.optString("organization").ifBlank { o.optString("isp") }
        val carrier = carrierFromAsnOrg(asn, org, org).ifBlank { prefixGuess }
        if (asn.isNotBlank() || org.isNotBlank()) {
            return listOf(carrier, asn.takeIf { it.isNotBlank() }?.let { "AS$it" }.orEmpty(), org).filter { it.isNotBlank() }.distinct().joinToString(" · ")
        }
    }

    if (prefixGuess.isNotBlank()) return "$prefixGuess · IPv6 前缀判断（在线 ASN 查询失败）"
    throw IllegalStateException("ASN/Geo 查询失败")
}

private fun carrierFromAsnOrg(asText: String, isp: String, org: String): String {
    val text = "$asText $isp $org".lowercase(Locale.getDefault())
    val asn = Regex("as\\s*(\\d+)", RegexOption.IGNORE_CASE).find(asText)?.groupValues?.getOrNull(1).orEmpty()
    return when {
        asn in setOf("4134", "4809", "4812", "4816", "58543") || text.contains("chinanet") || text.contains("china telecom") || text.contains("ct") && text.contains("telecom") -> "中国电信"
        asn in setOf("4837", "4808", "9929", "10099") || text.contains("china unicom") || text.contains("unicom") -> "中国联通"
        asn in setOf("9808", "56040", "56041", "56046", "58453") || text.contains("china mobile") || text.contains("cmcc") || text.contains("cmi") -> "中国移动"
        asn == "4538" || text.contains("cernet") || text.contains("education") -> "中国教育网"
        else -> ""
    }
}


fun copy(ctx: Context, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .setPrimaryClip(ClipData.newPlainText("极客网探", text))
    toast(ctx, "已复制")
}
