package com.labprobe.app

import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotSame
import org.junit.Test

class RouterSlowDataCacheTest {
    @Test
    fun slowSettingsSnapshotsAreScopedToHubTokenAndWorkspace() {
        val first = RouterSlowDataCache.forScope("http://hub-a:58443", "token-a", "router-a")
        val second = RouterSlowDataCache.forScope("http://hub-b:58444", "token-b", "router-a")
        first.upnpState = UpnpState(enabled = true)

        assertNotSame(first, second)
        assertNull(second.upnpState)
        val otherWorkspace = RouterSlowDataCache.forScope("http://hub-a:58443", "token-a", "router-b")
        assertNull(otherWorkspace.upnpState)
        assertSame(first, RouterSlowDataCache.forScope("http://hub-a:58443/", "token-a", "router-a"))
    }
}
