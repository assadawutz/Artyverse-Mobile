package com.example.engine

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "CollabEngine"

enum class CollabMode {
    OFFLINE,
    CONNECTING,
    LIVE_WEBSOCKET,
    SIMULATED_PEERS,
    ERROR
}

data class PeerPresence(
    val peerId: String,
    val displayName: String,
    val colorHex: Long,
    val activeFilePath: String,
    val cursorLine: Int,
    val cursorCol: Int,
    val isTyping: Boolean = false,
    val isSimulated: Boolean = false,
    val lastSeenMs: Long = System.currentTimeMillis()
)

data class CrdtSyncEvent(
    val id: String,
    val summary: String,
    val lamportTs: Long,
    val peerName: String,
    val filePath: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class CollabState(
    val mode: CollabMode = CollabMode.OFFLINE,
    val roomId: String = "artyverse-main",
    val relayUrl: String = "",
    val localPeerId: String = "peer_${UUID.randomUUID().toString().take(6)}",
    val localDisplayName: String = "Architect",
    val lamportClock: Long = 1L,
    val peers: List<PeerPresence> = emptyList(),
    val recentEvents: List<CrdtSyncEvent> = emptyList(),
    val errorMessage: String? = null
)

class CollabEngine(
    private val scope: CoroutineScope,
    private val onRemoteFileUpdate: (path: String, content: String, crdtVersion: Long, peerName: String) -> Unit
) {
    private val _state = MutableStateFlow(CollabState())
    val state: StateFlow<CollabState> = _state.asStateFlow()

    private val lamport = AtomicLong(1L)
    private val fileVersions = ConcurrentHashMap<String, Long>()
    private val fileAuthors = ConcurrentHashMap<String, String>()
    private val crdtLock = Any()

    private var webSocket: WebSocket? = null
    private var simulatorJob: Job? = null

    private val client = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    fun configureIdentity(displayName: String, roomId: String) {
        _state.update {
            it.copy(
                localDisplayName = displayName.trim().ifBlank { "Architect" },
                roomId = roomId.trim().ifBlank { "artyverse-main" }
            )
        }
    }

    fun connectWebSocket(relayUrl: String, roomId: String, displayName: String) {
        disconnect()
        val trimmedUrl = relayUrl.trim()
        if (!trimmedUrl.startsWith("wss://") && !trimmedUrl.startsWith("ws://")) {
            _state.update {
                it.copy(
                    mode = CollabMode.ERROR,
                    errorMessage = "Relay URL must start with wss:// or ws:// (e.g. wss://relay.example.com/ws)"
                )
            }
            return
        }
        val cleanRoom = roomId.trim().ifBlank { "artyverse-main" }
        val cleanName = displayName.trim().ifBlank { "Architect" }
        val sep = if ('?' in trimmedUrl) "&" else "?"
        val encodedRoom = URLEncoder.encode(cleanRoom, "UTF-8").replace("+", "%20")
        val fullUrl = "$trimmedUrl${sep}room=$encodedRoom"

        _state.update {
            it.copy(
                mode = CollabMode.CONNECTING,
                relayUrl = trimmedUrl,
                roomId = cleanRoom,
                localDisplayName = cleanName,
                errorMessage = null
            )
        }

        try {
            val request = Request.Builder().url(fullUrl).build()
            webSocket = client.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val clock = lamport.incrementAndGet()
                    _state.update {
                        it.copy(
                            mode = CollabMode.LIVE_WEBSOCKET,
                            lamportClock = clock,
                            errorMessage = null
                        )
                    }
                    logEvent("Connected to room '$cleanRoom'", clock, cleanName, "*")
                    sendEnvelope(
                        "JOIN",
                        JSONObject().apply {
                            put("peerId", _state.value.localPeerId)
                            put("displayName", cleanName)
                            put("colorHex", 0xFFCCFF00)
                        }
                    )
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleIncomingPacket(text)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    Log.e(TAG, "WebSocket failure", t)
                    _state.update {
                        it.copy(
                            mode = CollabMode.ERROR,
                            errorMessage = "WebSocket error: ${t.localizedMessage ?: "connection failed"}"
                        )
                    }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    _state.update {
                        if (it.mode == CollabMode.LIVE_WEBSOCKET) {
                            it.copy(mode = CollabMode.OFFLINE, peers = emptyList())
                        } else it
                    }
                }
            })
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    mode = CollabMode.ERROR,
                    errorMessage = "Invalid relay URL: ${e.localizedMessage}"
                )
            }
        }
    }

    // Optional clearly-labeled local loopback peer simulation for testing live cursors & CRDT merges on one device
    fun startPeerSimulation(availableFilePaths: List<String>) {
        disconnect()
        val paths = availableFilePaths.ifEmpty { listOf("App.tsx", "users.controller.ts", "types.ts") }
        val simPeers = listOf(
            PeerPresence("sim_maya", "Maya (Sim)", 0xFF38BDF8, paths.first(), 12, 8, isTyping = true, isSimulated = true),
            PeerPresence("sim_ken", "Ken (Sim)", 0xFFFF5E8E, paths.last(), 4, 15, isTyping = false, isSimulated = true)
        )
        _state.update {
            it.copy(
                mode = CollabMode.SIMULATED_PEERS,
                peers = simPeers,
                errorMessage = null
            )
        }
        val clock = lamport.incrementAndGet()
        logEvent("Started local peer cursor simulator (2 peers)", clock, "System", "*")

        simulatorJob = scope.launch(Dispatchers.Default) {
            var tick = 0
            while (isActive) {
                delay(2_200L)
                tick++
                val currentPaths = if (availableFilePaths.isNotEmpty()) availableFilePaths else paths
                val nextClock = lamport.incrementAndGet()
                var firstActor: PeerPresence? = null
                _state.update { current ->
                    val updated = current.peers.mapIndexed { idx, p ->
                        val nextLine = ((p.cursorLine + idx + 1 + tick) % 28) + 1
                        val nextCol = ((p.cursorCol + tick * 3) % 36) + 1
                        val nextPath = if (tick % 4 == 0 && idx == 0) currentPaths[tick % currentPaths.size] else p.activeFilePath
                        p.copy(
                            activeFilePath = nextPath,
                            cursorLine = nextLine,
                            cursorCol = nextCol,
                            isTyping = (tick + idx) % 2 == 0,
                            lastSeenMs = System.currentTimeMillis()
                        )
                    }
                    firstActor = updated.firstOrNull()
                    current.copy(peers = updated, lamportClock = nextClock)
                }
                if (tick % 3 == 0) {
                    firstActor?.let { actor ->
                        logEvent("CRDT cursor heartbeat L:$nextClock", nextClock, actor.displayName, actor.activeFilePath)
                    }
                }
            }
        }
    }

    fun broadcastCursor(filePath: String, line: Int, col: Int, isTyping: Boolean) {
        val current = _state.value
        if (current.mode != CollabMode.LIVE_WEBSOCKET) return
        sendEnvelope(
            "CURSOR",
            JSONObject().apply {
                put("peerId", current.localPeerId)
                put("displayName", current.localDisplayName)
                put("colorHex", 0xFFCCFF00)
                put("filePath", filePath)
                put("line", line)
                put("col", col)
                put("isTyping", isTyping)
            }
        )
    }

    fun broadcastFileEdit(filePath: String, content: String): Long {
        val current = _state.value
        val nextClock = lamport.incrementAndGet()
        synchronized(crdtLock) {
            fileVersions[filePath] = nextClock
            fileAuthors[filePath] = current.localPeerId
        }
        _state.update { it.copy(lamportClock = nextClock) }

        if (current.mode == CollabMode.LIVE_WEBSOCKET) {
            sendEnvelope(
                "OP_SYNC",
                JSONObject().apply {
                    put("peerId", current.localPeerId)
                    put("displayName", current.localDisplayName)
                    put("filePath", filePath)
                    put("content", content)
                    put("lamportTs", nextClock)
                }
            )
            logEvent("Pushed LWW op (L:$nextClock)", nextClock, current.localDisplayName, filePath)
        } else if (current.mode == CollabMode.SIMULATED_PEERS) {
            logEvent("Local CRDT commit (L:$nextClock)", nextClock, current.localDisplayName, filePath)
        }
        return nextClock
    }

    fun disconnect() {
        simulatorJob?.cancel()
        simulatorJob = null
        try {
            webSocket?.close(1000, "User disconnected")
        } catch (_: Exception) {
        }
        webSocket = null
        _state.update {
            it.copy(
                mode = CollabMode.OFFLINE,
                peers = emptyList()
            )
        }
    }

    private fun sendEnvelope(type: String, payload: JSONObject) {
        try {
            val env = JSONObject().apply {
                put("type", type)
                put("roomId", _state.value.roomId)
                put("lamportTs", lamport.get())
                put("payload", payload)
            }
            webSocket?.send(env.toString())
        } catch (e: Exception) {
            Log.w(TAG, "Failed sending WebSocket frame", e)
        }
    }

    // Last-Writer-Wins CRDT merge using Lamport clock + deterministic peerId tie-breaker
    private fun handleIncomingPacket(raw: String) {
        try {
            val env = JSONObject(raw)
            val remoteTs = env.optLong("lamportTs", lamport.get())
            val mergedClock = lamport.updateAndGet { maxOf(it, remoteTs) + 1 }
            val type = env.optString("type")
            val payload = env.optJSONObject("payload") ?: return
            val senderId = payload.optString("peerId", "")
            if (senderId == _state.value.localPeerId) return

            when (type) {
                "JOIN", "PRESENCE", "CURSOR" -> {
                    val peer = PeerPresence(
                        peerId = senderId.ifBlank { "peer_remote" },
                        displayName = payload.optString("displayName", "Collaborator"),
                        colorHex = payload.optLong("colorHex", 0xFF38BDF8),
                        activeFilePath = payload.optString("filePath", "App.tsx"),
                        cursorLine = payload.optInt("line", 1),
                        cursorCol = payload.optInt("col", 1),
                        isTyping = payload.optBoolean("isTyping", false),
                        isSimulated = false
                    )
                    _state.update { current ->
                        current.copy(
                            peers = current.peers.filterNot { it.peerId == peer.peerId } + peer,
                            lamportClock = mergedClock
                        )
                    }
                }
                "LEAVE" -> {
                    _state.update { current ->
                        current.copy(
                            peers = current.peers.filterNot { it.peerId == senderId },
                            lamportClock = mergedClock
                        )
                    }
                }
                "OP_SYNC" -> {
                    val path = payload.optString("filePath", "")
                    val content = payload.optString("content", "")
                    val opTs = payload.optLong("lamportTs", remoteTs)
                    val author = payload.optString("displayName", "Collaborator")
                    if (path.isBlank()) return

                    val (remoteWins, localTs) = synchronized(crdtLock) {
                        val currentTs = fileVersions[path] ?: 0L
                        val currentAuthor = fileAuthors[path] ?: ""
                        val wins = opTs > currentTs || (opTs == currentTs && senderId > currentAuthor)
                        if (wins) {
                            fileVersions[path] = opTs
                            fileAuthors[path] = senderId
                        }
                        wins to currentTs
                    }
                    if (remoteWins) {
                        onRemoteFileUpdate(path, content, opTs, author)
                        logEvent("Merged remote CRDT op (L:$opTs)", mergedClock, author, path)
                    } else {
                        logEvent("Rejected stale op L:$opTs <= L:$localTs", mergedClock, author, path)
                    }
                    _state.update { it.copy(lamportClock = mergedClock) }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Ignoring malformed WebSocket payload", e)
        }
    }

    private fun logEvent(summary: String, lamportTs: Long, peerName: String, filePath: String) {
        val ev = CrdtSyncEvent(
            id = UUID.randomUUID().toString().take(8),
            summary = summary,
            lamportTs = lamportTs,
            peerName = peerName,
            filePath = filePath
        )
        _state.update { current ->
            current.copy(recentEvents = (listOf(ev) + current.recentEvents).take(20))
        }
    }
}
