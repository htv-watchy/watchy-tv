package me.watchy.tv

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

// Expected values are computed here with the JDK, never through RemoteCrypto.
private val KEY = ByteArray(32) { (it * 7 + 3).toByte() }
private const val KEY_ID = "k_test1"
private const val DEVICE = "dev_receiver"

private fun hmac(key: ByteArray, msg: String): ByteArray =
    Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(msg.toByteArray())

private fun b64(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)

private fun creds() = RemoteCreds(KEY, KEY_ID, DEVICE)

/** A scripted controller that answers a receiver's hello. */
private class Controller(val id: String = "ctl_1") {
    val nc = "controller-nonce"
    fun auth(hello: String, keyId: String = KEY_ID, name: String? = null, mac: String? = null): String {
        val nr = JSONObject(hello).getString("nonce")
        val m1 = mac ?: b64(hmac(KEY, "watchy-remote-v1|controller|$nr|$nc|$DEVICE"))
        return JSONObject().put("type", "auth").put("v", 1).put("device_id", id).put("key_id", keyId)
            .put("nonce", nc).put("mac", m1).apply { if (name != null) put("name", name) }.toString()
    }
    fun session(nr: String) = hmac(KEY, "watchy-remote-v1|session|$nr|$nc")
}

private fun ws(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

private fun masked(opcode: Int, payload: ByteArray, fin: Boolean = true): ByteArray {
    val mask = byteArrayOf(0x11, 0x22, 0x33, 0x44)
    val head = java.io.ByteArrayOutputStream()
    head.write((if (fin) 0x80 else 0) or opcode)
    when {
        payload.size < 126 -> head.write(0x80 or payload.size)
        else -> { head.write(0x80 or 126); head.write(payload.size shr 8); head.write(payload.size and 0xff) }
    }
    head.write(mask)
    for (i in payload.indices) head.write(payload[i].toInt() xor mask[i % 4].toInt())
    return head.toByteArray()
}

class RemoteProtocolTest {
    @Test fun RP01_b64url_noPaddingUrlSafeAndRoundTrips() {
        val bytes = byteArrayOf(0xfb.toByte(), 0xff.toByte(), 0xbe.toByte(), 0x01)
        val s = RemoteCrypto.b64url(bytes)
        assertEquals("-_--AQ", s)
        assertFalse(s.contains("=") || s.contains("+") || s.contains("/"))
        assertArrayEquals(bytes, RemoteCrypto.unb64url(s))
        assertArrayEquals(bytes, RemoteCrypto.unb64url("-_--AQ=="))
        val rnd = ByteArray(32) { (it * 11).toByte() }
        assertArrayEquals(rnd, RemoteCrypto.unb64url(RemoteCrypto.b64url(rnd)))
    }

    @Test fun RP02_acctTag_isFirst8BytesOfHmacAsLowerHex() {
        val h = hmac(KEY, "watchy-acct")
        val expected = h.take(8).joinToString("") { "%02x".format(it) }
        val tag = RemoteCrypto.acctTag(KEY)
        assertEquals(16, tag.length)
        assertEquals(expected, tag)
    }

    @Test fun RP03_handshake_happyPath() {
        val hs = ReceiverHandshake(creds(), "Nr-fixed")
        val hello = JSONObject(hs.hello())
        assertEquals("hello", hello.getString("type"))
        assertEquals(1, hello.getInt("v"))
        assertEquals(DEVICE, hello.getString("device_id"))
        assertEquals(KEY_ID, hello.getString("key_id"))
        assertEquals("Nr-fixed", hello.getString("nonce"))

        val c = Controller()
        val r = hs.onAuth(c.auth(hs.hello(), name = "Marcus's iPhone"))
        assertTrue(r is HandshakeResult.Ok)
        r as HandshakeResult.Ok
        assertEquals("ctl_1", r.controllerId)
        assertEquals("Marcus's iPhone", r.name)
        val reply = JSONObject(r.reply)
        assertEquals("auth_ok", reply.getString("type"))
        assertEquals(b64(hmac(KEY, "watchy-remote-v1|receiver|Nr-fixed|${c.nc}|ctl_1")), reply.getString("mac"))
        assertArrayEquals(c.session("Nr-fixed"), r.session)
    }

    @Test fun RP03b_handshake_nameIsOptional() {
        val hs = ReceiverHandshake(creds(), "Nr2")
        val r = hs.onAuth(Controller().auth(hs.hello()))
        assertTrue(r is HandshakeResult.Ok)
        assertNull((r as HandshakeResult.Ok).name)
    }

    @Test fun RP04_handshake_failures() {
        fun fail(text: (ReceiverHandshake) -> String): String {
            val hs = ReceiverHandshake(creds(), "Nr3")
            val r = hs.onAuth(text(hs))
            assertTrue(r is HandshakeResult.Fail)
            return (r as HandshakeResult.Fail).reason
        }
        assertEquals("key_mismatch", fail { Controller().auth(it.hello(), keyId = "k_other") })
        assertEquals("bad_mac", fail { Controller().auth(it.hello(), mac = b64(ByteArray(32))) })
        assertEquals("bad_mac", fail { "{not json" })
        assertEquals("bad_mac", fail { """{"type":"nope","key_id":"$KEY_ID","nonce":"x","mac":"y","device_id":"c"}""" })
        assertEquals("bad_mac", fail { """{"type":"auth","key_id":"$KEY_ID","mac":"y","device_id":"c"}""" })
    }

    @Test fun RP05_frameCodec_sealAndOpen() {
        val session = ByteArray(32) { 9 }
        val mine = FrameCodec(session)
        val peer = FrameCodec(session)
        for (n in 1..3) {
            val frame = mine.seal(JSONObject().put("type", "state"))
            val dot = frame.indexOf('.')
            val json = frame.substring(dot + 1)
            assertEquals(n, JSONObject(json).getInt("seq"))
            assertEquals(b64(hmac(session, json)), frame.substring(0, dot))
            assertEquals(n, peer.open(frame).getInt("seq"))
        }
    }

    @Test fun RP05b_frameCodec_rejectsTamperReplayAndMalformed() {
        val session = ByteArray(32) { 9 }
        val sender = FrameCodec(session)
        val f1 = sender.seal(JSONObject().put("type", "a"))
        val f2 = sender.seal(JSONObject().put("type", "b"))

        fun reason(block: () -> Unit): String {
            try { block() } catch (e: FrameException) { return e.reason }
            fail("expected FrameException"); return ""
        }
        val rx = FrameCodec(session)
        assertEquals("bad_mac", reason { rx.open(f1.replace("\"a\"", "\"z\"")) })
        assertEquals("bad_mac", reason { rx.open("nodothere") })
        rx.open(f2)
        assertEquals("replay", reason { rx.open(f2) })
        assertEquals("replay", reason { rx.open(f1) })
    }

    @Test fun RP09_handshake_paddedControllerMacIsAccepted() {
        val hs = ReceiverHandshake(creds(), "Nr-pad")
        val c = Controller()
        val m1 = Base64.getUrlEncoder().encodeToString(hmac(KEY, "watchy-remote-v1|controller|Nr-pad|${c.nc}|$DEVICE"))
        assertTrue(m1.endsWith("="))
        val r = hs.onAuth(c.auth(hs.hello(), mac = m1))
        assertTrue(r is HandshakeResult.Ok)
    }

    @Test fun RP10_frameCodec_acceptsPaddedMacButStillRejectsTamper() {
        val session = ByteArray(32) { 9 }
        val frame = FrameCodec(session).seal(JSONObject().put("type", "a"))
        val dot = frame.indexOf('.')
        val json = frame.substring(dot + 1)
        val padded = Base64.getUrlEncoder().encodeToString(hmac(session, json)) + "." + json
        assertTrue(padded.substring(0, padded.indexOf('.')).endsWith("="))
        assertEquals(1, FrameCodec(session).open(padded).getInt("seq"))

        val tampered = padded.substring(0, padded.indexOf('.')) + "." + json.replace("\"a\"", "\"z\"")
        try {
            FrameCodec(session).open(tampered)
            fail("expected FrameException")
        } catch (e: FrameException) {
            assertEquals("bad_mac", e.reason)
        }
    }

    @Test fun RP06_commandParse_mapsEachType() {
        fun p(json: String) = RemoteCommand.parse(JSONObject(json))
        assertTrue(p("""{"id":"1","type":"get_state"}""") is RemoteCommand.GetState)
        assertEquals("ch_9", (p("""{"id":"1","type":"open","channel":"ch_9"}""") as RemoteCommand.Open).channel)
        assertTrue(p("""{"id":"1","type":"play"}""") is RemoteCommand.Play)
        assertTrue(p("""{"id":"1","type":"pause"}""") is RemoteCommand.Pause)
        assertTrue(p("""{"id":"1","type":"stop"}""") is RemoteCommand.Stop)
        assertEquals(42, (p("""{"id":"1","type":"volume","level":42}""") as RemoteCommand.Volume).level)
        assertEquals(100, (p("""{"id":"1","type":"volume","level":250}""") as RemoteCommand.Volume).level)
        assertEquals(0, (p("""{"id":"1","type":"volume","level":-5}""") as RemoteCommand.Volume).level)
        assertEquals(-10, (p("""{"id":"1","type":"volume_step","delta":-50}""") as RemoteCommand.VolumeStep).delta)
        assertEquals(10, (p("""{"id":"1","type":"volume_step","delta":99}""") as RemoteCommand.VolumeStep).delta)
        assertEquals(3, (p("""{"id":"1","type":"volume_step","delta":3}""") as RemoteCommand.VolumeStep).delta)
        assertTrue((p("""{"id":"1","type":"mute","on":true}""") as RemoteCommand.Mute).on)
        assertEquals("1", p("""{"id":"1","type":"play"}""")!!.id)
    }

    @Test fun RP06b_commandParse_badUnsupportedAndNoId() {
        fun p(json: String) = RemoteCommand.parse(JSONObject(json))
        assertTrue(p("""{"id":"1","type":"open"}""") is RemoteCommand.Bad)
        val u = p("""{"id":"7","type":"teleport"}""")
        assertTrue(u is RemoteCommand.Unsupported)
        assertEquals("teleport", (u as RemoteCommand.Unsupported).type)
        assertNull(p("""{"type":"play"}"""))
    }

    @Test fun RP07_ackShapes() {
        val ok = RemoteMsg.ack("a1")
        assertEquals("ack", ok.getString("type"))
        assertEquals("a1", ok.getString("id"))
        assertTrue(ok.getBoolean("ok"))
        assertFalse(ok.has("error"))
        val bad = RemoteMsg.ack("a2", RemoteErr.BUSY)
        assertFalse(bad.getBoolean("ok"))
        assertEquals("busy", bad.getString("error"))
    }

    @Test fun RP07b_stateJson_playerFieldsAndNulls() {
        val player = RemoteState("player", true, false, "ch_1", "Game", "ESPN", 40, false, true, 1234L).toJson()
        assertEquals("state", player.getString("type"))
        assertEquals("player", player.getString("screen"))
        assertEquals("ch_1", player.getString("channel"))
        assertEquals("Game", player.getString("title"))
        assertEquals("ESPN", player.getString("feed"))
        assertEquals(40, player.getInt("volume"))
        assertTrue(player.getBoolean("can_volume"))
        assertEquals(1234L, player.getLong("at"))

        val home = RemoteState("home", false, false, "ch_1", "Game", "ESPN", null, null, false, 5L).toJson()
        assertFalse(home.has("channel") || home.has("title") || home.has("feed"))
        assertTrue(home.isNull("volume"))
        assertTrue(home.has("volume"))
        assertTrue(home.isNull("muted"))
        assertTrue(home.has("muted"))
        assertFalse(home.getBoolean("can_volume"))
    }

    @Test fun RP08_ws_acceptKeyRfcExample() {
        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", Ws.acceptKey("dGhlIHNhbXBsZSBub25jZQ=="))
    }

    @Test fun RP08b_ws_readMaskedTextFrames() {
        val short = Ws.read(ByteArrayInputStream(masked(Ws.TEXT, "hello".toByteArray())))!!
        assertTrue(short.fin)
        assertEquals(Ws.TEXT, short.opcode)
        assertEquals("hello", String(short.payload))

        val big = "x".repeat(300).toByteArray()
        val ext = Ws.read(ByteArrayInputStream(masked(Ws.TEXT, big)))!!
        assertArrayEquals(big, ext.payload)

        assertNull(Ws.read(ByteArrayInputStream(ByteArray(0))))
    }

    @Test fun RP08c_ws_unmaskedAndOversizeRejected() {
        try {
            Ws.read(ByteArrayInputStream(ws(0x81, 0x02, 'h'.code, 'i'.code)))
            fail("expected IOException")
        } catch (e: Ws.TooBig) {
            fail("wrong type")
        } catch (e: IOException) { /* ok */ }

        try {
            Ws.read(ByteArrayInputStream(masked(Ws.TEXT, ByteArray(200))), maxLen = 100)
            fail("expected TooBig")
        } catch (e: Ws.TooBig) { /* ok */ }
    }

    @Test fun RP08d_ws_readUpgradeParsesPathAndLowercasedHeaders() {
        val req = "GET /remote HTTP/1.1\r\nHost: 10.0.0.2:47800\r\nUpgrade: websocket\r\nSec-WebSocket-Key: abc==\r\n\r\n"
        val u = Ws.readUpgrade(ByteArrayInputStream(req.toByteArray()))
        assertNotNull(u)
        assertEquals("/remote", u!!.path)
        assertEquals("websocket", u.headers["upgrade"])
        assertEquals("abc==", u.headers["sec-websocket-key"])
        assertNull(Ws.readUpgrade(ByteArrayInputStream("POST /x HTTP/1.1\r\n\r\n".toByteArray())))
    }
}
