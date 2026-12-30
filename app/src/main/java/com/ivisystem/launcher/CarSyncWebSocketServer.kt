package com.ivisystem.launcher

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.java_websocket.WebSocket
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.server.WebSocketServer
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.Collections

data class CarRadarState(
    val connected: Boolean = false,
    val speedKmh: Int = 0,
    val limitKmh: Int = 60,
    val cameraLabel: String = "等待手機連線",
    val cameraType: String = "fixed",
    val distanceM: Int = 0,
    val lastAlertMessage: String = "",
    val alertSeq: Int = 0
)

data class CarMediaState(
    val connected: Boolean = false,
    val trackTitle: String = "",
    val trackArtist: String = "",
    val isPlaying: Boolean = false,
    val source: String = ""
)

class CarSyncWebSocketServer(
    private val port: Int = DEFAULT_PORT,
    private val onAlert: (String) -> Unit = {}
) : WebSocketServer(InetSocketAddress("0.0.0.0", port)) {

    private var started = false

    private val _radarState = MutableStateFlow(CarRadarState())
    val radarState: StateFlow<CarRadarState> = _radarState

    private val _mediaState = MutableStateFlow(CarMediaState())
    val mediaState: StateFlow<CarMediaState> = _mediaState

    private val _connectedPhones = MutableStateFlow(0)
    val connectedPhones: StateFlow<Int> = _connectedPhones

    private val _serverAddress = MutableStateFlow("ws://${getLocalIpAddress()}:$port/ws")
    val serverAddress: StateFlow<String> = _serverAddress

    init {
        isReuseAddr = true
        connectionLostTimeout = 20
    }

    fun startSafely() {
        if (started) return
        started = true
        refreshAddress()
        try {
            start()
        } catch (_: Exception) {
            started = false
        }
    }

    fun stopSafely() {
        if (!started) return
        started = false
        try {
            stop(1000)
        } catch (_: Exception) {
            // 忽略關閉例外
        }
    }

    fun refreshAddress() {
        _serverAddress.value = "ws://${getLocalIpAddress()}:$port/ws"
    }

    fun sendMediaControl(action: String) {
        if (connections.isEmpty()) return
        val payload = JSONObject().apply {
            put("type", "media:control")
            put("action", action)
        }.toString()
        broadcast(payload)
    }

    override fun onStart() {
        refreshAddress()
    }

    override fun onOpen(conn: WebSocket?, handshake: ClientHandshake?) {
        refreshPhoneCount()
        refreshAddress()
        conn?.send(
            JSONObject().apply {
                put("type", "welcome")
                put("model", BuildConfig.IVI_MODEL)
            }.toString()
        )
    }

    override fun onClose(conn: WebSocket?, code: Int, reason: String?, remote: Boolean) {
        refreshPhoneCount()
    }

    override fun onMessage(conn: WebSocket?, message: String?) {
        val raw = message ?: return
        try {
            val json = JSONObject(raw)
            when (json.optString("type")) {
                "ping" -> conn?.send(JSONObject().put("type", "pong").toString())

                "radar:update" -> {
                    val patch = json.optJSONObject("patch") ?: return
                    val current = _radarState.value
                    _radarState.value = current.copy(
                        connected = true,
                        speedKmh = patch.optInt("speedKmh", current.speedKmh),
                        limitKmh = patch.optInt("limitKmh", current.limitKmh),
                        cameraLabel = patch.optString("cameraLabel", current.cameraLabel)
                            .ifBlank { current.cameraLabel },
                        cameraType = patch.optString("cameraType", current.cameraType)
                            .ifBlank { current.cameraType },
                        distanceM = patch.optInt("distanceM", current.distanceM)
                    )
                }

                "radar:alert" -> {
                    val current = _radarState.value
                    val limit = json.optInt("limitKmh", current.limitKmh)
                    val dist = json.optInt("distanceM", current.distanceM)
                    val label = json.optString("cameraLabel", "神盾測速提醒").ifBlank { "神盾測速提醒" }
                    val camType = json.optString("cameraType", "fixed").ifBlank { "fixed" }
                    val msg = json.optString("message", "").ifBlank {
                        "前方 ${dist} 公尺，${label}，限速 ${limit} 公里"
                    }
                    _radarState.value = current.copy(
                        connected = true,
                        limitKmh = limit,
                        distanceM = dist,
                        cameraLabel = label,
                        cameraType = camType,
                        lastAlertMessage = msg,
                        alertSeq = current.alertSeq + 1
                    )
                    onAlert(msg)
                }

                "media:update" -> {
                    val patch = json.optJSONObject("patch") ?: return
                    val current = _mediaState.value
                    _mediaState.value = current.copy(
                        connected = true,
                        trackTitle = patch.optString("trackTitle", current.trackTitle),
                        trackArtist = patch.optString("trackArtist", current.trackArtist),
                        isPlaying = patch.optBoolean("isPlaying", current.isPlaying),
                        source = patch.optString("source", current.source)
                    )
                }
            }
        } catch (_: Exception) {
            // 忽略非 JSON 或損毀封包
        }
    }

    override fun onError(conn: WebSocket?, ex: Exception?) {
        // 避免連接埠忙碌或熱點切換時造成 Launcher 閃退
    }

    private fun refreshPhoneCount() {
        val count = connections.size
        _connectedPhones.value = count
        if (count == 0) {
            _radarState.value = _radarState.value.copy(
                connected = false,
                cameraLabel = "等待手機連線"
            )
            _mediaState.value = _mediaState.value.copy(connected = false)
        } else {
            _radarState.value = _radarState.value.copy(connected = true)
        }
    }

    companion object {
        const val DEFAULT_PORT = 8765

        fun getLocalIpAddress(): String {
            return try {
                val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
                val candidates = mutableListOf<String>()
                for (intf in interfaces) {
                    if (!intf.isUp || intf.isLoopback) continue
                    for (addr in Collections.list(intf.inetAddresses)) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            addr.hostAddress?.let { candidates.add(it) }
                        }
                    }
                }
                candidates.firstOrNull { it.startsWith("192.168.") }
                    ?: candidates.firstOrNull { it.startsWith("10.") }
                    ?: candidates.firstOrNull { it.startsWith("172.") }
                    ?: candidates.firstOrNull()
                    ?: "192.168.43.1"
            } catch (_: Exception) {
                "192.168.43.1"
            }
        }
    }
}
