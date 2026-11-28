
package com.labprobe.app

import android.content.Context
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RouterCapabilityWorkspaceTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun prefs(id: String, hub: String): AppPrefs = AppPrefs(context, id).apply {
        this.hub = hub
        context.getSharedPreferences(routerWorkspacePreferencesName(id, hubRoot), Context.MODE_PRIVATE)
            .edit().putString("token", "fixture-token").commit()
    }

    @Test
    fun warmsOnlyFromTheSelectedWorkspacesPersistedSnapshot() {
        val hub = "http://127.0.0.1:21485"
        val first = prefs("local_capability_first", hub)
        first.saveRouterCapabilities(first.routerCapabilitiesFingerprint(),
            RouterCapabilities(configured = true, firewall = true))
        val firstRepo = RouterRepository(first)
        val secondRepo = RouterRepository(prefs("local_capability_second", hub))
        try {
            assertTrue(firstRepo.capabilities.value.value?.firewall == true)
            assertNull(secondRepo.capabilities.value.value)
        } finally {
            firstRepo.close()
            secondRepo.close()
        }
    }

    @Test
    fun statusAndFirmwareFramesUpdateCapabilitiesWithoutASecondRequest() = runBlocking {
        val statusCalls = AtomicInteger()
        val capabilityCalls = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/api/router/status") { exchange ->
                val status = JSONObject().put("state", "ready").put("connected", true)
                if (statusCalls.getAndIncrement() == 0) {
                    status.put("routerCapabilities", envelope("2", false)).put("routerCapabilitiesAt", 150)
                }
                val body = status.toString().toByteArray()
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            createContext("/api/router/capabilities") { exchange ->
                capabilityCalls.incrementAndGet()
                exchange.sendResponseHeaders(503, -1)
                exchange.close()
            }
            start()
        }
        try {
            val prefs = prefs("local_capability_live", "http://127.0.0.1:" + server.address.port)
            prefs.saveRouterCapabilities(prefs.routerCapabilitiesFingerprint(),
                RouterCapabilities(configured = true, firewall = true))
            val repo = RouterRepository(prefs)
            try {
                repo.refreshStatus(force = true)
                assertEquals(false, repo.capabilities.value.value?.firewall)
                assertEquals("2", repo.capabilities.value.value?.firmwareVersion)
                repo.acceptConfigRealtime(frame(envelope("1", true), timestamp = 100))
                assertEquals(0, capabilityCalls.get())
                repo.refreshStatus(force = true)
                assertFalse(repo.capabilities.value.value!!.firewall)

                repo.acceptConfigRealtime(frame(envelope("3", true), timestamp = 200))
                withTimeout(3000) {
                    while (repo.capabilities.value.value?.firewall != true) delay(10)
                }
                repo.acceptConfigRealtime(frame(envelope("2", false), timestamp = 180))
                repo.acceptConfigRealtime(frame(JSONObject().put("configured", true), timestamp = 300))
                repo.refreshCapabilities()
                delay(100)
                assertTrue(repo.capabilities.value.value!!.firewall)
                assertEquals("3", repo.capabilities.value.value?.firmwareVersion)
                assertEquals("3", prefs.loadRouterCapabilities(prefs.routerCapabilitiesFingerprint())?.firmwareVersion)
                assertEquals(0, capabilityCalls.get())
            } finally {
                repo.close()
            }
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun delayedStatusCannotOverwriteANewerFirmwareFrame() = runBlocking {
        val statusRequested = CountDownLatch(1)
        val releaseStatus = CountDownLatch(1)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/api/router/status") { exchange ->
                statusRequested.countDown()
                releaseStatus.await(3, TimeUnit.SECONDS)
                val body = JSONObject().put("state", "ready").put("connected", true)
                    .put("routerCapabilities", envelope("1", false)).put("routerCapabilitiesAt", 100)
                    .toString().toByteArray()
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            start()
        }
        val prefs = prefs("local_capability_delayed", "http://127.0.0.1:" + server.address.port)
        val repo = RouterRepository(prefs)
        try {
            val pendingStatus = async { repo.refreshStatus(force = true) }
            assertTrue(withContext(Dispatchers.IO) { statusRequested.await(2, TimeUnit.SECONDS) })
            repo.acceptConfigRealtime(frame(envelope("2", true), timestamp = 200))
            withTimeout(3000) {
                while (repo.capabilities.value.value?.firmwareVersion != "2") delay(10)
            }
            releaseStatus.countDown()
            pendingStatus.await()
            assertEquals("2", repo.capabilities.value.value?.firmwareVersion)
            assertTrue(repo.capabilities.value.value!!.firewall)
        } finally {
            releaseStatus.countDown()
            repo.close()
            server.stop(0)
        }
    }

    @Test
    fun oldHubFallbackKeepsItsLastResultOnAnIncompleteResponse() = runBlocking {
        val calls = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/api/router/status") { exchange ->
                val body = """{"state":"recovering","sessionConnected":false}""".toByteArray()
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            createContext("/api/router/capabilities") { exchange ->
                val response = if (calls.getAndIncrement() == 0) {
                    envelope("1", true).apply { remove("routerFirmware") }
                } else JSONObject().put("configured", true).put("features", JSONObject().put("upnp", true))
                val body = response.toString().toByteArray()
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            start()
        }
        val prefs = prefs("local_capability_legacy", "http://127.0.0.1:" + server.address.port)
        val repo = RouterRepository(prefs)
        try {
            repo.refreshStatus(force = true)
            repo.refreshCapabilities()
            assertTrue(repo.capabilities.value.value!!.firewall)
            repo.refreshCapabilities()
            assertEquals(1, calls.get())
            repo.refreshCapabilities(force = true)
            assertTrue(repo.capabilities.value.value!!.firewall)
            assertTrue(repo.capabilities.value.stale)
            assertEquals(2, calls.get())
        } finally {
            repo.close()
            server.stop(0)
        }
    }

    private fun envelope(version: String, firewall: Boolean) = JSONObject()
        .put("configured", true)
        .put("routerFirmware", JSONObject().put("serialNumber", "FIXTURE-SN").put("version", version))
        .put("features", JSONObject().apply {
            for (name in listOf("dashboard", "devices", "nativePortMapping", "upnp", "ddns", "diagnostic")) {
                put(name, true)
            }
            put("firewall", firewall)
        })

    private fun frame(data: JSONObject, timestamp: Long) = JSONObject()
        .put("resource", "routerCapabilities").put("data", data).put("timestamp", timestamp).toString()
}
