package me.watchy.tv

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Relay side of the Watchy remote (`wss://<auth origin>/api/remote/ws`), joined as a receiver.
 * Reconnects with [BACKOFF_MS]; stops for good after [stop], 4401 or 4409. Pure JVM.
 * Never logs the token or message bodies.
 */
class RemoteRelay(
    private val http: OkHttpClient,
    private val url: String,                   // relayUrl(BuildConfig.AUTH_ORIGIN)
    private val listener: Listener,
) {
    interface Listener {                       // called on OkHttp threads
        fun onReady(deviceId: String)
        fun onMessage(from: String, msg: JSONObject)   // a {"type":"msg"} from the relay
        fun onRejected(reason: String)         // close 4401 (bad_token, revoked): no reconnect
    }

    data class Lan(val addrs: List<String>, val port: Int)

    private val client: OkHttpClient = http.newBuilder().pingInterval(PING_S, TimeUnit.SECONDS).build()
    private val timer = ScheduledThreadPoolExecutor(1) { r -> Thread(r, "remote-relay").apply { isDaemon = true } }.apply {
        setKeepAliveTime(10, TimeUnit.SECONDS)
        allowCoreThreadTimeOut(true)
        removeOnCancelPolicy = true
    }

    private val lock = Any()
    private var running = false
    private var gen = 0
    private var ws: WebSocket? = null
    private var retry: ScheduledFuture<*>? = null
    private var attempt = 0
    private var token: String? = null
    private var name = ""
    private var lan: Lan? = null
    private var sentName = ""
    private var sentLan: Lan? = null

    @Volatile var ready: Boolean = false
        private set

    /** Connects and joins as receiver; idempotent. */
    fun start(token: String, name: String, lan: Lan?) {
        synchronized(lock) {
            this.token = token; this.name = name; this.lan = lan
            if (running) return
            running = true
            attempt = 0
            connect()
        }
    }

    /** Sends {"type":"update",…} when ready; always kept for the next join. */
    fun update(name: String, lan: Lan?) {
        val s: WebSocket
        synchronized(lock) {
            this.name = name; this.lan = lan
            s = ws?.takeIf { ready } ?: return
            sentName = name; sentLan = lan
        }
        s.send(updateMsg(name, lan).toString())
    }

    /** {"type":"send","to","msg"} when ready, else dropped. */
    fun send(to: String, msg: JSONObject) {
        sendRaw(JSONObject().put("type", "send").put("to", to).put("msg", msg))
    }

    /** {"type":"publish","msg"} when ready, else dropped. */
    fun publish(msg: JSONObject) {
        sendRaw(JSONObject().put("type", "publish").put("msg", msg))
    }

    fun stop() {
        val s: WebSocket?
        synchronized(lock) {
            running = false
            gen++
            ready = false
            retry?.cancel(false); retry = null
            s = ws; ws = null
        }
        s?.close(1000, null)
    }

    private fun sendRaw(j: JSONObject) {
        val s = synchronized(lock) { ws?.takeIf { ready } } ?: return
        s.send(j.toString())
    }

    /** Under [lock]. */
    private fun connect() {
        val g = ++gen
        ready = false
        retry = null
        val req = try { Request.Builder().url(url).build() } catch (e: IllegalArgumentException) { null }
        if (req == null) { scheduleRetry(0); return }
        ws = client.newWebSocket(req, Events(g))
    }

    /** Under [lock]. */
    private fun scheduleRetry(minMs: Long) {
        if (!running) return
        val delay = maxOf(BACKOFF_MS[minOf(attempt, BACKOFF_MS.size - 1)], minMs)
        attempt++
        val g = gen
        retry = timer.schedule({
            synchronized(lock) { if (running && gen == g) connect() }
        }, delay, TimeUnit.MILLISECONDS)
    }

    /** One socket ended (close or failure). Only the first end of the current socket counts. */
    private fun ended(g: Int, code: Int, reason: String) {
        var rejected = false
        synchronized(lock) {
            if (g != gen || !running) return
            gen++               // ignore anything else from this socket
            ready = false
            ws = null
            when (code) {
                4401 -> { running = false; rejected = true }
                4409 -> running = false
                4429 -> scheduleRetry(RATE_LIMIT_MS)
                else -> scheduleRetry(0)
            }
        }
        if (rejected) listener.onRejected(reason)
    }

    private inner class Events(private val g: Int) : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            val join = synchronized(lock) {
                if (g != gen) return
                val t = token ?: return
                sentName = name; sentLan = lan
                joinMsg(t, name, lan)
            }
            webSocket.send(join.toString())
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val j = try { JSONObject(text) } catch (e: JSONException) { return }
            when (j.optString("type")) {
                "ready" -> {
                    var upd: JSONObject? = null
                    synchronized(lock) {
                        if (g != gen) return
                        ready = true
                        attempt = 0
                        if (sentName != name || sentLan != lan) {
                            sentName = name; sentLan = lan
                            upd = updateMsg(name, lan)
                        }
                    }
                    upd?.let { webSocket.send(it.toString()) }
                    listener.onReady(j.optString("device_id"))
                }
                "msg" -> {
                    if (synchronized(lock) { g != gen }) return
                    val from = j.opt("from") as? String ?: return
                    val msg = j.optJSONObject("msg") ?: return
                    listener.onMessage(from, msg)
                }
                else -> {} // "error" (e.g. offline) and anything newer: ignored
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
            ended(g, code, reason)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = ended(g, code, reason)

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = ended(g, -1, "")
    }

    companion object {
        private const val PING_S = 30L
        private const val RATE_LIMIT_MS = 30_000L

        /** "https://h" → "wss://h/api/remote/ws"; "http://h" → "ws://h/api/remote/ws". */
        fun relayUrl(origin: String): String {
            val o = origin.trim().trimEnd('/')
            val ws = when {
                o.startsWith("https://", ignoreCase = true) -> "wss://" + o.substring(8)
                o.startsWith("http://", ignoreCase = true) -> "ws://" + o.substring(7)
                else -> o
            }
            return "$ws/api/remote/ws"
        }

        /** {"type":"join","token","role":"receiver","name","lan":{"addrs","port"}?} */
        fun joinMsg(token: String, name: String, lan: Lan?): JSONObject {
            val j = JSONObject().put("type", "join").put("token", token).put("role", "receiver").put("name", name)
            if (lan != null) j.put("lan", lanJson(lan))
            return j
        }

        private fun updateMsg(name: String, lan: Lan?): JSONObject {
            val j = JSONObject().put("type", "update").put("name", name)
            if (lan != null) j.put("lan", lanJson(lan))
            return j
        }

        private fun lanJson(lan: Lan) = JSONObject().put("addrs", JSONArray(lan.addrs)).put("port", lan.port)

        /** 1000, 2000, 4000, 8000, 16000, 30000 (stays at 30 s). */
        val BACKOFF_MS: LongArray = longArrayOf(1000, 2000, 4000, 8000, 16000, 30000)
    }
}
