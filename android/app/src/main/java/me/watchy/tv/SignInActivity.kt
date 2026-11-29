package me.watchy.tv

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Sign-in v2 (watchy.zuxi.me device flow): shows a QR and short code, polls until the phone
 * approves, then opens Home. "Use username and password" switches to the password form.
 * Polling stops whenever the screen is hidden and resumes with the same code on return.
 */
class SignInActivity : AppCompatActivity() {
    private lateinit var screen: SignInScreen
    private var code: DeviceCode? = null
    private var state = CodeState.LOADING
    private var expiresAt = 0L // elapsedRealtime
    private var interval = 5
    private var flow: Job? = null
    private var ticker: Job? = null
    private var submitting: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screen = SignInScreen(this)
        setContentView(screen)
        screen.newCode.setOnClickListener { startCode() }
        screen.usePassword.setOnClickListener { showPassword() }
        screen.submit.setOnClickListener { submit() }
        screen.pass.setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_DONE) { submit(); true } else false }
        screen.user.setText(api.username)
        screen.panel.requestFocus()
    }

    override fun onStart() {
        super.onStart()
        if (screen.isPassword) return
        val c = code
        when {
            c == null || state == CodeState.LOADING -> startCode()
            state == CodeState.WAITING -> if (secondsLeft() > 0) resume(c) else render(CodeState.EXPIRED)
        }
    }

    override fun onStop() {
        stopPolling()
        super.onStop()
    }

    private fun secondsLeft() = ((expiresAt - SystemClock.elapsedRealtime()) / 1000).toInt().coerceAtLeast(0)

    private fun stopPolling() {
        flow?.cancel(); flow = null
        ticker?.cancel(); ticker = null
    }

    private fun render(s: CodeState) {
        val wasDead = state == CodeState.EXPIRED || state == CodeState.FAILED || state == CodeState.OFFLINE
        state = s
        screen.setCode(code, s, secondsLeft())
        val dead = s == CodeState.EXPIRED || s == CodeState.FAILED || s == CodeState.OFFLINE
        if (s != CodeState.WAITING && s != CodeState.LOADING) stopPolling()
        if (screen.isPassword) return
        // Get a new code becomes the primary button and takes focus; back on the panel once a code shows.
        if (dead && !wasDead) screen.newCode.requestFocus()
        if (s == CodeState.WAITING && wasDead) screen.panel.requestFocus()
    }

    /** POST device/start, then poll. A failed start shows "Can't reach Watchy". */
    private fun startCode() {
        stopPolling()
        code = null
        render(CodeState.LOADING)
        flow = lifecycleScope.launch {
            val c = try { api.auth.deviceStart() } catch (e: ApiException) { render(CodeState.OFFLINE); return@launch }
            code = c
            interval = c.interval
            expiresAt = SystemClock.elapsedRealtime() + c.expiresIn * 1000L
            render(CodeState.WAITING)
            startTicker()
            poll(c)
        }
    }

    private fun resume(c: DeviceCode) {
        stopPolling()
        render(CodeState.WAITING)
        startTicker()
        flow = lifecycleScope.launch { poll(c) }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = lifecycleScope.launch {
            while (isActive) {
                val left = secondsLeft()
                if (left <= 0) { render(CodeState.EXPIRED); return@launch }
                screen.setCode(code, CodeState.WAITING, left)
                delay(1000)
            }
        }
    }

    private suspend fun poll(c: DeviceCode) {
        while (true) {
            delay(interval * 1000L)
            if (secondsLeft() <= 0) { render(CodeState.EXPIRED); return }
            when (api.auth.devicePoll(c.deviceCode)) {
                PollResult.PENDING, PollResult.ERROR -> {}
                PollResult.SLOW_DOWN -> interval += 5
                PollResult.EXPIRED -> { render(CodeState.EXPIRED); return }
                PollResult.DENIED -> { render(CodeState.FAILED); return }
                PollResult.APPROVED -> {
                    ticker?.cancel()
                    state = CodeState.APPROVED
                    screen.setCode(c, CodeState.APPROVED, 0)
                    delay(1200)
                    toHome()
                    return
                }
            }
        }
    }

    // ---- Password

    private fun showPassword() {
        stopPolling()
        screen.setError(null)
        screen.showPassword(true)
        (if (screen.user.text.isBlank()) screen.user else screen.pass).requestFocus()
    }

    private fun showCode() {
        submitting?.cancel()
        screen.setBusy(false)
        screen.showPassword(false)
        screen.panel.requestFocus()
        val c = code
        if (c != null && state == CodeState.WAITING && secondsLeft() > 0) resume(c)
        else if (state == CodeState.WAITING || state == CodeState.LOADING) startCode()
        else if (state != CodeState.APPROVED) screen.newCode.requestFocus()
    }

    private fun submit() {
        if (submitting?.isActive == true) return
        val user = screen.user.text.toString().trim()
        val pass = screen.pass.text.toString()
        if (user.isEmpty() || pass.isEmpty()) {
            screen.setError("Enter your username and password.")
            (if (user.isEmpty()) screen.user else screen.pass).requestFocus()
            return
        }
        screen.setBusy(true)
        screen.setError(null)
        submitting = lifecycleScope.launch {
            try {
                api.auth.password(user, pass)
                toHome()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AuthException) {
                fail("Wrong username or password")
            } catch (e: ApiException) {
                fail(e.message ?: "Sign-in failed")
            } catch (e: Exception) {
                fail("Sign-in failed")
            }
        }
    }

    private fun fail(msg: String) {
        screen.setBusy(false)
        screen.setError(msg)
        screen.pass.requestFocus()
    }

    private fun toHome() {
        startActivity(Intent(this, MainActivity::class.java))
        overridePendingTransition(R.anim.crossfade_in, R.anim.crossfade_out)
        finish()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Back on the password form returns to the code; on the code screen it exits (system).
        if (event.keyCode == KeyEvent.KEYCODE_BACK && screen.isPassword) {
            if (event.action == KeyEvent.ACTION_UP) showCode()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
