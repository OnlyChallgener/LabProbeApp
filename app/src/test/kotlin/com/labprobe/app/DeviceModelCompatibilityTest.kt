package com.labprobe.app

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DeviceModelCompatibilityTest {
    private val mac = "02:00:00:00:00:11"

    private fun device(fields: String): DeviceItem =
        parseDeviceArray("""[{"mac":"$mac","name":"device-01","ip":"192.0.2.11",$fields}]""").single()

    @Test fun recognizedModelUsesExistingTypesAndIcons() {
        for ((model, type) in listOf(
            "MiAiSoundbox-LX04" to "speaker",
            "SM-R940" to "watch",
            "ONVIF Camera" to "camera",
            "NAS" to "nas"
        )) {
            val profile = inferDeviceProfile(device(""""devModel":"$model""""))
            assertEquals(model, type, profile.type)
            assertEquals(deviceTypeById(type).iconKey, profile.iconKey)
        }
        val watch = device(""""devModel":"SM-R940"""")
        assertFalse(isDeviceUsableForPublicEndpoint(watch))
        assertFalse(inferDeviceProfile(watch).wolCandidate)
    }

    @Test fun oldHubAliasesAndRawPayloadRemainReadable() {
        val old = device(""""vendor":"xiaomi","raw":{"devModel":"MiAiSoundbox-LX04"}""")
        val alias = device(""""devModel":"--","product":"NAS","manufacture":"--","manufacturer":"ugreen"""")
        val noModel = device(""""manufacture":"xiaomi"""")
        assertEquals("MiAiSoundbox-LX04", old.devModel)
        assertEquals("Xiaomi", old.manufacture)
        assertEquals("NAS", alias.devModel)
        assertEquals("UGREEN", alias.manufacture)
        assertEquals("", noModel.devModel)
        assertEquals("unknown", inferDeviceProfile(noModel).type)
        assertEquals("unknown", inferDeviceProfile(noModel.copy(devModel = "Xiaomi")).type)
    }

    @Test fun modelSurvivesCacheAndPartialUpdatesForTheSameMac() {
        val saved = device(""""devModel":"NAS"""")
        val partial = device(""""online":true""")
        val other = partial.copy(mac = "02:00:00:00:00:12")
        assertEquals("NAS", parseDeviceArray(JSONArray().put(saved.toJson()).toString()).single().devModel)
        assertEquals(listOf("NAS", ""), retainDeviceModels(listOf(saved), listOf(partial, other)).map { it.devModel })
        assertEquals("", other.withPreviousModel(saved).devModel)
        assertEquals("NAS", mergeDeviceCache(listOf(saved), listOf(partial)).single().devModel)
        assertEquals("ONVIF Camera", partial.copy(devModel = "ONVIF Camera").withPreviousModel(saved).devModel)
    }

    @Test fun manualTypeAndClearNamesKeepTheirPriority() {
        val model = device(""""devModel":"MiAiSoundbox-LX04","manualType":"printer","remark":"书房设备","followed":true""")
        assertEquals("printer", inferDeviceProfile(model).type)
        assertEquals("书房设备", deviceDisplayName(model))
        assertEquals(true, model.followedOverride)
        assertEquals("tablet", inferDeviceProfile(model.copy(manualType = "", remark = "iPad")).type)
    }

    @Test fun nestedEventModelSurvivesCacheRoundTrip() {
        val event = parseEvents("""[{"type":"device_offline","device":{"mac":"$mac","devModel":"SM-R940","manufacturer":"samsung"}}]""").single()
        val saved = parseEvents(JSONArray().put(event.toJson()).toString()).single()
        assertEquals("SM-R940", saved.devModel)
        assertEquals("Samsung", saved.manufacture)
    }
}
