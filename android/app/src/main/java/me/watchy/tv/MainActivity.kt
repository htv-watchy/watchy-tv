package me.watchy.tv

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The signed-in shell: nav rail (Home, Guide, Settings, Sign out) over a content frame that
 * starts at x=96. Pages are views swapped in the frame. Reload 120 s, clock 1 s.
 * The session was checked by the splash (LaunchActivity) before we got here.
 * The synced account ([Account]) is re-read on every start (launch, sign-in, back from the
 * player or another app); its cached copy paints first. Synced prefs used here: start_view
 * (Guide, on a fresh launch), favourite_teams (Home order), time_format (clock and times).
 */
class MainActivity : AppCompatActivity(), Rail.Host, HomeView.Host, RemoteTarget {
    private lateinit var content: FrameLayout
    private lateinit var rail: Rail
    private lateinit var clock: TextView
    private lateinit var home: HomeView
    private lateinit var guideView: GuideView
    private lateinit var settings: SettingsView
    private var page = Page.HOME
    private var channels: List<Channel> = emptyList()
    private var guide: Guide? = null
    private var previews: List<Preview> = emptyList()
    private var loaded = false
    private var refresh: Job? = null
    private var loading: Job? = null
    private var backHandled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        home = HomeView(this, this)
        guideView = GuideView(this, ::play)
        settings = SettingsView(this)
        content = FrameLayout(this)
        clock = text("", Type.BODY, R.color.text_dim)
        rail = Rail(this, this)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(color(R.color.bg))
            addView(content, flp(MATCH, MATCH).apply { leftMargin = px(96) })
            addView(clock, flp(WRAP, WRAP, Gravity.TOP or Gravity.END).apply { topMargin = px(56); rightMargin = px(96) })
            addView(rail, flp(MATCH, MATCH))
        })
        bindAccount()
        show(if (savedInstanceState == null && Account.prefs.startView == "guide") Page.GUIDE else Page.HOME)
    }

    private fun bindAccount() {
        rail.bindAccount(api.username, Account.profile, api.auth.token)
        settings.bindAccount()
    }

    /** Re-reads the synced profile and prefs; a 401 signs out, anything else keeps the cache. */
    private suspend fun syncAccount() {
        val changed = try { api.syncAccount() } catch (e: AuthException) { toSignIn(); return }
        if (!changed) return
        bindAccount()
        clock.text = fmtTime(System.currentTimeMillis())
        render()
    }

    private fun show(p: Page) {
        val same = page == p && content.childCount > 0
        page = p
        rail.current = p
        clock.visibility = if (p == Page.HOME) View.GONE else View.VISIBLE
        if (!same) {
            content.removeAllViews()
            content.addView(when (p) { Page.HOME -> home; Page.GUIDE -> guideView; Page.SETTINGS -> settings }, flp(MATCH, MATCH))
        }
        render()
        remote.stateChanged()
    }

    private fun focusPage() {
        when (page) {
            Page.HOME -> home.focusDefault()
            Page.GUIDE -> guideView.focusDefault()
            Page.SETTINGS -> settings.focusDefault()
        }
    }

    private fun render() {
        when (page) {
            Page.HOME -> home.bind(if (loaded) Account.favouriteFirst(Games.build(channels, guide, previews), { listOf(it.away, it.home) }) else null)
            Page.GUIDE -> guideView.bind(if (loaded) channels else null, guide)
            Page.SETTINGS -> {}
        }
    }

    override fun onStart() {
        super.onStart()
        Updater.check(this)
        lifecycleScope.launch { syncAccount() }
        refresh = lifecycleScope.launch {
            var n = 0
            while (isActive) {
                clock.text = fmtTime(System.currentTimeMillis())
                // Load off the clock loop so a slow feed never freezes the clock; skip if one is still running.
                if (n % 120 == 0 && loading?.isActive != true) loading = launch { load() }
                n++
                delay(1000)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        remote.attach(this)
    }

    override fun onPause() {
        remote.detach(this)
        super.onPause()
    }

    override fun onStop() {
        refresh?.cancel()
        loading = null
        super.onStop()
    }

    private suspend fun load() {
        try {
            channels = api.channels()
            guide = runCatching { api.guide() }.getOrNull() ?: guide
            // A 401 is AuthException (handled below); any other failure means no descriptions.
            previews = try { api.previews() } catch (e: CancellationException) { throw e }
                catch (e: AuthException) { throw e } catch (e: Exception) { emptyList() }
            home.error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: AuthException) {
            toSignIn(); return
        } catch (e: Exception) {
            // Keep what we have; with nothing loaded Home shows "Can't reach Watchy".
            home.error = "Can't reach Watchy"
        }
        loaded = true
        remote.channels = channels
        render()
        if (!rail.expanded && (currentFocus == null || !isInContent(currentFocus!!))) focusPage()
    }

    // ---- HomeView.Host

    override fun play(c: Channel) {
        startActivity(PlayerActivity.intent(this, channels, c))
    }

    override fun openRail(from: View) = rail.open(from)

    override fun openGuide() { show(Page.GUIDE); focusPage() }

    override fun retry() { lifecycleScope.launch { load() } }

    // ---- RemoteTarget

    override val remoteScreen: String get() = if (page == Page.GUIDE) "guide" else "home"

    override val nowPlaying: NowPlaying? get() = null

    override fun onRemote(cmd: RemoteCommand): String? = when (cmd) {
        is RemoteCommand.Open -> {
            val c = channels.firstOrNull { it.id == cmd.channel } ?: remote.channels.firstOrNull { it.id == cmd.channel }
            if (c == null) RemoteErr.UNKNOWN_CHANNEL else { play(c); null }
        }
        is RemoteCommand.Play, is RemoteCommand.Pause -> RemoteErr.NOT_PLAYING
        is RemoteCommand.Stop -> { select(Page.HOME); null }
        else -> RemoteErr.UNSUPPORTED
    }

    // ---- Rail.Host

    override fun select(page: Page) {
        if (page != this.page) { show(page); focusPage() }
        rail.close()
    }

    override fun requestSignOut() {
        showTvDialog(this, "Sign out of Watchy?", "You'll need to sign in again with a code or your password.", listOf(
            DialogButton("Cancel", primary = false) { rail.focusSignOut() },
            DialogButton("Sign out", primary = true) { api.signOut(); toSignIn() },
        ), onCancel = { rail.focusSignOut() })
    }

    private fun toSignIn() {
        startActivity(Intent(this, SignInActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    private fun isInContent(v: View): Boolean {
        var p: Any? = v
        while (p is View) { if (p === content) return true; p = p.parent }
        return false
    }

    /** Back: closes the rail, then Guide/Settings go Home, then Home's rows go to the hero, then exit. */
    private fun onBack(): Boolean = when {
        rail.expanded -> { rail.close(); true }
        page != Page.HOME -> { show(Page.HOME); focusPage(); true }
        else -> home.onBack()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.repeatCount == 0) backHandled = onBack()
                if (backHandled) return true
            } else if (event.action == KeyEvent.ACTION_UP && backHandled) {
                backHandled = false
                return true
            }
            return super.dispatchKeyEvent(event)
        }
        if (super.dispatchKeyEvent(event)) return true
        // Left from the leftmost control of a page opens the rail (Home handles its own edges).
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT && !rail.expanded) {
            val f = currentFocus
            if (f != null && isInContent(f) && f.focusSearch(View.FOCUS_LEFT) == null) { rail.open(f); return true }
        }
        return false
    }
}
