# Android TV remote-control receiver (contract for task C1)

Implements the receiver side of `../watchy/docs/remote-control.md` (v1) on Android TV. That
doc is the source of truth for the wire format; this file fixes how the Android code is split
and the Kotlin interfaces between the pieces. Stack: `android-views`.

## Decisions (PM, 2026-11-28)
- **No new dependency.** The LAN server is a small RFC 6455 server on `java.net.ServerSocket`
  (text, close, ping/pong, continuation; no extensions). The relay client is OkHttp's
  WebSocket. Base64url, hex and HMAC-SHA256 come from okio `ByteString` (API 23 safe; never
  `java.util.Base64`, which is API 26).
- `RemoteProtocol.kt`, `RemoteServer.kt` and `RemoteRelay.kt` are **pure JVM** (org.json,
  okio/OkHttp, `java.*`, `javax.crypto`; no `android.*`) so they run in JVM unit tests.
- The controller may add an optional `"name"` to its `auth` message; the toast uses it
  ("Connected to Marcus's iPhone"), else "Connected to a Watchy remote". FOLLOW-UP watchy:
  add `name` to `auth` in the contract.
- `volume_step.delta` is in percentage points (−10…10) and always moves at least one device
  step when non-zero. `volume.level` maps to `round(level × max / 100)`.
- `settings` reports `screen: "home"` (the contract has no settings screen).
- `open` with no channel list loaded yet → `busy`. An `open` while signed out can't arrive:
  the hub only runs while signed in.
- Relay close 4401 (`bad_token`/`revoked`) does not sign out directly: the hub runs
  `api.refresh()`, and only its `AuthException` sends the TV to sign-in.
- Relay close 4409 (`replaced`) stops the relay client without reconnecting.

## Files and owners
| File (`android/app/src/main/java/me/watchy/tv/`) | Owner |
| --- | --- |
| `RemoteProtocol.kt` (crypto, handshake, frames, commands, state, `Ws` codec) | logic-builder |
| `RemoteServer.kt` (LAN WebSocket server) | logic-builder |
| `RemoteRelay.kt` (relay client) | logic-builder |
| `Auth.kt` (`token`, `remoteKey()`, `savedRemoteKey()`, key storage) | logic-builder |
| `Remote.kt` (`RemoteHub`: lifecycle, NSD, AudioManager, dispatch, state, toast) | wiring-builder |
| `WatchyApp.kt`, `MainActivity.kt`, `PlayerActivity.kt`, `AndroidManifest.xml` | wiring-builder |

## Contract
```kotlin
// ===== RemoteProtocol.kt (pure JVM) =====
object RemoteCrypto {
    fun b64url(b: ByteArray): String              // URL-safe, no padding
    fun unb64url(s: String): ByteArray            // accepts missing padding; IllegalArgumentException if invalid
    fun hmac(key: ByteArray, msg: String): ByteArray   // HMAC-SHA256 over UTF-8
    fun acctTag(key: ByteArray): String           // lowercase hex of the first 8 bytes of hmac(key, "watchy-acct") (16 chars)
    fun nonce(): String                           // 16 SecureRandom bytes, b64url
    fun same(a: String, b: String): Boolean       // constant time (MessageDigest.isEqual on UTF-8)
}

/** Remote key from GET /api/remote/key. `key` is the decoded 32 bytes. */
class RemoteCreds(val key: ByteArray, val keyId: String, val deviceId: String)

/** Receiver side of the direct handshake. One per connection. */
class ReceiverHandshake(creds: RemoteCreds, val nonce: String = RemoteCrypto.nonce()) {
    fun hello(): String                           // {"type":"hello","v":1,"device_id":R,"key_id":K,"nonce":Nr}
    fun onAuth(text: String): HandshakeResult
}
sealed class HandshakeResult {
    /** reply = {"type":"auth_ok","mac":M2}; session = S (32 raw bytes); name = optional "name" from auth. */
    class Ok(val reply: String, val controllerId: String, val session: ByteArray, val name: String?) : HandshakeResult()
    /** reason "key_mismatch" (key_id differs) or "bad_mac" (bad mac, bad JSON, wrong type, missing field). Close 4401. */
    class Fail(val reason: String) : HandshakeResult()
}
// M1 = b64url(hmac(key, "watchy-remote-v1|controller|$Nr|$Nc|$R"))
// M2 = b64url(hmac(key, "watchy-remote-v1|receiver|$Nr|$Nc|$C"))
// S  = hmac(key, "watchy-remote-v1|session|$Nr|$Nc")

/** Signed frames after the handshake: "<b64url(hmac(S, json))>.<json>". */
class FrameCodec(session: ByteArray) {
    fun seal(msg: JSONObject): String             // sets msg["seq"] = next outgoing seq (1, 2, …), then signs msg.toString()
    fun open(frame: String): JSONObject           // splits at the first '.', checks mac over the exact json text,
                                                  // requires "seq" > last accepted; throws FrameException
}
class FrameException(val reason: String) : Exception(reason)   // "bad_mac" | "replay"

sealed class RemoteCommand {
    abstract val id: String
    class GetState(override val id: String) : RemoteCommand()
    class Open(override val id: String, val channel: String) : RemoteCommand()
    class Play(override val id: String) : RemoteCommand()
    class Pause(override val id: String) : RemoteCommand()
    class Stop(override val id: String) : RemoteCommand()
    class Volume(override val id: String, val level: Int) : RemoteCommand()        // clamped 0..100
    class VolumeStep(override val id: String, val delta: Int) : RemoteCommand()    // clamped -10..10
    class Mute(override val id: String, val on: Boolean) : RemoteCommand()
    class Unsupported(override val id: String, val type: String) : RemoteCommand() // unknown type → ack "unsupported"
    class Bad(override val id: String) : RemoteCommand()                           // known type, missing/invalid field → ack "failed"
    companion object {
        /** null when the message has no string "id" (ignored, no ack). */
        fun parse(msg: JSONObject): RemoteCommand?
    }
}

object RemoteErr {
    const val UNKNOWN_CHANNEL = "unknown_channel"; const val NOT_PLAYING = "not_playing"
    const val SIGNED_OUT = "signed_out"; const val UNSUPPORTED = "unsupported"
    const val BUSY = "busy"; const val FAILED = "failed"
}
object RemoteMsg {
    fun ack(id: String, error: String? = null): JSONObject  // {"type":"ack","id","ok":true} or {"type":"ack","id","ok":false,"error"}
}

data class RemoteState(
    val screen: String,          // "home" | "guide" | "player" | "signin"
    val playing: Boolean, val buffering: Boolean,
    val channel: String?, val title: String?, val feed: String?,   // only written when screen == "player"
    val volume: Int?, val muted: Boolean?,                         // JSON null when null
    val canVolume: Boolean, val at: Long,
) { fun toJson(): JSONObject }   // {"type":"state","screen",…,"can_volume","at"}

/** Minimal RFC 6455 server-side codec. */
object Ws {
    const val CONT = 0; const val TEXT = 1; const val BINARY = 2; const val CLOSE = 8; const val PING = 9; const val PONG = 10
    const val MAX_FRAME = 65536
    class Frame(val fin: Boolean, val opcode: Int, val payload: ByteArray)
    class TooBig : java.io.IOException("frame too big")
    fun acceptKey(secWebSocketKey: String): String   // standard base64 (with padding) of SHA-1(key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11")
    /** Reads one client frame (must be masked, else IOException). null on clean EOF. Payload > maxLen → TooBig. */
    fun read(input: java.io.InputStream, maxLen: Int = MAX_FRAME): Frame?
    fun write(out: java.io.OutputStream, opcode: Int, payload: ByteArray)  // unmasked, FIN set; caller synchronizes
    fun closePayload(code: Int, reason: String): ByteArray
    /** Parses the HTTP upgrade request head (lines up to the blank line). Header names lowercased. */
    class Upgrade(val path: String, val headers: Map<String, String>)
    fun readUpgrade(input: java.io.InputStream): Upgrade?   // null if not a GET … HTTP/1.1 request or head > 8 KB
}

// ===== RemoteServer.kt (pure JVM) =====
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
    val port: Int                              // bound port, 0 when stopped
    fun start(preferred: Int = 47800): Int     // binds 0.0.0.0:preferred, else any free port; idempotent; returns the port
    fun stop()                                 // closes the socket and every connection
    fun connections(): List<DirectConn>
    fun broadcast(msg: JSONObject)             // send() to every connection
}
class DirectConn internal constructor(/*…*/) {
    val controllerId: String
    val address: String
    fun send(msg: JSONObject)                  // thread-safe; FrameCodec.seal; drops silently when closed
    fun close(code: Int, reason: String)
}
// Behaviour:
// - Path must be "/remote" with Upgrade: websocket and Sec-WebSocket-Key, else HTTP 404/400 and close.
// - creds() == null → HTTP 503. Address with ≥5 failed handshakes in the last 60 s → HTTP 429.
// - Already 4 authenticated controllers → upgrade, then close 1013 "busy".
// - Receiver sends hello right after the 101; 5 s to receive a valid auth, else close 4401 "timeout".
// - Fail → close 4401 with the reason (key_mismatch also calls onKeyMismatch); counts as a failed handshake.
// - After Ok: send reply, then frames via FrameCodec; FrameException → close 4401 with its reason.
// - Server pings every 20 s; no frame of any kind for 45 s → close 1001. Answers pings with pongs.
// - Close frame → echo close, end. Frame > 64 KB → close 1009. Unmasked/invalid → close 1002.
// - Never logs keys, MACs or message bodies.

// ===== RemoteRelay.kt (pure JVM) =====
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
    val ready: Boolean
    fun start(token: String, name: String, lan: Lan?)  // connects and joins as receiver; idempotent
    fun update(name: String, lan: Lan?)        // sends {"type":"update",…} when ready; always kept for the next join
    fun send(to: String, msg: JSONObject)      // {"type":"send","to","msg"} when ready, else dropped
    fun publish(msg: JSONObject)               // {"type":"publish","msg"} when ready, else dropped
    fun stop()
    companion object {
        fun relayUrl(origin: String): String   // "https://h" → "wss://h/api/remote/ws"; "http://h" → "ws://h/api/remote/ws"
        fun joinMsg(token: String, name: String, lan: Lan?): JSONObject  // {"type":"join","token","role":"receiver","name","lan":{"addrs","port"}?}
        val BACKOFF_MS: LongArray              // 1000, 2000, 4000, 8000, 16000, 30000 (stays at 30 s)
    }
}
// Reconnect with BACKOFF_MS after any failure or close, reset after "ready"; 4429 waits at least 30 s.
// No reconnect after stop(), 4401 (→ onRejected) or 4409 "replaced". An {"type":"error"} frame is ignored.
// The client pings every 30 s (OkHttp pingInterval). Never logs the token.

// ===== Auth.kt additions =====
val token: String?                             // the saved device token, null for v1 sessions
suspend fun remoteKey(): RemoteCreds           // GET $origin/api/remote/key, Bearer token, on Dispatchers.IO;
                                               // 200 → parse + save (encrypted) + return; 401 → clear() + AuthException;
                                               // no token, network error, other status or bad body → ApiException
fun savedRemoteKey(): RemoteCreds?             // last saved key, or null
// Storage: TokenStore gets a prefKey parameter (default stays "token_enc"); the remote key is stored as JSON
// {"key","key_id","device_id"} in a second TokenStore with prefKey "remote_key_enc" (same Keystore alias).
// clear() also removes "remote_key_enc".

// ===== Remote.kt (Android) =====
/** Implemented by MainActivity and PlayerActivity. Called on the main thread. */
interface RemoteTarget {
    val remoteScreen: String                   // "home" | "guide" | "player"
    val nowPlaying: NowPlaying?                // player only
    /** Open, Play, Pause, Stop. Returns null (ok) or a RemoteErr code. */
    fun onRemote(cmd: RemoteCommand): String?
}
class NowPlaying(val channel: String, val title: String, val feed: String, val playing: Boolean, val buffering: Boolean)

class RemoteHub(private val app: Application) {
    var channels: List<Channel>                // set by MainActivity after each load; used to resolve `open`
    fun attach(t: RemoteTarget)                // onResume
    fun detach(t: RemoteTarget)                // onPause
    fun stateChanged()                         // targets call it on any change; sends state (coalesced 250 ms)
}
val Context.remote: RemoteHub                 // from WatchyApp, like Context.api

/** Builds the player intent (extras ids, urls, titles, roles, index). Used by MainActivity and the hub. */
fun PlayerActivity.Companion.intent(ctx: Context, list: List<Channel>, c: Channel): Intent
```

## Hub behaviour (Remote.kt)
- Runs while any activity is started **and** `api.signedIn` and `api.auth.token != null`
  (ActivityLifecycleCallbacks count). Re-checked on every activity start; stops when the
  count reaches 0 or the session ends.
- Start: `savedRemoteKey()` first, then `remoteKey()` (IO); refetch every 6 h and after
  `onKeyMismatch` (at most once a minute). Then `RemoteServer.start()`, NSD
  `registerService` (`_watchy._tcp`, name `Auth.deviceName`, port, TXT `v=1`, `id`, `acct`
  = `acctTag`, `kind=tv`), and `RemoteRelay.start(token, name, lan)`. A key change
  re-registers NSD. LAN addresses: IPv4, not loopback, site-local, from `NetworkInterface`;
  checked every 30 s, a change calls `relay.update`.
- Commands (from either path, handled on the main thread): `get_state` → ack + state;
  `volume`/`volume_step`/`mute` → AudioManager `STREAM_MUSIC` (flags 0), `unsupported` when
  `isVolumeFixed`; `open` → resolve in `channels` (`unknown_channel` if missing, `busy` if
  the list is empty or no target is attached) then `target.onRemote(Open)`; `play`, `pause`,
  `stop` → `target.onRemote`, or `not_playing` / ok when no target. `Unsupported` →
  `unsupported`, `Bad` → `failed`. Every command gets exactly one ack on the path it came
  from (direct: `conn.send`; relay: `relay.send(from, …)`), then a state if anything changed.
- State: `screen` from the attached target (none attached → skip), volume/muted from
  AudioManager (null when fixed), `at` = now. Sent to every direct connection and published
  on the relay after every change, after each `get_state`, and every 15 s while playing.
- Toast "Connected to <name>" the first time each controller id sends a command or connects
  directly in a foreground session (reset when the hub stops).
- Relay `onRejected`: stop the relay, run `api.refresh()`; on `AuthException` stop the hub and
  start SignInActivity from the current activity (CLEAR_TASK), as MainActivity does.
- Never log the key, token, MACs or message bodies; device ids only.

## Activities
- `PlayerActivity`: `launchMode="singleTop"`; extra `ids` (channel ids, parallel to `urls`);
  `onNewIntent` replaces the lists and tunes. `onRemote`: Open → same list contains it: switch
  index and tune, else `startActivity(intent(this, remote.channels, c))`; Play/Pause →
  `player.play()/pause()`; Stop → `finish()`. `nowPlaying` from the current index (title = game,
  feed = the OSD feed line), `playing` = `playWhenReady`, `buffering` = `STATE_BUFFERING`.
  Calls `remote.stateChanged()` on tune, playWhenReady and playback-state changes.
- `MainActivity`: `remoteScreen` = `"guide"` on Guide, else `"home"`; Open →
  `startActivity(intent(…))`; Play/Pause → `not_playing`; Stop → show Home, ok. Sets
  `remote.channels` after each load, calls `stateChanged()` on page changes.
