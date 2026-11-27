package com.labprobe.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class DeviceSmartCardTest {
    @get:Rule val compose = createComposeRule()

    @Test fun longOfflineDeviceNameWrapsAndRemovalRemainsReachable() {
        val context = RuntimeEnvironment.getApplication()
        val state = AppState(AppPrefs(context, "device-card-test"), context)
        val name = "Office network storage and workstation backup device in room 201"
        val device = DeviceItem(
            name = name, mac = "02:00:00:00:00:01", online = false, ip = "192.0.2.1",
            ssid = "", band = "", rssi = "", rxrate = "", onlineSince = "", offlineAt = "",
            onlineDurationText = "", lastSeenAt = ""
        )
        var removals = 0
        try {
            compose.setContent { DeviceSmartCard(state, device, onDelete = { removals++ }) }

            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(name, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(2, layouts.single().lineCount)
            compose.onNodeWithText("离线", useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithContentDescription("编辑设备").assertIsDisplayed()
            compose.onNodeWithContentDescription("移除离线设备").performClick()
            compose.runOnIdle { assertEquals(1, removals) }
        } finally {
            state.close()
        }
    }
}
