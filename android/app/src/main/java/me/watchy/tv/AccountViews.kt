package me.watchy.tv

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import coil.load

/**
 * The account avatar: a circle on the username's tone with the first letter (Label, white), a
 * Phosphor Bold icon (white, 55 % of the size) or the uploaded image (`{AUTH_ORIGIN}{url}` with
 * the device token; Coil caches it by the `v` in the URL). An image that fails shows the letter.
 * Decorative: the name sits next to it.
 */
@SuppressLint("ViewConstructor")
class AccountAvatar(ctx: Context, private val size: Int) : FrameLayout(ctx) {
    private val letter = TextView(ctx).apply {
        typeface = Fonts.bold(ctx)
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * 0.42f)
        setTextColor(Color.WHITE)
        includeFontPadding = false
        gravity = Gravity.CENTER
    }
    private val glyph = ImageView(ctx).apply { setColorFilter(Color.WHITE); scaleType = ImageView.ScaleType.FIT_CENTER }
    private val image = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
    private var bound: Pair<String, Profile>? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) { outline.setOval(0, 0, view.width, view.height) }
        }
        clipToOutline = true
        addView(letter, LayoutParams(MATCH, MATCH))
        val g = (size * 0.55f).toInt()
        addView(glyph, LayoutParams(g, g, Gravity.CENTER))
        addView(image, LayoutParams(MATCH, MATCH))
    }

    fun bind(username: String, p: Profile, token: String?) {
        if (bound == username to p) return
        bound = username to p
        background = context.oval(Account.avatarTone(username))
        letter.text = Account.avatarLetter(username, p)
        val a = p.avatar
        val icon = (a as? Avatar.Icon)?.let { iconRes(it.name) }
        glyph.visibility = if (icon != null) VISIBLE else GONE
        letter.visibility = if (icon == null) VISIBLE else GONE
        if (icon != null) glyph.setImageResource(icon)
        if (a is Avatar.Image && token != null) {
            image.visibility = VISIBLE
            image.load(BuildConfig.AUTH_ORIGIN.trimEnd('/') + a.url) {
                addHeader("Authorization", "Bearer $token")
                listener(onError = { _, _ -> image.visibility = GONE })
            }
        } else {
            image.setImageDrawable(null)
            image.visibility = GONE
        }
    }

    companion object {
        fun iconRes(name: String): Int? = when (name) {
            "hockey" -> R.drawable.ic_ph_av_hockey
            "trophy" -> R.drawable.ic_ph_av_trophy
            "star" -> R.drawable.ic_ph_av_star
            "lightning" -> R.drawable.ic_ph_av_lightning
            "fire" -> R.drawable.ic_ph_av_fire
            "snowflake" -> R.drawable.ic_ph_av_snowflake
            "rocket" -> R.drawable.ic_ph_av_rocket
            "crown" -> R.drawable.ic_ph_av_crown
            "ghost" -> R.drawable.ic_ph_av_ghost
            "cat" -> R.drawable.ic_ph_av_cat
            "dog" -> R.drawable.ic_ph_av_dog
            "bird" -> R.drawable.ic_ph_av_bird
            "smiley" -> R.drawable.ic_ph_av_smiley
            "popcorn" -> R.drawable.ic_ph_av_popcorn
            "game-controller" -> R.drawable.ic_ph_av_game_controller
            "heart" -> R.drawable.ic_ph_av_heart
            else -> null
        }
    }
}

/**
 * Settings → Account: avatar 96, display name (Title 3, else the username), the username under
 * it when a display name is set, a read-only line of the synced prefs the TV uses, and where to
 * change them. Nothing here is focusable: TV edits happen on the phone or the website.
 */
@SuppressLint("ViewConstructor")
class AccountSection(ctx: Context) : LinearLayout(ctx) {
    private val avatar = AccountAvatar(ctx, ctx.px(96))
    private val name = ctx.text("", Type.TITLE3).oneLine()
    private val user = ctx.text("", Type.BODY_S, R.color.text_dim).oneLine()
    private val summary = ctx.text("", Type.BODY, R.color.text_dim).multiline(2)

    init {
        orientation = VERTICAL
        addView(ctx.text("Account", Type.OVERLINE, R.color.text_faint))
        addView(LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(avatar, lp(ctx.px(96), ctx.px(96)))
            addView(LinearLayout(ctx).apply {
                orientation = VERTICAL
                addView(name)
                addView(user, lp().apply { topMargin = ctx.px(4) })
            }, lp().apply { marginStart = ctx.px(24) })
        }, lp().apply { topMargin = ctx.px(24) })
        addView(summary, lp(ctx.px(1400)).apply { topMargin = ctx.px(24) })
        val host = BuildConfig.AUTH_ORIGIN.removePrefix("https://").removePrefix("http://").trimEnd('/')
        addView(ctx.text("Change your name, picture and preferences in the Watchy app on your phone or at $host/settings.", Type.BODY_S, R.color.text_faint).multiline(2),
            lp(ctx.px(1400)).apply { topMargin = ctx.px(12) })
    }

    fun bind(username: String, p: Profile, prefs: Prefs, token: String?) {
        avatar.bind(username, p, token)
        name.text = Account.nameOf(username, p)
        user.text = username
        user.visibility = if (p.displayName != null && username.isNotEmpty()) VISIBLE else GONE
        summary.text = Account.summary(prefs)
    }
}
