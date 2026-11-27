package com.labprobe.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StunModelTest {
    @Test
    fun wireGuardDependencyPolicyUsesExplicitReferencesOnly() {
        assertEquals(
            StunWireGuardMutationPolicy.ALLOW,
            stunWireGuardMutationPolicy(StunWireGuardDependencySnapshot()),
        )
        assertEquals(
            StunWireGuardMutationPolicy.CONFIRM_REMOTE_RESIDUE,
            stunWireGuardMutationPolicy(StunWireGuardDependencySnapshot(remoteProfileNames = listOf("old-profile"))),
        )
        assertEquals(
            StunWireGuardMutationPolicy.BLOCK_LOCAL_REFERENCE,
            stunWireGuardMutationPolicy(
                StunWireGuardDependencySnapshot(
                    localProfileNames = listOf("local-profile"),
                    remoteProfileNames = listOf("old-profile"),
                ),
            ),
        )
    }

    @Test
    fun samePortDoesNotImplyWireGuardOwnership() {
        assertTrue(isWireGuardManagedStunRule("stun-1", setOf("stun-1"), emptySet()))
        assertFalse(isWireGuardManagedStunRule("stun-2", setOf("stun-1"), emptySet()))
        assertFalse(isWireGuardManagedStunRule("stun-2", emptySet(), emptySet()))
    }

    @Test
    fun stunOperationIsolationUsesOnlyStunPrefix() {
        assertTrue(isStunOperationTarget("stun:rule-1"))
        assertFalse(isStunOperationTarget("wg:gateway"))
        assertFalse(isStunOperationTarget("gateway"))
    }

    @Test
    fun stunSnapshotDistinguishesUnknownRulesFromConfirmedEmptyRules() {
        assertFalse(parseStunSnapshot(JSONObject()).rulesLoaded)
        assertTrue(parseStunSnapshot(JSONObject().put("rules", org.json.JSONArray())).rulesLoaded)
        assertFalse(
            parseStunSnapshot(
                JSONObject().put("rules", org.json.JSONArray().put(JSONObject().put("name", "缺少规则 ID"))),
            ).rulesLoaded,
        )
    }

    @Test
    fun stunSnapshotParsesAgentAndDaemonStatusIndependently() {
        val snapshot = parseStunSnapshot(JSONObject()
            .put("rules", org.json.JSONArray())
            .put("agentOnline", true)
            .put("agentLastSeenEpoch", 123)
            .put("stunStatusFresh", false)
            .put("stunStatusAgeSeconds", 42)
            .put("relayDaemonHealthy", false)
            .put("stunStatusError", "socket missing"))
        assertTrue(snapshot.agentOnline)
        assertEquals(123L, snapshot.agentLastSeenEpoch)
        assertEquals(false, snapshot.stunStatusFresh)
        assertEquals(42L, snapshot.stunStatusAgeSeconds)
        assertEquals(false, snapshot.relayDaemonHealthy)
        assertEquals("socket missing", snapshot.stunStatusError)
        assertEquals(null, parseStunSnapshot(JSONObject().put("rules", org.json.JSONArray())).stunStatusFresh)
    }

    @Test
    fun presenceDecaysByLocalReceiveTimeInsteadOfRemainingOnlineForever() {
        val store = AgentPresenceStore()
        store.acceptHttp(PortMapAgentInfo(
            online = true, router = "router", lastSeenAt = "old", portMin = 1, portMax = 65535,
        ), nowEpoch = 100L)
        assertTrue(store.state.value?.isOnlineAt(135L) == true)
        assertFalse(store.state.value?.isOnlineAt(136L) == true)
    }

    @Test
    fun stunHttpSupplementsNewerRealtimePresenceWithoutOverwritingIt() {
        val store = AgentPresenceStore()
        store.acceptRealtime(JSONObject().put("agentOnline", true).put("agentRevision", 9).toString())
        val realtime = store.state.value!!
        store.acceptHttp(PortMapAgentInfo(
            online = false, router = "router", lastSeenAt = "stale", portMin = 1, portMax = 65535,
            stunStatusFresh = false, relayDaemonHealthy = false,
        ), nowEpoch = realtime.receivedAtEpoch + 1L)
        assertEquals(true, store.state.value?.online)
        assertEquals(9L, store.state.value?.revision)
        assertEquals(false, store.state.value?.relayDaemonHealthy)
    }

    @Test
    fun oldSnapshotPresenceExpiresEvenWhenHttpRefreshFails() {
        val snapshot = StunSnapshot(agentOnline = true)
        assertTrue(stunEffectiveAgentOnline(snapshot, null, 100L, 135L))
        assertFalse(stunEffectiveAgentOnline(snapshot, null, 100L, 136L))
    }

    @Test
    fun benignUntrackedMessageIsNeutralAndRealErrorsStayErrors() {
        val benign = "沿用内容一致的现有放行规则；不接管或删除该规则"
        assertEquals(StunMessageSeverity.INFO, stunMessageSeverity(benign))
        assertEquals(LabV2.InkMuted, stunMessageColor(StunMessageSeverity.INFO))
        val rule = sampleStunRule().copy(
            firewallState = "manual_change",
            firewallMessage = benign,
            runtime = StunRuntime(lastError = "路由器映射更新失败"),
        )
        val status = stunRuleStatusMessage(rule, liveReady = false)!!
        assertEquals("路由器映射更新失败", status.first)
        assertEquals(StunMessageSeverity.ERROR, status.second)
    }

    @Test
    fun sharedServiceTemplatesApplySuggestedPortAndTransport() {
        val https = applyStunService(StunDraft(), stunTemplate("HTTPS"))
        val wireGuard = applyStunService(StunDraft(), stunTemplate("WireGuard"))
        val dns = applyStunService(StunDraft(), stunTemplate("DNS"))

        assertEquals("443", https.targetPort)
        assertEquals("TCP", https.transportProtocol)
        assertEquals("51820", wireGuard.targetPort)
        assertEquals("UDP", wireGuard.transportProtocol)
        assertEquals("53", dns.targetPort)
        assertEquals("UDP", dns.transportProtocol)
    }

    @Test
    fun draftUsesOnlyTheSimpleStunInputs() {
        val json = StunDraft(
            serviceType = "SSH",
            transportProtocol = "TCP",
            targetIpv4 = "192.168.5.46",
            targetPort = "22",
        ).toJson()

        assertEquals("SSH", json.getString("serviceType"))
        assertEquals("TCP", json.getString("transportProtocol"))
        assertEquals("192.168.5.46", json.getString("targetIpv4"))
        assertEquals(22, json.getInt("targetPort"))
        assertEquals("", json.getString("name"))
        assertTrue(json.getBoolean("enabled"))
        assertEquals("manual", json.getString("targetType"))
        assertEquals("wan", json.getString("wanId"))
        assertEquals(8, json.length())
    }

    @Test
    fun generatedTitleUsesStableServiceFallbackAndDoesNotPopulateRemark() {
        val rule = StunRule(
            id = "stun-1",
            name = "HTTPS · 192.168.5.46:8443",
            enabled = true,
            listenPort = 20_001,
            targetIpv4 = "192.168.5.46",
            targetPort = 9443,
            serviceType = "HTTPS",
            transportProtocol = "TCP",
            forwardMode = "router_native",
            actualState = "mapped",
            firewallState = "ready",
            nativeMappingState = "ready",
            runtime = StunRuntime(publicEndpoint = "111.23.167.91:10193"),
        )

        assertEquals("HTTPS 穿透", stunRuleTitle(rule))
        assertEquals(
            "",
            StunDraft.from(rule).toJson().getString("name"),
        )
    }

    @Test
    fun customTitleIsPreserved() {
        val rule = StunRule(
            id = "stun-1",
            name = "家庭 NAS",
            enabled = true,
            listenPort = 20_001,
            targetIpv4 = "192.168.5.46",
            targetPort = 9443,
            serviceType = "HTTPS",
            transportProtocol = "TCP",
            forwardMode = "router_native",
            actualState = "mapped",
            firewallState = "ready",
            nativeMappingState = "ready",
            runtime = StunRuntime(),
        )

        assertEquals("家庭 NAS", stunRuleTitle(rule))
        assertEquals("家庭 NAS", StunDraft.from(rule).toJson().getString("name"))
    }

    @Test
    fun editingStoppedRuleDoesNotRestartIt() {
        val rule = StunRule(
            id = "stun-1",
            name = "家庭 NAS",
            enabled = false,
            listenPort = 20_001,
            targetIpv4 = "192.168.5.46",
            targetPort = 9999,
            serviceType = "HTTP",
            transportProtocol = "TCP",
            forwardMode = "router_native",
            actualState = "stopped",
            firewallState = "ready",
            nativeMappingState = "ready",
            runtime = StunRuntime(publicEndpoint = "111.23.167.91:10193"),
        )

        val draft = StunDraft.from(rule)
        assertEquals(false, draft.toJson().getBoolean("enabled"))
        assertEquals(false, rule.ready)
    }

    @Test
    fun mappedAddressIsStillConfirmingUntilTheFreshMappingAndForwarderAreReady() {
        val pending = sampleStunRule().copy(
            runtime = StunRuntime(publicEndpoint = "203.0.113.9:20001", mappingFresh = false),
            nativeMappingState = "pending",
        )

        assertFalse(pending.ready)
        assertEquals("已保存 / 正在确认穿透", stunRuleStateLabel(pending, agentOnline = true))
        assertEquals("地址已获取", stunRuleStateLabel(sampleStunRule(), agentOnline = true))
    }

    @Test
    fun wireGuardBoundTargetChangesAreDetectedByFieldNotServiceName() {
        val rule = sampleStunRule().copy(name = "任意名称", serviceType = "Custom", transportProtocol = "UDP")

        assertFalse(stunTargetBindingChanged(rule, StunDraft.from(rule)))
        assertTrue(stunTargetBindingChanged(rule, StunDraft.from(rule).copy(targetPort = "51821")))
        assertTrue(stunTargetBindingChanged(rule, StunDraft.from(rule).copy(targetIpv4 = "192.168.5.47")))
        assertTrue(stunTargetBindingChanged(rule, StunDraft.from(rule).copy(transportProtocol = "TCP")))
        assertTrue(stunTargetBindingChanged(rule, StunDraft.from(rule).copy(enabled = false)))
    }

    @Test
    fun validatesIpv4PortAndRemarkBeforeSaving() {
        assertEquals("请输入有效的内网 IPv4 地址", stunDraftValidationError(StunDraft(targetIpv4 = "192.168.5.999")))
        assertEquals("目标端口必须是 1–65535", stunDraftValidationError(StunDraft(targetIpv4 = "192.168.5.46", targetPort = "0")))
        assertEquals("规则备注最多 64 个字符", stunDraftValidationError(StunDraft(targetIpv4 = "192.168.5.46", name = "a".repeat(65))))
        assertEquals(null, stunDraftValidationError(StunDraft(targetIpv4 = "192.168.5.46", targetPort = "9999", name = "NAS")))
    }

    @Test
    fun onlyHttpsCopyAddsAProtocolScheme() {
        assertEquals("https://111.23.167.91:10193", stunAddressForCopy("HTTPS", "111.23.167.91:10193"))
        assertEquals("https://111.23.167.91:10193", stunAddressForCopy("https", "http://111.23.167.91:10193"))
        assertEquals("111.23.167.91:10170", stunAddressForCopy("WireGuard", "111.23.167.91:10170"))
        assertEquals("111.23.167.91:10022", stunAddressForCopy("SSH", "111.23.167.91:10022"))
    }

    @Test
    fun stunFavoriteRoundTripKeepsLinkAndCurrentEndpoint() {
        val before = FavoriteShortcut(
            id = "stun-stun-1",
            title = "NAS HTTPS",
            description = "STUN 穿透 · HTTPS",
            iconType = "builtin",
            iconValue = "server",
            lanUrl = "https://192.168.5.46:443",
            wanUrl = "https://203.0.113.9:20001",
            order = 0,
            type = "stun",
            stunRuleId = "stun-1",
            localEndpoint = "https://192.168.5.46:443",
            remoteEndpoint = "https://203.0.113.9:20001",
            serviceType = "HTTPS",
        )

        val after = parseFavoriteShortcutsJson(serializeFavoriteShortcutsJson(listOf(before))).single()
        assertEquals("stun", after.type)
        assertEquals("stun-1", after.stunRuleId)
        assertEquals(before.remoteEndpoint, after.remoteEndpoint)
    }

    @Test
    fun stoppedStunRuleRetainsFavoriteAndLastKnownAddress() {
        val existing = sampleStunFavorite()
        val stopped = sampleStunRule().copy(
            enabled = false,
            targetPort = 8080,
            serviceType = "HTTP",
            actualState = "stopped",
            runtime = StunRuntime(publicEndpoint = "198.51.100.20:20200"),
        )

        val updated = reconcileStunFavoriteItems(listOf(existing), listOf(stopped)).single()
        assertEquals("https://192.168.5.46:443", updated.localEndpoint)
        assertEquals(existing.remoteEndpoint, updated.remoteEndpoint)
        assertEquals(
            "已停止",
            favoriteServiceStatus(updated, "wan", stun = resolveFavoriteStun(updated, listOf(stopped))),
        )
    }

    @Test
    fun transientStunUnavailabilityDoesNotDeleteFavorite() {
        val existing = sampleStunFavorite()
        val transient = sampleStunRule().copy(
            actualState = "mapping",
            runtime = StunRuntime(publicEndpoint = "", mappingFresh = false),
        )

        val updated = reconcileStunFavoriteItems(listOf(existing), listOf(transient)).single()
        assertEquals(existing.remoteEndpoint, updated.remoteEndpoint)
        assertEquals("当前不可达", favoriteServiceStatus(updated, "wan", stun = resolveFavoriteStun(updated, listOf(transient))))
    }

    @Test
    fun authoritativeStunSnapshotUpdatesAddressAndRetainsDeletedSourceCards() {
        val existing = sampleStunFavorite()
        val unrelated = existing.copy(id = "manual", type = "manual", stunRuleId = null, order = 1)
        val refreshed = sampleStunRule().copy(
            runtime = StunRuntime(
                publicEndpoint = "198.51.100.20:20200",
                publicPort = 20200,
                mappingFresh = true,
            ),
        )

        assertEquals("https://198.51.100.20:20200", reconcileStunFavoriteItems(listOf(existing), listOf(refreshed)).single().remoteEndpoint)
        assertEquals(listOf(existing, unrelated), reconcileStunFavoriteItems(listOf(existing, unrelated), emptyList()))
    }

    @Test
    fun stunFavoriteRefreshIsSourceKeyedAndPreservesUserMetadata() {
        val existing = sampleStunFavorite().copy(
            title = "我自己的 NAS 名称",
            description = "保留此说明",
            iconType = "url",
            iconValue = "https://example.test/icon.png",
            lanUrl = "https://192.168.5.46:443/local-path",
            localEndpoint = "https://192.168.5.46:443/local-path",
            wanUrl = "https://203.0.113.9:20001/admin?tab=1#logs",
            remoteEndpoint = "https://203.0.113.9:20001/admin?tab=1#logs",
            serviceType = "HTTPS",
            ddnsRecordId = "ddns-home",
        )
        val refreshed = sampleStunRule().copy(
            runtime = StunRuntime(publicEndpoint = "198.51.100.20:20200", publicPort = 20200, mappingFresh = true),
        )

        val updated = reconcileStunFavoriteItems(listOf(existing), listOf(refreshed)).single()
        assertEquals(existing.title, updated.title)
        assertEquals(existing.description, updated.description)
        assertEquals(existing.iconType, updated.iconType)
        assertEquals(existing.iconValue, updated.iconValue)
        assertEquals(existing.localEndpoint, updated.localEndpoint)
        assertEquals("ddns-home", updated.ddnsRecordId)
        assertEquals("https://198.51.100.20:20200/admin?tab=1#logs", updated.remoteEndpoint)
        assertEquals(updated.remoteEndpoint, updated.wanUrl)
    }

    @Test
    fun sameNamedStunRuleDoesNotRebindFavoriteAndDismissalPreventsResurrection() {
        val linked = sampleStunFavorite().copy(title = "用户自定义名称", iconValue = "custom-icon")
        val unrelatedSameName = sampleStunRule().copy(id = "stun-2")

        val result = reconcileStunFavoriteItems(listOf(linked), listOf(unrelatedSameName))
        // New sources must neither create cards nor claim an old binding by name.
        assertEquals(listOf(linked), result)
        assertTrue(reconcileStunFavoriteItems(emptyList(), listOf(unrelatedSameName)).isEmpty())
        assertTrue(
            reconcileStunFavoriteItems(
                current = emptyList(),
                rules = listOf(sampleStunRule()),
                dismissedStunRuleIds = setOf("stun-1"),
            ).isEmpty(),
        )
    }

    private fun sampleStunFavorite() = FavoriteShortcut(
        id = "stun-stun-1",
        title = "NAS HTTPS",
        description = "STUN 穿透 · HTTPS",
        iconType = "builtin",
        iconValue = "server",
        lanUrl = "https://192.168.5.46:443",
        wanUrl = "https://203.0.113.9:20001",
        order = 0,
        type = "stun",
        stunRuleId = "stun-1",
        localEndpoint = "https://192.168.5.46:443",
        remoteEndpoint = "https://203.0.113.9:20001",
        serviceType = "HTTPS",
    )

    private fun sampleStunRule() = StunRule(
        id = "stun-1",
        name = "NAS HTTPS",
        enabled = true,
        listenPort = 20_001,
        targetIpv4 = "192.168.5.46",
        targetPort = 443,
        serviceType = "HTTPS",
        transportProtocol = "TCP",
        forwardMode = "router_native",
        actualState = "mapped",
        firewallState = "ready",
        nativeMappingState = "ready",
        runtime = StunRuntime(
            publicEndpoint = "203.0.113.9:20001",
            publicPort = 20001,
            mappingFresh = true,
        ),
    )
}
