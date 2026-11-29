package me.watchy.tv

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout

enum class Page { HOME, GUIDE, SETTINGS }

/**
 * TV/Nav rail: a 96 px `surface` column at the left edge (brand mark, Home, Guide, Settings,
 * the account avatar and Sign out at the bottom; the display name shows next to the avatar
 * while expanded, see [bindAccount]). Focus enters only through [open] (Left from the leftmost content
 * control); it then expands to 320 px over a `scrim`, content stays put and is inert.
 * Up/Down move, OK picks, Right or Back ([close]) returns focus to the opener.
 * Items are focusable only while expanded, so focus can't wander in by itself.
 */
@SuppressLint("ViewConstructor")
class Rail(ctx: Context, private val host: Host) : FrameLayout(ctx) {
    interface Host {
        fun select(page: Page)
        fun requestSignOut()
    }

    var current: Page = Page.HOME
        set(v) { field = v; items.forEachIndexed { i, it -> it.chosen = i == v.ordinal } }

    var expanded = false
        private set

    private var returnTo: View? = null
    private val scrim = View(ctx).apply { setBackgroundColor(ctx.color(R.color.scrim)); visibility = GONE }
    private val wordmark = Wordmark.view(ctx, 60f).apply { visibility = GONE }
    private val items: List<NavItem> = listOf(
        NavItem(ctx, R.drawable.ic_ph_house, "Home", null, R.color.text_dim),
        NavItem(ctx, R.drawable.ic_ph_table, "Guide", null, R.color.text_dim),
        NavItem(ctx, R.drawable.ic_ph_gear_six, "Settings", null, R.color.text_dim),
        NavItem(ctx, R.drawable.ic_ph_sign_out, "Sign out", null, R.color.text_dim),
    )
    private val panel = FrameLayout(ctx).apply { setBackgroundColor(ctx.color(R.color.surface)) }
    private val avatar = AccountAvatar(ctx, ctx.px(56))
    private val accountName = ctx.text("", Type.LABEL_S, R.color.text_dim).oneLine().apply { visibility = GONE }

    init {
        clipChildren = false
        val itemH = ctx.px(56)
        panel.addView(View(ctx).apply { setBackgroundColor(ctx.color(R.color.stroke)) },
            LayoutParams(ctx.px(1), MATCH, Gravity.END))
        panel.addView(LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(ctx.appIcon(), lp(ctx.px(56), ctx.px(56)))
            addView(wordmark, lp().apply { marginStart = ctx.px(16) })
        }, flp(WRAP, WRAP).apply { leftMargin = ctx.px(20); topMargin = ctx.px(56) })
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        for (i in 0 until 3) col.addView(items[i], lp(ctx.px(56), itemH).apply { bottomMargin = ctx.px(16) })
        panel.addView(col, flp(WRAP, WRAP).apply { leftMargin = ctx.px(20); topMargin = ctx.px(160) })
        panel.addView(items[3], flp(ctx.px(56), itemH, Gravity.BOTTOM or Gravity.START).apply {
            leftMargin = ctx.px(20); bottomMargin = ctx.px(56)
        })
        // Signed-in account (not focusable): avatar, and the display name while expanded.
        panel.addView(LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(avatar, lp(ctx.px(56), ctx.px(56)))
            addView(accountName, lp(ctx.px(200), WRAP).apply { marginStart = ctx.px(16) })
        }, flp(WRAP, WRAP, Gravity.BOTTOM or Gravity.START).apply { leftMargin = ctx.px(20); bottomMargin = ctx.px(56 + 56 + 24) })
        addView(scrim, LayoutParams(MATCH, MATCH))
        addView(panel, LayoutParams(ctx.px(96), MATCH))

        items.forEachIndexed { i, item ->
            item.contentDescription = item.label.text
            item.showLabel(false)
            item.isFocusable = false
            item.setOnClickListener {
                if (i < 3) host.select(Page.entries[i]) else host.requestSignOut()
            }
            item.setOnKeyListener { _, code, e ->
                if (e.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (code) {
                    KeyEvent.KEYCODE_DPAD_UP -> { if (i > 0) items[i - 1].requestFocus(); true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { if (i < items.size - 1) items[i + 1].requestFocus(); true }
                    KeyEvent.KEYCODE_DPAD_LEFT -> true
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { close(); true }
                    else -> false
                }
            }
        }
        current = Page.HOME
    }

    /** Expands the rail and focuses the current page's item; [from] gets focus back on close. */
    fun open(from: View?) {
        if (expanded) return
        expanded = true
        returnTo = from
        setExpandedLook(true)
        items.forEach { it.isFocusable = true }
        items[current.ordinal].requestFocus()
    }

    /** Collapses. Focus goes back to the opener unless the caller already moved it out of the rail. */
    fun close() {
        if (!expanded) return
        expanded = false
        if (hasFocus()) returnTo?.takeIf { it.isAttachedToWindow && it.isShown }?.requestFocus()
        returnTo = null
        items.forEach { it.isFocusable = false }
        setExpandedLook(false)
    }

    /** Shows the account's display name (else the username) and avatar. */
    fun bindAccount(username: String, profile: Profile, token: String?) {
        avatar.bind(username, profile, token)
        accountName.text = Account.nameOf(username, profile)
    }

    /** Puts focus on the Sign out item (after the sign-out confirm is cancelled). */
    fun focusSignOut() { if (expanded) items[3].requestFocus() }

    private fun setExpandedLook(on: Boolean) {
        val ctx = context
        scrim.visibility = if (on) VISIBLE else GONE
        wordmark.visibility = if (on) VISIBLE else GONE
        accountName.visibility = if (on) VISIBLE else GONE
        panel.layoutParams = (panel.layoutParams as LayoutParams).apply { width = ctx.px(if (on) 320 else 96) }
        items.forEach { item ->
            item.showLabel(on)
            item.layoutParams = item.layoutParams.apply { width = ctx.px(if (on) 280 else 56) }
        }
        requestLayout()
    }
}
