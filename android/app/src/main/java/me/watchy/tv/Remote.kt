package me.watchy.tv

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.Executors

/** Implemented by MainActivity and PlayerActivity. Called on the main thread. */
interface RemoteTarget {
    val remoteScreen: String                   // "home" | "guide" | "player"
    val nowPlaying: NowPlaying?                // player only
    /** Open, Play, Pause, Stop. Returns null (ok) or a RemoteErr code. */
    fun onRemote(cmd: RemoteCommand): String?
}

class NowPlaying(val channel: String, val title: String, val feed: String, val playing: Boolean, val buffering: Boolean)

/**
 * Remote-control receiver (docs/remote-receiver.md). Runs while an activity is started and the
 * TV is signed in with a device token: LAN server + NSD advertisement, relay client, command
 * dispatch to the attached [RemoteTarget], AudioManager volume, state reports and the
 * "Connected to …" toast. Commands and AudioManager run on the main thread; sockets on [net]
 * (one thread, so sends keep their order and start/stop never overlap) and the server's threads.
 * Never logs the key, token, MACs or message bodies.
 */
class RemoteHub(private val app: Application) : Application.ActivityLifecycleCallbacks {
    /** Set by MainActivity after each load; used to resolve `open`. */
    var channels: List<Channel> = emptyList()

    private val main = Handler(Looper.getMainLooper())
    private val net = Executors.newSingleThreadExecutor { r -> Thread(r, "watchy-remote").apply { isDaemon = true } }
    private val netCtx = net.asCoroutineDispatcher()
    private val audio by lazy { app.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val nsd by lazy { app.getSystemService(Context.NSD_SERVICE) as NsdManager }

    @Volatile private var creds: RemoteCreds? = null
    private var running = false
    private var scope: CoroutineScope? = null
    private var started = 0
    private var current: Activity? = null
    private var target: RemoteTarget? = null
    private var port = 0
    private var addrs: List<String> = emptyList()
    private var nsdListener: NsdManager.RegistrationListener? = null
    private var lastMismatch = 0L
    private var relayRetried = false
    private val greeted = HashSet<String>()
    private val names = HashMap<String, String>()
    private var statePending = false
    private val sendStateNow = Runnable { statePending = false; sendState() }

    private val server = RemoteServer({ creds }, object : RemoteServer.Listener {
        override fun onConnected(conn: DirectConn, name: String?) {
            main.post {
                if (!running) return@post
                if (name != null) names[conn.controllerId] = name
                greet(conn.controllerId)
                state()?.let { s -> net.execute { conn.send(s.toJson()) } }
            }
        }
        override fun onMessage(conn: DirectConn, msg: JSONObject) {
            val cmd = RemoteCommand.parse(msg) ?: return
            main.post { handle(cmd, conn.controllerId) { m -> net.execute { conn.send(m) } } }
        }
        override fun onClosed(conn: DirectConn) {}
        override fun onKeyMismatch() { main.post { refetchAfterMismatch() } }
    })

    private val relay: RemoteRelay = RemoteRelay(app.api.http, RemoteRelay.relayUrl(BuildConfig.AUTH_ORIGIN), object : RemoteRelay.Listener {
        override fun onReady(deviceId: String) { main.post { if (running) sendState() } }
        override fun onMessage(from: String, msg: JSONObject) {
            val cmd = RemoteCommand.parse(msg) ?: return
            main.post { handle(cmd, from) { m -> net.execute { relay.send(from, m) } } }
        }
        override fun onRejected(reason: String) { main.post { onRelayRejected() } }
    })

    // ---- Targets

    fun attach(t: RemoteTarget) { target = t; stateChanged() }

    fun detach(t: RemoteTarget) { if (target === t) target = null }

    /** Targets call it on any change; sends state, coalesced over 250 ms. */
    fun stateChanged() {
        if (!running || statePending) return
        statePending = true
        main.postDelayed(sendStateNow, STATE_COALESCE_MS)
    }

    // ---- Lifecycle

    private fun check() {
        val want = started > 0 && app.api.signedIn && app.api.auth.token != null
        if (want && !running) start() else if (!want && running) stop()
    }

    private fun start() {
        running = true
        relayRetried = false
        greeted.clear(); names.clear()
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = s
        s.launch {
            creds = withContext(Dispatchers.IO) { app.api.auth.savedRemoteKey() }
            port = withContext(netCtx) { runCatching { server.start() }.getOrDefault(0) }
            addrs = withContext(Dispatchers.IO) { lanAddrs() }
            val token = app.api.auth.token ?: return@launch
            val name = deviceName()
            val lan = lan()
            net.execute { relay.start(token, name, lan) }
            registerNsd()
            fetchKey()
            launch { // remote key: every 6 h (every minute until we have one)
                while (isActive) { delay(if (creds == null) KEY_RETRY_MS else KEY_REFRESH_MS); fetchKey() }
            }
            launch { // LAN addresses for the relay's presence
                while (isActive) {
                    delay(LAN_CHECK_MS)
                    val a = withContext(Dispatchers.IO) { lanAddrs() }
                    if (a != addrs) {
                        addrs = a
                        val n = deviceName(); val l = lan()
                        net.execute { relay.update(n, l) }
                    }
                }
            }
            launch { // periodic state while playing
                while (isActive) { delay(PLAYING_TICK_MS); if (target?.nowPlaying?.playing == true) sendState() }
            }
        }
    }

    private fun stop() {
        running = false
        scope?.cancel(); scope = null
        main.removeCallbacks(sendStateNow); statePending = false
        unregisterNsd()
        port = 0
        greeted.clear(); names.clear()
        net.execute { relay.stop(); server.stop() }
    }

    private suspend fun fetchKey() {
        try {
            val c = app.api.auth.remoteKey()
            val old = creds
            creds = c
            if (old == null || old.keyId != c.keyId || old.deviceId != c.deviceId) registerNsd()
        } catch (e: CancellationException) {
            throw e
        } catch (e: AuthException) {
            toSignIn()
        } catch (e: Exception) {
            Log.d(TAG, "remote key unavailable")
        }
    }

    private fun refetchAfterMismatch() {
        if (!running) return
        val now = SystemClock.elapsedRealtime()
        if (lastMismatch != 0L && now - lastMismatch < MISMATCH_MIN_MS) return
        lastMismatch = now
        scope?.launch { fetchKey() }
    }

    private fun onRelayRejected() {
        if (!running) return
        net.execute { relay.stop() }
        scope?.launch {
            try {
                app.api.refresh()
                // Still signed in: rejoin once per foreground session (a second rejection leaves the relay off).
                val token = app.api.auth.token
                if (!relayRetried && token != null) {
                    relayRetried = true
                    val n = deviceName(); val l = lan()
                    net.execute { relay.start(token, n, l) }
                }
            }
            catch (e: CancellationException) { throw e }
            catch (e: AuthException) { toSignIn() }
            catch (e: Exception) { /* offline: keep the session; the relay stays off until the next start */ }
        }
    }

    /** Session ended: stop the hub and go to sign-in, as MainActivity does. */
    private fun toSignIn() {
        stop()
        val a = current ?: return
        a.startActivity(Intent(a, SignInActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        a.finish()
    }

    // ---- NSD

    private fun registerNsd() {
        unregisterNsd()
        val c = creds ?: return
        if (!running || port == 0) return
        val info = NsdServiceInfo().apply {
            serviceName = deviceName()
            serviceType = SERVICE_TYPE
            port = this@RemoteHub.port
            setAttribute("v", "1")
            setAttribute("id", c.deviceId)
            setAttribute("acct", RemoteCrypto.acctTag(c.key))
            setAttribute("kind", "tv")
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {}
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) { Log.d(TAG, "nsd register failed $errorCode") }
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        nsdListener = l
        runCatching { nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l) }
    }

    private fun unregisterNsd() {
        val l = nsdListener ?: return
        nsdListener = null
        runCatching { nsd.unregisterService(l) }
    }

    // ---- Commands (main thread)

    private fun handle(cmd: RemoteCommand, controllerId: String, reply: (JSONObject) -> Unit) {
        if (!running) return
        greet(controllerId)
        val before = state()?.copy(at = 0)
        val err: String? = try {
            when (cmd) {
                is RemoteCommand.GetState -> null
                is RemoteCommand.Open -> open(cmd)
                is RemoteCommand.Play, is RemoteCommand.Pause -> target.let { if (it == null) RemoteErr.NOT_PLAYING else it.onRemote(cmd) }
                is RemoteCommand.Stop -> target?.onRemote(cmd)
                is RemoteCommand.Volume -> volume { max ->
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, (cmd.level * max + 50) / 100, 0)
                }
                is RemoteCommand.VolumeStep -> volume { max ->
                    if (cmd.delta != 0) {
                        val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                        var step = Math.round(cmd.delta * max / 100f)
                        if (step == 0) step = if (cmd.delta > 0) 1 else -1
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (cur + step).coerceIn(0, max), 0)
                    }
                }
                is RemoteCommand.Mute -> volume { _ ->
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (cmd.on) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE, 0)
                }
                is RemoteCommand.Unsupported -> RemoteErr.UNSUPPORTED
                is RemoteCommand.Bad -> RemoteErr.FAILED
            }
        } catch (e: Exception) {
            Log.d(TAG, "remote command failed: ${e.javaClass.simpleName}")
            RemoteErr.FAILED
        }
        reply(RemoteMsg.ack(cmd.id, err))
        if (cmd is RemoteCommand.GetState || state()?.copy(at = 0) != before) sendState()
    }

    private fun open(cmd: RemoteCommand.Open): String? {
        val t = target
        if (channels.isEmpty() || t == null) return RemoteErr.BUSY
        if (channels.none { it.id == cmd.channel }) return RemoteErr.UNKNOWN_CHANNEL
        return t.onRemote(cmd)
    }

    private inline fun volume(set: (max: Int) -> Unit): String? {
        if (audio.isVolumeFixed) return RemoteErr.UNSUPPORTED
        set(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
        return null
    }

    private fun greet(controllerId: String) {
        if (!greeted.add(controllerId)) return
        val name = names[controllerId]
        Toast.makeText(app, if (name != null) "Connected to $name" else "Connected to a Watchy remote", Toast.LENGTH_SHORT).show()
    }

    // ---- State

    private fun state(): RemoteState? {
        val t = target ?: return null
        val screen = t.remoteScreen
        val np = if (screen == "player") t.nowPlaying else null
        val fixed = audio.isVolumeFixed
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val vol = if (fixed || max <= 0) null else (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 + max / 2) / max
        return RemoteState(
            screen = screen,
            playing = np?.playing ?: false, buffering = np?.buffering ?: false,
            channel = np?.channel, title = np?.title, feed = np?.feed,
            volume = vol, muted = if (fixed) null else audio.isStreamMute(AudioManager.STREAM_MUSIC),
            canVolume = !fixed, at = System.currentTimeMillis(),
        )
    }

    private fun sendState() {
        if (!running) return
        val s = state() ?: return
        val direct = s.toJson()
        val published = s.toJson()
        net.execute { server.broadcast(direct); relay.publish(published) }
    }

    // ---- Helpers

    private fun deviceName() = Auth.deviceName(app)

    private fun lan(): RemoteRelay.Lan? = if (port == 0 || addrs.isEmpty()) null else RemoteRelay.Lan(addrs, port)

    /** IPv4, not loopback, site-local addresses of the up interfaces. */
    private fun lanAddrs(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress && it.isSiteLocalAddress }
            .mapNotNull { it.hostAddress }
            .distinct().sorted()
    }.getOrDefault(emptyList())

    // ---- ActivityLifecycleCallbacks (registered by WatchyApp)

    override fun onActivityStarted(activity: Activity) { started++; current = activity; check() }
    override fun onActivityStopped(activity: Activity) { started = (started - 1).coerceAtLeast(0); check() }
    override fun onActivityResumed(activity: Activity) { current = activity }
    override fun onActivityDestroyed(activity: Activity) { if (current === activity) current = null }
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    companion object {
        private const val TAG = "WatchyRemote"
        private const val SERVICE_TYPE = "_watchy._tcp"
        private const val STATE_COALESCE_MS = 250L
        private const val PLAYING_TICK_MS = 15_000L
        private const val LAN_CHECK_MS = 30_000L
        private const val KEY_REFRESH_MS = 6 * 60 * 60 * 1000L
        private const val KEY_RETRY_MS = 60_000L
        private const val MISMATCH_MIN_MS = 60_000L
    }
}

val Context.remote: RemoteHub get() = (applicationContext as WatchyApp).remote
