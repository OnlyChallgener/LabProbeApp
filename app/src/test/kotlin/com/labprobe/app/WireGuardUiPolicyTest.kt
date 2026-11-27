package com.labprobe.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

class WireGuardUiPolicyTest {
    private fun rule(
        id: String,
        enabled: Boolean = true,
        targetType: String = "manual",
        targetIpv4: String = "192.168.5.1",
        targetPort: Int = 51820,
        protocol: String = "UDP",
        serviceType: String = "WireGuard",
        forwardMode: String = "router_native",
    ) = StunRule(
        id = id,
        name = id,
        enabled = enabled,
        listenPort = 0,
        targetType = targetType,
        targetIpv4 = targetIpv4,
        targetPort = targetPort,
        serviceType = serviceType,
        transportProtocol = protocol,
        forwardMode = forwardMode,
        actualState = "mapped",
        firewallState = "ready",
        nativeMappingState = "ready",
        runtime = StunRuntime(),
    )

    @Test
    fun onlyWireGuardTargetsBelongToWireGuardStatusSurface() {
        assertTrue(isWireGuardOperationTarget("wireguard:gateway"))
        assertTrue(isWireGuardOperationTarget("wireguard:sync"))
        assertTrue(isWireGuardOperationTarget("wireguard:profile:home"))
        assertTrue(isWireGuardOperationTarget("wireguard:connect:home"))
        assertFalse(isWireGuardOperationTarget("stun:rule:wg-51820"))
        assertFalse(isWireGuardOperationTarget("favorites:refresh"))
    }

    @Test
    fun selectorKeepsEveryEligibleCurrentRouterRuleAndRejectsOthers() {
        val selected = selectableWireGuardStunRules(
            rules = listOf(
                rule("first"),
                rule("second", targetType = "manual", targetIpv4 = "192.168.5.1"),
                rule("disabled", enabled = false),
                rule("tcp", protocol = "TCP"),
                rule("other-service", serviceType = "DNS"),
                rule("wrong-port", targetPort = 51826),
                rule("foreign-router", targetType = "manual", targetIpv4 = "192.168.5.2"),
                rule("relay-proxy", targetType = "router_self", targetIpv4 = "127.0.0.1", forwardMode = "relay_proxy"),
            ),
            listenPort = 51820,
            routerIp = "192.168.5.1",
        )

        assertEquals(listOf("first", "second"), selected.map { it.id })
    }

    @Test
    fun remoteMutationMessagesKeepPendingAndNotSubmittedSemanticsDistinct() {
        val pending = wireGuardRemoteMutationStatus(
            "配置",
            WireGuardRemoteMutationResult.PendingVerification(12L, "等待 Agent 回执"),
        )
        val rejected = wireGuardRemoteMutationStatus(
            "保存",
            WireGuardRemoteMutationResult.NotSubmitted("Hub 拒绝请求"),
        )

        assertTrue(pending.contains("已提交"))
        assertTrue(pending.contains("待核对"))
        assertTrue(pending.contains("本地配置保持原样"))
        assertTrue(rejected.contains("失败，未更改"))
    }

    @Test
    fun unknownGatewaySubmissionIsNotReportedAsAccepted() {
        val unknown = wireGuardRemoteMutationStatus(
            "删除",
            WireGuardRemoteMutationResult.PendingVerification(null, "Hub 未确认接收"),
        )

        assertTrue(unknown.contains("提交结果待核对"))
        assertFalse(unknown.contains("已提交"))
    }

    @Test
    fun unchangedEndpointRetriesOnlyAfterPreviousSyncFailure() {
        val profile = WireGuardProfile.newProfile(WireGuardEndpointSource.STUN).copy(
            endpointHost = "203.0.113.8",
            endpointPort = 24567,
        )
        assertFalse(shouldRetryWireGuardEndpoint(profile, profile.endpoint))
        assertTrue(shouldRetryWireGuardEndpoint(profile.copy(endpointUpdateError = "Hub 同步失败"), profile.endpoint))
        assertTrue(shouldRetryWireGuardEndpoint(profile.copy(endpointHost = "203.0.113.9"), profile.endpoint))
        assertFalse(shouldRetryWireGuardEndpoint(profile.copy(endpointHost = ""), profile.endpoint))
    }

    @Test
    fun completeCachedProfileStartsWhenHubAndEndpointPrechecksFail() = runBlocking {
        val cached = cachedManagedProfile()
        val result = prepareWireGuardManagedProfileForStart(
            cached,
            loadServerState = { error("Hub unavailable") },
            refreshEndpoint = { error("STUN unavailable") },
            patchEndpoint = { error("must not patch unchanged cached endpoint") },
        )
        assertEquals(cached, result.profile)
        assertTrue(result.usedCachedConfiguration)
        assertNull(result.serverState)
    }

    @Test
    fun endpointRefreshCanStillSucceedWhenHubPrecheckFailsAndPatchFailureDoesNotBlock() = runBlocking {
        val cached = cachedManagedProfile()
        val refreshed = cached.copy(endpointHost = "203.0.113.10")
        var patched: WireGuardProfile? = null
        val result = prepareWireGuardManagedProfileForStart(
            cached,
            loadServerState = { error("Hub unavailable") },
            refreshEndpoint = { refreshed },
            patchEndpoint = { patched = it; error("patch unavailable") },
        )
        assertEquals(refreshed, result.profile)
        assertEquals(refreshed, patched)
        assertTrue(result.usedCachedConfiguration)
    }

    @Test
    fun startRefreshTimeoutFallsBackToCompleteCachedProfile() = runBlocking {
        val cached = cachedManagedProfile()
        val result = prepareWireGuardManagedProfileForStart(
            cached,
            loadServerState = { delay(1_000L); WireGuardServerState(WireGuardServerConfig()) },
            refreshEndpoint = { cached },
            patchEndpoint = {},
            timeoutMillis = 5L,
        )
        assertEquals(cached, result.profile)
        assertTrue(result.usedCachedConfiguration)
    }

    @Test
    fun incompleteCachedProfileIsNotAllowedToStartAfterFailedRefresh() = runBlocking {
        val incomplete = cachedManagedProfile().copy(serverPublicKey = "")
        val failure = try {
            prepareWireGuardManagedProfileForStart(
                incomplete,
                loadServerState = { error("Hub unavailable") },
                refreshEndpoint = { error("STUN unavailable") },
                patchEndpoint = {},
            )
            null
        } catch (error: IllegalArgumentException) {
            error
        }
        assertTrue(failure?.message?.contains("服务端公钥") == true)
    }

    @Test
    fun startRefreshRejectsSilentBindingOrWanSourceChange() = runBlocking {
        val cached = cachedManagedProfile()
        val rebound = cached.copy(endpointBindingId = "other-wan-rule", endpointHost = "203.0.113.11")
        val result = prepareWireGuardManagedProfileForStart(
            cached,
            loadServerState = { WireGuardServerState(WireGuardServerConfig(serverPublicKey = "server-key")) },
            refreshEndpoint = { rebound },
            patchEndpoint = {},
        )
        assertEquals(cached.endpointBindingId, result.profile.endpointBindingId)
        assertEquals(cached.endpointHost, result.profile.endpointHost)
        assertTrue(result.usedCachedConfiguration)
    }

    @Test
    fun tunnelEvidenceDistinguishesLocalAndServerHandshakes() {
        val now = 2_000_000_000_000L
        assertEquals(WireGuardTunnelEvidence.NONE, wireGuardTunnelEvidence(true, 0L, null, now))
        assertEquals(WireGuardTunnelEvidence.LOCAL, wireGuardTunnelEvidence(true, now - 1_000L, null, now))
        assertEquals(WireGuardTunnelEvidence.SERVER, wireGuardTunnelEvidence(true, 0L, now / 1_000L - 1, now))
        assertEquals(WireGuardTunnelEvidence.BOTH, wireGuardTunnelEvidence(true, now - 1_000L, now / 1_000L - 1, now))
        assertEquals(WireGuardTunnelEvidence.NONE, wireGuardTunnelEvidence(false, now - 1_000L, now / 1_000L - 1, now))
        assertEquals(WireGuardTunnelEvidence.NONE, wireGuardTunnelEvidence(true, now - 181_000L, now / 1_000L - 181, now))
    }

    private fun cachedManagedProfile() = WireGuardProfile.newProfile(WireGuardEndpointSource.STUN).copy(
        endpointHost = "203.0.113.8",
        endpointPort = 24567,
        endpointBindingId = "stun-wg",
        serverPublicKey = "server-key",
        allowedIps = listOf("0.0.0.0/0"),
    )

    @Test
    fun gatewayRefreshComparesDesiredSettingsBeforeAgentState() {
        val desired = WireGuardServerConfig(listenPort = 51826, mtu = 1420, address = "10.77.0.1/24", enabled = false)
        assertTrue(wireGuardServerConfigMatchesDesired(desired.copy(revision = 9), desired))
        assertFalse(wireGuardServerConfigMatchesDesired(desired.copy(listenPort = 51820), desired))
        assertFalse(wireGuardServerConfigMatchesDesired(desired.copy(enabled = true), desired))
    }
}
