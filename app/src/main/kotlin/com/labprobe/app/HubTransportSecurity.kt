package com.labprobe.app

import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.util.Locale
import okhttp3.OkHttpClient

/**
 * HTTPS is accepted everywhere. Plain HTTP is restricted to literal/private LAN
 * targets and local host names because LabProbe must still support direct Hub
 * access inside a home network.
 */
fun validateHubTransportAddress(raw: String): String {
    val normalized = normalizeHubBaseUrl(raw)
    if (normalized.isBlank()) return normalized
    val uri = runCatching { URI(normalized) }.getOrElse { throw IllegalArgumentException("Hub 地址格式无效") }
    val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
    val host = uri.host?.trim('[', ']')?.lowercase(Locale.ROOT).orEmpty()
    require(host.isNotBlank()) { "Hub 地址缺少或包含无效的主机名；IPv6 地址请使用方括号" }
    require(uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null) {
        "Hub 地址只支持协议、主机、端口和反向代理路径"
    }
    require(uri.port == -1 || uri.port in 1..65535) { "Hub 端口无效" }
    if (scheme == "https") return normalized
    if (scheme != "http") throw IllegalArgumentException("Hub 仅支持 HTTPS，或局域网内的 HTTP 地址")
    if (host == "localhost" || host.endsWith(".local") || host.endsWith(".lan") || host.endsWith(".home")) return normalized
    val address = runCatching { InetAddress.getByName(host) }.getOrNull()
        ?: throw IllegalArgumentException("公网 HTTP Hub 已被阻止，请改用 HTTPS")
    val privateAddress = when (address) {
        is Inet6Address -> address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress ||
            ((address.address.first().toInt() and 0xFE) == 0xFC)
        else -> address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress || isPrivateIpv4(host)
    }
    if (!privateAddress) throw IllegalArgumentException("公网 HTTP Hub 已被阻止，请改用 HTTPS")
    return normalized
}

// Hub requests carry credentials and are bound to the exact selected address.
// TLS and hostname checks remain the platform defaults.
internal fun hubTransportClient() = OkHttpClient.Builder().followRedirects(false)
