package com.labprobe.app

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.labprobe.app.feature.router.ipv6.Ipv6Screen
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
class Ipv6WanSelectionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun secondaryWanLoadsItsOwnStatusAndConfig() {
        val workspaceId = "ipv6-dual-wan"
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/r/$workspaceId/api/router/ipv6/config") { request ->
            request.respond("""
                {"ok":true,"data":{"wan":{"wanId":"wan","proto":"dhcpv6"},"wans":[
                    {"wanId":"wan","proto":"dhcpv6"},{"wanId":"wan1","proto":"relay","ifname":"@wan1"}
                ],"lan":{}}}
            """.trimIndent())
        }
        server.createContext("/r/$workspaceId/api/router/ipv6/status") { request ->
            val secondary = request.requestURI.query == "wanId=wan1"
            val id = if (secondary) "wan1" else "wan"
            val address = if (secondary) "2001:db8:2::1" else "2001:db8:1::1"
            request.respond("""{"ok":true,"data":{"wanId":"$id","address":"$address","connected":true}}""")
        }
        server.start()
        try {
            val context = RuntimeEnvironment.getApplication()
            val hub = "http://127.0.0.1:${server.address.port}"
            RouterWorkspaceStore.resetActive()
            RouterWorkspaceStore.bindHubRoot(context, workspaceId, hub)
            RouterWorkspaceStore.activate(context, hub, workspaceId)
            context.getSharedPreferences(routerWorkspacePreferencesName(workspaceId, hub), Context.MODE_PRIVATE)
                .edit().putString("token", "fixture-token").commit()
            val prefs = AppPrefs(context, workspaceId)
            compose.setContent { MaterialTheme { Ipv6Screen(prefs, onBack = {}) } }
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("2001:db8:1::1").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("WAN1").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("2001:db8:2::1").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("WAN1 IPv6").assertExists()
            compose.onNodeWithText("2001:db8:1::1").assertDoesNotExist()
        } finally {
            RouterWorkspaceStore.resetActive()
            server.stop(0)
        }
    }

    private fun HttpExchange.respond(body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        responseHeaders.set("Content-Type", "application/json")
        sendResponseHeaders(200, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }
}
