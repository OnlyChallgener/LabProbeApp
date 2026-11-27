package com.labprobe.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class ChildInternetRepositoryTest {
    private companion object {
        /** 断言写死 Asia/Shanghai，不受跑测试的机器时区影响。 */
        const val SHANGHAI = "Asia/Shanghai"
    }

    private fun device(id: String = "AABBCCDDEEFF00112233445566778899") = ChildInternetDeviceState(
        summary = ProtectedDeviceSummary(id, "测试手机", "phone", 0, GuardStatus.UNRESTRICTED),
        plan = DeviceGuardPlan()
    )

    @Test
    fun successfulEmptyMembershipRemovesPreviouslyCachedDevices() {
        assertTrue(mergeChildGuardDeviceList(listOf(device()), emptyList(), ChildGuardCapabilities()).isEmpty())
    }

    @Test
    fun membershipRefreshPreservesMeasuredUsageButNotStaleBlockState() {
        val cached = device().copy(
            summary = device().summary.copy(status = GuardStatus.BLOCKED),
            usage = ChildUsageStats(date = "2026-09-19", onlineMinutes = 42, lateNightMinutes = 0, hasData = true),
            todayUsage = InternetUsageSummary(42, emptyList(), emptyList()),
            runtime = ChildGuardRuntimeState(deviceId = device().summary.deviceId, paused = true)
        )
        val fresh = device().copy(summary = device().summary.copy(name = "路由器新名称", isOnline = true))
        val result = mergeChildGuardDeviceList(listOf(cached), listOf(fresh, fresh), ChildGuardCapabilities()).single()
        assertEquals(42, result.todayUsage.totalMinutes)
        assertEquals(42, result.usage?.onlineMinutes)
        assertEquals("路由器新名称", result.summary.name)
        assertTrue(result.summary.isOnline)
        assertFalse(result.runtime.paused)
        assertEquals(GuardStatus.UNRESTRICTED, result.summary.status)
    }

    @Test
    fun uidNormalizationPreservesRouterUppercaseIdentity() {
        assertEquals("AABBCCDDEEFF00112233445566778899", childGuardDeviceKey("aabbccddeeff00112233445566778899"))
        assertEquals("aabbccddeeff", childGuardDeviceKey("AA-BB-CC-DD-EE-FF"))
    }

    @Test
    fun consecutiveMinuteRunsDisplayServerMinutesNotTheWallClockSpan() {
        val start = java.time.Instant.parse("2026-09-18T00:15:00Z").epochSecond
        val root = JSONObject().put("timezone", SHANGHAI).put("onlineMinutes", 3).put("apps", JSONArray().put(JSONObject()
            .put("app", "微信").put("minutes", 3).put("sessions", 1)
            .put("sessionRanges", JSONArray().put(JSONObject()
                .put("startEpoch", start).put("endEpoch", start + 180).put("minutes", 3)
                .put("activeSeconds", 120)))))
        val entry = parseChildGuardUsageReport(root).today.entries.single()
        // endEpoch 已是最后一个活跃分钟 +60，所以 08:15/16/17 显示 08:15–08:18。
        assertEquals("08:15 – 08:18", entry.sessions.single().timeRange)
        // 时长只认服务器的 minutes，不用 end-start，也不用 activeSeconds。
        assertEquals("3分钟", entry.sessions.single().durationText)
        assertEquals(3, entry.durationMinutes)
        assertEquals(1, entry.count)
    }

    @Test
    fun nonConsecutiveMinuteRunsStaySeparateRanges() {
        val first = java.time.Instant.parse("2026-09-18T00:15:00Z").epochSecond
        val ranges = JSONArray()
        listOf(first, first + 600, first + 1200).forEach { start ->
            ranges.put(JSONObject().put("startEpoch", start).put("endEpoch", start + 60).put("minutes", 1))
        }
        val root = JSONObject().put("timezone", SHANGHAI).put("onlineMinutes", 3).put("apps", JSONArray().put(JSONObject()
            .put("app", "微信").put("minutes", 3).put("sessions", 3).put("sessionRanges", ranges)))
        val entry = parseChildGuardUsageReport(root).today.entries.single()
        assertEquals(
            listOf("08:15 – 08:16", "08:25 – 08:26", "08:35 – 08:36"),
            entry.sessions.map { it.timeRange }
        )
        // 多段区间绝不塌成一条 08:15–08:36。
        assertEquals("", entry.timeRange)
    }

    @Test
    fun sessionRunWithoutServerMinutesIsNotDisplayed() {
        val start = java.time.Instant.parse("2026-09-18T00:15:00Z").epochSecond
        val root = JSONObject().put("timezone", SHANGHAI).put("onlineMinutes", 4).put("apps", JSONArray().put(JSONObject()
            .put("app", "微信").put("minutes", 4).put("sessionRanges", JSONArray().put(JSONObject()
                .put("startEpoch", start).put("endEpoch", start + 240)))))
        assertTrue(parseChildGuardUsageReport(root).today.entries.single().sessions.isEmpty())
    }

    @Test
    fun parallelAppMinutesAreNeverScaledToTheDeviceTotal() {
        val root = JSONObject().put("timezone", SHANGHAI)
            .put("onlineMinutes", 10).put("apps", JSONArray()
                .put(JSONObject().put("app", "微信").put("minutes", 8))
                .put(JSONObject().put("app", "抖音").put("minutes", 7)))
        val report = parseChildGuardUsageReport(root)
        assertEquals(10, report.today.totalMinutes)
        // 8+7 > 10 是并发使用的真实结果，不做任何缩放。
        assertEquals(listOf(8, 7), report.today.entries.map { it.durationMinutes })
    }

    @Test
    fun sessionsWithoutTimestampsNeverCreateInventedTimeline() {
        val root = JSONObject().put("timezone", SHANGHAI).put("onlineMinutes", 2).put("apps", JSONArray().put(JSONObject()
            .put("app", "微信").put("minutes", 2).put("sessions", 4)))
        val entry = parseChildGuardUsageReport(root).today.entries.single()
        assertTrue(entry.sessions.isEmpty())
        assertEquals("", entry.timeRange)
    }

    @Test
    fun invalidSessionTimestampIsSkippedWithoutLosingAppRow() {
        val root = JSONObject().put("timezone", SHANGHAI).put("onlineMinutes", 2).put("apps", JSONArray().put(JSONObject()
            .put("app", "微信").put("minutes", 2).put("sessionRanges", JSONArray().put(JSONObject()
                .put("startEpoch", Long.MAX_VALUE).put("endEpoch", Long.MAX_VALUE).put("minutes", 2)))))
        val entry = parseChildGuardUsageReport(root).today.entries.single()
        assertTrue(entry.sessions.isEmpty())
        assertEquals(2, entry.durationMinutes)
    }

    /** 流量卡片只认 Hub 的 traffic 块；没有块或全为零就没有卡片。 */
    @Test
    fun trafficBlockFeedsTheDeviceReportAndItsAbsenceHidesTheCard() {
        val root = JSONObject().put("onlineMinutes", 10).put("traffic", JSONObject()
            .put("txBytes", 27_338_079L).put("rxBytes", 840_542_158L).put("totalBytes", 867_880_237L)
            .put("daily", JSONArray().put(JSONObject().put("date", "2026-09-20")
                .put("txBytes", 1L).put("rxBytes", 2L).put("totalBytes", 3L))))
        val report = parseChildGuardUsageReport(root)
        val traffic = report.traffic
        assertNotNull(traffic)
        assertEquals(27_338_079L, traffic!!.todayTxBytes)
        assertEquals(840_542_158L, traffic.todayRxBytes)
        assertEquals(867_880_237L, traffic.todayTotalBytes)
        assertEquals("2026-09-20", traffic.daily.single().date)
        assertEquals(traffic, device().withUsage(report).usageReport)
        assertNull(parseChildGuardUsageReport(JSONObject().put("onlineMinutes", 5)).traffic)
        assertNull(parseChildGuardUsageReport(JSONObject().put("traffic", JSONObject()
            .put("txBytes", 0).put("rxBytes", 0).put("totalBytes", 0))).traffic)
    }

    @Test
    fun candidateWithoutAnOnlineFieldIsNotAssumedOnline() {
        val parsed = parseChildGuardCandidates(JSONObject().put("devices", JSONArray()
            .put(JSONObject().put("mac", "aa:bb:cc:dd:ee:02").put("hostname", "iPad"))))
        assertFalse(parsed.single().online)
    }

    /** 预览仓库没有假设备列表，乐观插入的设备也只带身份字段。 */
    @Test
    fun fakeRepositoryCarriesIdentityOnly() {
        assertEquals(emptyList<ChildInternetDeviceState>(), FakeChildInternetRepository.state.devices)
        FakeChildInternetRepository.ensureDevice("preview-device", "小明平板", "tablet", 0xFF7C5CE7.toInt())
        val added = FakeChildInternetRepository.state.devices.single()
        assertEquals("preview-device", added.summary.deviceId)
        assertEquals("小明平板", added.summary.name)
        // 缺的一律是 null / 空，不是编出来的 0 分钟或「一切正常」。
        assertNull(added.usage)
        assertNull(added.todayUsage.totalMinutes)
        assertTrue(added.attentionEntries.isEmpty())
        assertFalse(added.summary.isOnline)
        assertNull(added.usageReport)
        assertTrue(added.todayUsage.entries.isEmpty())
        assertTrue(added.todayUsage.bars.isEmpty())
        assertTrue(added.recentUsage.bars.isEmpty())
    }

    /** 家长请注意只列服务器逐日返回的那几天：缺 coverage 的那天是「暂无使用记录」，不是 0 分钟。 */
    @Test
    fun attentionUsesEachDaysActualNightMinutesAndPreservesMissingCoverage() {
        val report = parseChildGuardUsageReport(JSONObject().put("date", "2026-09-19")
            .put("onlineMinutes", 30).put("lateNightMinutes", 4)
            .put("coverage", JSONObject().put("status", "recorded"))
            .put("range", JSONObject().put("days", JSONArray()
                .put(JSONObject().put("date", "2026-09-17").put("hasData", false).put("lateNightMinutes", 0))
                .put(JSONObject().put("date", "2026-09-18").put("hasData", true).put("lateNightMinutes", 0))
                .put(JSONObject().put("date", "2026-09-19").put("hasData", true).put("lateNightMinutes", 4)))))
        val rows = report.attention
        assertEquals(4, report.stats.lateNightMinutes)
        assertEquals(listOf("2026-09-19", "2026-09-18", "2026-09-17"), rows.map { it.date })
        assertTrue(rows[0].message.contains("4分钟"))
        assertFalse(rows[0].normal)
        assertEquals(ChildAttentionState.ALERT, rows[0].state)
        assertTrue(rows[1].normal)
        assertFalse(rows[2].normal)
        assertFalse(rows[2].hasData)
        assertEquals("暂无使用记录", rows[2].message)
        assertEquals(ChildAttentionState.UNKNOWN, rows[2].state)
    }

    @Test
    fun zeroUsageRequiresRecordedCoverageToBeCalledHealthy() {
        val report = parseChildGuardUsageReport(JSONObject().put("date", "2026-09-19")
            .put("onlineMinutes", 0).put("lateNightMinutes", 0)
            .put("coverage", JSONObject().put("hasRecords", true))
            .put("range", JSONObject().put("days", JSONArray().put(JSONObject()
                .put("date", "2026-09-19").put("coverage", "recorded").put("lateNightMinutes", 0)))))
        assertTrue(report.stats.hasData)
        assertEquals(0, report.stats.onlineMinutes)
        assertEquals(ChildAttentionState.NONE, report.stats.attention)
        assertTrue(report.attention.single().normal)
        // 整份 payload 是空的：既不能写成 0 分钟，也不能写成「一切正常」。
        val blank = parseChildGuardUsageReport(JSONObject())
        assertFalse(blank.stats.hasData)
        assertNull(blank.stats.onlineMinutes)
        assertEquals(ChildAttentionState.UNKNOWN, blank.stats.attention)
        assertFalse(blank.attention.single().normal)
        assertEquals("暂无使用记录", blank.attention.single().message)
    }

    @Test
    fun wechatCatalogExpandsToEveryKnownRdpiSignature() {
        assertEquals(
            setOf("7-1-2-0", "7-1-2-3", "7-1-2-12", "7-1-2-14"),
            childInternetRdpiIds("微信")
        )
        val wechat = SelectableAppItem("wechat", "微信", "wechat", selected = true, rdpiIds = childInternetRdpiIds("微信"))
        assertEquals(childInternetRdpiIds("微信"), expandRdpiIds(listOf(wechat)))
    }

    @Test
    fun planSerializesAndDeserializesStableHubContract() {
        val wechat = SelectableAppItem("social-1", "微信", "wechat", selected = true, rdpiIds = childInternetRdpiIds("微信"))
        val plan = DeviceGuardPlan(
            id = "plan-1", configured = true, enabled = true, startTime = "08:00", endTime = "20:30",
            repeatDays = setOf(1, 3, 5), categories = listOf(AppCategoryPlan("social", "社交", true, listOf(wechat)))
        )
        val body = plan.toChildGuardJson()
        assertEquals("app_allowlist", body.getString("mode"))
        assertEquals(3, body.getJSONArray("weekdays").length())
        assertEquals(4, body.getJSONArray("applications").getJSONObject(0).getJSONArray("rdpiIds").length())

        val parsed = parseChildGuardPlans(JSONObject().put("plans", JSONArray().put(body))).single()
        assertEquals("plan-1", parsed.id)
        assertEquals(setOf(1, 3, 5), parsed.repeatDays)
        assertEquals(childInternetRdpiIds("微信"), parsed.allowedRdpiIds)
    }

    @Test
    fun runtimeEffectPolicyMapsNoneBoundAndUnknownPolicies() {
        val bound = setOf("pid-7")
        assertEquals(RuntimeEffectPolicy.NONE, mapRuntimeEffectPolicy("none", bound))
        assertEquals(RuntimeEffectPolicy.ACTIVE, mapRuntimeEffectPolicy("pid-7", bound))
        assertEquals(RuntimeEffectPolicy.UNKNOWN, mapRuntimeEffectPolicy("pid-other", bound))

        val runtime = parseChildGuardRuntime(JSONObject().put("runtime", JSONObject()
            .put("uid", "AA:BB")
            .put("policyIds", JSONArray().put("pid-7"))
            .put("effectPolicyId", "pid-7")
            .put("active", true)
        ))
        assertEquals(RuntimeEffectPolicy.ACTIVE, runtime.effectPolicy)
        assertFalse(runtime.paused)
    }

    @Test
    fun pcIsNotBlockedByPhoneTabletGateWhenCapabilitySupportsAppControl() {
        val supported = ChildGuardCapabilities(childGuard = true, rdpi = true, supported = true)
        assertTrue(supported.appManagementSupported)
        assertTrue(isExperimentalAppControlDevice("computer"))
        assertTrue(isExperimentalAppControlDevice("desktop"))
        assertFalse(isExperimentalAppControlDevice("phone"))
    }

    @Test
    fun routerDevIdentifyTypeUsesExistingLabProbeIconVocabulary() {
        val root = JSONObject().put("devices", JSONArray().put(JSONObject()
            .put("uid", "router-uid")
            .put("macs", JSONArray().put("1a:9c:c5:c5:b7:bb"))
            .put("name", "电脑")
            .put("deviceType", "pc")
        ))
        val parsed = parseChildGuardDevices(root).single().summary
        assertEquals("desktop", parsed.iconKey)
        assertTrue(isExperimentalAppControlDevice(parsed.iconKey))
    }

    @Test
    fun capabilitiesParserRequiresOriginalChildGuardAndRdpi() {
        val unsupported = parseChildGuardCapabilities(JSONObject().put("capabilities", JSONObject()
            .put("available", true).put("rdpiEnabled", false).put("appControlSupported", true)
        ))
        assertFalse(unsupported.appManagementSupported)
        val supported = parseChildGuardCapabilities(JSONObject().put("capabilities", JSONObject()
            .put("available", true).put("rdpiEnabled", true).put("appControlSupported", true).put("version", "2.1")
        ))
        assertTrue(supported.appManagementSupported)
        assertEquals("2.1", supported.version)
    }

    @Test
    fun routerUidAndStationMacResolveToTheSameProtectedDevice() {
        val summary = ProtectedDeviceSummary(
            deviceId = "9A59FF88998744D4B7B4FB05E3E0255C",
            name = "有线电脑",
            iconKey = "computer",
            accentArgb = 0,
            status = GuardStatus.UNRESTRICTED,
            macAddresses = setOf("1a:9c:c5:c5:b7:bb")
        )
        assertTrue(summary.matchesChildGuardDevice("1A-9C-C5-C5-B7-BB"))
        assertTrue(summary.matchesChildGuardDevice("9a59ff88998744d4b7b4fb05e3e0255c"))
        assertEquals("1a9cc5c5b7bb", childGuardDeviceKey("1A:9C:C5:C5:B7:BB"))
    }

    @Test
    fun originalWeekdayNamesDeserializeToUiNumbers() {
        val plan = JSONObject()
            .put("id", "router-plan")
            .put("enabled", true)
            .put("startTime", "08:00")
            .put("endTime", "09:00")
            .put("weekdays", JSONArray().put("mon").put("wed").put("sun"))
            .put("applications", JSONArray())
        val parsed = parseChildGuardPlans(JSONObject().put("plans", JSONArray().put(plan))).single()
        assertEquals(setOf(1, 3, 7), parsed.repeatDays)
    }

    @Test
    fun candidateListParsesDhcpLeaseShapeWithGuardStatus() {
        val root = JSONObject().put("ok", true).put("devices", JSONArray()
            .put(JSONObject().put("mac", "aa:bb:cc:dd:ee:01").put("ip", "192.168.1.101").put("hostname", "小明的手机").put("guarded", true).put("uid", "9A59FF88998744D4B7B4FB05E3E0255C").put("name", "华为 Mate60 手机"))
            .put(JSONObject().put("mac", "aa:bb:cc:dd:ee:02").put("ip", "192.168.1.102").put("hostname", "iPad").put("guarded", false))
        )
        val parsed = parseChildGuardCandidates(root)
        assertEquals(2, parsed.size)
        val guarded = parsed.first { it.guarded }
        assertEquals("9A59FF88998744D4B7B4FB05E3E0255C", guarded.uid)
        assertEquals("华为 Mate60 手机", guarded.displayName)
        val free = parsed.first { !it.guarded }
        assertEquals("iPad", free.displayName)
        assertEquals("", free.uid)
    }

    @Test
    fun usageReportParsesOfficialShapeIntoBothTabs() {
        val root = JSONObject()
            .put("ok", true)
            .put("date", "2026-09-18")
            .put("timezone", SHANGHAI)
            .put("source", "hub")
            // 秒字段是旧 payload 的残留：分钟数一律只认 onlineMinutes。
            .put("onlineSeconds", 421)
            .put("onlineMinutes", 120)
            .put("coverage", JSONObject().put("status", "recorded"))
            .put("hourly", JSONArray()
                .put(JSONObject().put("hour", 20).put("minutes", 45).put("txBytes", 1).put("rxBytes", 2))
                .put(JSONObject().put("hour", 21).put("minutes", 75)))
            .put("apps", JSONArray()
                .put(JSONObject().put("app", "抖音").put("minutes", 88).put("sessions", 4))
                .put(JSONObject().put("app", "微信").put("minutes", 32).put("sessions", 9)))
            .put("range", JSONObject()
                .put("start", "2026-09-09")
                .put("end", "2026-09-18")
                .put("days", JSONArray()
                    .put(JSONObject().put("date", "2026-09-09").put("onlineMinutes", 0))
                    .put(JSONObject().put("date", "2026-09-17").put("onlineMinutes", 30))
                    .put(JSONObject().put("date", "2026-09-18").put("onlineMinutes", 120)))
                .put("apps", JSONArray()
                    .put(JSONObject().put("app", "抖音").put("minutes", 300).put("sessions", 11))))

        val report = parseChildGuardUsageReport(root, now = java.time.Instant.parse("2026-09-18T12:00:00Z"))
        assertEquals("hub", report.source)
        assertEquals("2026-09-18", report.stats.date)

        // 今日 tab: 柱子就是 Hub 给的那几个小时，缺席的小时不补 0 格。
        assertEquals(120, report.today.totalMinutes)
        assertEquals(listOf(20, 21), report.today.bars.map { it.hour })
        assertEquals(listOf("20点", "21点"), report.today.bars.map { it.label })
        assertEquals(listOf(45, 75), report.today.bars.map { it.minutes })
        assertEquals(listOf("抖音", "微信"), report.today.entries.map { it.appName })
        assertEquals(88, report.today.entries.first().durationMinutes)
        assertEquals(4, report.today.entries.first().count)
        assertEquals("douyin", report.today.entries.first().iconKey)
        // apps[] 没有 hourlyMinutes，就没有这一列，不拿总时长去摊。
        assertTrue(report.today.entries.first().hourlyMinutes.isEmpty())

        // 最近10天 tab: one bar per returned day, total = sum of the window.
        assertEquals(3, report.recent.bars.size)
        assertEquals(150, report.recent.totalMinutes)
        assertEquals("今天", report.recent.bars.last().label)
        assertEquals(300, report.recent.entries.single().durationMinutes)
    }

    @Test
    fun heartbeatOnlyAppsDoNotAppearAsZeroMinuteRows() {
        val root = JSONObject()
            .put("date", "2026-09-18")
            .put("onlineMinutes", 0)
            .put("coverage", JSONObject().put("hasRecords", true))
            .put("hourly", JSONArray())
            .put("apps", JSONArray()
                // 微信 kept a push channel alive all night: bytes but no active time.
                .put(JSONObject().put("app", "微信").put("minutes", 0).put("sessions", 1))
                .put(JSONObject().put("app", "抖音").put("minutes", 12).put("sessions", 2)))

        val report = parseChildGuardUsageReport(root)
        assertEquals(listOf("抖音"), report.today.entries.map { it.appName })
        assertEquals(0, report.today.totalMinutes)
    }

    /** 没有 coverage 就是没统计过：不画 24 格假框架，也不写 0 分钟。 */
    @Test
    fun anEmptyReportInventsNeitherBarsNorMinutes() {
        val report = parseChildGuardUsageReport(JSONObject().put("source", "empty"))
        assertTrue(report.today.bars.isEmpty())
        assertTrue(report.today.entries.isEmpty())
        assertNull(report.today.totalMinutes)
        assertNull(report.recent.totalMinutes)
        assertTrue(report.recent.bars.isEmpty())
        assertFalse(report.stats.hasData)
        assertEquals(ChildAttentionState.UNKNOWN, report.stats.attention)
    }

    @Test
    fun unavailableUsageReportCannotOverwriteACachedDay() {
        val unavailable = parseChildGuardUsageReport(JSONObject()
            .put("source", "empty")
            .put("coverage", JSONObject().put("status", "unavailable").put("hasRecords", false)))
        assertTrue(unavailable.isUsageUnavailable())

        val quiet = parseChildGuardUsageReport(JSONObject()
            .put("source", "empty")
            .put("lastSampleAt", 1791154795L)
            .put("coverage", JSONObject().put("status", "no_record").put("hasRecords", false)))
        assertFalse(quiet.isUsageUnavailable())
    }

    @Test
    fun malformedUsageRowsAreSkippedRatherThanCrashing() {
        val root = JSONObject()
            .put("onlineMinutes", 30)
            .put("hourly", JSONArray().put(JSONObject().put("hour", 5).put("minutes", 30)).put(JSONObject().put("minutes", 1)))
            .put("apps", JSONArray().put(JSONObject().put("minutes", 5)).put(JSONObject().put("app", "百度").put("minutes", 5)))
        val report = parseChildGuardUsageReport(root)
        // 没有 hour 的那条小时记录被丢掉，而不是当成 0 点。
        assertEquals(30, report.today.bars.single().minutes)
        assertEquals(5, report.today.bars.single().hour)
        assertEquals(listOf("百度"), report.today.entries.map { it.appName })
    }

    /**
     * 「适用年龄」分级已按产品决策整体移除：官方那份来自锐捷云端应用目录，
     * 路由器本地目录没有真实数据源。这里有意的**没有**回归测试 ——
     * 移除是靠类型系统保证的（`SelectableAppItem` 不再有 `ageRating` 字段，
     * 想编造也编不出来），比运行时断言更强；`check_kotlin.py` 的
     * FORBIDDEN_IN_MAIN 另外禁掉 `ageRating` / `适用年龄` 字样防止回潮。
     */

    /** 移除年龄筛选后，分类原本的默认勾选行为不能被带坏。 */
    @Test
    fun catalogDefaultsStillSelectTheCuratedBaseline() {
        val categories = childInternetCatalogCategories()
        assertEquals(rdpiCatalogCategories.map { it.first }, categories.map { it.id })
        categories.forEach { category ->
            assertTrue("${category.id} should ship at least one app", category.apps.isNotEmpty())
        }
        assertEquals(setOf("education", "media", "tools"), categories.filter { it.enabled }.map { it.id }.toSet())
        // 条目 id 就是主特征编号：目录会随固件增删，只有编号在版本之间不会挪位置。
        val ids = categories.flatMap { it.apps }.map { it.id }
        assertEquals("app ids must be unique", ids.size, ids.toSet().size)
        categories.flatMap { it.apps }.forEach { app ->
            assertTrue("${app.name} needs a signature to enforce", app.rdpiIds.isNotEmpty())
            assertTrue("${app.id} must belong to ${app.name}", app.id in app.rdpiIds)
        }
    }

    /**
     * 离线设备在三个小时后刷新，历史时段必须一字不动。会动的只有时钟，所以这里
     * 直接封掉守护统计这条链路上的读钟/编造符号：`Calendar.getInstance().HOUR_OF_DAY`
     * 正是把 08:20-08:31 平移成 11:20-11:31 的那个锚点。
     * 倒计时和临时屏蔽截止时间用 `System.currentTimeMillis` 是另一回事，不在禁用之列。
     */
    @Test
    fun productionSourcesNeverRebuildHistoryFromTheWallClock() {
        val root = java.io.File("src/main/kotlin")
        org.junit.Assume.assumeTrue("Production sources are not next to this module", root.isDirectory)
        val forbidden = listOf(
            "deriveMockSessions",
            "buildDefaultDailyBars",
            "deriveAttentionEntries",
            "Calendar.getInstance",
            "HOUR_OF_DAY",
            "LocalTime.now()",
            "LocalDateTime.now()"
        )
        val hits = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name.startsWith("ChildInternet") }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    val token = forbidden.firstOrNull { line.contains(it) } ?: return@mapIndexedNotNull null
                    "${file.name}:${index + 1} $token -> ${line.trim()}"
                }
            }.toList()
        assertTrue(
            "时段只能来自 Hub 的真实分钟桶，不能用当前时间推算：\n" + hits.joinToString("\n"),
            hits.isEmpty()
        )
    }

    /** 缓存写入必须能跑过非空 store：`names()` 非 null 那条路曾经直接抛异常。 */
    @Test
    fun cachePruneKeepsTheWindowAndDropsExpiredDays() {
        val store = JSONObject()
            .put("router|aabbccddeeff|2026-09-01", "{}")
            .put("router|aabbccddeeff|2026-09-19", "{}")
            .put("router|aabbccddeeff|2026-09-20", "{}")
        val pruned = pruneChildGuardCache(store, "2026-09-20", 10)
        assertFalse(pruned.has("router|aabbccddeeff|2026-09-01"))
        assertTrue(pruned.has("router|aabbccddeeff|2026-09-19"))
        assertTrue(pruned.has("router|aabbccddeeff|2026-09-20"))
    }

    @Test
    fun cachePruneOnAnEmptyStoreIsANoOp() {
        assertEquals(0, pruneChildGuardCache(JSONObject(), "2026-09-20", 10).length())
    }

    /** 反代超时回的那一整页 HTML 曾经直接铺满屏幕顶部（真机截图 15:56）。 */
    @Test
    fun gatewayErrorPageNeverReachesTheScreen() {
        val html = "HTTP 502: <!DOCTYPE html>\n<html lang=\"zh\">\n<head><title>Lucky Warning</title></head>" +
            "<body><center><h1>502 Bad Gateway</h1></center></body></html>"
        val message = HubHttpException(502, html).userMessage()
        assertFalse(message.contains("<"))
        assertFalse(message.contains("Lucky"))
        assertFalse(message.contains("502"))
        assertEquals("Hub 网关无响应，路由器可能还在处理，稍后自动重试", message)
    }

    @Test
    fun statusTextWithoutTheTypedExceptionStillMaps() {
        assertEquals("Hub 网关无响应，路由器可能还在处理，稍后自动重试",
            IllegalStateException("HTTP 502: <html><body>Bad Gateway</body></html>").userMessage())
        assertEquals("身份凭证已失效，请重新连接 Hub", HubHttpException(401, "bad hook token").userMessage())
        assertEquals("无法连接 Hub，请检查网络",
            IllegalStateException("Failed to connect to hub.example.com").userMessage())
    }

    @Test
    fun hubSideChineseMessagesStayVerbatim() {
        assertEquals("儿童上网操作失败", IllegalStateException("儿童上网操作失败").userMessage())
        assertEquals("儿童守护请求失败", IllegalStateException("   ").userMessage())
    }

    /**
     * 202 不是失败，也不是数据。当成空计划解析会把屏幕上真实的那一屏擦掉，
     * 所以它必须是自己的异常类型，让调用方留着缓存再查一次。
     */
    @Test
    fun aPendingReadThrowsInsteadOfLookingLikeAnEmptyPlanList() {
        val api = ChildGuardHubApi({ _, _, _ ->
            JSONObject().put("ok", true).put("pending", true).put("commandId", "a".repeat(24))
        }, "default")
        val error = runCatching { api.plans("AABBCCDDEEFF00112233445566778899") }.exceptionOrNull()
        assertTrue(error is ChildGuardPendingException)
        assertEquals("a".repeat(24), (error as ChildGuardPendingException).commandId)
        // 同一条 202 走 runtime 也一样：不能回一份「没被禁网」的空状态。
        assertTrue(runCatching { api.runtime("AABBCCDDEEFF00112233445566778899") }
            .exceptionOrNull() is ChildGuardPendingException)
    }

    @Test
    fun overviewCarriesTheServerComputedSchedule() {
        val next = 1_800_000_000L
        val root = JSONObject().put("devices", JSONArray().put(JSONObject()
            .put("uid", "AABBCCDDEEFF00112233445566778899")
            .put("planCount", 2).put("schedule", "blocked")
            .put("blockedRange", JSONObject().put("start", "00:00").put("end", "17:00"))
            .put("nextChangeAtEpoch", next).put("minutesToChange", 139)))
        val schedule = parseChildGuardOverview(root).devices.single().schedule
        assertEquals("blocked", schedule.state)
        assertEquals(2, schedule.planCount)
        assertEquals(next, schedule.nextChangeAtEpoch)
        assertEquals("当前时段禁网，2 小时 19 分钟后允许上网",
            childGuardScheduleText(schedule, next - 139 * 60))
    }

    /** 「Hub 还没读过计划」不能显示成「不受限」，也不能显示成任何一句判断。 */
    @Test
    fun unknownScheduleSaysNothingAtAll() {
        assertEquals("", childGuardScheduleText(ChildGuardSchedule(), 0L))
        assertEquals("", childGuardScheduleText(ChildGuardSchedule(state = "unknown"), 0L))
        assertEquals("当前网络无限制",
            childGuardScheduleText(ChildGuardSchedule(state = "unrestricted"), 0L))
        assertEquals("允许上网 17:00–21:30", childGuardScheduleText(
            ChildGuardSchedule(state = "allowed", planCount = 1, currentStart = "17:00", currentEnd = "21:30"), 0L))
        assertEquals("部分应用可用 19:00–20:00", childGuardScheduleText(
            ChildGuardSchedule(state = "partial", currentStart = "19:00", currentEnd = "20:00"), 0L))
    }

    /** 缓存里那份旧总览的边界可能已经过了：这时只说「当前时段禁网」，不编倒计时。 */
    @Test
    fun aScheduleWhoseNextChangeAlreadyPassedDropsTheCountdown() {
        val stale = ChildGuardSchedule(state = "blocked", nextChangeAtEpoch = 1_000L, minutesToChange = 139)
        assertEquals("当前时段禁网", childGuardScheduleText(stale, 2_000L))
        assertEquals("当前时段禁网，3 小时后允许上网",
            childGuardScheduleText(ChildGuardSchedule(state = "blocked", nextChangeAtEpoch = 12_600L), 1_800L))
        assertEquals("当前时段禁网，3 小时 15 分钟后允许上网",
            childGuardScheduleText(ChildGuardSchedule(state = "blocked", nextChangeAtEpoch = 13_500L), 1_800L))
        // 两天以上报的是真实边界那一刻（北京时间 1970-01-03 08:00 是周六），不是「2 天」。
        val previousZone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone(SHANGHAI))
            assertEquals("当前时段禁网，本周周六 08:00后允许上网",
                childGuardScheduleText(ChildGuardSchedule(state = "blocked", nextChangeAtEpoch = 172_800L), 0L))
        } finally {
            TimeZone.setDefault(previousZone)
        }
    }

    /** 规则列表里「重复时间」那一列：全选说「每天」，其余按周一到周日列，不掺排序。 */
    @Test
    fun repeatLabelCoversEverydayAndPartialWeeks() {
        fun label(days: Set<Int>) = planRepeatLabel(DeviceGuardPlan(repeatDays = days))
        assertEquals("每天", label(setOf(1, 2, 3, 4, 5, 6, 7)))
        assertEquals("周一、周五", label(setOf(5, 1)))
        assertEquals("周日", label(setOf(7)))
        assertEquals("", label(emptySet()))
    }

    /** 真机 17:03 的那条：OkHttp 的自定义 DNS 一时解析不出 Hub 域名。 */
    @Test
    fun dnsBlipBecomesASentenceAndNotAnExceptionDump() {
        val dns = IllegalStateException(
            "com.labprobe.app.CustomDns@4f393b0 returned no addresses for lp.fixture.example.com")
        assertEquals("无法解析 Hub 域名，请检查手机网络或 DNS", dns.userMessage())
        assertTrue(dns.needsASilentRetry())
        assertTrue(ChildGuardPendingException("a".repeat(24)).needsASilentRetry())
        assertFalse(HubHttpException(401, "bad hook token").needsASilentRetry())
        assertFalse(IllegalStateException("invalid plan id").needsASilentRetry())
    }

    /**
     * 公网穿透回收空闲 keep-alive 连接后，OkHttp 复用旧连接会把下面这些英文
     * 原文直接抛上来。它们都属于「换条新连接就好」，不该弹红色横幅。
     */
    @Test
    fun recycledKeepAliveSocketIsASilentRetry() {
        for (raw in listOf(
            "unexpected end of stream on http://hub.example.com/",
            "Connection closed",
            "java.net.SocketException: Connection reset",
            "Broken pipe",
            "Software caused connection abort: socket write error",
            "java.io.EOFException",
        )) {
            val error = java.io.IOException(raw)
            assertTrue("应静默重试: $raw", error.isTransientHubLink())
            assertTrue("应静默重试: $raw", error.needsASilentRetry())
            assertEquals("和 Hub 的连接中断，路由器可能还在处理，稍后自动重试", error.userMessage())
        }
        assertFalse(java.io.IOException("HTTP 404 Not Found").needsASilentRetry())
        assertFalse(java.io.IOException("read timed out").isTransientHubLink())
    }

    /**
     * 「设备名经常变成一长串字符」= 名字被占位串挤掉后退成了 32 位 UID。
     * 名字只能是真的，或者是「未命名设备 · MAC 尾号」。
     */
    @Test
    fun aDeviceNameIsNeverTheUid() {
        val uid = "AABBCCDDEEFF00112233445566778899"
        val macs = setOf("da:1f:85:0c:19:fc")
        assertEquals("华为Mate60", childGuardDisplayName(listOf("受守护设备", "华为Mate60"), uid, macs))
        // 路由器这一轮只给了占位串：继承上一轮的真名字，不退回 UID。
        assertEquals("华为Mate60", childGuardDisplayName(listOf("", "华为Mate60"), uid, macs))
        assertEquals("未命名设备 · 19:FC", childGuardDisplayName(listOf("LabProbe 设备", ""), uid, macs))
        assertEquals("未命名设备", childGuardDisplayName(listOf(uid), uid, emptySet()))
        assertEquals("", childGuardRealName(listOf("受保护设备", uid), uid))
        assertEquals("t982_ar31a8", childGuardRealName(listOf("t982_ar31a8"), uid))
    }

    @Test
    fun overviewRowsPreferARealHostnameOverThePlaceholder() {
        val uid = "AABBCCDDEEFF00112233445566778899"
        val root = JSONObject().put("devices", JSONArray().put(JSONObject()
            .put("uid", uid).put("name", "LabProbe 设备").put("hostname", "printer-702F")
            .put("macs", JSONArray().put("da:1f:85:0c:19:fc"))))
        val row = parseChildGuardOverview(root).devices.single()
        assertEquals("printer-702F", row.name)
    }

    @Test
    fun aLivePassWindowCarriesItsOwnDeadline() {
        val uid = "AABBCCDDEEFF00112233445566778899"
        val root = JSONObject().put("devices", JSONArray().put(JSONObject()
            .put("uid", uid).put("name", "小明平板")
            .put("blocked", false).put("blockedUntilEpoch", 1_789_862_400L)
            .put("passUntilEpoch", 1_789_866_000L)))
        val row = parseChildGuardOverview(root).devices.single()
        assertEquals(1_789_866_000L, row.passUntilEpoch)
        assertEquals(1_789_866_000L, row.summary.passUntilEpoch)
        // 放行期间 Hub 已经把「此刻能不能上网」算成 blocked=false；界面不许再拿
        // block 自己反推一遍，否则会出现放行中显示「已禁网」。
        assertEquals(GuardStatus.UNRESTRICTED, row.summary.status)

        val runtime = parseChildGuardRuntime(JSONObject().put("data", JSONObject()
            .put("runtime", JSONObject().put("blocked", false)
                .put("blockedUntilEpoch", 0L).put("passUntilEpoch", 1_789_866_000L))), uid)
        assertEquals(1_789_866_000L, runtime.passUntilEpoch)
    }

    /**
     * 图标映射里出现的每个 key 都必须在 APK assets 里带着图。缺图不会报错，只会
     * 悄悄显示成未识别图标 —— 以前还会去第三方 CDN 拿一张，于是出现过「腾讯会议」
     * 显示今日头条的 logo。这条测试把这一整类问题钉死在源码层。
     */
    @Test
    fun everyMappedIconKeyShipsBundledArtwork() {
        val source = java.io.File("src/main/kotlin/com/labprobe/app/ChildInternetRepository.kt")
        val assets = java.io.File("src/main/assets/appicons")
        assertTrue("找不到图标映射源码：${source.absolutePath}", source.exists())
        assertTrue("找不到内置图标目录：${assets.absolutePath}", assets.exists())
        assertTrue("未识别应用图标必须内置", java.io.File(assets, "unknown.png").exists())

        val body = source.readText()
            .substringAfter("private fun dashboardIconKey")
            .substringBefore("\n}")
        val keys = Regex("""->\s*"([a-z0-9][a-z0-9-]*)"""")
            .findAll(body)
            .map { it.groupValues[1] }
            .toSet() - "missing"
        assertTrue("映射表为空，八成是函数名或结构变了", keys.size > 50)

        val bare = keys.filter { !java.io.File(assets, "$it.png").exists() }.sorted()
        assertTrue("这些图标 key 没有内置图，只会显示未识别图标：$bare", bare.isEmpty())
    }
}
