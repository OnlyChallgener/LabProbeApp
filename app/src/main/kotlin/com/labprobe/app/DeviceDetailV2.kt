package com.labprobe.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun DeviceDetailScreen(
    state: AppState,
    deviceMac: String?,
    onBack: () -> Unit,
    onOpenChildInternet: () -> Unit,
    onOpenPortMap: () -> Unit,
    onOpenSsh: () -> Unit,
    childInternetRepository: ChildInternetRepository? = null,
    onOpenChildInternetOverview: () -> Unit = onOpenChildInternet
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val devices = remember(state.devices, state.onlineDevices, state.offlineDevices) {
        mergeSharedDeviceState(state.offlineDevices + state.devices, state.onlineDevices)
    }
    val device = remember(deviceMac, devices) {
        deviceMac?.let { mac -> devices.firstOrNull { cleanMac(it.mac) == cleanMac(mac) } }
    }
    if (device == null) {
        DetailShell("设备详情", "设备数据已刷新", onBack, unifiedTypography = true) {
            CompactListCard(coreSurface = true) {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabV2ToolIcon(Icons.Rounded.DeviceUnknown, LabV2.InkMuted, size = 50)
                    Text("找不到该设备", style = LabTypography.CardTitle)
                    TextButton(onClick = onBack) { Text("返回设备列表", style = LabTypography.CompactButton) }
                }
            }
        }
        return
    }

    val profile = remember(device) { inferDeviceProfile(device) }
    val ipv6 = remember(device.ipv6, device.ipv6Candidates) { device.pickIpv6().best.orEmpty() }
    val wifi = hasWifiInfo(device)
    val wired = normalizeConnectType(device.connectType) == "wire"
    val connectionKnown = wifi || wired
    val signal = cleanApiText(device.rssi).takeIf { it.isNotBlank() }?.let { if (it.endsWith("dBm", true)) it else "$it dBm" } ?: "--"
    val rate = cleanApiText(device.rxrate).ifBlank { "--" }
    val band = if (wifi) cleanApiText(device.band).ifBlank { "Wi-Fi" } else "有线"
    val wifiName = if (wifi) cleanApiText(device.ssid) else ""
    var editing by remember { mutableStateOf(false) }
    var waking by remember { mutableStateOf(false) }

    val manufacturer = resolveDeviceManufacturer(device)
    val totalTraffic = remember(device.totalUpload, device.totalDownload) {
        val bytes = parseTrafficBytes(cleanApiText(device.totalUpload)) + parseTrafficBytes(cleanApiText(device.totalDownload))
        if (bytes > 0L) formatTrafficBytes(bytes) else "--"
    }

    DetailShell("设备详情", "信息紧凑视图", onBack, unifiedTypography = true) {
        CompactListCard(coreSurface = true) {
            Box(Modifier.fillMaxWidth()) {
                Canvas(Modifier.fillMaxWidth().height(124.dp)) {
                    val centerX = size.width / 2f
                    val centerY = 58.dp.toPx()
                    val accent = profile.accent
                    val ringStroke = Stroke(width = 1.2.dp.toPx())
                    val dashStroke = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f))

                    drawCircle(accent.copy(alpha = 0.07f), radius = 56.dp.toPx(), center = Offset(centerX, centerY), style = ringStroke)
                    drawCircle(accent.copy(alpha = 0.035f), radius = 70.dp.toPx(), center = Offset(centerX, centerY), style = dashStroke)
                }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        Modifier
                            .size(100.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(profile.accent.copy(alpha = .08f))
                            .clickable { editing = true },
                        contentAlignment = Alignment.Center
                    ) {
                        LabMiniDeviceIcon(profile.iconKey, profile.accent, sizeDp = 86)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(device.remark.ifBlank { device.name.ifBlank { device.mac } }, style = LabTypography.CardTitle, maxLines = 2, overflow = TextOverflow.Clip)
                        LabStatusBadge(device.online, label = device.presenceLabel())
                    }
                    Text(
                        // 厂商/类型/主机名在「设备信息」卡里都有；头部这一行只放别处没有的 Wi-Fi 名。
                        // SSID 原样显示：锐捷的 SSID 本身就带前导 @，再拼一个就成了 @@Ruijie-s8067。
                        if (wifiName.isNotBlank()) "Wi-Fi $wifiName" else listOf(manufacturer, profile.label).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { profile.label },
                        fontSize = LabTypography.Supporting.fontSize,
                        fontWeight = FontWeight.SemiBold,
                        color = LabV2.InkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                    Text(cleanApiText(device.ip).ifBlank { ipv6.ifBlank { device.mac } }, fontSize = LabTypography.Value.fontSize, lineHeight = LabTypography.Value.lineHeight, fontWeight = FontWeight.Medium, color = LabV2.Primary, maxLines = 2, overflow = TextOverflow.Clip)

                    Spacer(Modifier.height(2.dp))

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DeviceHeroMetricPill(
                            icon = when {
                                wifi -> Icons.Rounded.Wifi
                                wired -> Icons.Rounded.Lan
                                else -> Icons.Rounded.DeviceUnknown
                            },
                            title = when {
                                wifi -> "$band Wi-Fi"
                                wired -> "有线网络"
                                else -> "接入方式未知"
                            },
                            // 信号强度只在「无线信号」那一格出现，这里再写一遍就是
                            // 同一个数在页面上出现两次。
                            subtitle = if (device.online) "已连接" else if (connectionKnown) "离线" else "状态未知",
                            accent = if (wifi) LabV2.Amber else if (wired) LabV2.Primary else LabV2.InkMuted,
                            modifier = Modifier.weight(1f)
                        )
                        DeviceHeroMetricPill(
                            icon = Icons.Rounded.Speed,
                            title = if (rate != "--") rate else if (device.online) "正常连通" else "--",
                            subtitle = "实时速率",
                            accent = if (device.online) LabV2.Green else LabV2.InkMuted,
                            modifier = Modifier.weight(1f)
                        )
                        DeviceHeroMetricPill(
                            icon = when {
                                wifi -> Icons.Rounded.SignalCellularAlt
                                wired -> Icons.Rounded.SettingsEthernet
                                else -> Icons.Rounded.DeviceUnknown
                            },
                            title = when {
                                wifi && signal != "--" -> signal
                                device.online && connectionKnown -> "良好"
                                else -> "--"
                            },
                            subtitle = when {
                                wifi -> "无线信号"
                                wired -> "网线直连"
                                else -> "接入方式"
                            },
                            accent = if (wifi) LabV2.Cyan else if (wired) LabV2.Primary else LabV2.InkMuted,
                            modifier = Modifier.weight(1f)
                        )
                        // 「在网时长」不在这里出现：它和下面「连接概览·在线」「在线统计·
                        // 连续在线」是同一件事的三个来源，统一归到在线统计那一张卡。
                    }
                }
            }
        }

        val childState = childInternetRepository?.state?.devices?.firstOrNull {
            it.summary.matchesChildGuardDevice(device.mac)
        }

        Surface(
            onClick = {
                if (childState == null) onOpenChildInternetOverview() else onOpenChildInternet()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = LabCoreSurface.CompactShape,
            color = Color.White,
            border = androidx.compose.foundation.BorderStroke(1.dp, LabCoreSurface.Border)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LabV2ToolIcon(Icons.Rounded.ChildCare, LabV2.Cyan, size = 42)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("儿童上网", style = LabTypography.SectionTitle)
                        if (childState != null) {
                            val badgeColor = when (childState.summary.status) {
                                GuardStatus.BLOCKED -> LabV2.Red
                                GuardStatus.GUARDED -> LabV2.Green
                                else -> LabV2.Cyan
                            }
                            val badgeText = when (childState.summary.status) {
                                GuardStatus.BLOCKED -> "已禁网"
                                GuardStatus.GUARDED -> "管控中"
                                else -> "已守护"
                            }
                            Surface(shape = RoundedCornerShape(20.dp), color = badgeColor.copy(alpha = .10f)) {
                                Text(
                                    badgeText,
                                    Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = LabTypography.Caption.copy(color = badgeColor, fontWeight = FontWeight.Bold)
                                )
                            }
                        } else {
                            Surface(shape = RoundedCornerShape(20.dp), color = LabV2.Field) {
                                Text(
                                    "未守护",
                                    Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = LabTypography.Caption.copy(color = LabV2.InkMuted, fontWeight = FontWeight.Medium)
                                )
                            }
                        }
                    }
                    Text(
                        // 今日分钟数只有上网报告才有；措辞与总览同一套口径（-- / 无上网记录 / 时长）。
                        // 整张卡本身就是入口，不用再写「点击管理计划与报告」。
                        if (childState != null) childGuardTodayLine(childState) else "未加入守护",
                        style = LabTypography.Supporting,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (childState == null) {
                    // 请求在飞的时候按钮自己得说话：以前它两秒毫无变化，然后突然跳页，
                    // 看起来像没反应。
                    var addingGuard by remember { mutableStateOf(false) }
                    Surface(
                        onClick = {
                            if (addingGuard) return@Surface
                            val repository = childInternetRepository ?: return@Surface
                            addingGuard = true
                            repository.addGuardDevice(device.mac, device.name) { result ->
                                addingGuard = false
                                result.onSuccess {
                                    toast(context, "已加入儿童守护")
                                    onOpenChildInternet()
                                }.onFailure { toast(context, it.message ?: "添加失败") }
                            }
                        },
                        enabled = childInternetRepository != null &&
                            childInternetRepository.state.pendingDeviceIds.isEmpty() && !addingGuard,
                        shape = RoundedCornerShape(50),
                        color = LabV2.Cyan.copy(alpha = .12f)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (addingGuard) {
                                CircularProgressIndicator(
                                    Modifier.size(12.dp),
                                    strokeWidth = 1.6.dp,
                                    color = LabV2.Cyan
                                )
                            } else {
                                Text("+", style = LabTypography.CompactButton.copy(color = LabV2.Cyan))
                            }
                            Text(
                                if (addingGuard) "配置中…" else "加入守护",
                                style = LabTypography.CompactButton.copy(
                                    color = LabV2.Cyan,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                } else {
                    LabNavigationIndicator()
                }
            }
        }
        CompactListCard(coreSurface = true) {
            Text("连接概览", fontSize = LabTypography.SectionTitle.fontSize, fontWeight = FontWeight.SemiBold, color = LabV2.Ink)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                DeviceDetailMetric("总流量", totalTraffic, LabV2.Amber, Modifier.weight(1f))
                DeviceDetailMetric("今日上传", cleanApiText(device.todayUpload).ifBlank { "--" }, LabV2.Primary, Modifier.weight(1f))
                DeviceDetailMetric("今日下载", cleanApiText(device.todayDownload).ifBlank { "--" }, LabV2.Cyan, Modifier.weight(1f))
            }
        }

        if (device.followedOverride == true) {
            FollowedDevicePresenceSection(device = device, events = state.events)
        }

        CompactListCard(coreSurface = true) {
            Text("地址信息", modifier = Modifier.fillMaxWidth(), fontSize = LabTypography.SectionTitle.fontSize, lineHeight = LabTypography.SectionTitle.lineHeight, fontWeight = FontWeight.SemiBold, color = LabV2.Ink)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceDetailGridItem("IPv4", cleanApiText(device.ip).ifBlank { "--" }, Modifier.weight(1f), labelWidth = 36.dp, valueColor = LabV2.Primary)
                DeviceDetailGridItem("MAC", cleanMac(device.mac).ifBlank { "--" }, Modifier.weight(1f), labelWidth = 36.dp, valueColor = profile.accent)
            }
            DeviceDetailAddress("IPv6", ipv6.ifBlank { "--" }, LabV2.Cyan, allowTwoLines = true)
        }

        CompactListCard(coreSurface = true) {
            Text("设备信息", modifier = Modifier.fillMaxWidth(), fontSize = LabTypography.SectionTitle.fontSize, lineHeight = LabTypography.SectionTitle.lineHeight, fontWeight = FontWeight.SemiBold, color = LabV2.Ink)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceDetailGridItem("类型", profile.label, Modifier.weight(1f), labelWidth = 44.dp)
                DeviceDetailGridItem("厂商", manufacturer.ifBlank { "--" }, Modifier.weight(1f), labelWidth = 36.dp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceDetailGridItem("主机名", cleanApiText(device.hostName).ifBlank { "--" }, Modifier.weight(1f), labelWidth = 44.dp)
                DeviceDetailGridItem("备注", cleanApiText(device.remark).ifBlank { "--" }, Modifier.weight(1f), labelWidth = 36.dp)
            }
            if (device.devModel.isNotBlank()) {
                DeviceDetailGridItem("型号", device.devModel, Modifier.fillMaxWidth(), labelWidth = 44.dp)
            }
        }


        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            DeviceActionButton(Icons.Rounded.PowerSettingsNew, if (waking) "发送中" else "WOL", Color(0xFF2563EB), Modifier.weight(1f), enabled = !waking) {
                if (device.online) {
                    toast(context, "设备当前在线")
                } else {
                    waking = true
                    scope.launch {
                        val result = runCatching { state.wakeDevice(context, device) }.getOrElse { "WOL失败：${it.message}" }
                        toast(context, result)
                        waking = false
                    }
                }
            }
            DeviceActionButton(Icons.Rounded.SwapHoriz, "端口映射", Color(0xFF0EA5E9), Modifier.weight(1f), onClick = onOpenPortMap)
            DeviceActionButton(Icons.Rounded.Terminal, "SSH", Color(0xFF64748B), Modifier.weight(1f), onClick = onOpenSsh)
            DeviceActionButton(Icons.Rounded.MoreHoriz, "更多", Color(0xFF0284C7), Modifier.weight(1f)) { editing = true }
        }
    }

    if (editing) LabDeviceEditSheet(device = device, state = state, onDismiss = { editing = false })
}

private fun parseTrafficBytes(text: String): Long {
    val match = Regex("""([0-9]+(?:\.[0-9]+)?)\s*([KMGT]?)\s*(?:i?B)?""", RegexOption.IGNORE_CASE).find(text.trim()) ?: return 0L
    val value = match.groupValues[1].toDoubleOrNull() ?: return 0L
    val multiplier = when (match.groupValues[2].uppercase(Locale.US)) {
        "K" -> 1024L
        "M" -> 1024L * 1024L
        "G" -> 1024L * 1024L * 1024L
        "T" -> 1024L * 1024L * 1024L * 1024L
        else -> 1L
    }
    return (value * multiplier).toLong()
}

private fun formatTrafficBytes(bytes: Long): String {
    if (bytes < 1024L) return "${bytes}B"
    val units = arrayOf("K", "M", "G", "T")
    var value = bytes.toDouble()
    var unit = -1
    while (value >= 1024.0 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return String.format(Locale.US, "%.2f%s", value, units[unit.coerceAtLeast(0)])
}

@Composable
private fun DeviceDetailMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    Surface(
        modifier = modifier,
        shape = LabCoreSurface.InnerShape,
        color = if (polished) polishColors.surfaceInset else LabCoreSurface.Inner,
        border = if (polished) null else androidx.compose.foundation.BorderStroke(1.dp, LabCoreSurface.Border)
    ) {
        Column(Modifier.padding(horizontal = 7.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, fontSize = LabTypography.Caption.fontSize, lineHeight = LabTypography.Caption.lineHeight, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted, maxLines = 1)
            Text(value, modifier = Modifier.fillMaxWidth(), style = LabTypography.Value.copy(color = color, fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Clip)
        }
    }
}

@Composable
private fun DeviceDetailAddress(label: String, value: String, color: Color, allowTwoLines: Boolean = false) {
    val context = LocalContext.current
    val polished = LabMaterialPolish.enabled
    Row(Modifier.fillMaxWidth().clickable(enabled = value != "--", interactionSource = remember { MutableInteractionSource() }, indication = null) { copy(context, value) }, verticalAlignment = Alignment.Top) {
        Text(label, Modifier.width(36.dp).padding(top = 1.dp), fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight, fontWeight = FontWeight.SemiBold, color = LabV2.InkMuted)
        Text(
            value,
            Modifier.weight(1f).then(if (allowTwoLines && polished) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
            fontSize = LabTypography.Value.fontSize,
            lineHeight = LabTypography.Value.lineHeight,
            fontWeight = FontWeight.SemiBold,
            color = if (value == "--") LabV2.InkFaint else color,
            maxLines = if (allowTwoLines && !polished) 2 else 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
        if (!polished && value != "--") Icon(Icons.Rounded.ContentCopy, null, Modifier.size(14.dp), tint = color.copy(alpha = .55f))
    }
}

@Composable
private fun DeviceDetailGridItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelWidth: Dp = 42.dp,
    valueColor: Color = LabV2.Ink,
    allowCopy: Boolean = true
) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .then(
                if (allowCopy && value != "--") {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { copy(context, value) }
                } else Modifier
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            modifier = Modifier.width(labelWidth),
            fontSize = LabTypography.Supporting.fontSize,
            lineHeight = LabTypography.Supporting.lineHeight,
            fontWeight = FontWeight.SemiBold,
            color = LabV2.InkMuted
        )
        Text(
            value,
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            fontSize = LabTypography.Value.fontSize,
            lineHeight = LabTypography.Value.lineHeight,
            fontWeight = FontWeight.SemiBold,
            color = if (value == "--") LabV2.InkFaint else valueColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun DeviceHeroMetricPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val polished = LabMaterialPolish.enabled
    val polishColors = LabMaterialPolish.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (polished) polishColors.surfaceInset else LabCoreSurface.Inner,
        border = if (polished) null else androidx.compose.foundation.BorderStroke(1.dp, LabCoreSurface.Border.copy(alpha = 0.65f))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = accent)
            Text(
                title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = LabV2.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeviceDetailPair(label: String, value: String) {
    DeviceDetailGridItem(label, value, Modifier.fillMaxWidth(), labelWidth = 54.dp)
}

@Composable
private fun DeviceActionButton(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(onClick = onClick, enabled = enabled, modifier = modifier, shape = RoundedCornerShape(16.dp), color = color.copy(alpha = .09f), border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = .12f))) {
        Column(Modifier.padding(horizontal = 3.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, null, Modifier.size(19.dp), tint = color)
            Text(text, fontSize = LabTypography.Supporting.fontSize, lineHeight = LabTypography.Supporting.lineHeight, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
