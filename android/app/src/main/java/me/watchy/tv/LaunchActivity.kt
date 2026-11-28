package me.watchy.tv

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Launcher and splash (Figma ice-tv/Splash): app icon (224) above the wordmark (72), 40 apart,
 * on `bg`. Fade in 300 ms, hold at least 500 ms while the session is checked (at most 3 s),
 * fade out 250 ms crossfading into Home (signed in) or Sign-in. No focus; Back is ignored.
 */
class LaunchActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            alpha = 0f
            addView(appIcon(), lp(px(224), px(224)))
            addView(Wordmark.view(this@LaunchActivity, 72f), lp().apply { topMargin = px(40) })
        }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(color(R.color.bg))
            addView(group, flp(WRAP, WRAP, Gravity.CENTER))
        })
        val reduced = runCatching { Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f) == 0f
        val fadeIn = if (reduced) 150L else 300L
        val fadeOut = if (reduced) 150L else 250L
        group.animate().alpha(1f).setDuration(fadeIn).setInterpolator(PathInterpolator(0.2f, 0f, 0f, 1f)).start()

        lifecycleScope.launch {
            val started = SystemClock.elapsedRealtime()
            // A slow network must not hold the splash past 3 s: the check goes on in the background.
            val checking = async { check() }
            val signedIn = withTimeoutOrNull(3000L) { checking.await() } ?: api.signedIn
            // Hold at least 500 ms after the fade-in ends.
            val wait = fadeIn + 500L - (SystemClock.elapsedRealtime() - started)
            if (wait > 0) delay(wait)
            group.animate().alpha(0f).setDuration(fadeOut).setInterpolator(PathInterpolator(0.4f, 0f, 1f, 1f)).start()
            startActivity(Intent(this@LaunchActivity, if (signedIn) MainActivity::class.java else SignInActivity::class.java))
            overridePendingTransition(R.anim.crossfade_in, R.anim.crossfade_out)
            finish()
        }
    }

    /**
     * The session check: refresh the token (or upgrade a v1 password) once per launch.
     * 401 signs out; offline or 5xx keeps the saved key.
     */
    private suspend fun check(): Boolean {
        if (!api.signedIn) return false
        return try {
            api.refresh()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: AuthException) {
            false
        } catch (e: Exception) {
            api.signedIn
        }
    }

    // No focus here and Back does nothing during the splash.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        if (event.keyCode == KeyEvent.KEYCODE_BACK) true else super.dispatchKeyEvent(event)
}
