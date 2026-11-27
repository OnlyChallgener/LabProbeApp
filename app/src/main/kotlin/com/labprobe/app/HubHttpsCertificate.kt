package com.labprobe.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Locale

internal data class HttpsCertificateInfo(
    val domains: List<String>,
    val subject: String,
    val issuer: String,
    val notBefore: Long,
    val notAfter: Long,
    val fingerprint: String,
    val source: String,
)

internal data class HttpsServiceStatus(
    val enabled: Boolean,
    val running: Boolean,
    val supported: Boolean,
    val port: Int,
    val domain: String,
    val source: String,
    val localCertPath: String,
    val localKeyPath: String,
    val localCertRoot: String,
    val certificate: HttpsCertificateInfo?,
    val publicUrl: String,
    val realtimeUrl: String,
    val mqttUrl: String,
    val adminTokenRequired: Boolean,
    val lastError: String,
)

internal data class HttpsImportFile(
    val path: String,
    val name: String,
    val size: Long,
    val modifiedAt: Long,
)

internal fun parseHttpsImportFiles(root: JSONObject): List<HttpsImportFile> {
    val array = root.optJSONArray("files") ?: return emptyList()
    return (0 until array.length()).mapNotNull { index ->
        val item = array.optJSONObject(index) ?: return@mapNotNull null
        val path = item.optString("path").trim()
        if (path.isBlank()) return@mapNotNull null
        HttpsImportFile(path, item.optString("name").ifBlank { path }, item.optLong("size", 0L), item.optLong("modifiedAt", 0L))
    }
}

internal fun parseHttpsStatus(root: JSONObject): HttpsServiceStatus {
    val cert = root.optJSONObject("certificate")?.takeIf { it.has("fingerprint") }
    val certificate = cert?.let {
        HttpsCertificateInfo(
            domains = buildList {
                val values = it.optJSONArray("domains") ?: org.json.JSONArray()
                for (index in 0 until values.length()) add(values.optString(index))
            }.distinct(),
            subject = it.optString("subject"),
            issuer = it.optString("issuer"),
            notBefore = it.optLong("notBefore", 0L),
            notAfter = it.optLong("notAfter", 0L),
            fingerprint = it.optString("fingerprint"),
            source = it.optString("source").ifBlank { root.optString("source") },
        )
    }
    return HttpsServiceStatus(
        enabled = root.optBoolean("enabled"),
        running = root.optBoolean("running"),
        supported = root.optBoolean("supported", true),
        port = root.optInt("port", 58445),
        domain = root.optString("domain"),
        source = root.optString("source", "manual").ifBlank { "manual" },
        localCertPath = root.optString("localCertPath"),
        localKeyPath = root.optString("localKeyPath"),
        localCertRoot = root.optString("localCertRoot"),
        certificate = certificate,
        publicUrl = root.optString("publicUrl"),
        realtimeUrl = root.optString("realtimeUrl"),
        mqttUrl = root.optString("mqttUrl"),
        adminTokenRequired = root.optBoolean("adminTokenRequired"),
        lastError = root.optString("lastError"),
    )
}

internal fun hubHttpsUsesEncryptedTransport(rawHub: String): Boolean =
    normalizeHubBaseUrl(rawHub).startsWith("https://", ignoreCase = true)

internal fun httpsStatusErrorMessage(error: Throwable): String = when (error) {
    is HubHttpException -> when (error.statusCode) {
        404, 405 -> "当前 Hub 不支持 HTTPS 组件"
        401 -> "Hub 认证失败，请检查 APP Token"
        403 -> "没有 HTTPS 管理权限，请检查管理员令牌"
        in 500..599 -> "Hub HTTPS 服务暂不可用，请稍后重试"
        else -> uiMessageZh(error.message)
    }
    is HubAuthenticationException -> when (error.statusCode) {
        401 -> "Hub 认证失败，请检查 APP Token"
        403 -> "没有 HTTPS 管理权限，请检查管理员令牌"
        else -> uiMessageZh(error.message)
    }
    is java.io.IOException -> "无法连接 Hub，请检查网络或 Hub 地址"
    else -> uiMessageZh(error.message).ifBlank { "暂时无法读取 Hub HTTPS 状态" }
}

internal fun canImportHttpsCertificate(
    encryptedTransport: Boolean,
    domain: String,
    files: CertificateFileSelection?,
    busy: Boolean,
): Boolean = !busy && encryptedTransport && domain.isNotBlank() &&
    files != null && files.certificate != null && files.privateKey != null

internal fun canImportHttpsLocalCertificate(
    domain: String,
    localCertPath: String,
    localKeyPath: String,
    busy: Boolean,
): Boolean = !busy && domain.isNotBlank() && localCertPath.isNotBlank() && localKeyPath.isNotBlank()

internal fun hubHttpsCertificateRecordId(prefs: AppPrefs, domain: String, port: Int): String? {
    if (domain.isBlank() || port !in 1..65535) return null
    val key = "${prefs.workspaceId}|${domain.lowercase(Locale.ROOT)}|$port"
    return "hub-https-" + MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        .joinToString("") { "%02x".format(it) }
        .take(24)
}

internal fun hubHttpsCertificateExpiryItem(prefs: AppPrefs, status: HttpsServiceStatus): CertificateExpiryItem? {
    val certificate = status.certificate ?: return null
    val id = hubHttpsCertificateRecordId(prefs, status.domain, status.port) ?: return null
    if (certificate.notAfter <= 0L) return null
    fun date(epochSeconds: Long): String = Instant.ofEpochSecond(epochSeconds)
        .atZone(ZoneId.systemDefault()).toLocalDate().toString()
    return CertificateExpiryItem(
        id = id,
        note = "Hub HTTPS",
        domain = status.domain,
        organization = certificate.issuer.ifBlank { certificate.subject },
        provider = "Hub 内置 HTTPS",
        appliedOn = if (certificate.notBefore > 0L) date(certificate.notBefore) else "",
        expiresOn = date(certificate.notAfter),
        url = status.publicUrl.ifBlank { "https://${status.domain}:${status.port}" },
        owner = "hub_https",
    )
}

@Composable
fun HubHttpsCertificateScreen(prefs: AppPrefs, onBack: () -> Unit) = DetailShell(
    title = "HTTPS 与证书",
    subtitle = "Hub 安全接入",
    onBack = onBack,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember(prefs.hub, prefs.token, prefs.hubDns) { HubApi(prefs) }
    var status by remember { mutableStateOf<HttpsServiceStatus?>(null) }
    var port by remember { mutableStateOf("58445") }
    var domain by remember { mutableStateOf("") }
    var localCertPath by remember { mutableStateOf("") }
    var localKeyPath by remember { mutableStateOf("") }
    var files by remember { mutableStateOf<CertificateFileSelection?>(null) }
    var importMode by remember { mutableStateOf(0) }
    var importPickerTarget by remember { mutableStateOf(0) }
    var showImportFiles by remember { mutableStateOf(false) }
    var importFiles by remember { mutableStateOf<List<HttpsImportFile>>(emptyList()) }
    var importFilesBusy by remember { mutableStateOf(false) }
    var importFilesError by remember { mutableStateOf("") }
    var adminToken by remember { mutableStateOf(prefs.httpsAdminToken) }
    var busy by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    val encryptedTransport = hubHttpsUsesEncryptedTransport(prefs.hub)

    fun applyStatus(next: HttpsServiceStatus) {
        status = next
        if (!loaded) {
            port = next.port.toString()
            domain = next.domain
            localCertPath = next.localCertPath
            localKeyPath = next.localKeyPath
            loaded = true
        }
        hubHttpsCertificateRecordId(prefs, next.domain, next.port)?.let { recordId ->
            updateHubHttpsCertificateRecord(context, prefs, recordId, hubHttpsCertificateExpiryItem(prefs, next))
        }
    }

    suspend fun loadStatus() {
        applyStatus(parseHttpsStatus(api.getHttpsStatus()))
    }

    LaunchedEffect(api) {
        loaded = false
        status = null
        busy = true
        try {
            loadStatus()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            message = httpsStatusErrorMessage(error)
        } finally {
            busy = false
        }
    }

    LaunchedEffect(showImportFiles, api) {
        if (!showImportFiles) return@LaunchedEffect
        importFilesBusy = true
        importFilesError = ""
        try {
            val response = api.listHttpsImportFiles()
            importFiles = parseHttpsImportFiles(response)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            importFiles = emptyList()
            importFilesError = httpsStatusErrorMessage(error)
        } finally {
            importFilesBusy = false
        }
    }

    suspend fun runAction(label: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = label
        try {
            action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            message = "${label}失败：${uiMessageZh(error.message.orEmpty())}"
        } finally {
            busy = false
        }
    }

    fun configBody(): JSONObject = JSONObject()
        .put("port", port.toIntOrNull() ?: status?.port ?: 58445)
        .put("domain", domain.trim())
        .put("localCertPath", localCertPath.trim())
        .put("localKeyPath", localKeyPath.trim())

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ExpressiveCard(
            title = "HTTPS 服务",
            subtitle = when {
                status?.running == true -> "运行中"
                status?.enabled == true -> "未就绪"
                status == null -> "读取中"
                else -> "已关闭"
            },
            icon = Icons.Rounded.Lock,
            accent = Color(0xFF0F766E),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("启用 HTTPS", style = LabTypography.CardTitle)
                    Text("不影响原有 HTTP 58443", style = LabTypography.Caption, color = LabV2.InkMuted)
                }
                Switch(
                    checked = status?.enabled == true,
                    enabled = !busy && status?.supported == true,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            runAction(if (enabled) "正在启用 HTTPS" else "正在关闭 HTTPS") {
                                if (enabled) applyStatus(parseHttpsStatus(api.saveHttpsConfig(configBody())))
                                applyStatus(parseHttpsStatus(api.setHttpsEnabled(enabled)))
                                message = if (enabled) "HTTPS 已启用" else "HTTPS 已关闭"
                            }
                        }
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF0F766E)),
                )
            }
            if (status?.supported == false) {
                Text("当前 Hub 暂不支持 HTTPS 组件", style = LabTypography.Supporting, color = LabV2.Amber)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(.45f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("监听端口", style = LabTypography.FieldLabel.copy(color = LabV2.InkMuted))
                    CompactTextField(
                        port,
                        { port = it.filter(Char::isDigit).take(5) },
                        Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("访问域名", style = LabTypography.FieldLabel.copy(color = LabV2.InkMuted))
                    CompactTextField(domain, { domain = it }, Modifier.fillMaxWidth(), placeholder = "hub.example.com")
                }
            }
            PillButton("保存配置", enabled = !busy && domain.isNotBlank()) {
                scope.launch {
                    runAction("正在保存 HTTPS 配置") {
                        applyStatus(parseHttpsStatus(api.saveHttpsConfig(configBody())))
                        message = "HTTPS 配置已保存"
                    }
                }
            }
        }

        ExpressiveCard(
            title = "SSL 证书",
            subtitle = status?.certificate?.let { httpsCertificateStatus(it) } ?: "未导入",
            icon = Icons.Rounded.Badge,
            accent = LabV2.Cyan,
        ) {
            status?.certificate?.let { certificate ->
                HttpsCertificateDetail("域名", certificate.domains.joinToString(", ").ifBlank { "--" })
                HttpsCertificateDetail("签发机构", certificate.issuer.ifBlank { certificate.subject.ifBlank { "--" } })
                HttpsCertificateDetail("签发时间", formatHttpsDate(certificate.notBefore))
                HttpsCertificateDetail("有效期至", formatHttpsDate(certificate.notAfter))
                HttpsCertificateDetail("剩余有效", httpsRemainingDays(certificate.notAfter))
                HttpsCertificateDetail("来源", if (certificate.source == "local") "NAS 本地文件" else "APP 安全导入")
                PillButton("删除证书", enabled = !busy) { confirmDelete = true }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = { importMode = 0 },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (importMode == 0) LabV2.Primary.copy(alpha = .10f) else LabV2.FieldSoft,
                ) {
                    Text(
                        "手机导入",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        style = LabTypography.Supporting,
                        color = if (importMode == 0) LabV2.Primary else LabV2.InkMuted,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Surface(
                    onClick = { importMode = 1 },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (importMode == 1) LabV2.Primary.copy(alpha = .10f) else LabV2.FieldSoft,
                ) {
                    Text(
                        "NAS导入",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        style = LabTypography.Supporting,
                        color = if (importMode == 1) LabV2.Primary else LabV2.InkMuted,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (importMode == 0) {
                Text(
                    if (encryptedTransport) "证书与私钥均需为 PEM 格式；私钥仅通过当前 HTTPS 连接上传。"
                    else "内网 HTTP 下不能上传私钥，请切换 NAS 导入。",
                    style = LabTypography.Caption,
                    color = if (encryptedTransport) LabV2.InkMuted else LabV2.Amber,
                )
                CertificateFileSelector(
                    files,
                    { files = it },
                    enabled = !busy && encryptedTransport,
                    certificateLabel = "选择证书文件（PEM / CRT）",
                )
                PillButton(
                    "导入或更新证书",
                    enabled = canImportHttpsCertificate(encryptedTransport, domain, files, busy),
                ) {
                    scope.launch {
                        runAction("正在导入证书") {
                            val selected = requireNotNull(files)
                            val body = certificateImportBody(context, selected).put("domain", domain.trim())
                            applyStatus(parseHttpsStatus(api.importHttpsManual(body)))
                            files = null
                            message = "证书已更新"
                        }
                    }
                }
            } else {
                val localRoot = status?.localCertRoot?.takeIf { it.isNotBlank() }
                    ?: "data/https/import/"
                Text(
                    "Hub 授权目录：$localRoot",
                    style = LabTypography.Caption,
                    color = if (encryptedTransport) LabV2.InkMuted else LabV2.Amber,
                )
                CompactTextField(
                    localCertPath,
                    { localCertPath = it },
                    Modifier.fillMaxWidth(),
                    placeholder = "fullchain.pem",
                    trailingIcon = {
                        IconButton(onClick = { importPickerTarget = 0; showImportFiles = true }, enabled = !busy) {
                            Icon(Icons.Rounded.Folder, "选择证书文件", modifier = Modifier.size(18.dp), tint = LabV2.Primary)
                        }
                    },
                )
                CompactTextField(
                    localKeyPath,
                    { localKeyPath = it },
                    Modifier.fillMaxWidth(),
                    placeholder = "privkey.pem",
                    trailingIcon = {
                        IconButton(onClick = { importPickerTarget = 1; showImportFiles = true }, enabled = !busy) {
                            Icon(Icons.Rounded.Folder, "选择私钥文件", modifier = Modifier.size(18.dp), tint = LabV2.Primary)
                        }
                    },
                )
                PillButton("导入本地证书", enabled = canImportHttpsLocalCertificate(domain, localCertPath, localKeyPath, busy)) {
                    scope.launch {
                        runAction("正在读取本地证书") {
                            applyStatus(parseHttpsStatus(api.importHttpsLocal(localCertPath.trim(), localKeyPath.trim(), domain.trim())))
                            message = "本地证书已导入"
                        }
                    }
                }
            }
        }

        if (status?.adminTokenRequired == true) {
            SettingsPasswordField(
                "HTTPS 管理员令牌",
                adminToken,
                {
                    adminToken = it
                    prefs.httpsAdminToken = it
                },
                placeholder = "与 Hub HTTPS_ADMIN_TOKEN 一致",
            )
        }
        if (!status?.publicUrl.isNullOrBlank()) {
            HttpsCertificateDetail("访问地址", status?.publicUrl.orEmpty())
        }
        if (!status?.lastError.isNullOrBlank()) {
            Text("HTTPS 服务：${status?.lastError}", style = LabTypography.Caption, color = LabV2.Red)
        }
        PillButton("刷新状态", enabled = !busy) {
            scope.launch {
                runAction("正在刷新 HTTPS") {
                    loadStatus()
                    message = "HTTPS 状态已刷新"
                }
            }
        }
        if (busy || message.isNotBlank()) {
            Text(if (busy) "$message…" else message, style = LabTypography.Caption, color = LabV2.InkMuted)
        }
    }

    if (showImportFiles) {
        LabCompactAlertDialog(
            onDismissRequest = { showImportFiles = false },
            title = { Text(if (importPickerTarget == 0) "选择证书文件" else "选择私钥文件") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    when {
                        importFilesBusy -> Text("正在读取 Hub 授权目录…", style = LabTypography.Supporting, color = LabV2.InkMuted)
                        importFilesError.isNotBlank() -> Text(importFilesError, style = LabTypography.Supporting, color = LabV2.Red)
                        importFiles.isEmpty() -> Text("授权目录中没有可导入文件", style = LabTypography.Supporting, color = LabV2.InkMuted)
                        else -> importFiles.forEach { file ->
                            TextButton(onClick = {
                                if (importPickerTarget == 0) localCertPath = file.path else localKeyPath = file.path
                                showImportFiles = false
                            }) {
                                Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showImportFiles = false }) { Text("关闭") } },
        )
    }

    if (confirmDelete) {
        LabCompactAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除 Hub HTTPS 证书") },
            text = { Text("将关闭 HTTPS 并删除 Hub 保存的证书及私钥，不影响 HTTP 58443，也不会删除 NAS 上的原文件。") },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        runAction("正在删除证书") {
                            applyStatus(parseHttpsStatus(api.deleteHttpsCertificate()))
                            files = null
                            message = "证书已删除"
                        }
                    }
                }, enabled = !busy) { Text("删除", color = LabV2.Red) }
            },
        )
    }
}

@Composable
private fun HttpsCertificateDetail(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.padding(end = 12.dp), style = LabTypography.Caption, color = LabV2.InkMuted)
        Text(value, Modifier.weight(1f), style = LabTypography.Caption, color = LabV2.Ink)
    }
}

private fun httpsCertificateStatus(certificate: HttpsCertificateInfo): String = when {
    certificate.notAfter <= System.currentTimeMillis() / 1000L -> "已过期"
    certificate.notAfter - System.currentTimeMillis() / 1000L <= 7L * 86_400 -> "即将到期"
    else -> "已导入"
}

private fun httpsRemainingDays(notAfter: Long): String {
    if (notAfter <= 0L) return "--"
    val days = (notAfter - System.currentTimeMillis() / 1000L).coerceAtLeast(0L) / 86_400L
    return if (days == 0L) "不足 1 天" else "$days 天"
}

private fun formatHttpsDate(epochSeconds: Long): String =
    if (epochSeconds <= 0L) "--" else SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(epochSeconds * 1000))
