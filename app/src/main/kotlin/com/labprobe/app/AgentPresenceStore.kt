package com.labprobe.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

internal class AgentPresenceStore {
    private val _state = MutableStateFlow<PortMapAgentInfo?>(null)
    val state: StateFlow<PortMapAgentInfo?> = _state.asStateFlow()

    fun acceptHttp(value: PortMapAgentInfo, nowEpoch: Long = System.currentTimeMillis() / 1_000L) {
        val stamped = value.copy(receivedAtEpoch = nowEpoch)
        val previous = _state.value
        if (previous != null && !isNewer(previous, stamped)) {
            // STUN HTTP supplements daemon diagnostics but must not overwrite
            // newer realtime Agent presence.
            _state.value = previous.copy(
                stunStatusFresh = stamped.stunStatusFresh ?: previous.stunStatusFresh,
                stunStatusAgeSeconds = stamped.stunStatusAgeSeconds ?: previous.stunStatusAgeSeconds,
                relayDaemonHealthy = stamped.relayDaemonHealthy ?: previous.relayDaemonHealthy,
                stunStatusError = stamped.stunStatusError,
            )
            return
        }
        accept(stamped)
    }

    private fun accept(next: PortMapAgentInfo) {
        val previous = _state.value
        if (previous != null && !isNewer(previous, next)) return
        _state.value = merge(previous, next)
    }

    private fun isNewer(previous: PortMapAgentInfo, next: PortMapAgentInfo): Boolean {
        if (next.revision > 0L || previous.revision > 0L) return next.revision >= previous.revision
        return next.lastSeenEpoch >= previous.lastSeenEpoch
    }

    fun acceptRealtime(raw: String) {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val previous = _state.value
        val stateName = root.optString("agentState").ifBlank {
            if (root.optBoolean("agentOnline", false)) "online" else "offline"
        }
        val next = PortMapAgentInfo(
            online = stateName == "online",
            router = root.optString("router").ifBlank { previous?.router ?: "router" },
            lastSeenAt = root.optString("agentLastSeenAt").ifBlank { previous?.lastSeenAt.orEmpty() },
            portMin = previous?.portMin ?: 1,
            portMax = previous?.portMax ?: 65535,
            protocolVersion = previous?.protocolVersion.orEmpty(),
            hubVersion = previous?.hubVersion.orEmpty(),
            agentVersion = root.optString("agentVersion").ifBlank { previous?.agentVersion.orEmpty() },
            capabilities = previous?.capabilities.orEmpty(),
            state = stateName,
            ageSeconds = root.optLong("agentAgeSeconds", previous?.ageSeconds ?: 0L),
            lastSeenEpoch = root.optLong("agentLastSeenEpoch", previous?.lastSeenEpoch ?: 0L),
            revision = root.optLong("agentRevision", previous?.revision ?: 0L),
            receivedAtEpoch = System.currentTimeMillis() / 1_000L,
            stunStatusFresh = previous?.stunStatusFresh,
            stunStatusAgeSeconds = previous?.stunStatusAgeSeconds,
            relayDaemonHealthy = previous?.relayDaemonHealthy,
            stunStatusError = previous?.stunStatusError.orEmpty(),
        )
        accept(next)
    }

    private fun merge(previous: PortMapAgentInfo?, next: PortMapAgentInfo): PortMapAgentInfo = next.copy(
        router = next.router.ifBlank { previous?.router ?: "router" },
        lastSeenAt = next.lastSeenAt.ifBlank { previous?.lastSeenAt.orEmpty() },
        protocolVersion = next.protocolVersion.ifBlank { previous?.protocolVersion.orEmpty() },
        hubVersion = next.hubVersion.ifBlank { previous?.hubVersion.orEmpty() },
        agentVersion = next.agentVersion.ifBlank { previous?.agentVersion.orEmpty() },
        capabilities = next.capabilities.ifBlank { previous?.capabilities.orEmpty() },
        receivedAtEpoch = next.receivedAtEpoch.takeIf { it > 0L } ?: previous?.receivedAtEpoch ?: 0L,
        stunStatusFresh = next.stunStatusFresh ?: previous?.stunStatusFresh,
        stunStatusAgeSeconds = next.stunStatusAgeSeconds ?: previous?.stunStatusAgeSeconds,
        relayDaemonHealthy = next.relayDaemonHealthy ?: previous?.relayDaemonHealthy,
    )
}

internal object AgentPresenceStoreRegistry {
    private val stores = ConcurrentHashMap<String, AgentPresenceStore>()

    fun get(prefs: AppPrefs): AgentPresenceStore {
        val key = listOf(prefs.hub.trim(), prefs.token.trim(), prefs.hubDns.trim()).joinToString("|")
        return stores.getOrPut(key) { AgentPresenceStore() }
    }
}
