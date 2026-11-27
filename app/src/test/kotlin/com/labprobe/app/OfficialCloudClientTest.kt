package com.labprobe.app

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficialCloudClientTest {
    @Test
    fun cloudClientUsesFixedHttpsOriginAndNeverFollowsRedirects() {
        var capturedUrl = ""
        var capturedAuthorization = ""
        val http = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor { chain ->
            val request = chain.request()
            capturedUrl = request.url.toString()
            capturedAuthorization = request.header("Authorization").orEmpty()
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("""{"code":"0","data":{"token":"cloud-token","expireTime":1893456000000}}""".toResponseBody())
                .build()
        }.build()
        val client = OfficialCloudClient(http)

        val session = client.login("owner@example.com", "password")

        assertEquals("https://shinyaapp.ruijie.com.cn/api/v1/base/homeUser/accountPasswordLogin", capturedUrl)
        assertEquals("", capturedAuthorization)
        assertEquals("cloud-token", session.token)
        assertFalse(http.followRedirects)
        assertFalse(http.followSslRedirects)
        assertTrue(session.expireTime > 0L)
    }

    @Test
    fun bindingMetadataAlwaysContainsPositiveBindingVersion() {
        val json = OfficialCloudBinding(
            serial = "SN72",
            projectId = "p72",
            projectName = "Home",
            createTime = "2026-01-01 00:00:00",
            meshSerials = listOf("SN72"),
            bindingVersion = 7,
        ).toJson()

        assertEquals(7, json.getInt("bindingVersion"))
        assertTrue(json.getInt("bindingVersion") > 0)
    }

    @Test
    fun loginClassifiesOnlyKnownCredentialCodesAsAccountOrPasswordErrors() {
        val credentials = cloudClient("""{"code":"401","msg":"rejected"}""")
        val credentialError = assertThrows(OfficialCloudException::class.java) {
            credentials.login("owner@example.com", "wrong")
        }
        assertEquals("official_credentials_invalid", credentialError.code)
        assertTrue(credentialError.message.orEmpty().contains("账号或密码错误"))

        val service = cloudClient("""{"code":"418","msg":"unknown"}""")
        val serviceError = assertThrows(OfficialCloudException::class.java) {
            service.login("owner@example.com", "wrong")
        }
        assertEquals("official_service_error", serviceError.code)
        assertFalse(serviceError.message.orEmpty().contains("密码错误"))

        val expired = cloudClient("""{"code":"401","msg":"expired"}""")
        val expiredError = assertThrows(OfficialCloudException::class.java) {
            expired.projects(OfficialCloudSession("owner", "token", 1893456000000L))
        }
        assertEquals("official_auth_required", expiredError.code)
    }

    @Test
    fun missingOrInvalidExpiryIsNeverFabricated() {
        val missing = cloudClient("""{"code":"0","data":{"token":"cloud-token"}}""")
        val missingError = assertThrows(OfficialCloudException::class.java) {
            missing.login("owner@example.com", "password")
        }
        assertEquals("official_expiry_unknown", missingError.code)

        val invalid = cloudClient("""{"code":"0","data":{"token":"cloud-token","expireTime":"not-a-time"}}""")
        val invalidError = assertThrows(OfficialCloudException::class.java) {
            invalid.login("owner@example.com", "password")
        }
        assertEquals("official_response_invalid", invalidError.code)
    }

    @Test
    fun refreshWithoutKnownExpiryDoesNotInventOne() {
        val client = cloudClient("""{"code":"0","data":{"token":"rotated-token"}}""")

        val error = assertThrows(OfficialCloudException::class.java) {
            client.refresh(OfficialCloudSession("owner", "old-token", 0L))
        }

        assertEquals("official_expiry_unknown", error.code)
    }

    @Test
    fun discoverBindingSkipsMalformedUnrelatedProjectAndKeepsMismatchDistinct() {
        val client = cloudClient(
            """{"code":"0","data":{"dataList":[{"buildingId":"bad","name":"Broken"},{"buildingId":"good","name":"Home"}]}}""",
            """{"code":"0","data":{"mainAp":"OTHER"}}""",
            """{"code":"0","data":{"mainAp":"SN72","apList":[{"sn":"SN72","createTime":"2026-01-01 00:00:00"}]}}""",
            """{"code":"0","data":{"rows":[]}}""",
        )

        val binding = client.discoverBinding(OfficialCloudSession("owner", "token", 1893456000000L), "SN72")

        assertEquals("good", binding.projectId)
        assertEquals(1, binding.bindingVersion)

        val mismatch = cloudClient(
            """{"code":"0","data":{"dataList":[{"buildingId":"good","name":"Home"}]}}""",
            """{"code":"0","data":{"mainAp":"OTHER","apList":[{"sn":"OTHER","createTime":"2026-01-01 00:00:00"}]}}""",
        )
        val mismatchError = assertThrows(OfficialCloudException::class.java) {
            mismatch.discoverBinding(OfficialCloudSession("owner", "token", 1893456000000L), "SN72")
        }
        assertEquals("official_router_mismatch", mismatchError.code)

        val empty = cloudClient("""{"code":"0","data":{"dataList":[]}}""")
        val emptyError = assertThrows(OfficialCloudException::class.java) {
            empty.discoverBinding(OfficialCloudSession("owner", "token", 1893456000000L), "SN72")
        }
        assertEquals("official_router_mismatch", emptyError.code)
    }

    @Test
    fun discoverBindingKeepsOfficialServiceFailuresDistinctFromRouterMismatch() {
        val client = cloudClient(
            """{"code":"0","data":{"dataList":[{"buildingId":"good","name":"Home"}]}}""",
            """{"code":"500","msg":"unavailable"}""",
        )

        val error = assertThrows(OfficialCloudException::class.java) {
            client.discoverBinding(OfficialCloudSession("owner", "token", 1893456000000L), "SN72")
        }

        assertEquals("official_unavailable", error.code)
    }

    @Test
    fun discoverBindingFailsWhenAllProjectsAreUnreadableOrOnlyTargetIsMalformed() {
        val allUnreadable = cloudClient(
            """{"code":"0","data":{"dataList":[{"buildingId":"bad","name":"Broken"}]}}""",
            """{"code":"0","data":{"mainAp":"OTHER"}}""",
        )
        val unreadableError = assertThrows(OfficialCloudException::class.java) {
            allUnreadable.discoverBinding(OfficialCloudSession("owner", "token", 1893456000000L), "SN72")
        }
        assertEquals("official_response_invalid", unreadableError.code)

        val targetMalformed = cloudClient(
            """{"code":"0","data":{"dataList":[{"buildingId":"target","name":"Home"}]}}""",
            """{"code":"0","data":{"mainAp":"SN72"}}""",
        )
        val targetError = assertThrows(OfficialCloudException::class.java) {
            targetMalformed.discoverBinding(OfficialCloudSession("owner", "token", 1893456000000L), "SN72")
        }
        assertEquals("official_response_invalid", targetError.code)
    }

    private fun cloudClient(vararg bodies: String): OfficialCloudClient {
        var index = 0
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val body = bodies.getOrElse(index) { error("unexpected request ${request.url}") }
            index++
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody())
                .build()
        }.build()
        return OfficialCloudClient(http)
    }
}
