package com.labprobe.app

import com.labprobe.app.ui.design.LabActionIcons

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class CertificateExpiryItem(
    val id: String,
    val note: String,
    val domain: String,
    val organization: String,
    val provider: String,
    val appliedOn: String,
    val expiresOn: String,
    val url: String = "",
    val owner: String = "",
)

private const val CERTIFICATE_CHANNEL_ID = "labprobe_certificate_expiry_v1"

fun AppPrefs.certificates(): List<CertificateExpiryItem> {
    val array = runCatching { JSONArray(certificateExpiryJson) }.getOrElse { JSONArray() }
    return (0 until array.length()).mapNotNull { index ->
        val item = array.optJSONObject(index) ?: return@mapNotNull null
        val id = item.optString("id").trim().ifBlank { UUID.randomUUID().toString() }
        val domain = item.optString("domain").trim()
        val expiresOn = normalizeCertificateDate(item.optString("expiresOn"))
        if (domain.isBlank() || expiresOn.isBlank()) return@mapNotNull null
        CertificateExpiryItem(
            id = id,
            note = item.optString("note").trim(),
            domain = domain,
            organization = item.optString("organization").trim(),
            provider = item.optString("provider").trim(),
            appliedOn = normalizeCertificateDate(item.optString("appliedOn")),
            expiresOn = expiresOn,
            url = item.optString("url").trim(),
            owner = item.optString("owner").trim(),
        )
    }.sortedBy { parseCertificateDate(it.expiresOn) ?: LocalDate.MAX }
}

fun AppPrefs.saveCertificates(items: List<CertificateExpiryItem>) {
    val array = JSONArray()
    items.forEach { item ->
        array.put(
            JSONObject()
                .put("id", item.id)
                .put("note", item.note.trim())
                .put("domain", item.domain.trim())
                .put("organization", item.organization.trim())
                .put("provider", item.provider.trim())
                .put("appliedOn", normalizeCertificateDate(item.appliedOn))
                .put("expiresOn", normalizeCertificateDate(item.expiresOn))
                .put("url", item.url.trim())
                .put("owner", item.owner.trim())
        )
    }
    certificateExpiryJson = array.toString()
}

private fun AppPrefs.certificateReminderKeys(): Set<String> {
    val array = runCatching { JSONArray(certificateReminderKeysJson) }.getOrElse { JSONArray() }
    return (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }.toSet()
}

private fun AppPrefs.markCertificateReminderSent(key: String) {
    certificateReminderKeysJson = JSONArray((certificateReminderKeys() + key).sorted().takeLast(200)).toString()
}

private fun AppPrefs.certificateEventKeys(): Set<String> {
    val array = runCatching { JSONArray(certificateEventKeysJson) }.getOrElse { JSONArray() }
    return (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }.toSet()
}

private fun AppPrefs.markCertificateEventSynced(key: String) = synchronized(this) {
    certificateEventKeysJson = JSONArray((certificateEventKeys() + key).sorted().takeLast(200)).toString()
}

fun AppPrefs.clearCertificateReminderHistory(id: String) {
    certificateReminderKeysJson = JSONArray(certificateReminderKeys().filterNot { it.startsWith("$id:") }.sorted()).toString()
    certificateEventKeysJson = JSONArray(certificateEventKeys().filterNot { it.startsWith("$id:") }.sorted()).toString()
}

private fun parseCertificateDate(raw: String): LocalDate? {
    val normalized = raw.trim().take(10).replace('/', '-').replace('.', '-')
    return runCatching { LocalDate.parse(normalized) }.getOrNull()
}

private fun normalizeCertificateDate(raw: String): String = parseCertificateDate(raw)?.toString().orEmpty()

private fun CertificateExpiryItem.remainingDays(today: LocalDate = LocalDate.now()): Long? =
    parseCertificateDate(expiresOn)?.let { ChronoUnit.DAYS.between(today, it) }

private fun certificateOpenUrl(raw: String): String {
    val value = raw.trim()
    if (value.isBlank()) return ""
    return if (value.contains("://")) value else "https://$value"
}

internal fun certificateReminderMilestone(remaining: Long): Int? = when (remaining) {
    in 4L..7L -> 7
    in 1L..3L -> 3
    0L -> 0
    else -> null
}

internal fun certificateEventKey(item: CertificateExpiryItem, milestone: Int, hubIdentity: String = ""): String {
    val base = "${item.id}:${item.expiresOn}:$milestone"
    return if (hubIdentity.isBlank()) base else "$base:$hubIdentity"
}

object CertificateReminderCenter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CERTIFICATE_CHANNEL_ID, "证书到期提醒", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "打开或刷新 APP 时，在证书到期前 7 天、3 天和当天各提醒一次"
                enableVibration(true)
            }
        )
    }

    fun notifyDue(context: Context, prefs: AppPrefs, onlyId: String? = null) {
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (canNotify) ensureChannel(context)
        val alreadySent = prefs.certificateReminderKeys()
        val syncedEvents = prefs.certificateEventKeys()
        val hubIdentity = workspaceDigest("${prefs.hub.trimEnd('/')}|${prefs.token.trim()}")
        prefs.certificates().asSequence()
            .filter { onlyId == null || it.id == onlyId }
            .forEach { item ->
                val remaining = item.remainingDays() ?: return@forEach
                val milestone = certificateReminderMilestone(remaining) ?: return@forEach
                val reminderKey = "${item.id}:$milestone"
                if (canNotify && reminderKey !in alreadySent) {
                    notify(context, item, remaining, milestone)
                    prefs.markCertificateReminderSent(reminderKey)
                }
                val eventKey = certificateEventKey(item, milestone, hubIdentity)
                if (eventKey !in syncedEvents) syncEvent(prefs, item, remaining, milestone, eventKey)
            }
    }

    private fun syncEvent(
        prefs: AppPrefs,
        item: CertificateExpiryItem,
        remaining: Long,
        milestone: Int,
        eventKey: String,
    ) {
        if (!inFlight.add(eventKey)) return
        scope.launch {
            try {
                val title = if (remaining == 0L) "证书今天到期" else "证书将在 $remaining 天后到期"
                val body = JSONObject()
                    .put("type", "certificate_expiry")
                    .put("eventKey", eventKey)
                    .put("title", title)
                    .put("name", item.note.ifBlank { "证书" })
                    .put("newValue", "${item.domain} · 到期 ${item.expiresOn}")
                    .put("domain", item.domain)
                    .put("expiresOn", item.expiresOn)
                    .put("daysRemaining", remaining)
                    .put("milestone", milestone)
                HubApi(prefs).requestJson("/api/events", "POST", body)
                prefs.markCertificateEventSynced(eventKey)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the key pending so the next app open or successful Hub sync retries it.
            } finally {
                inFlight.remove(eventKey)
            }
        }
    }

    private fun notify(context: Context, item: CertificateExpiryItem, remaining: Long, milestone: Int) {
        val requestCode = 5200 + ((item.id + milestone).hashCode() and 0x000FFFFF)
        val openApp = PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                data = Uri.parse("labprobe://daily/certificate/${Uri.encode(item.id)}")
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra("navigate_route", "daily")
                putExtra("certificate_id", item.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (remaining == 0L) "证书今天到期" else "证书将在 $remaining 天后到期"
        val detail = listOf(item.note, item.domain, item.organization, item.provider).filter { it.isNotBlank() }.joinToString(" · ")
        val notification = NotificationCompat.Builder(context, CERTIFICATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_labprobe)
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$detail\n到期时间：${item.expiresOn}"))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        val id = 0x52000000 or ((item.id + milestone).hashCode() and 0x000FFFFF)
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

internal data class CertificateFileSelection(
    val certificate: Uri?,
    val privateKey: Uri?,
    val chain: Uri?,
    val certificateName: String = "",
    val privateKeyName: String = "",
    val chainName: String = "",
)

internal fun certificateDisplayName(context: Context, uri: Uri): String =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    } ?: uri.lastPathSegment.orEmpty()

internal suspend fun readCertificateFile(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
    val output = java.io.ByteArrayOutputStream()
    context.contentResolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > 2 * 1024 * 1024) throw IllegalStateException("证书文件超过 2 MB")
            output.write(buffer, 0, count)
        }
    } ?: throw IllegalStateException("无法读取证书文件")
    output.toByteArray()
}

internal suspend fun certificateImportBody(
    context: Context,
    selection: CertificateFileSelection,
): JSONObject = withContext(Dispatchers.IO) {
    val certificate = requireNotNull(selection.certificate) { "请选择证书文件" }
    val privateKey = requireNotNull(selection.privateKey) { "请选择私钥文件" }
    JSONObject()
        .put("certificateBase64", Base64.encodeToString(readCertificateFile(context, certificate), Base64.NO_WRAP))
        .put("keyBase64", Base64.encodeToString(readCertificateFile(context, privateKey), Base64.NO_WRAP))
        .put("issuerCertificateBase64", selection.chain?.let {
            Base64.encodeToString(readCertificateFile(context, it), Base64.NO_WRAP)
        }.orEmpty())
}

internal fun updateHubHttpsCertificateRecord(
    context: Context,
    prefs: AppPrefs,
    recordId: String,
    certificate: CertificateExpiryItem?,
) {
    val items = prefs.certificates()
    val index = items.indexOfFirst { it.id == recordId && it.owner == "hub_https" }
    val next = when {
        certificate == null -> items.filterNot { it.id == recordId && it.owner == "hub_https" }
        index >= 0 -> items.toMutableList().also { it[index] = certificate }
        else -> items + certificate
    }
    if (next == items) return
    val previous = items.getOrNull(index)
    if (previous?.expiresOn != certificate?.expiresOn) prefs.clearCertificateReminderHistory(recordId)
    prefs.saveCertificates(next)
    CertificateReminderCenter.notifyDue(context, prefs, onlyId = recordId)
}

@Composable
internal fun CertificateFileSelector(
    selection: CertificateFileSelection?,
    onSelectionChange: (CertificateFileSelection?) -> Unit,
    enabled: Boolean = true,
    certificateLabel: String = "选择证书文件（PEM / CRT）",
) {
    val context = LocalContext.current
    val certificatePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { certificate ->
        if (certificate != null) onSelectionChange(CertificateFileSelection(
            certificate, selection?.privateKey, selection?.chain,
            certificateDisplayName(context, certificate), selection?.privateKeyName.orEmpty(), selection?.chainName.orEmpty(),
        ))
    }
    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { privateKey ->
        if (privateKey != null) onSelectionChange(CertificateFileSelection(
            selection?.certificate, privateKey, selection?.chain,
            selection?.certificateName.orEmpty(), certificateDisplayName(context, privateKey), selection?.chainName.orEmpty(),
        ))
    }
    val chainPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { chain ->
        if (chain != null) onSelectionChange(CertificateFileSelection(
            selection?.certificate, selection?.privateKey, chain,
            selection?.certificateName.orEmpty(), selection?.privateKeyName.orEmpty(), certificateDisplayName(context, chain),
        ))
    }
    val mimeTypes = arrayOf(
        "application/x-x509-ca-cert", "application/x-pem-file", "application/pkcs8",
        "application/octet-stream", "text/plain",
    )
    OutlinedButton({ certificatePicker.launch(mimeTypes) }, Modifier.fillMaxWidth(), shape = LabPopupShapes.Field, enabled = enabled) {
        Text(selection?.certificateName?.takeIf { it.isNotBlank() } ?: certificateLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    OutlinedButton({ keyPicker.launch(mimeTypes) }, Modifier.fillMaxWidth(), shape = LabPopupShapes.Field, enabled = enabled) {
        Text(selection?.privateKeyName?.takeIf { it.isNotBlank() } ?: "选择私钥文件（PEM / KEY）", maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    OutlinedButton({ chainPicker.launch(mimeTypes) }, Modifier.fillMaxWidth(), shape = LabPopupShapes.Field, enabled = enabled) {
        Text(selection?.chainName?.takeIf { it.isNotBlank() } ?: "选择证书链（可选）", maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun CertificateExpirySection(prefs: AppPrefs) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var items by remember { mutableStateOf(prefs.certificates()) }
    var editing by remember { mutableStateOf<CertificateExpiryItem?>(null) }
    var adding by remember { mutableStateOf(false) }
    val dueSoon = remember(items) { items.count { (it.remainingDays() ?: Long.MAX_VALUE) in 0L..7L } }

    fun persist(next: List<CertificateExpiryItem>) {
        prefs.saveCertificates(next)
        items = prefs.certificates()
        CertificateReminderCenter.notifyDue(context, prefs)
    }

    ExpressiveCard(
        title = "证书到期",
        subtitle = if (items.isEmpty()) "可添加多张证书" else "${items.size} 张 · ${dueSoon} 张临期",
        icon = Icons.Rounded.Badge,
        accent = LabV2.Cyan,
        headerAction = {
            Surface(onClick = { adding = true }, modifier = Modifier.size(34.dp), shape = CircleShape, color = LabV2.Primary.copy(alpha = .10f)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, "添加证书", Modifier.size(18.dp), tint = LabV2.Primary) }
            }
        }
    ) {
        if (items.isEmpty()) {
            Text("暂无证书；添加后，打开或刷新 APP 会检查 7 天、3 天和当天提醒。", fontSize = 11.5.sp, color = LabV2.InkMuted)
        } else {
            items.forEach { item ->
                CertificateExpiryCard(
                    item = item,
                    onEdit = { editing = item },
                    onDelete = {
                        prefs.clearCertificateReminderHistory(item.id)
                        persist(items.filterNot { it.id == item.id })
                    }
                )
            }
        }
    }

    if (adding || editing != null) {
        CertificateEditorSheet(
            existing = editing,
            onDismiss = { adding = false; editing = null },
            onSave = { saved ->
                if (editing?.expiresOn != saved.expiresOn) prefs.clearCertificateReminderHistory(saved.id)
                val index = items.indexOfFirst { it.id == saved.id }
                persist(if (index >= 0) items.toMutableList().also { it[index] = saved } else items + saved)
                adding = false
                editing = null
            }
        )
    }
}

@Composable
private fun CertificateExpiryCard(item: CertificateExpiryItem, onEdit: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    var menu by remember(item.id) { mutableStateOf(false) }
    val remaining = item.remainingDays()
    val accent = when {
        remaining == null -> LabV2.InkMuted
        remaining < 0 -> LabV2.InkMuted
        remaining <= 3 -> LabV2.Red
        remaining <= 7 -> LabV2.Amber
        else -> LabV2.Green
    }
    val remainingText = when {
        remaining == null -> "日期无效"
        remaining < 0 -> "已过期 ${-remaining} 天"
        remaining == 0L -> "今天到期"
        else -> "剩余 $remaining 天"
    }
    Surface(shape = RoundedCornerShape(16.dp), color = accent.copy(alpha = .055f), border = BorderStroke(1.dp, accent.copy(alpha = .12f))) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(item.note.ifBlank { "证书" }, fontSize = 12.5.sp, fontWeight = FontWeight.Black, color = LabV2.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(7.dp))
                Text(item.domain, Modifier.weight(1f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = LabV2.Primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Surface(shape = RoundedCornerShape(99.dp), color = accent.copy(alpha = .12f)) {
                    Text(remainingText, Modifier.padding(horizontal = 7.dp, vertical = 3.dp), fontSize = 9.5.sp, fontWeight = FontWeight.Black, color = accent, maxLines = 1)
                }
                if (item.url.isNotBlank()) {
                    Surface(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(certificateOpenUrl(item.url))))
                            }
                        },
                        modifier = Modifier.size(32.dp),
                        shape = CircleShape,
                        color = Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            LabNavigationIndicator(external = true, description = "打开快捷网址")
                        }
                    }
                }
                if (item.owner != "hub_https") Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.MoreVert, "更多", Modifier.size(17.dp), tint = LabV2.InkMuted) }
                    LabDropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = LabPopupShapes.Menu, containerColor = LabV2.Field, actionMenu = true) {
                        LabDropdownMenuItem(text = { Text("编辑", fontWeight = FontWeight.SemiBold) }, leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp)) }, onClick = { menu = false; onEdit() })
                        LabDropdownMenuItem(text = { Text("删除", color = LabV2.Red, fontWeight = FontWeight.SemiBold) }, leadingIcon = { Icon(LabActionIcons.Delete, null, Modifier.size(16.dp), tint = LabV2.Red) }, onClick = { menu = false; onDelete() })
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CertificateCardInfo("机构", item.organization.ifBlank { "--" }, Modifier.weight(1f))
                CertificateCardInfo("服务商", item.provider.ifBlank { "--" }, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CertificateCardInfo("申请", item.appliedOn.ifBlank { "--" }, Modifier.weight(1f))
                CertificateCardInfo("到期", item.expiresOn, Modifier.weight(1f), valueColor = accent)
            }
        }
    }
}

@Composable
private fun CertificateCardInfo(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = LabV2.InkMuted) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("$label ", fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, color = LabV2.InkFaint, maxLines = 1)
        Text(value, Modifier.weight(1f), fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CertificateEditorSheet(existing: CertificateExpiryItem?, onDismiss: () -> Unit, onSave: (CertificateExpiryItem) -> Unit) {
    var note by remember(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var domain by remember(existing?.id) { mutableStateOf(existing?.domain.orEmpty()) }
    var organization by remember(existing?.id) { mutableStateOf(existing?.organization.orEmpty()) }
    var provider by remember(existing?.id) { mutableStateOf(existing?.provider.orEmpty()) }
    var appliedOn by remember(existing?.id) { mutableStateOf(existing?.appliedOn.orEmpty()) }
    var expiresOn by remember(existing?.id) { mutableStateOf(existing?.expiresOn.orEmpty()) }
    var url by remember(existing?.id) { mutableStateOf(existing?.url.orEmpty()) }
    var error by remember(existing?.id) { mutableStateOf("") }

    LabEditorDialog(title = if (existing == null) "添加证书" else "编辑证书", onDismiss = onDismiss, actions = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 40.dp), shape = LabV2.ButtonShape) { Text("取消", fontWeight = FontWeight.SemiBold) }
            Button(
                onClick = {
                    val normalizedApplied = if (appliedOn.isBlank()) "" else normalizeCertificateDate(appliedOn)
                    val normalizedExpiry = normalizeCertificateDate(expiresOn)
                    error = when {
                        domain.trim().isBlank() -> "请填写域名"
                        appliedOn.isNotBlank() && normalizedApplied.isBlank() -> "申请时间请使用 YYYY-MM-DD"
                        normalizedExpiry.isBlank() -> "到期时间请使用 YYYY-MM-DD"
                        else -> ""
                    }
                    if (error.isBlank()) {
                        onSave(
                            CertificateExpiryItem(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                note = note.trim(),
                                domain = domain.trim(),
                                organization = organization.trim(),
                                provider = provider.trim(),
                                appliedOn = normalizedApplied,
                                expiresOn = normalizedExpiry,
                                url = certificateOpenUrl(url)
                            )
                        )
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                shape = LabV2.ButtonShape
            ) { Text("保存", fontWeight = FontWeight.SemiBold) }
    }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CertificateInput("备注", note, { note = it }, "例如 lab6", Modifier.weight(1f))
            CertificateInput("域名", domain, { domain = it }, "lab.example.com", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CertificateInput("机构", organization, { organization = it }, "ZeroSSL", Modifier.weight(1f))
            CertificateInput("服务商", provider, { provider = it }, "阿里云 DNS", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CertificateInput("申请时间", appliedOn, { appliedOn = it }, "2026-07-17", Modifier.weight(1f))
            CertificateInput("到期时间", expiresOn, { expiresOn = it }, "2026-10-15", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            CertificateInput("快捷网址", url, { url = it }, "https://example.com", Modifier.weight(1f), uri = true)
        }
        if (error.isNotBlank()) Text(error, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = LabV2.Red)
    }
}

@Composable
private fun RowScope.CertificateInput(label: String, value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier, uri: Boolean = false) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, modifier = Modifier.padding(start = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LabV2.InkMuted, maxLines = 1)
        CompactTextField(value, onValueChange, Modifier.fillMaxWidth(), placeholder = placeholder, keyboardOptions = KeyboardOptions(keyboardType = if (uri) KeyboardType.Uri else KeyboardType.Text))
    }
}
