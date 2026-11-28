package me.watchy.tv

import android.annotation.SuppressLint
import android.content.Context
import android.widget.LinearLayout

/**
 * Settings page inside MainActivity (so the rail is shared): Stream format (Auto / fMP4 /
 * MPEG-TS, saved on this device), its hint, and a device line. Content from x=152.
 */
@SuppressLint("ViewConstructor")
class SettingsView(ctx: Context) : LinearLayout(ctx) {
    private val hint = ctx.text("", Type.BODY, R.color.text_dim).multiline(3)
    private val options: List<NavItem> = StreamFormat.entries.map { NavItem(ctx, null, it.label, R.color.surface, R.color.text) }

    init {
        orientation = VERTICAL
        setPadding(ctx.px(56), ctx.px(120), ctx.px(96), ctx.px(56))
        addView(ctx.text("Settings", Type.TITLE1))
        addView(ctx.text("Stream format", Type.OVERLINE, R.color.text_faint), lp().apply { topMargin = ctx.px(64) })
        val row = LinearLayout(ctx).apply { orientation = HORIZONTAL }
        options.forEachIndexed { i, o ->
            val f = StreamFormat.entries[i]
            o.setOnClickListener { select(f) }
            row.addView(o, lp(WRAP, ctx.px(80)).apply { marginEnd = ctx.px(16) })
        }
        addView(row, lp().apply { topMargin = ctx.px(24) })
        addView(hint, lp(ctx.px(1200)).apply { topMargin = ctx.px(24) })
        addView(ctx.text("This TV: ${Auth.deviceName(ctx)}  ·  Watchy ${BuildConfig.VERSION_NAME}", Type.CAPTION, R.color.text_faint),
            lp().apply { topMargin = ctx.px(48) })
        select(Streams.setting(ctx))
    }

    private fun select(f: StreamFormat) {
        Streams.setSetting(context, f)
        options.forEachIndexed { i, o -> o.chosen = StreamFormat.entries[i] == f }
        hint.text = f.hint
    }

    fun focusDefault() {
        options[Streams.setting(context).ordinal].requestFocus()
    }
}
