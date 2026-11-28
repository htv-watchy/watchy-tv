package me.watchy.tv

import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock

/**
 * LAN side of the Watchy remote (`ws://<host>:<port>/remote`): a small RFC 6455 server.
 * One daemon thread accepts, one daemon thread per connection reads, and one scheduler
 * thread sends pings and enforces the handshake and idle timeouts. Pure JVM.
 * Never logs keys, MACs or message bodies.
 */
class RemoteServer(
    private val creds: () -> RemoteCreds?,
    private val listener: Listener,
    private val now: () -> Long = System::currentTimeMillis,
) {
    interface Listener {                       // called on server threads
        fun onConnected(conn: DirectConn, name: String?)
        fun onMessage(conn: DirectConn, msg: JSONObject)
        fun onClosed(conn: DirectConn)
        fun onKeyMismatch()                    // a controller used another key_id: the hub refetches the key
    }

    private var socket: ServerSocket? = null
    private var timer: ScheduledExecutorService? = null
    // Collections.newSetFromMap: ConcurrentHashMap.newKeySet is API 24 (minSdk 23).
    private val peers: MutableSet<Peer> = Collections.newSetFromMap(ConcurrentHashMap<Peer, Boolean>())
    private val slots = Any()
    private val failures = HashMap<String, ArrayDeque<Long>>()

    /** Bound port, 0 when stopped. */
    @Volatile var port: Int = 0
        private set

    /** Binds 0.0.0.0:preferred, else any free port; idempotent; returns the port. */
    @Synchronized
    fun start(preferred: Int = 47800): Int {
        if (socket != null) return port
        val ss = bind(preferred) ?: bind(0) ?: throw IOException("can't bind the remote server")
        socket = ss
        port = ss.localPort
        val t = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "remote-timer").apply { isDaemon = true } }
        t.scheduleWithFixedDelay({ tick() }, TICK_MS, TICK_MS, TimeUnit.MILLISECONDS)
        timer = t
        Thread({ acceptLoop(ss) }, "remote-accept").apply { isDaemon = true }.start()
        return port
    }

    /** Closes the socket and every connection. */
    fun stop() {
        val ss: ServerSocket?
        val t: ScheduledExecutorService?
        synchronized(this) {
            ss = socket; t = timer
            socket = null; timer = null; port = 0
        }
        runCatching { ss?.close() }
        t?.shutdownNow()
        for (p in ArrayList(peers)) p.shutdown()
        peers.clear()
        synchronized(failures) { failures.clear() }
    }

    fun connections(): List<DirectConn> = peers.mapNotNull { p -> p.conn?.takeIf { !p.closed } }

    /** send() to every connection. */
    fun broadcast(msg: JSONObject) {
        for (c in connections()) c.send(msg)
    }

    private fun bind(p: Int): ServerSocket? {
        val ss = ServerSocket()
        return try {
            ss.reuseAddress = true
            ss.bind(InetSocketAddress("0.0.0.0", p))
            ss
        } catch (e: IOException) {
            runCatching { ss.close() }
            null
        }
    }

    private fun acceptLoop(ss: ServerSocket) {
        while (!ss.isClosed) {
            val s = try { ss.accept() } catch (e: IOException) { break }
            Thread({ serve(s) }, "remote-conn").apply { isDaemon = true }.start()
        }
    }

    private fun tick() {
        val t = now()
        for (p in ArrayList(peers)) {
            when {
                p.closed -> peers.remove(p)
                p.closeSentAt > 0 -> if (t - p.closeSentAt >= CLOSE_GRACE_MS) p.shutdown()
                p.conn == null && t - p.startedAt >= HANDSHAKE_MS -> p.close(4401, "timeout")
                t - p.lastRx >= IDLE_MS -> p.close(1001, "idle")
                t - p.lastPing >= PING_MS -> p.ping(t)
            }
        }
    }

    // ---- handshake bookkeeping ----

    private fun recentFailures(addr: String): Int = synchronized(failures) {
        val q = failures[addr] ?: return 0
        val t = now()
        while (q.isNotEmpty() && t - q.first() >= FAIL_WINDOW_MS) q.removeFirst()
        if (q.isEmpty()) failures.remove(addr)
        q.size
    }

    private fun failed(addr: String) = synchronized(failures) {
        failures.getOrPut(addr) { ArrayDeque() }.addLast(now())
    }

    private fun authed(): Int = peers.count { it.conn != null && !it.closed }

    // ---- one connection ----

    private fun serve(s: Socket) {
        val addr = s.inetAddress?.hostAddress ?: "?"
        val input: InputStream
        val out: OutputStream
        try {
            s.tcpNoDelay = true
            s.soTimeout = HANDSHAKE_MS.toInt()
            input = BufferedInputStream(s.getInputStream())
            out = s.getOutputStream()
        } catch (e: IOException) {
            runCatching { s.close() }; return
        }
        val up = try { Ws.readUpgrade(input) } catch (e: IOException) { null }
        val path = up?.path?.substringBefore('?')
        val c = creds()
        val status = when {
            up == null -> "400 Bad Request"
            path != "/remote" -> "404 Not Found"
            up.headers["upgrade"]?.lowercase()?.contains("websocket") != true -> "400 Bad Request"
            up.headers["sec-websocket-key"].isNullOrEmpty() -> "400 Bad Request"
            c == null -> "503 Service Unavailable"
            recentFailures(addr) >= MAX_FAILS -> "429 Too Many Requests"
            else -> null
        }
        if (status != null || up == null || c == null || socket == null) {
            val st = status ?: "503 Service Unavailable"
            runCatching { out.write("HTTP/1.1 $st\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()); out.flush() }
            runCatching { s.close() }
            return
        }
        val accept = Ws.acceptKey(up.headers.getValue("sec-websocket-key"))
        val peer = Peer(s, out, addr, now())
        peers.add(peer)
        try {
            s.soTimeout = 0
            out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                "Sec-WebSocket-Accept: $accept\r\n\r\n").toByteArray())
            out.flush()
            if (socket == null) { peer.shutdown(); return }
            if (authed() >= MAX_CONTROLLERS) peer.close(1013, "busy")
            else {
                val hs = ReceiverHandshake(c)
                peer.text(hs.hello())
                readLoop(peer, input, hs)
            }
            if (peer.closeSentAt > 0) drain(peer, input)
        } catch (e: IOException) {
            // Connection dropped or we closed it.
        } finally {
            peer.shutdown()
            peers.remove(peer)
            peer.conn?.let { listener.onClosed(it) }
        }
    }

    /** Reads frames until the peer closes or we send a close. */
    private fun readLoop(peer: Peer, input: InputStream, hs: ReceiverHandshake) {
        var message: java.io.ByteArrayOutputStream? = null
        while (peer.closeSentAt == 0L) {
            val f = try {
                Ws.read(input) ?: return
            } catch (e: Ws.TooBig) {
                peer.close(1009, "too big"); return
            } catch (e: SocketException) {
                return
            } catch (e: EOFException) {
                return
            } catch (e: IOException) {
                if (peer.closeSentAt == 0L && !peer.closed) peer.close(1002, "protocol error")
                return
            }
            peer.lastRx = now()
            when (f.opcode) {
                Ws.PING -> peer.send(Ws.PONG, f.payload)
                Ws.PONG -> {}
                Ws.CLOSE -> { peer.echoClose(f.payload); return }
                Ws.BINARY -> { peer.close(1003, "text only"); return }
                Ws.TEXT, Ws.CONT -> {
                    if ((f.opcode == Ws.TEXT) == (message != null)) { peer.close(1002, "protocol error"); return }
                    val buf = message ?: java.io.ByteArrayOutputStream().also { message = it }
                    if (buf.size() + f.payload.size > Ws.MAX_FRAME) { peer.close(1009, "too big"); return }
                    buf.write(f.payload)
                    if (f.fin) {
                        message = null
                        if (!onText(peer, String(buf.toByteArray(), Charsets.UTF_8), hs)) return
                    }
                }
            }
        }
    }

    /** false when the connection is closing. */
    private fun onText(peer: Peer, text: String, hs: ReceiverHandshake): Boolean {
        val conn = peer.conn
        if (conn == null) {
            when (val r = hs.onAuth(text)) {
                is HandshakeResult.Fail -> {
                    failed(peer.address)
                    peer.close(4401, r.reason)
                    if (r.reason == "key_mismatch") listener.onKeyMismatch()
                    return false
                }
                is HandshakeResult.Ok -> {
                    val dc = DirectConn(r.controllerId, peer.address, peer)
                    // Check and claim a slot together, so two handshakes finishing at once can't admit a 5th.
                    val admitted = synchronized(slots) {
                        if (authed() >= MAX_CONTROLLERS) false
                        else { peer.codec = FrameCodec(r.session); peer.conn = dc; true }
                    }
                    if (!admitted) { peer.close(1013, "busy"); return false }
                    peer.text(r.reply)
                    listener.onConnected(dc, r.name)
                    return true
                }
            }
        }
        val msg = try {
            peer.codec!!.open(text)
        } catch (e: FrameException) {
            peer.close(4401, e.reason); return false
        }
        listener.onMessage(conn, msg)
        return true
    }

    /** After we sent a close: wait for the echo (or EOF) so the close frame isn't lost to a reset. */
    private fun drain(peer: Peer, input: InputStream) {
        try {
            while (!peer.closed) {
                val f = Ws.read(input) ?: return
                if (f.opcode == Ws.CLOSE) return
            }
        } catch (e: IOException) { /* done */ }
    }

    internal inner class Peer(private val s: Socket, private val out: OutputStream, val address: String, val startedAt: Long) {
        private val lock = ReentrantLock()
        @Volatile var lastRx = startedAt
        @Volatile var lastPing = startedAt
        @Volatile var closeSentAt = 0L
        @Volatile var closed = false
        @Volatile var conn: DirectConn? = null
        @Volatile var codec: FrameCodec? = null

        /** Writes one frame under the connection lock; false when the socket is closing or gone. */
        fun send(opcode: Int, payload: ByteArray): Boolean = locked {
            if (closed || closeSentAt > 0) return@locked false
            write(opcode, payload)
        }

        fun text(s: String) { send(Ws.TEXT, s.toByteArray(Charsets.UTF_8)) }

        fun ping(t: Long) {
            lastPing = t
            if (lock.tryLock()) try {
                if (!closed && closeSentAt == 0L) write(Ws.PING, ByteArray(0))
            } finally { lock.unlock() }
        }

        fun sealAndSend(msg: JSONObject) {
            val codec = codec ?: return
            locked {
                if (closed || closeSentAt > 0) return@locked false
                write(Ws.TEXT, codec.seal(JSONObject(msg.toString())).toByteArray(Charsets.UTF_8))
            }
        }

        /** Sends a close frame; the reader waits for the echo, the timer cuts it off after a grace period. */
        fun close(code: Int, reason: String) {
            val sent = lock.tryLock(LOCK_WAIT_MS, TimeUnit.MILLISECONDS)
            if (!sent) { shutdown(); return }
            try {
                if (closed || closeSentAt > 0) return
                closeSentAt = maxOf(now(), 1L)
                if (!write(Ws.CLOSE, Ws.closePayload(code, reason))) { shutdown(); return }
                runCatching { s.shutdownOutput() }
            } finally { lock.unlock() }
        }

        /** The peer closed first: echo its code and end. */
        fun echoClose(payload: ByteArray) {
            locked {
                if (!closed && closeSentAt == 0L) {
                    closeSentAt = maxOf(now(), 1L)
                    write(Ws.CLOSE, if (payload.size >= 2) payload.copyOf(2) else ByteArray(0))
                } else false
            }
            shutdown()
        }

        /** Closes at once (stop(), errors, grace expired). */
        fun shutdown() {
            if (closed) return
            closed = true
            if (closeSentAt == 0L && lock.tryLock()) try {
                closeSentAt = maxOf(now(), 1L)
                runCatching { Ws.write(out, Ws.CLOSE, Ws.closePayload(1001, "going away")) }
            } finally { lock.unlock() }
            runCatching { s.close() }
        }

        private fun write(opcode: Int, payload: ByteArray): Boolean = try {
            Ws.write(out, opcode, payload); true
        } catch (e: IOException) {
            closed = true; runCatching { s.close() }; false
        }

        private inline fun locked(block: () -> Boolean): Boolean {
            if (!lock.tryLock(LOCK_WAIT_MS, TimeUnit.MILLISECONDS)) { shutdown(); return false }
            try { return block() } finally { lock.unlock() }
        }
    }

    private companion object {
        const val TICK_MS = 1000L
        const val PING_MS = 20_000L
        const val IDLE_MS = 45_000L
        const val HANDSHAKE_MS = 5_000L
        const val CLOSE_GRACE_MS = 2_000L
        const val LOCK_WAIT_MS = 5_000L
        const val FAIL_WINDOW_MS = 60_000L
        const val MAX_FAILS = 5
        const val MAX_CONTROLLERS = 4
    }
}

/** An authenticated direct controller. */
class DirectConn internal constructor(
    val controllerId: String,
    val address: String,
    private val peer: RemoteServer.Peer,
) {
    /** Thread-safe; FrameCodec.seal; drops silently when closed. */
    fun send(msg: JSONObject) = peer.sealAndSend(msg)

    fun close(code: Int, reason: String) = peer.close(code, reason)
}
