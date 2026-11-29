package me.watchy.tv

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import io.nayuki.qrcodegen.QrCode

enum class CodeState { LOADING, WAITING, EXPIRED, FAILED, OFFLINE, APPROVED }

/**
 * Views of Sign-in v2 (Figma ice-tv/Sign-in frames): the code screen (QR + short code on one
 * panel, Get a new code, Use username and password) and the password screen. No logic:
 * SignInActivity drives it.
 */
@SuppressLint("ViewConstructor")
class SignInScreen(ctx: Context) : FrameLayout(ctx) {
    // ---- Code screen
    private val qrImage = ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_XY }
    private val qrTile = FrameLayout(ctx).apply {
        background = rounded(ctx.color(R.color.text), ctx.pxf(12))
        clipToOutline = true
        addView(qrImage, LayoutParams(MATCH, MATCH))
    }
    private val scan = ctx.text("Scan with your phone's camera", Type.BODY_L).apply { gravity = Gravity.CENTER }
    private val opens = ctx.text("Opens the Watchy app or " + BuildConfig.AUTH_ORIGIN.removePrefix("https://").removePrefix("http://").trimEnd('/'), Type.BODY, R.color.text_dim).apply { gravity = Gravity.CENTER }
    private val goTo = ctx.text("Or go to", Type.BODY_L, R.color.text_dim)
    private val uri = ctx.text("", Type.BODY_L, R.color.accent)
    private val enter = ctx.text("and enter this code", Type.BODY_L, R.color.text_dim)
    private val code = ctx.text("", Type.CODE).apply {
        gravity = Gravity.CENTER
        background = rounded(ctx.color(R.color.surface_hi), ctx.pxf(16))
        setPadding(ctx.px(48), ctx.px(16), ctx.px(48), ctx.px(16))
    }
    private val dot = View(ctx).apply { background = ctx.oval(ctx.color(R.color.accent)) }
    private val status = ctx.text("", Type.BODY, R.color.text_dim)
    private val second = ctx.text("", Type.BODY, R.color.text_faint).apply { gravity = Gravity.CENTER }
    private val divider = View(ctx).apply { setBackgroundColor(ctx.color(R.color.stroke)) }
    private val leftCol = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        addView(qrTile, lp(ctx.px(440), ctx.px(440)))
        addView(scan, lp().apply { topMargin = ctx.px(32) })
        addView(opens, lp().apply { topMargin = ctx.px(8) })
    }
    // Centred in its half of the panel, both ways, like the QR column.
    private val rightCol = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        addView(goTo, lp())
        addView(uri, lp().apply { topMargin = ctx.px(8) })
        addView(enter, lp().apply { topMargin = ctx.px(8) })
        addView(code, lp().apply { topMargin = ctx.px(24) })
        addView(LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(dot, lp(ctx.px(14), ctx.px(14)).apply { marginEnd = ctx.px(12) })
            addView(status)
        }, lp().apply { topMargin = ctx.px(28) })
        addView(second, lp(ctx.px(760)).apply { topMargin = ctx.px(8) })
    }
    private val approved = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        visibility = GONE
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_ph_check_circle)
            imageTintList = android.content.res.ColorStateList.valueOf(ctx.color(R.color.accent))
        }, lp(ctx.px(64), ctx.px(64)))
        addView(ctx.text("Approved on your phone", Type.TITLE3), lp().apply { topMargin = ctx.px(24) })
        addView(ctx.text("Signing in…", Type.BODY, R.color.text_dim), lp().apply { topMargin = ctx.px(8) })
    }

    /** The code panel: initial focus, 6 px ring with a 6 px gap, no zoom. */
    val panel = FrameLayout(ctx).apply {
        id = View.generateViewId()
        isFocusable = true
        setPadding(ctx.px(RING_OUT), ctx.px(RING_OUT), ctx.px(RING_OUT), ctx.px(RING_OUT))
        foreground = ctx.focusRing(24)
        addView(FrameLayout(ctx).apply {
            background = rounded(ctx.color(R.color.surface), ctx.pxf(24))
            addView(leftCol, LayoutParams(ctx.px(864), MATCH).apply { topMargin = ctx.px(28) })
            addView(divider, LayoutParams(ctx.px(2), ctx.px(504)).apply { leftMargin = ctx.px(863); topMargin = ctx.px(48) })
            addView(rightCol, LayoutParams(ctx.px(862), MATCH, Gravity.END).apply { topMargin = 0 })
            addView(approved, LayoutParams(MATCH, MATCH))
        }, LayoutParams(MATCH, MATCH))
    }
    val newCode = TvButton(ctx, "Get a new code", primary = false).apply { id = View.generateViewId() }
    val usePassword = TvButton(ctx, "Use username and password", primary = false).apply { id = View.generateViewId() }
    private val codeScreen = FrameLayout(ctx).apply {
        addView(Wordmark.view(ctx, 64f), flp(WRAP, WRAP).apply { leftMargin = ctx.px(96); topMargin = ctx.px(48) })
        addView(ctx.text("Sign in to Watchy", Type.TITLE2), flp(WRAP, WRAP).apply { leftMargin = ctx.px(96); topMargin = ctx.px(140) })
        addView(panel, flp(ctx.px(1728 + 2 * RING_OUT), ctx.px(600 + 2 * RING_OUT)).apply {
            leftMargin = ctx.px(96 - RING_OUT); topMargin = ctx.px(228 - RING_OUT)
        })
        addView(newCode, flp(ctx.px(640), ctx.px(100)).apply { leftMargin = ctx.px(96); topMargin = ctx.px(868) })
        addView(usePassword, flp(ctx.px(640), ctx.px(100)).apply { leftMargin = ctx.px(768); topMargin = ctx.px(868) })
    }

    // ---- Password screen
    val user: EditText = field("Username", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, EditorInfo.IME_ACTION_NEXT)
    val pass: EditText = field("Password", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, EditorInfo.IME_ACTION_DONE)
    val submit = TvButton(ctx, "Sign in", primary = true)
    private val errorText = ctx.text("", Type.BODY).apply { setTextColor(ctx.color(R.color.error)) }
    private val errorLine = LinearLayout(ctx).apply {
        gravity = Gravity.CENTER
        visibility = INVISIBLE
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_ph_warning_circle)
            imageTintList = android.content.res.ColorStateList.valueOf(ctx.color(R.color.error))
        }, lp(ctx.px(28), ctx.px(28)).apply { marginEnd = ctx.px(12) })
        addView(errorText)
    }
    private val passwordScreen = FrameLayout(ctx).apply {
        visibility = GONE
        addView(ctx.text("‹ Back   Use a code instead", Type.BODY, R.color.text_dim),
            flp(WRAP, WRAP).apply { leftMargin = ctx.px(96); topMargin = ctx.px(96) })
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = rounded(ctx.color(R.color.surface), ctx.pxf(40), ctx.px(2), ctx.color(R.color.stroke))
            setPadding(ctx.px(68), ctx.px(64), ctx.px(68), ctx.px(64))
            addView(Wordmark.view(ctx, 80f))
            addView(ctx.text("Sign in with password", Type.TITLE2), lp().apply { topMargin = ctx.px(16); bottomMargin = ctx.px(28) })
            addView(ring(user), lp(ctx.px(640 + 2 * RING_OUT), ctx.px(96 + 2 * RING_OUT)))
            addView(ring(pass), lp(ctx.px(640 + 2 * RING_OUT), ctx.px(96 + 2 * RING_OUT)).apply { topMargin = ctx.px(8) })
            addView(errorLine, lp(MATCH, ctx.px(64)).apply { topMargin = ctx.px(8) })
            addView(submit, lp(ctx.px(640), ctx.px(100)).apply { topMargin = ctx.px(8) })
        }, flp(ctx.px(800), WRAP, Gravity.CENTER))
    }

    val isPassword get() = passwordScreen.visibility == VISIBLE

    init {
        setBackgroundColor(ctx.color(R.color.bg))
        addView(codeScreen, LayoutParams(MATCH, MATCH))
        addView(passwordScreen, LayoutParams(MATCH, MATCH))
        panel.nextFocusDownId = newCode.id
        panel.nextFocusLeftId = panel.id
        panel.nextFocusRightId = panel.id
        panel.nextFocusUpId = panel.id
        newCode.nextFocusUpId = panel.id
        usePassword.nextFocusUpId = panel.id
        newCode.nextFocusRightId = usePassword.id
        usePassword.nextFocusLeftId = newCode.id
        panel.contentDescription = "Sign-in code"
        setCode(null, CodeState.LOADING, 0)
    }

    /** Renders one code-screen state; [secondsLeft] feeds "Code expires in m:ss" while waiting. */
    fun setCode(c: DeviceCode?, s: CodeState, secondsLeft: Int) {
        val ctx = context
        if (c != null && qrImage.tag != c.uriComplete) {
            qrImage.tag = c.uriComplete
            qrImage.setImageBitmap(runCatching { qrBitmap(c.uriComplete, ctx.px(440), ctx.color(R.color.bg)) }.getOrNull())
        }
        if (c == null) { qrImage.tag = null; qrImage.setImageDrawable(null) }
        uri.text = (c?.uri ?: BuildConfig.AUTH_ORIGIN + "/link").removePrefix("https://").removePrefix("http://")
        code.text = c?.userCode ?: "····-····"

        val done = s == CodeState.APPROVED
        leftCol.visibility = if (done) INVISIBLE else VISIBLE
        rightCol.visibility = if (done) INVISIBLE else VISIBLE
        divider.visibility = if (done) INVISIBLE else VISIBLE
        approved.visibility = if (done) VISIBLE else GONE
        newCode.visibility = if (done) INVISIBLE else VISIBLE
        usePassword.visibility = if (done) INVISIBLE else VISIBLE
        panel.isFocusable = !done

        val dead = s == CodeState.EXPIRED || s == CodeState.FAILED || s == CodeState.OFFLINE
        qrTile.alpha = if (dead || c == null) 0.25f else 1f
        val caption = if (dead) R.color.text_faint else R.color.text
        scan.setTextColor(ctx.color(caption))
        opens.setTextColor(ctx.color(if (dead) R.color.text_faint else R.color.text_dim))
        code.setTextColor(ctx.color(if (dead || c == null) R.color.text_faint else R.color.text))
        newCode.primary = dead

        dot.visibility = if (s == CodeState.WAITING) VISIBLE else GONE
        status.style(if (dead) Type.BODY_L else Type.BODY)
        status.setTextColor(ctx.color(if (dead) R.color.text else R.color.text_dim))
        second.setTextColor(ctx.color(if (dead) R.color.text_dim else R.color.text_faint))
        when (s) {
            CodeState.LOADING -> { status.text = "Getting a code…"; second.text = "" }
            CodeState.WAITING -> { status.text = "Waiting for approval…"; second.text = "Code expires in ${secondsLeft / 60}:${"%02d".format(secondsLeft % 60)}" }
            CodeState.EXPIRED -> { status.text = "This code has expired"; second.text = "Get a new code to keep signing in." }
            CodeState.FAILED -> { status.text = "Couldn't sign in"; second.text = "Something went wrong after approval. Try again with a new code." }
            CodeState.OFFLINE -> { status.text = "Can't reach Watchy"; second.text = "Check your internet connection and try again." }
            CodeState.APPROVED -> {}
        }
        if (dead) second.multiline(2) else second.oneLine()
    }

    fun showPassword(show: Boolean) {
        passwordScreen.visibility = if (show) VISIBLE else GONE
        codeScreen.visibility = if (show) GONE else VISIBLE
    }

    /** Shows the error line and puts the Password field in Error; null clears both. */
    fun setError(msg: String?) {
        errorText.text = msg.orEmpty()
        errorLine.visibility = if (msg == null) INVISIBLE else VISIBLE
        pass.background = fieldBg(error = msg != null)
    }

    fun setBusy(busy: Boolean) {
        submit.isEnabled = !busy
        submit.label.text = if (busy) "Signing in…" else "Sign in"
    }

    private fun field(hint: String, type: Int, action: Int) = EditText(context).apply {
        this.hint = hint
        inputType = type
        isSingleLine = true
        setTextColor(context.color(R.color.text))
        setHintTextColor(context.color(R.color.text_faint))
        style(Type.BODY_L)
        includeFontPadding = false
        gravity = Gravity.CENTER_VERTICAL
        background = fieldBg(error = false)
        setPadding(context.px(32), 0, context.px(32), 0)
        imeOptions = action or EditorInfo.IME_FLAG_NO_EXTRACT_UI
    }

    private fun fieldBg(error: Boolean) = rounded(
        context.color(R.color.bg), context.pxf(16), context.px(2), context.color(if (error) R.color.error else R.color.stroke_strong),
    )

    /** TV/Sign-in field: the ring shows while the field inside has focus. */
    private fun ring(f: EditText) = FrameLayout(context).apply {
        setAddStatesFromChildren(true)
        setPadding(context.px(RING_OUT), context.px(RING_OUT), context.px(RING_OUT), context.px(RING_OUT))
        foreground = context.focusRing(16)
        addView(f, LayoutParams(MATCH, MATCH))
    }

    companion object {
        /** QR for [text]: `bg` modules on a transparent square (the tile is the light `text` colour), 4-module quiet zone. */
        fun qrBitmap(text: String, size: Int, dark: Int): Bitmap {
            val qr = QrCode.encodeText(text, QrCode.Ecc.MEDIUM)
            val n = qr.size + 8
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint().apply { color = dark; isAntiAlias = false; style = Paint.Style.FILL }
            val m = size.toFloat() / n
            for (y in 0 until qr.size) for (x in 0 until qr.size) {
                if (qr.getModule(x, y)) canvas.drawRect((x + 4) * m, (y + 4) * m, (x + 5) * m, (y + 5) * m, paint)
            }
            return bmp
        }
    }
}
