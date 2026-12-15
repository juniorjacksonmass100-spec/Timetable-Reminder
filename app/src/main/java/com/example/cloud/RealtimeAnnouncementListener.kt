package com.example.cloud

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.AnnouncementEntity
import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Maintains a lightweight Phoenix WebSocket connection to Supabase Realtime
 * (`public.announcements` and `public.timetable_versions`) so online users receive
 * admin news banners and timetable/room/module updates immediately.
 */
class RealtimeAnnouncementListener(
    private val onAnnouncementEvent: suspend (AnnouncementEntity, Boolean) -> Unit,
    private val onAnnouncementRemoved: suspend (String) -> Unit = {},
    private val onTimetableVersionChanged: suspend (String, Int, Boolean, Boolean) -> Unit = { _, _, _, _ -> },
    private val onProfilesChanged: suspend () -> Unit = {},
    private val onAppReleasesChanged: suspend () -> Unit = {}
) {
    private val tag = "RealtimeSync"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(tag, "Realtime background coroutine caught exception", throwable)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var isStarted = false
    private var reconnectAttempt = 0
    private var refCounter = 1
    private var currentAccessToken: String? = null

    fun start(accessToken: String?) {
        currentAccessToken = accessToken
        if (isStarted) return
        if (!CloudSyncClient.isConfigured()) return
        isStarted = true
        connect()
    }

    fun updateToken(accessToken: String?) {
        currentAccessToken = accessToken
        if (isStarted && webSocket == null) {
            connect()
        }
    }

    fun stop() {
        isStarted = false
        heartbeatJob?.cancel()
        reconnectJob?.cancel()
        webSocket?.close(1000, "Stopped")
        webSocket = null
    }

    private fun connect() {
        val httpUrl = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
        val anonKey = BuildConfig.SUPABASE_ANON_KEY.trim()
        if (!httpUrl.startsWith("https://") || anonKey.isBlank()) return

        val wsBase = httpUrl.replaceFirst("https://", "wss://")
        val wsUrl = "$wsBase/realtime/v1/websocket?apikey=$anonKey&vsn=1.0.0"

        val request = Request.Builder().url(wsUrl).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempt = 0
                sendTableJoin(webSocket, "announcements")
                sendTableJoin(webSocket, "timetable_versions")
                sendTableJoin(webSocket, "profiles")
                sendTableJoin(webSocket, "app_releases")
                startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(tag, "Realtime socket disconnected: ${t.message}")
                this@RealtimeAnnouncementListener.webSocket = null
                heartbeatJob?.cancel()
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                this@RealtimeAnnouncementListener.webSocket = null
                heartbeatJob?.cancel()
                if (isStarted && code != 1000) {
                    scheduleReconnect()
                }
            }
        })
    }

    private fun sendTableJoin(ws: WebSocket, tableName: String) {
        val pgChange = JSONObject().apply {
            put("event", "*")
            put("schema", "public")
            put("table", tableName)
        }
        val config = JSONObject().apply {
            put("broadcast", JSONObject().apply { put("self", true) })
            put("presence", JSONObject().apply { put("key", "") })
            put("postgres_changes", JSONArray().put(pgChange))
        }
        val payload = JSONObject().apply {
            put("config", config)
            if (!currentAccessToken.isNullOrBlank()) {
                put("access_token", currentAccessToken)
            }
        }
        val joinFrame = JSONObject().apply {
            put("topic", "realtime:public:$tableName")
            put("event", "phx_join")
            put("payload", payload)
            put("ref", (refCounter++).toString())
        }
        try {
            ws.send(joinFrame.toString())
        } catch (e: Exception) {
            Log.w(tag, "Failed sending join frame for $tableName", e)
        }
    }

    private fun startHeartbeat(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && isStarted) {
                delay(25_000L)
                val beat = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", (refCounter++).toString())
                }
                try {
                    ws.send(beat.toString())
                } catch (e: Exception) {
                    Log.w(tag, "Heartbeat send failed", e)
                    break
                }
            }
        }
    }

    private fun scheduleReconnect() {
        if (!isStarted) return
        reconnectJob?.cancel()
        val delayMs = when (reconnectAttempt) {
            0 -> 3_000L
            1 -> 10_000L
            else -> 30_000L
        }
        reconnectAttempt++
        reconnectJob = scope.launch {
            delay(delayMs)
            if (isStarted) connect()
        }
    }

    private fun handleIncomingMessage(raw: String) {
        try {
            val json = JSONObject(raw)
            if (json.optString("event") != "postgres_changes") return
            val data = json.optJSONObject("payload")?.optJSONObject("data") ?: return
            val changeType = data.optString("type", "")
            val tableName = data.optString("table", "")
            val topic = json.optString("topic", "")

            if (tableName == "timetable_versions" || topic.endsWith(":timetable_versions")) {
                if (changeType != "INSERT" && changeType != "UPDATE") return
                val record = data.optJSONObject("record") ?: return
                val stream = record.optString("stream", "").trim()
                val version = record.optInt("version", 0)
                val isSuspended = record.optBoolean("is_suspended", false)
                val officialTestsEnabled = record.optBoolean("official_tests_enabled", true)
                if (stream.isNotBlank() && version > 0) {
                    scope.launch {
                        onTimetableVersionChanged(stream, version, isSuspended, officialTestsEnabled)
                    }
                }
                return
            }

            if (tableName == "profiles" || topic.endsWith(":profiles")) {
                scope.launch { onProfilesChanged() }
                return
            }

            if (tableName == "app_releases" || topic.endsWith(":app_releases")) {
                scope.launch { onAppReleasesChanged() }
                return
            }

            if (tableName != "announcements" && !topic.endsWith(":announcements")) return

            if (changeType == "DELETE") {
                val oldRecord = data.optJSONObject("old_record")
                val record = data.optJSONObject("record")
                val deletedId = oldRecord?.optString("id", "").orEmpty()
                    .ifBlank { record?.optString("id", "").orEmpty() }
                if (deletedId.isNotBlank()) {
                    scope.launch {
                        onAnnouncementRemoved(deletedId)
                    }
                }
                return
            }

            if (changeType != "INSERT" && changeType != "UPDATE") return
            val record = data.optJSONObject("record") ?: return
            val id = record.optString("id", "").ifBlank { return }
            val now = System.currentTimeMillis()
            val expires = record.optLong("expires_at_millis", 0L)
            val isActive = record.optBoolean("is_active", true)
            if (!isActive || (expires > 0L && expires <= now)) {
                scope.launch {
                    onAnnouncementRemoved(id)
                }
                return
            }

            val title = record.optString("title", "").trim().ifBlank { return }
            val message = record.optString("message", "").trim()

            val entity = AnnouncementEntity(
                id = id,
                title = title,
                message = message,
                priority = record.optString("priority", "NORMAL").uppercase(),
                targetUniversity = record.optString("target_university", "ALL").ifBlank { "ALL" },
                targetStream = record.optString("target_stream", "ALL").ifBlank { "ALL" },
                createdAtMillis = record.optLong("created_at_millis", now),
                expiresAtMillis = expires,
                isRead = false
            )
            scope.launch {
                onAnnouncementEvent(entity, changeType == "INSERT")
            }
        } catch (e: Exception) {
            Log.w(tag, "Could not parse realtime message", e)
        }
    }
}
