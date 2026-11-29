package me.watchy.tv

import android.widget.FrameLayout
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Rule
import org.junit.Test

/** Renders the TV screens on the JVM (no device needed): ./gradlew recordPaparazziDebug */
class ScreensTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.NEXUS_5.copy(screenWidth = 1920, screenHeight = 1080, xdpi = 320, ydpi = 320, density = com.android.resources.Density.XHIGH, orientation = com.android.resources.ScreenOrientation.LANDSCAPE), theme = "Theme.Watchy")

    private val now = System.currentTimeMillis()
    private val channels = listOf(
        Channel("a1", 1, "", "CAR @ EDM", "SN West", "CAR", "EDM"),
        Channel("a2", 2, "", "CAR @ EDM", "ESPN+", "CAR", "EDM"),
        Channel("a3", 3, "", "CAR @ EDM", "EDM Home", "CAR", "EDM"),
        Channel("b1", 4, "", "BOS @ TOR", "TSN4", "BOS", "TOR"),
        Channel("b2", 5, "", "BOS @ TOR", "NESN", "BOS", "TOR"),
        Channel("c1", 6, "", "VGK @ SEA", "Main feed", "VGK", "SEA"),
    )
    private val guide = Guide(now, listOf(
        Programme("a1", now - 3_600_000, now + 5_400_000, "CAR @ EDM · SN West", "Hurricanes at Oilers", false),
        Programme("a2", now - 3_600_000, now + 5_400_000, "CAR @ EDM · ESPN+", null, false),
        Programme("b1", now - 1_800_000, now + 7_200_000, "BOS @ TOR · TSN4", "Bruins at Maple Leafs", false),
        Programme("c1", now + 2_400_000, now + 13_000_000, "VGK @ SEA", null, false),
    ))

    private val noRail = object : Rail.Host {
        override fun select(page: Page) {}
        override fun requestSignOut() {}
    }
    private val noHome = object : HomeView.Host {
        override fun play(c: Channel) {}
        override fun openRail(from: android.view.View) {}
        override fun openGuide() {}
        override fun retry() {}
    }

    /** MainActivity's layout: collapsed rail over a content frame at x=96, clock on Guide/Settings. */
    private fun shell(page: Page, content: android.view.View) = android.widget.FrameLayout(paparazzi.context).apply {
        val ctx = context
        setBackgroundColor(ctx.color(R.color.bg))
        addView(content, flp(MATCH, MATCH).apply { leftMargin = ctx.px(96) })
        if (page != Page.HOME) addView(ctx.text("7:42 PM", Type.BODY, R.color.text_dim),
            flp(WRAP, WRAP, android.view.Gravity.TOP or android.view.Gravity.END).apply { topMargin = ctx.px(56); rightMargin = ctx.px(96) })
        addView(Rail(ctx, noRail).apply { current = page }, flp(MATCH, MATCH))
    }

    @Test fun home() {
        val v = HomeView(paparazzi.context, noHome)
        v.bind(Games.build(channels, guide))
        paparazzi.snapshot(shell(Page.HOME, v))
    }

    @Test fun guide() {
        val v = GuideView(paparazzi.context) {}
        v.bind(channels, guide)
        paparazzi.snapshot(shell(Page.GUIDE, v))
    }

    @Test fun signIn() {
        val v = SignInScreen(paparazzi.context)
        val code = DeviceCode("dc", "WXYZ-2345", "https://watchy.zuxi.me/link", "https://watchy.zuxi.me/link?code=WXYZ2345", 600, 5)
        v.setCode(code, CodeState.WAITING, 581)
        paparazzi.snapshot(v)
    }

    @Test fun signInExpired() {
        val v = SignInScreen(paparazzi.context)
        val code = DeviceCode("dc", "WXYZ-2345", "https://watchy.zuxi.me/link", "https://watchy.zuxi.me/link?code=WXYZ2345", 600, 5)
        v.setCode(code, CodeState.EXPIRED, 0)
        paparazzi.snapshot(v)
    }

    @Test fun signInPassword() {
        val v = SignInScreen(paparazzi.context)
        v.showPassword(true)
        v.setError("Wrong username or password")
        paparazzi.snapshot(v)
    }

    @Test fun qrEncodes() {
        val qr = io.nayuki.qrcodegen.QrCode.encodeText("https://watchy.zuxi.me/link?code=WXYZ2345", io.nayuki.qrcodegen.QrCode.Ecc.MEDIUM)
        org.junit.Assert.assertTrue(qr.size >= 21)
    }

    @Test fun parsesFixtures() {
        val dir = java.io.File("../../tests/fixtures")
        val chans = Api.parseM3U(java.io.File(dir, "playlist.m3u").readText())
        val progs = Api.parseXmltv(java.io.File(dir, "guide.xml").readText())
        println("channels=${chans.size} first=${chans.firstOrNull()} programmes=${progs.size} first=${progs.firstOrNull()} soon=${progs.count { it.soon }}")
        org.junit.Assert.assertTrue(chans.isNotEmpty() && chans.all { it.url.endsWith("index.m3u8") })
        org.junit.Assert.assertTrue(progs.isNotEmpty())
        org.junit.Assert.assertEquals(Api.parseTime("20261022130000 +0000"), 1792674000000L)
    }
}
