package me.watchy.tv

import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom

// Watchy remote control v1, receiver side (see docs/remote-receiver.md and
// ../watchy/docs/remote-control.md). Pure JVM: no android.* so it runs in unit tests.
// Never log keys, MACs, nonces or message bodies.

object RemoteCrypto {
    private val random = SecureRandom()
    private val B64URL = Regex("^[A-Za-z0-9_-]*={0,2}$")

    /** URL-safe base64, no padding. */
    fun b64url(b: ByteArray): String = b.toByteString().base64Url().trimEnd('=')

    /** Accepts missing padding; IllegalArgumentException if invalid. */
    fun unb64url(s: String): ByteArray {
        val body = s.trimEnd('=')
        if (!B64URL.matches(s) || body.length % 4 == 1) throw IllegalArgumentException("invalid base64url")
        return body.decodeBase64()?.toByteArray() ?: throw IllegalArgumentException("invalid base64url")
    }

    /** HMAC-SHA256 over the UTF-8 bytes of [msg]. */
    fun hmac(key: ByteArray, msg: String): ByteArray = msg.encodeUtf8().hmacSha256(key.toByteString()).toByteArray()

    /** Lowercase hex of the first 8 bytes of hmac(key, "watchy-acct") (16 chars). */
    fun acctTag(key: ByteArray): String = hmac(key, "watchy-acct").copyOf(8).toByteString().hex()

    /** 16 SecureRandom bytes, b64url. */
    fun nonce(): String = ByteArray(16).also { random.nextBytes(it) }.let(::b64url)

    /** Constant-time comparison. */
    fun same(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
}

/** Remote key from GET /api/remote/key. `key` is the decoded 32 bytes. */
class RemoteCreds(val key: ByteArray, val keyId: String, val deviceId: String)

/** Receiver side of the direct handshake. One per connection. */
class ReceiverHandshake(private val creds: RemoteCreds, val nonce: String = RemoteCrypto.nonce()) {

    fun hello(): String = JSONObject()
        .put("type", "hello").put("v", 1).put("device_id", creds.deviceId)
        .put("key_id", creds.keyId).put("nonce", nonce).toString()

    fun onAuth(text: String): HandshakeResult {
        val msg = try { JSONObject(text) } catch (e: JSONException) { return HandshakeResult.Fail(BAD_MAC) }
        if (msg.opt("type") != "auth") return HandshakeResult.Fail(BAD_MAC)
        val keyId = msg.str("key_id") ?: return HandshakeResult.Fail(BAD_MAC)
        if (keyId != creds.keyId) return HandshakeResult.Fail(KEY_MISMATCH)
        val c = msg.str("device_id") ?: return HandshakeResult.Fail(BAD_MAC)
        val nc = msg.str("nonce") ?: return HandshakeResult.Fail(BAD_MAC)
        val mac = msg.str("mac") ?: return HandshakeResult.Fail(BAD_MAC)
        val r = creds.deviceId
        val m1 = RemoteCrypto.b64url(RemoteCrypto.hmac(creds.key, "watchy-remote-v1|controller|$nonce|$nc|$r"))
        // MACs are accepted with or without padding.
        if (!RemoteCrypto.same(mac.trimEnd('='), m1)) return HandshakeResult.Fail(BAD_MAC)
        val m2 = RemoteCrypto.b64url(RemoteCrypto.hmac(creds.key, "watchy-remote-v1|receiver|$nonce|$nc|$c"))
        val session = RemoteCrypto.hmac(creds.key, "watchy-remote-v1|session|$nonce|$nc")
        val name = (msg.opt("name") as? String)?.trim()?.ifEmpty { null }
        return HandshakeResult.Ok(JSONObject().put("type", "auth_ok").put("mac", m2).toString(), c, session, name)
    }

    private fun JSONObject.str(k: String): String? = (opt(k) as? String)?.ifEmpty { null }

    private companion object {
        const val BAD_MAC = "bad_mac"
        const val KEY_MISMATCH = "key_mismatch"
    }
}

sealed class HandshakeResult {
    /** reply = {"type":"auth_ok","mac":M2}; session = S (32 raw bytes); name = optional "name" from auth. */
    class Ok(val reply: String, val controllerId: String, val session: ByteArray, val name: String?) : HandshakeResult()
    /** reason "key_mismatch" (key_id differs) or "bad_mac" (bad mac, bad JSON, wrong type, missing field). Close 4401. */
    class Fail(val reason: String) : HandshakeResult()
}

class FrameException(val reason: String) : Exception(reason)   // "bad_mac" | "replay"

/** Signed frames after the handshake: "<b64url(hmac(S, json))>.<json>". */
class FrameCodec(private val session: ByteArray) {
    private var outSeq = 0L
    private var inSeq = 0L

    /** Sets msg["seq"] = next outgoing seq (1, 2, …), then signs msg.toString(). */
    @Synchronized
    fun seal(msg: JSONObject): String {
        msg.put("seq", ++outSeq)
        val json = msg.toString()
        return RemoteCrypto.b64url(RemoteCrypto.hmac(session, json)) + "." + json
    }

    /** Checks the MAC over the exact json text and that "seq" increases; throws [FrameException]. */
    @Synchronized
    fun open(frame: String): JSONObject {
        val dot = frame.indexOf('.')
        if (dot < 0) throw FrameException("bad_mac")
        val mac = frame.substring(0, dot)
        val json = frame.substring(dot + 1)
        if (!RemoteCrypto.same(mac.trimEnd('='), RemoteCrypto.b64url(RemoteCrypto.hmac(session, json)))) throw FrameException("bad_mac")
        val msg = try { JSONObject(json) } catch (e: JSONException) { throw FrameException("bad_mac") }
        val seq = (msg.opt("seq") as? Number)?.toDouble()
        if (seq == null || seq.isNaN() || seq != Math.floor(seq) || seq <= inSeq) throw FrameException("replay")
        inSeq = seq.toLong()
        return msg
    }
}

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
        fun parse(msg: JSONObject): RemoteCommand? {
            val id = msg.opt("id") as? String ?: return null
            val type = msg.opt("type") as? String ?: ""
            return when (type) {
                "get_state" -> GetState(id)
                "open" -> (msg.opt("channel") as? String)?.ifEmpty { null }?.let { Open(id, it) } ?: Bad(id)
                "play" -> Play(id)
                "pause" -> Pause(id)
                "stop" -> Stop(id)
                "volume" -> int(msg, "level")?.let { Volume(id, it.coerceIn(0, 100)) } ?: Bad(id)
                "volume_step" -> int(msg, "delta")?.let { VolumeStep(id, it.coerceIn(-10, 10)) } ?: Bad(id)
                "mute" -> (msg.opt("on") as? Boolean)?.let { Mute(id, it) } ?: Bad(id)
                else -> Unsupported(id, type)
            }
        }

        /** A JSON number rounded to Int (saturating); null when missing, not a number or not finite. */
        private fun int(msg: JSONObject, k: String): Int? {
            val d = (msg.opt(k) as? Number)?.toDouble() ?: return null
            if (d.isNaN() || d.isInfinite()) return null
            return Math.round(d.coerceIn(Int.MIN_VALUE.toDouble(), Int.MAX_VALUE.toDouble())).toInt()
        }
    }
}

object RemoteErr {
    const val UNKNOWN_CHANNEL = "unknown_channel"; const val NOT_PLAYING = "not_playing"
    const val SIGNED_OUT = "signed_out"; const val UNSUPPORTED = "unsupported"
    const val BUSY = "busy"; const val FAILED = "failed"
}

object RemoteMsg {
    /** {"type":"ack","id","ok":true} or {"type":"ack","id","ok":false,"error"}. */
    fun ack(id: String, error: String? = null): JSONObject {
        val j = JSONObject().put("type", "ack").put("id", id).put("ok", error == null)
        if (error != null) j.put("error", error)
        return j
    }
}

data class RemoteState(
    val screen: String,          // "home" | "guide" | "player" | "signin"
    val playing: Boolean, val buffering: Boolean,
    val channel: String?, val title: String?, val feed: String?,   // only written when screen == "player"
    val volume: Int?, val muted: Boolean?,                         // JSON null when null
    val canVolume: Boolean, val at: Long,
) {
    fun toJson(): JSONObject {
        val j = JSONObject().put("type", "state").put("screen", screen)
            .put("playing", playing).put("buffering", buffering)
        if (screen == "player") {
            j.put("channel", channel ?: JSONObject.NULL).put("title", title ?: JSONObject.NULL).put("feed", feed ?: JSONObject.NULL)
        }
        return j.put("volume", volume ?: JSONObject.NULL).put("muted", muted ?: JSONObject.NULL)
            .put("can_volume", canVolume).put("at", at)
    }
}

/** Minimal RFC 6455 server-side codec. */
object Ws {
    const val CONT = 0; const val TEXT = 1; const val BINARY = 2; const val CLOSE = 8; const val PING = 9; const val PONG = 10
    const val MAX_FRAME = 65536
    private const val GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
    private const val MAX_HEAD = 8192

    class Frame(val fin: Boolean, val opcode: Int, val payload: ByteArray)
    class TooBig : IOException("frame too big")

    /** Standard base64 (with padding) of SHA-1(key + GUID). */
    fun acceptKey(secWebSocketKey: String): String = (secWebSocketKey.trim() + GUID).encodeUtf8().sha1().base64()

    /** Reads one client frame (must be masked, else IOException). null on clean EOF. Payload > maxLen → TooBig. */
    fun read(input: InputStream, maxLen: Int = MAX_FRAME): Frame? {
        val b0 = input.read()
        if (b0 < 0) return null
        val b1 = byte(input)
        if (b0 and 0x70 != 0) throw IOException("reserved bits set")
        val fin = b0 and 0x80 != 0
        val opcode = b0 and 0x0f
        if (opcode !in CONT..BINARY && opcode !in CLOSE..PONG) throw IOException("bad opcode")
        if (b1 and 0x80 == 0) throw IOException("unmasked frame")
        var len = (b1 and 0x7f).toLong()
        if (len == 126L) len = ((byte(input) shl 8) or byte(input)).toLong()
        else if (len == 127L) {
            len = 0
            repeat(8) { len = (len shl 8) or byte(input).toLong() }
            if (len < 0) throw TooBig()
        }
        if (opcode >= CLOSE && (len > 125 || !fin)) throw IOException("bad control frame")
        if (len > maxLen) throw TooBig()
        val mask = ByteArray(4).also { full(input, it) }
        val payload = ByteArray(len.toInt()).also { full(input, it) }
        for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i and 3].toInt()).toByte()
        return Frame(fin, opcode, payload)
    }

    /** Unmasked, FIN set; the caller synchronizes. */
    fun write(out: OutputStream, opcode: Int, payload: ByteArray) {
        val n = payload.size
        val head = when {
            n < 126 -> byteArrayOf((0x80 or opcode).toByte(), n.toByte())
            n < 65536 -> byteArrayOf((0x80 or opcode).toByte(), 126, (n shr 8).toByte(), n.toByte())
            else -> ByteArray(10).also {
                it[0] = (0x80 or opcode).toByte(); it[1] = 127
                for (i in 0 until 8) it[9 - i] = (n.toLong() shr (8 * i)).toByte()
            }
        }
        val buf = ByteArray(head.size + n)
        System.arraycopy(head, 0, buf, 0, head.size)
        System.arraycopy(payload, 0, buf, head.size, n)
        out.write(buf)
        out.flush()
    }

    /** 2-byte code + UTF-8 reason (cut to fit a control frame). */
    fun closePayload(code: Int, reason: String): ByteArray {
        var r = reason.toByteArray(Charsets.UTF_8)
        if (r.size > 123) r = r.copyOf(123)
        val out = ByteArray(2 + r.size)
        out[0] = (code shr 8).toByte(); out[1] = code.toByte()
        System.arraycopy(r, 0, out, 2, r.size)
        return out
    }

    /** Parses the HTTP upgrade request head (lines up to the blank line). Header names lowercased. */
    class Upgrade(val path: String, val headers: Map<String, String>)

    /** null if not a GET … HTTP/1.1 request or head > 8 KB. Reads byte by byte, so frames after it stay unread. */
    fun readUpgrade(input: InputStream): Upgrade? {
        val buf = ByteArrayOutputStream()
        var last4 = 0
        while (true) {
            val b = input.read()
            if (b < 0) return null
            buf.write(b)
            if (buf.size() > MAX_HEAD) return null
            last4 = (last4 shl 8) or b
            if (last4 == 0x0d0a0d0a || (last4 and 0xffff) == 0x0a0a) break
        }
        val lines = String(buf.toByteArray(), Charsets.ISO_8859_1).split("\n").map { it.trimEnd('\r') }
        val req = lines.first().split(" ")
        if (req.size != 3 || req[0] != "GET" || req[2] != "HTTP/1.1" || req[1].isEmpty()) return null
        val headers = HashMap<String, String>()
        for (line in lines.drop(1)) {
            if (line.isEmpty()) continue
            val c = line.indexOf(':')
            if (c <= 0) continue
            headers[line.substring(0, c).trim().lowercase()] = line.substring(c + 1).trim()
        }
        return Upgrade(req[1], headers)
    }

    private fun byte(input: InputStream): Int {
        val b = input.read()
        if (b < 0) throw EOFException()
        return b
    }

    private fun full(input: InputStream, b: ByteArray) {
        var off = 0
        while (off < b.size) {
            val n = input.read(b, off, b.size - off)
            if (n < 0) throw EOFException()
            off += n
        }
    }
}
