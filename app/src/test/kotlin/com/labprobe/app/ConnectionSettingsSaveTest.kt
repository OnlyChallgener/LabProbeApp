package com.labprobe.app

import android.content.Context
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.security.Key
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.Security
import java.security.cert.Certificate
import java.util.Collections
import java.util.Date
import java.util.concurrent.*
import javax.crypto.spec.SecretKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ConnectionSettingsSaveTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var prefs: AppPrefs
    private val id = "local_save_test"
    @Before fun setup() {
        Security.addProvider(object : Provider("LabProbeTestKeys", 1.0, "Test-only Android token key") {
            init { put("KeyStore.AndroidKeyStore", ConnectionTestKeyStore::class.java.name) }
        })
        RouterWorkspaceStore.resetActive()
        context.getSharedPreferences("labprobe", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("labprobe_workspaces", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(routerWorkspacePreferencesName(id, ""), Context.MODE_PRIVATE)
            .edit().clear().putString("token", "test-token").commit()
        prefs = AppPrefs(context, id)
        prefs.hub = "http://100.66.1.4:58443"
    }

    @After fun removeTestKeyProvider() {
        Security.removeProvider("LabProbeTestKeys")
    }

    @Test fun offlineSaveSurvivesNewPageAndDoesNotChangeOtherRouter() {
        val other = AppPrefs(context, "local_other_save_test")
        other.hub = "http://100.66.1.4:58444"
        prefs.saveConnectionSettings("http://192.168.5.46:58443", "test-token", "223.5.5.5", "",
            RouterConfigUpdate("BE72", "admin", "http://192.168.5.1", "test-password"), "BE72")
        val reopened = AppPrefs(context, id)
        assertEquals("http://192.168.5.46:58443", reopened.hub)
        assertEquals("http://192.168.5.1", reopened.routerLanUrl)
        assertEquals("test-password", reopened.routerPassword)
        assertTrue(reopened.pendingHubIdentity)
        assertTrue(reopened.pendingRouterSettings)
        assertEquals("http://100.66.1.4:58444", other.hub)
    }

    @Test fun defaultWorkspaceKeepsChannelFromFullHubAddress() {
        context.getSharedPreferences("labprobe", Context.MODE_PRIVATE).edit()
            .putString("hub", "http://192.168.5.46:58443")
            .putString("router_hub_id_v1", "be72")
            .commit()
        val reopened = AppPrefs(context, DEFAULT_ROUTER_WORKSPACE_ID)
        assertEquals("http://192.168.5.46:58443", reopened.hubRoot)
        assertEquals("be72", reopened.routerHubId)
        assertEquals("http://192.168.5.46:58443/r/be72", reopened.hub)
    }

    @Test fun routeIdRewiresTheCardOntoItsChannel() {
        // 合并前端的根路径说不出要哪一台路由器，网关会直接 400。填了标识就必须真的带上
        // /r/<id>，否则这台卡片永远连不上 —— 用户看到的正是"一直连接待恢复"。
        prefs.saveConnectionSettings("http://192.168.5.46:58453", "test-token", "223.5.5.5", "BE50",
            null, "BE50")
        assertEquals("http://192.168.5.46:58453/r/be50", AppPrefs(context, id).hub)
    }

    @Test fun savingAFullAddressKeepsTheChannelWhenTheRouteFieldIsBlank() {
        prefs.saveConnectionSettings("http://127.0.0.1:58443/r/BE72/", "test-token", "", "", null, "BE72")
        assertEquals("be72", AppPrefs(context, id).routerHubId)
        assertEquals("http://127.0.0.1:58443/r/be72", AppPrefs(context, id).hub)
    }

    @Test fun defaultWorkspaceReopensAnExplicitChannel() {
        AppPrefs(context).saveConnectionSettings("http://127.0.0.1:58443/r/BE72", "test-token", "", "", null, "BE72")
        val reopened = AppPrefs(context)
        assertEquals("http://127.0.0.1:58443", reopened.hubRoot)
        assertEquals("be72", reopened.routerHubId)
        assertEquals("http://127.0.0.1:58443/r/be72", reopened.hub)
    }

    @Test fun conflictingExplicitChannelsAreRejectedWithoutChangingTheConnection() {
        val before = prefs.hub
        assertThrows(IllegalArgumentException::class.java) {
            prefs.saveConnectionSettings("http://127.0.0.1:58443/r/be72", "test-token", "", "be50", null, "BE72")
        }
        assertEquals(before, prefs.hub)
    }

    @Test fun resavingTheShownAddressNeitherStacksTheChannelNorLooksLikeAChange() {
        prefs.saveConnectionSettings("http://192.168.5.46:58453", "test-token", "223.5.5.5", "be50", null, "BE50")
        val reopened = AppPrefs(context, id)
        reopened.pendingHubIdentity = false
        reopened.saveConnectionSettings(reopened.hub, "test-token", "223.5.5.5", "be50", null, "BE50")
        val saved = AppPrefs(context, id)
        assertEquals("http://192.168.5.46:58453/r/be50", saved.hub)
        assertFalse("照显示的原样再保存一次不该被判成连接变更", saved.pendingHubIdentity)
    }

    @Test fun clearingTheRouteIdDropsTheChannelBackToTheRoot() {
        prefs.saveConnectionSettings("http://192.168.5.46:58453", "test-token", "223.5.5.5", "be50", null, "BE50")
        val withChannel = AppPrefs(context, id)
        withChannel.saveConnectionSettings(hubChannelRoot(withChannel.hub), "test-token", "223.5.5.5", "", null, "BE50")
        assertEquals("http://192.168.5.46:58453", AppPrefs(context, id).hub)
    }

    @Test fun pendingIdentityBlocksWritesBeforeOpeningANetworkConnection() {        prefs.pendingHubIdentity = true
        assertThrows(java.io.IOException::class.java) {
            HubApi(prefs).requestText("/api/router/child-guard/devices/uid", "DELETE")
        }
    }

    @Test fun pendingIdentityAllowsRegistryReadButStillBlocksRouterWrites() {
        prefs.pendingHubIdentity = true
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/routers") { exchange ->
            val body = "{\"routers\":[]}".toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
            exchange.close()
        }
        server.start()
        try {
            prefs.hub = "http://127.0.0.1:${server.address.port}"
            val api = HubApi(prefs)
            assertEquals(0, api.requestJson("/api/routers").optJSONArray("routers")?.length())
            assertThrows(java.io.IOException::class.java) {
                api.requestText("/api/router/child-guard/devices/uid", "DELETE")
            }
        } finally {
            server.stop(0)
        }
    }

    private val registry = """
        {"ok":true,"defaultRouterId":"be50","routers":[
          {"routerId":"be50","basePath":"/r/be50","serialNumber":"DEMO-50"},
          {"routerId":"be72","basePath":"/r/be72","serialNumber":"DEMO-72"}
        ]}
    """.trimIndent()

    private fun withPendingHub(
        route: String = "",
        reply: (String) -> Pair<Int, String>,
        verify: (AppPrefs, AppState, List<String>) -> Unit,
    ) {
        val requests = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val path = exchange.requestURI.path
            requests += "${exchange.requestMethod} $path"
            val (status, body) = if (exchange.requestHeaders.getFirst("Authorization") == "Bearer test-token")
                reply(path) else 401 to "{}"
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val default = AppPrefs(context)
        default.saveConnectionSettings("http://127.0.0.1:${server.address.port}$route", "test-token", "", "", null, "BE72")
        val state = AppState(default, context)
        try {
            verify(default, state, requests)
        } finally {
            state.close()
            server.stop(0)
        }
    }

    @Test fun pendingRecoversTheKnownWorkerInsteadOfTheGatewayDefault() = withPendingHub(
        reply = { path ->
            when (path) {
                "/api/router/config" -> 400 to """{"ok":false,"error":"multi_router_path_required"}"""
                "/api/routers" -> 200 to registry
                "/r/be72/api/router/config" -> 200 to """{"ok":true,"name":"BE72","routerId":"be72"}"""
                else -> 404 to "{}"
            }
        },
    ) { prefs, state, requests ->
        prefs.cacheRouterDashboard = """{"details":{"identity":{"serialNumber":"DEMO-72"}}}"""
        assertThrows(java.io.IOException::class.java) { HubApi(prefs).requestText("/api/routers", "POST") }
        assertTrue(runBlocking { state.ensureHubIdentity() })
        assertFalse(prefs.pendingHubIdentity)
        assertEquals("be72", AppPrefs(context).routerHubId)
        assertEquals("be72", prefs.hubServerRouterId)
        assertEquals(listOf("GET /api/router/config", "GET /api/routers", "GET /r/be72/api/router/config"), requests.toList())
    }

    @Test fun pendingDoesNotGuessWhichOfSeveralWorkersToUse() = withPendingHub(
        reply = { path ->
            if (path == "/api/routers") 200 to registry
            else 400 to """{"ok":false,"error":"multi_router_path_required"}"""
        },
    ) { prefs, state, requests ->
        RouterWorkspaceStore.recordServerDefault(context, prefs.hubRoot, "be50")
        RouterWorkspaceStore.cacheList(context, prefs.hubRoot, JSONObject(registry))
        assertTrue(prefs.hub.endsWith("/r/be50"))
        assertFalse(runBlocking { state.ensureHubIdentity() })
        assertTrue(prefs.pendingHubIdentity)
        assertEquals("", prefs.routerHubId)
        assertEquals(listOf("GET /api/router/config", "GET /api/routers"), requests.toList())
    }

    @Test fun savedGatewayRootRecoversTheKnownRouterWithoutResaving() = withPendingHub(
        reply = { path ->
            when (path) {
                "/api/router/config" -> 400 to """{"ok":false,"error":"multi_router_path_required"}"""
                "/api/routers" -> 200 to registry
                "/r/be72/api/router/config" -> 200 to """{"ok":true,"name":"BE72","routerId":"be72"}"""
                else -> 404 to "{}"
            }
        },
    ) { prefs, state, requests ->
        prefs.cacheRouterDashboard = """{"details":{"identity":{"serialNumber":"DEMO-72"}}}"""
        prefs.pendingHubIdentity = false
        assertTrue(runBlocking { state.ensureHubIdentity() })
        assertEquals("be72", prefs.routerHubId)
        assertTrue(runBlocking { state.ensureHubIdentity() })
        assertEquals(listOf("GET /api/router/config", "GET /api/routers", "GET /r/be72/api/router/config"), requests.toList())
    }

    @Test fun pendingRejectsAWorkerThatReportsTheWrongRouterId() = withPendingHub(
        route = "/r/be72",
        reply = { 200 to """{"ok":true,"name":"BE72","routerId":"be50"}""" },
    ) { prefs, state, requests ->
        assertFalse(runBlocking { state.ensureHubIdentity() })
        assertTrue(prefs.pendingHubIdentity)
        assertEquals(listOf("GET /r/be72/api/router/config"), requests.toList())
    }

    @Test fun pendingLegacyHubStillVerifiesAtTheRootWithoutARegistry() = withPendingHub(
        reply = { path ->
            if (path == "/api/router/config") 200 to """{"ok":true,"name":"BE72"}""" else 404 to "{}"
        },
    ) { prefs, state, requests ->
        assertTrue(runBlocking { state.ensureHubIdentity() })
        assertFalse(prefs.pendingHubIdentity)
        assertEquals(listOf("GET /api/router/config"), requests.toList())
    }

    @Test fun addressChangeCancelsInFlightReadAndRejectsLateResponse() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            entered.countDown()
            release.await(3, TimeUnit.SECONDS)
            runCatching {
                val body = "{\"old\":true}".toByteArray()
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            exchange.close()
        }
        server.start()
        try {
            prefs.hub = "http://127.0.0.1:${server.address.port}"
            val api = HubApi(prefs)
            val pending = executor.submit<Throwable?> { runCatching { api.requestText("/slow") }.exceptionOrNull() }
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            prefs.saveConnectionSettings("http://192.168.5.46:58443", "test-token", "223.5.5.5", "", null, "BE72")
            assertTrue(pending.get(2, TimeUnit.SECONDS) is CancellationException)
        } finally { release.countDown(); server.stop(0); executor.shutdownNow() }
    }

    @Test fun transportTimeoutIsNotMistakenForAnExplicitConnectionSwitch() {
        val client = OkHttpClient()
        val call = client.newCall(okhttp3.Request.Builder().url("http://localhost/").build())
        val key = HubConnectionRequests.key(id, "timeout", "test")
        HubConnectionRequests.register(key, HubConnectionRequests.generation(key), call)
        call.cancel()
        assertFalse(HubConnectionRequests.wasCancelled(call))
        HubConnectionRequests.cancel(key, invalidate = false)
        assertTrue(HubConnectionRequests.wasCancelled(call))
        HubConnectionRequests.remove(key, call)
    }

    @Test fun blankTokenKeepsTheKeyThatIsAlreadyStored() {
        // Moving a standalone Hub entry onto the merged front changes the workspace
        // identity, not the secret. Clearing the field must not lose the key.
        prefs.saveConnectionSettings("http://100.66.1.4:58443", "   ", "223.5.5.5", "be50", null, "BE50")
        val reopened = AppPrefs(context, id)
        assertEquals("test-token", reopened.token)
        assertEquals("be50", reopened.routerHubId)
        assertEquals("http://100.66.1.4:58443/r/be50", reopened.hub)
    }
}

/** Supplies a JVM AES key for Robolectric. The App's encrypted token path still runs. */
class ConnectionTestKeyStore : KeyStoreSpi() {
    override fun engineGetKey(alias: String?, password: CharArray?): Key = SecretKeySpec(ByteArray(16), "AES")
    override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit
    override fun engineGetCertificateChain(alias: String?): Array<Certificate>? = null
    override fun engineGetCertificate(alias: String?): Certificate? = null
    override fun engineGetCreationDate(alias: String?): Date? = null
    override fun engineSetKeyEntry(alias: String?, key: Key?, password: CharArray?, chain: Array<out Certificate>?) = error("Unsupported in test")
    override fun engineSetKeyEntry(alias: String?, key: ByteArray?, chain: Array<out Certificate>?) = error("Unsupported in test")
    override fun engineSetCertificateEntry(alias: String?, cert: Certificate?) = error("Unsupported in test")
    override fun engineDeleteEntry(alias: String?) = error("Unsupported in test")
    override fun engineAliases() = Collections.emptyEnumeration<String>()
    override fun engineContainsAlias(alias: String?) = false
    override fun engineSize() = 0
    override fun engineIsKeyEntry(alias: String?) = false
    override fun engineIsCertificateEntry(alias: String?) = false
    override fun engineGetCertificateAlias(cert: Certificate?): String? = null
    override fun engineStore(stream: OutputStream?, password: CharArray?) = error("Unsupported in test")
}
