package com.stepbeat.app.data.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

data class RoomMemberProgress(
    val userId: Long,
    val nickname: String,
    val floors: Int,
    val spm: Int,
)

data class CoClimbRoomState(
    val roomCode: String = "",
    val connected: Boolean = false,
    val members: List<RoomMemberProgress> = emptyList(),
) {
    val isInRoom: Boolean get() = roomCode.isNotBlank()
}

/**
 * 基于 OkHttp WebSocket 的实时「共爬房间」客户端（2–6 人）：
 * - 断网时静默容错，绝不影响本地节拍发声与计步
 * - 支持每 5 秒上报层数/SPM，以及点击搭子头像发送「拍一拍加油」
 */
class BuddyRoomWebSocketClient(
    private val okHttpClient: OkHttpClient,
    private val onPatReceived: (fromNickname: String, message: String) -> Unit,
) {
    private val _roomState = MutableStateFlow(CoClimbRoomState())
    val roomState: StateFlow<CoClimbRoomState> = _roomState.asStateFlow()

    private var webSocket: WebSocket? = null

    fun joinRoom(baseUrl: String, roomCode: String, token: String) {
        leaveRoom()
        val cleanCode = roomCode.trim()
        if (cleanCode.isBlank() || token.isBlank()) return
        val wsUrl = baseUrl.trim().trimEnd('/')
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://") + "/ws/rooms/$cleanCode?token=$token"

        _roomState.value = CoClimbRoomState(roomCode = cleanCode, connected = false, members = emptyList())
        val req = Request.Builder().url(wsUrl).build()
        webSocket = okHttpClient.newWebSocket(
            req,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _roomState.update { it.copy(connected = true) }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    try {
                        val json = JSONObject(text)
                        when (json.optString("type")) {
                            "roster" -> {
                                val arr = json.optJSONArray("members")
                                val list = mutableListOf<RoomMemberProgress>()
                                if (arr != null) {
                                    for (i in 0 until arr.length()) {
                                        val m = arr.getJSONObject(i)
                                        list.add(
                                            RoomMemberProgress(
                                                userId = m.optLong("userId"),
                                                nickname = m.optString("nickname", "搭子"),
                                                floors = m.optInt("floors", 0),
                                                spm = m.optInt("spm", 72),
                                            ),
                                        )
                                    }
                                }
                                _roomState.update { it.copy(connected = true, members = list) }
                            }
                            "pat" -> {
                                val from = json.optString("fromNickname", "搭子")
                                val msg = json.optString("message", "搭子 $from 拍了拍你，加油冲！")
                                onPatReceived(from, msg)
                            }
                        }
                    } catch (_: Exception) {
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    _roomState.update { it.copy(connected = false) }
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    _roomState.update { it.copy(connected = false) }
                }
            },
        )
    }

    fun sendProgress(floors: Int, spm: Int) {
        val ws = webSocket ?: return
        val payload = JSONObject().apply {
            put("type", "progress")
            put("floors", floors)
            put("spm", spm)
        }.toString()
        try {
            ws.send(payload)
        } catch (_: Exception) {
        }
    }

    fun sendPat(targetUserId: Long) {
        val ws = webSocket ?: return
        val payload = JSONObject().apply {
            put("type", "pat")
            put("targetUserId", targetUserId)
        }.toString()
        try {
            ws.send(payload)
        } catch (_: Exception) {
        }
    }

    fun leaveRoom() {
        try {
            webSocket?.close(1000, "leave")
        } catch (_: Exception) {
        }
        webSocket = null
        _roomState.value = CoClimbRoomState()
    }
}
