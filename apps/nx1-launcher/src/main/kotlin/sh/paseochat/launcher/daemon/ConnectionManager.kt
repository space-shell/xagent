package sh.paseochat.launcher.daemon

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import sh.paseochat.launcher.daemon.models.ConnectionState
import sh.paseochat.launcher.model.AgentSession
import sh.paseochat.launcher.model.ConnectionProfile
import sh.paseochat.launcher.model.ConnectionType
import sh.paseochat.launcher.model.WorkspaceOption

private const val TAG = "ConnectionManager"

class ConnectionManager(
    private val httpClient: OkHttpClient = OkHttpClient(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private data class ManagedConnection(
        val client: PaseoDaemonClient,
        val profile: ConnectionProfile,
    )

    private val connections = mutableMapOf<String, ManagedConnection>()

    private val _allAgents = MutableStateFlow<List<AgentSession>>(emptyList())
    val allAgents: StateFlow<List<AgentSession>> = _allAgents.asStateFlow()

    private val _connectionStates = MutableStateFlow<Map<String, ConnectionState>>(emptyMap())
    val connectionStates: StateFlow<Map<String, ConnectionState>> = _connectionStates.asStateFlow()

    private val _serverNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val serverNames: StateFlow<Map<String, String>> = _serverNames.asStateFlow()

    private val _serverIds = MutableStateFlow<Map<String, String>>(emptyMap())
    val serverIds: StateFlow<Map<String, String>> = _serverIds.asStateFlow()

    private val _workspaces = MutableStateFlow<Map<String, List<WorkspaceOption>>>(emptyMap())
    val workspaces: StateFlow<Map<String, List<WorkspaceOption>>> = _workspaces.asStateFlow()

    fun connect(profile: ConnectionProfile) {
        disconnect(profile.id)

        val client = PaseoDaemonClient(httpClient)
        connections[profile.id] = ManagedConnection(client, profile)

        scope.launch {
            client.agents.collect { remerge() }
        }
        scope.launch {
            client.connectionState.collect { state ->
                _connectionStates.value = _connectionStates.value.toMutableMap().apply {
                    this[profile.id] = state
                }
            }
        }
        scope.launch {
            client.serverName.collect { name ->
                _serverNames.value = _serverNames.value.toMutableMap().apply {
                    this[profile.id] = name
                }
                remerge()
            }
        }
        scope.launch {
            client.serverId.collect { sid ->
                _serverIds.value = _serverIds.value.toMutableMap().apply {
                    this[profile.id] = sid
                }
                remerge()
            }
        }
        scope.launch {
            client.workspaces.collect { ws ->
                _workspaces.value = _workspaces.value.toMutableMap().apply {
                    this[profile.id] = ws
                }
            }
        }

        Log.d(TAG, "connect() profile=${profile.id} type=${profile.connectionType}")
        when (profile.connectionType) {
            ConnectionType.RELAY -> {
                if (profile.serverId.isNotBlank() && profile.daemonPublicKeyB64.isNotBlank()) {
                    client.connectRelay(
                        RelayConfig(
                            serverId = profile.serverId,
                            daemonPublicKeyB64 = profile.daemonPublicKeyB64,
                            relayEndpoint = profile.relayEndpoint.ifBlank { "relay.paseo.sh:443" },
                            relayUseTls = profile.relayUseTls,
                        )
                    )
                }
            }
            ConnectionType.DIRECT -> {
                client.connect(profile.host, profile.password)
            }
        }
    }

    fun disconnect(profileId: String) {
        connections.remove(profileId)?.let { conn ->
            Log.d(TAG, "disconnect() profile=$profileId")
            conn.client.close()
        }
        _connectionStates.value = _connectionStates.value.toMutableMap().apply {
            remove(profileId)
        }
        _serverNames.value = _serverNames.value.toMutableMap().apply {
            remove(profileId)
        }
        _serverIds.value = _serverIds.value.toMutableMap().apply {
            remove(profileId)
        }
        _workspaces.value = _workspaces.value.toMutableMap().apply {
            remove(profileId)
        }
        remerge()
    }

    fun getConnectionState(profileId: String): ConnectionState {
        return _connectionStates.value[profileId] ?: ConnectionState.Disconnected
    }

    fun getServerName(profileId: String): String {
        return connections[profileId]?.client?.serverName?.value ?: ""
    }

    private var remergeJob: Job? = null

    private fun remerge() {
        remergeJob?.cancel()
        remergeJob = scope.launch {
            delay(50)
            doRemerge()
        }
    }

    private fun doRemerge() {
        val sortedEntries = connections.entries.sortedBy { entry ->
            if (entry.value.profile.connectionType == ConnectionType.DIRECT) 0 else 1
        }
        val merged = sortedEntries.flatMap { (profileId, entry) ->
            entry.client.agents.value.map { session ->
                session.copy(
                    connectionId = profileId,
                    serverName = entry.client.serverName.value,
                    serverId = entry.client.serverId.value,
                )
            }
        }
        val seen = HashSet<String>()
        _allAgents.value = merged.filter { seen.add(it.id) }.toList()
    }

    private fun clientForAgent(agentId: String): PaseoDaemonClient? {
        return connections.values.firstOrNull { conn ->
            conn.client.agents.value.any { it.id == agentId }
        }?.client
    }

    fun respondToPermission(agentId: String, permissionRequestId: String, allow: Boolean) {
        clientForAgent(agentId)?.respondToPermission(agentId, permissionRequestId, allow)
    }

    fun respondToPermissionWithAction(
        agentId: String,
        permissionRequestId: String,
        selectedActionId: String,
        allow: Boolean,
    ) {
        clientForAgent(agentId)?.respondToPermissionWithAction(
            agentId, permissionRequestId, selectedActionId, allow,
        )
    }

    fun respondToQuestion(agentId: String, permissionRequestId: String, answers: Map<String, String>) {
        clientForAgent(agentId)?.respondToQuestion(agentId, permissionRequestId, answers)
    }

    fun setAgentMode(agentId: String, modeId: String) {
        clientForAgent(agentId)?.setAgentMode(agentId, modeId)
    }

    fun sendAgentMessage(agentId: String, text: String) {
        clientForAgent(agentId)?.sendAgentMessage(agentId, text)
    }

    fun close() {
        connections.values.forEach { it.client.close() }
        connections.clear()
        scope.cancel()
    }
}
