package me.watchy.tv

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.util.Base64
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private val SKEY = ByteArray(32) { (it * 5 + 1).toByte() }
private const val SKEY_ID = "k_srv"
private const val SDEVICE = "dev_tv"

private fun shmac(key: ByteArray, msg: String): ByteArray =
    Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(msg.toByteArray())

private fun sb64(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)

private const val WAIT = 5L

/** Records what the server's listener sees. */
private class Rec : RemoteServer.Listener {
    val connected = LinkedBlockingQueue<Pair<DirectConn, String?>>()
    val messages = LinkedBlockingQueue<JSONObject>()
    val closed = LinkedBlockingQueue<DirectConn>()
    val mismatch = CountDownLatch(1)
    override fun onConnected(conn: DirectConn, name: String?) { connected.put(conn to name) }
    override fun onMessage(conn: DirectConn, msg: JSONObject) { messages.put(msg) }
    override fun onClosed(conn: DirectConn) { closed.put(conn) }
    override fun onKeyMismatch() { mismatch.countDown() }
}

/** A scripted controller: does the handshake as told, then exposes sealed frames. */
private class Ctl(
    port: Int,
    path: String = "/remote",
    private val keyId: String = SKEY_ID,
    private val badMac: Boolean = false,
    private val name: String? = "Test phone",
    private val id: String = "ctl_" + System.nanoTime(),
    private val gate: CountDownLatch? = null,
) {
    val hello = CountDownLatch(1)
    val frames = LinkedBlockingQueue<String>()     // verified, unsealed json texts from the receiver
    val ready = CountDownLatch(1)
    val closed = CompletableFuture<Pair<Int, String>>()
    val failure = CompletableFuture<Response?>()
    @Volatile var session: ByteArray? = null
    @Volatile var codec: FrameCodec? = null
    @Volatile private var step = 0
    private val nc = "nc-" + id
    lateinit var socket: WebSocket

    init {
        val req = Request.Builder().url("http://127.0.0.1:$port$path").build()
        socket = CLIENT.newWebSocket(req, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                when (step) {
                    0 -> {
                        step = 1
                        val nr = JSONObject(text).getString("nonce")
                        val mac = if (badMac) sb64(ByteArray(32)) else sb64(shmac(SKEY, "watchy-remote-v1|controller|$nr|$nc|$SDEVICE"))
                        session = shmac(SKEY, "watchy-remote-v1|session|$nr|$nc")
                        codec = FrameCodec(session!!)
                        val auth = JSONObject().put("type", "auth").put("v", 1).put("device_id", id)
                            .put("key_id", keyId).put("nonce", nc).put("mac", mac)
                        if (name != null) auth.put("name", name)
                        hello.countDown()
                        gate?.await(WAIT, TimeUnit.SECONDS)
                        webSocket.send(auth.toString())
                    }
                    1 -> { step = 2; ready.countDown() }
                    else -> frames.put(text)
                }
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                closed.complete(code to reason); webSocket.close(code, reason)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { closed.complete(code to reason) }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { failure.complete(response) }
        })
    }

    fun awaitReady() = assertTrue("handshake did not finish", ready.await(WAIT, TimeUnit.SECONDS))
    fun awaitClose(): Pair<Int, String> = closed.get(WAIT, TimeUnit.SECONDS)
    fun sendSealed(msg: JSONObject) { socket.send(codec!!.seal(msg)) }
    fun sendRaw(text: String) { socket.send(text) }
    fun nextFrame(): String = frames.poll(WAIT, TimeUnit.SECONDS) ?: throw AssertionError("no frame")

    companion object { val CLIENT: OkHttpClient = OkHttpClient() }
}

class RemoteServerTest {
    private val rec = Rec()
    private var clock = 1_000_000L
    private var creds: RemoteCreds? = RemoteCreds(SKEY, SKEY_ID, SDEVICE)
    private val server = RemoteServer({ creds }, rec, { clock })
    private val sockets = CopyOnWriteArrayList<WebSocket>()
    private val blockers = CopyOnWriteArrayList<ServerSocket>()

    private fun ctl(port: Int, path: String = "/remote", keyId: String = SKEY_ID, badMac: Boolean = false, gate: CountDownLatch? = null): Ctl =
        Ctl(port, path, keyId, badMac, gate = gate).also { sockets.add(it.socket) }

    @After fun tearDown() {
        sockets.forEach { it.cancel() }
        server.stop()
        blockers.forEach { runCatching { it.close() } }
    }

    private fun startServer(): Int = server.start(freePort())

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    @Test fun RS01_handshake_messagesAndBroadcastFlowBothWays() {
        val port = startServer()
        assertTrue(port > 0)
        assertEquals(port, server.port)

        val c = ctl(port)
        c.awaitReady()
        val (conn, name) = rec.connected.poll(WAIT, TimeUnit.SECONDS)!!
        assertEquals("Test phone", name)
        assertNotNull(conn.controllerId)

        c.sendSealed(JSONObject().put("id", "m1").put("type", "play"))
        val got = rec.messages.poll(WAIT, TimeUnit.SECONDS)!!
        assertEquals("m1", got.getString("id"))
        assertEquals("play", got.getString("type"))

        server.broadcast(JSONObject().put("type", "state").put("screen", "home"))
        val opened = FrameCodec(c.session!!).open(c.nextFrame())
        assertEquals("state", opened.getString("type"))
        assertEquals("home", opened.getString("screen"))
        assertEquals(1, server.connections().size)
    }

    @Test fun RS02_badMac_closes4401() {
        val port = startServer()
        val c = ctl(port, badMac = true)
        assertEquals(4401 to "bad_mac", c.awaitClose())
        assertTrue(rec.connected.isEmpty())
    }

    @Test fun RS02b_wrongKeyId_closes4401AndCallsOnKeyMismatch() {
        val port = startServer()
        val c = ctl(port, keyId = "k_other")
        assertEquals(4401 to "key_mismatch", c.awaitClose())
        assertTrue(rec.mismatch.await(WAIT, TimeUnit.SECONDS))
    }

    @Test fun RS03_replayedSeq_closes4401() {
        val port = startServer()
        val c = ctl(port)
        c.awaitReady()
        val frame = c.codec!!.seal(JSONObject().put("id", "r1").put("type", "play"))
        c.sendRaw(frame)
        assertNotNull(rec.messages.poll(WAIT, TimeUnit.SECONDS))
        c.sendRaw(frame)
        assertEquals(4401 to "replay", c.awaitClose())
    }

    @Test fun RS04_wrongPath_isNotUpgraded() {
        val port = startServer()
        val c = ctl(port, path = "/other")
        val resp = c.failure.get(WAIT, TimeUnit.SECONDS)
        assertNotNull(resp)
        assertEquals(404, resp!!.code)
    }

    @Test fun RS05_fifthController_gets1013() {
        val port = startServer()
        val first = (1..4).map { ctl(port).also { it.awaitReady() } }
        assertEquals(4, first.size)
        val fifth = ctl(port)
        assertEquals(1013, fifth.awaitClose().first)
    }

    @Test fun RS05b_fiveHandshakeFailures_thenAddressIsRefusedWith429() {
        val port = startServer()
        repeat(5) { assertEquals(4401, ctl(port, badMac = true).awaitClose().first) }
        val blocked = ctl(port)
        val resp = blocked.failure.get(WAIT, TimeUnit.SECONDS)
        assertNotNull(resp)
        assertEquals(429, resp!!.code)
        // the window is 60 s: a minute later the address may connect again
        clock += 61_000
        val again = ctl(port)
        again.awaitReady()
    }

    @Test fun RS08_concurrentHandshakes_neverAdmitMoreThanFourControllers() {
        val port = startServer()
        val total = 8
        val go = CountDownLatch(1)
        val all = (1..total).map { ctl(port, gate = go) }
        // every controller has received hello and is parked right before sending auth
        all.forEach { assertTrue("hello not received", it.hello.await(WAIT, TimeUnit.SECONDS)) }
        go.countDown()
        var authed = 0
        var refused = 0
        all.forEach {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            while (System.nanoTime() < deadline && !it.ready.await(20, TimeUnit.MILLISECONDS) && !it.closed.isDone) { }
            if (it.ready.count == 0L) authed++
            else {
                assertEquals(1013, it.closed.get(10, TimeUnit.SECONDS).first)
                refused++
            }
        }
        assertEquals(4, authed)
        assertEquals(total - 4, refused)
        assertEquals(4, server.connections().size)
    }

    @Test fun RS06_preferredPortTaken_picksAnotherFreePort() {
        val taken = ServerSocket(0).also { blockers.add(it) }
        val port = server.start(taken.localPort)
        assertTrue(port > 0)
        assertTrue(port != taken.localPort)
        assertEquals(port, server.port)
    }

    @Test fun RS07_stop_closesConnectionsAndResetsPort() {
        val port = startServer()
        val c = ctl(port)
        c.awaitReady()
        server.stop()
        c.awaitClose()
        assertEquals(0, server.port)
        assertTrue(server.connections().isEmpty())
    }
}
